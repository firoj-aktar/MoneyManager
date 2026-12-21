package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.FriendLoanStatus
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.SmsDeliveryStatus
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootSnapshot
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRecoveryManager
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import javax.crypto.KeyGenerator

class FriendLoanTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender(
        var granted: Boolean = true
    ) : SmsSender {
        val sentMessages = mutableListOf<Pair<String, String>>()
        override fun hasSendSmsPermission(): Boolean = granted
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult {
            if (!granted) return SmsSendResult.PermissionDenied
            sentMessages.add(phoneNumber to message)
            return SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
        }
    }

    private fun createEnv(smsSender: SmsSender): Pair<FinanceRepository, StorageRepository> {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val dispatchers = object : AppDispatchers {
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
            override val main = Dispatchers.Main
        }
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val storage = SecureFileStorage(FileManager(tempFolder.newFolder()), EncryptionManager(kp, json), json, dispatchers)
        val storageRepo = StorageRepository(storage)
        val recovery = StorageRecoveryManager(storage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(storageRepo, storage, json, dispatchers)
        val bootProvider = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        val finRepo = FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, smsSender)
        return finRepo to storageRepo
    }

    @Test
    fun `phone normalization validation and default message formatting work`() {
        assertEquals("+919876543210", FriendLoanSmsFormatter.normalizePhoneNumber("+91 98765-43210"))
        assertEquals("9876543210", FriendLoanSmsFormatter.normalizePhoneNumber("(987) 654 3210"))
        assertTrue(FriendLoanSmsFormatter.isValidPhoneNumber("+91 98765-43210"))
        assertFalse(FriendLoanSmsFormatter.isValidPhoneNumber("12345"))

        val msg = FriendLoanSmsFormatter.buildDefaultMessage(
            loanType = FriendLoanType.LENT,
            friendName = "Rahul",
            remainingMinorUnits = 250_000L, // ₹2,500.00
            loanDateIso = "2026-12-01",
            reminderDateIso = "2026-12-08"
        )
        assertTrue(msg.contains("Rahul"))
        assertTrue(msg.contains("2,500.00"))
        assertTrue(msg.contains("08 Dec 2026"))
    }

    @Test
    fun `lent and borrow adjust bank and cash balances without distorting income or expense`() = runTest {
        val sms = FakeSmsSender()
        val (finRepo, storageRepo) = createEnv(sms)
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Tester", "9876543210", "pass123".toCharArray()).getOrThrow()

        val bank = finRepo.createAccount(
            name = "HDFC Bank",
            type = AccountType.BANK,
            openingBalanceMinorUnits = 1_000_000L, // ₹10,000
            color = 0xFF004C8F,
            icon = "account_balance"
        ).getOrThrow()
        val cash = finRepo.createAccount(
            name = "Cash",
            type = AccountType.CASH,
            openingBalanceMinorUnits = 500_000L, // ₹5,000
            color = 0xFF16A36A,
            icon = "payments"
        ).getOrThrow()

        val today = LocalDate.now().toString()
        // Lend ₹3,000 from HDFC with auto-SMS in 5 days + send immediately
        val lent = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Amit",
            rawPhoneNumber = "+91 98765 00001",
            isFromContacts = true,
            amountMinorUnits = 300_000L,
            accountId = bank.accountId,
            loanDate = today,
            notes = "Trip advance",
            autoSmsEnabled = true,
            reminderAfterDays = 5,
            customSmsMessage = null,
            sendSmsNow = true
        ).getOrThrow()

        assertEquals(SmsDeliveryStatus.SENT, lent.smsStatus)
        assertEquals(1, sms.sentMessages.size)
        assertEquals("+919876500001", sms.sentMessages.first().first)
        assertEquals(1, storageRepo.getSmsSchedules().size)
        assertEquals(700_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)
        // Must not create fake Income/Expense transactions
        assertEquals(0, finRepo.snapshot.value.transactions.size)

        // Borrow ₹1,000 into Cash
        val borrowed = finRepo.createFriendLoan(
            loanType = FriendLoanType.BORROWED,
            friendName = "Neha",
            rawPhoneNumber = "9876500002",
            isFromContacts = false,
            amountMinorUnits = 100_000L,
            accountId = cash.accountId,
            loanDate = today,
            notes = "Dinner split",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()

        assertEquals(600_000L, finRepo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        val directBorrowed = finRepo.createFriendLoan(
            loanType = FriendLoanType.BORROWED,
            friendName = "Ravi",
            rawPhoneNumber = "9876500004",
            isFromContacts = false,
            amountMinorUnits = 50_000L,
            accountId = cash.accountId,
            loanDate = today,
            notes = "Shop purchase paid directly",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = true,
            isPaidDirectlyForBorrower = true
        ).getOrThrow()

        assertTrue(directBorrowed.isPaidDirectlyForBorrower)
        assertEquals(600_000L, finRepo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)
        assertTrue(sms.sentMessages.last().second.contains("paying this amount directly for me"))

        // Amit repays ₹1,200 into Cash (partial)
        val partial = finRepo.addFriendLoanPayment(
            loanId = lent.loanId,
            amountMinorUnits = 120_000L,
            accountId = cash.accountId,
            paymentDate = today,
            note = "Cash return"
        ).getOrThrow()
        assertEquals(FriendLoanStatus.PARTIAL, FriendLoanSmsFormatter.statusOf(partial))
        assertEquals(180_000L, FriendLoanSmsFormatter.remainingAmountMinorUnits(partial))
        assertEquals(720_000L, finRepo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        val summary = FinancialCalculator.calculateFriendLoanSummary(finRepo.snapshot.value.friendLoans)
        assertEquals(180_000L, summary.toReceiveMinorUnits)
        assertEquals(150_000L, summary.toPayMinorUnits)
        assertEquals(30_000L, summary.netPositionMinorUnits)

        // Amit settles remaining ₹1,800 into HDFC -> cancels pending auto-SMS schedule!
        val settled = finRepo.addFriendLoanPayment(
            loanId = lent.loanId,
            amountMinorUnits = 180_000L,
            accountId = bank.accountId,
            paymentDate = today,
            note = "Full return"
        ).getOrThrow()
        assertTrue(settled.isSettled)
        assertEquals(0, storageRepo.getSmsSchedules().size)
        assertEquals(880_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)

        // Manual SMS send on borrowed record works
        val manualRes = finRepo.sendFriendLoanSmsNow(borrowed.loanId, "Hi Neha, paying ₹1000 tonight.").getOrThrow()
        assertTrue(manualRes is SmsSendResult.Sent)
        assertEquals(3, sms.sentMessages.size)

        // Logout clears pending schedules for privacy
        finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Vikram",
            rawPhoneNumber = "9876500003",
            isFromContacts = false,
            amountMinorUnits = 50_000L,
            accountId = bank.accountId,
            loanDate = today,
            notes = null,
            autoSmsEnabled = true,
            reminderAfterDays = 3,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()
        assertEquals(1, storageRepo.getSmsSchedules().size)
        finRepo.logout()
        assertEquals(0, storageRepo.getSmsSchedules().size)
    }

    @Test
    fun `optional phone number and pending delete protection work end to end`() = runTest {
        val sms = FakeSmsSender()
        val (finRepo, storageRepo) = createEnv(sms)
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Owner", "9876543277", "pass123".toCharArray()).getOrThrow()

        val bank = finRepo.createAccount("ICICI", AccountType.BANK, 500_000L, 0xFFF37021, "account_balance").getOrThrow()
        val today = LocalDate.now().toString()

        // Create lent entry WITHOUT phone number -> succeeds, autoSmsEnabled forced false, no SMS sent
        val loan = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Kiran",
            rawPhoneNumber = "",
            isFromContacts = false,
            amountMinorUnits = 100_000L,
            accountId = bank.accountId,
            loanDate = today,
            notes = "No phone yet",
            autoSmsEnabled = true,
            reminderAfterDays = 5,
            customSmsMessage = null,
            sendSmsNow = true
        ).getOrThrow()
        assertEquals("", loan.phoneNumber)
        assertFalse(loan.autoSmsEnabled)
        assertEquals(0, sms.sentMessages.size)
        assertEquals(0, storageRepo.getSmsSchedules().size)

        // Delete while PENDING -> must fail!
        val delPending = finRepo.deleteFriendLoan(loan.loanId)
        assertTrue(delPending.isFailure)
        assertTrue(delPending.exceptionOrNull()?.message.orEmpty().contains("settle", ignoreCase = true))

        // Partial payment (still pending) -> delete still blocked!
        finRepo.addFriendLoanPayment(loan.loanId, 40_000L, bank.accountId, today, "Part").getOrThrow()
        assertTrue(finRepo.deleteFriendLoan(loan.loanId).isFailure)

        // Update later to add phone number & enable SMS
        val updated = finRepo.updateFriendLoan(
            loanId = loan.loanId,
            loanType = FriendLoanType.LENT,
            friendName = "Kiran",
            rawPhoneNumber = "9876599999",
            isFromContacts = false,
            amountMinorUnits = 100_000L,
            accountId = bank.accountId,
            loanDate = today,
            notes = "Phone added later",
            autoSmsEnabled = true,
            reminderAfterDays = 5,
            customSmsMessage = null
        ).getOrThrow()
        assertEquals("9876599999", updated.phoneNumber)
        assertTrue(updated.autoSmsEnabled)

        // Settle remaining ₹600 -> now deletion succeeds and reverts balance back cleanly!
        finRepo.addFriendLoanPayment(loan.loanId, 60_000L, bank.accountId, today, "Final").getOrThrow()
        assertTrue(finRepo.deleteFriendLoan(loan.loanId).isSuccess)
        assertTrue(finRepo.snapshot.value.friendLoans.none { it.loanId == loan.loanId })
    }

    @Test
    fun `multiple daily auto-SMS time slots normalize sort deduplicate and persist in schedule`() = runTest {
        val sms = FakeSmsSender()
        val (finRepo, storageRepo) = createEnv(sms)
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Owner", "9876543266", "pass123".toCharArray()).getOrThrow()

        val bank = finRepo.createAccount("SBI", AccountType.BANK, 500_000L, 0xFF1D4ED8, "account_balance").getOrThrow()
        val today = LocalDate.now().toString()

        val loan = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Rohan",
            rawPhoneNumber = "9876588888",
            isFromContacts = false,
            amountMinorUnits = 200_000L,
            accountId = bank.accountId,
            loanDate = today,
            notes = "Multi-slot test",
            autoSmsEnabled = true,
            reminderAfterDays = 3,
            customSmsMessage = null,
            sendSmsNow = false,
            autoSmsTimes = listOf("18:30", "09:00", "09:00", "14:15", "20:00", "21:00", "22:00", "23:00")
        ).getOrThrow()

        assertEquals(6, loan.autoSmsTimes.size)
        assertEquals(listOf("09:00", "14:15", "18:30", "20:00", "21:00", "22:00"), loan.autoSmsTimes)
        val sched = storageRepo.getSmsSchedules().first { it.loanId == loan.loanId }
        assertEquals(loan.autoSmsTimes, sched.sendTimes)
        assertTrue(sched.sentSlotKeys.isEmpty())
    }

    @Test
    fun `distinct lent borrowed settled templates include payment history and auto footer`() = runTest {
        val sms = FakeSmsSender()
        val (finRepo, _) = createEnv(sms)
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Owner", "9876543255", "pass123".toCharArray()).getOrThrow()
        val bank = finRepo.createAccount("HDFC", AccountType.BANK, 500_000L, 0xFF004C8F, "account_balance").getOrThrow()

        val lentMsg = FriendLoanSmsFormatter.buildDefaultMessage(
            loanType = FriendLoanType.LENT,
            friendName = "Asha",
            remainingMinorUnits = 60_000L,
            loanDateIso = "2026-12-01",
            reminderDateIso = "2026-12-20",
            totalMinorUnits = 100_000L,
            paidMinorUnits = 40_000L,
            paymentHistoryLines = listOf("- Received ₹400.00 on 10 Dec 2026")
        )
        assertTrue(lentMsg.contains("PAYMENT REMINDER (LENT)"))
        assertTrue(lentMsg.contains("Already Paid:"))
        assertTrue(lentMsg.contains("Received ₹400.00 on 10 Dec 2026"))
        assertTrue(lentMsg.contains("600.00"))
        assertTrue(lentMsg.contains(FriendLoanSmsFormatter.AUTO_FOOTER))

        val borrowedMsg = FriendLoanSmsFormatter.buildDefaultMessage(
            loanType = FriendLoanType.BORROWED,
            friendName = "Suman",
            remainingMinorUnits = 50_000L,
            loanDateIso = "2026-12-02",
            reminderDateIso = "2026-12-25",
            totalMinorUnits = 100_000L,
            paidMinorUnits = 50_000L,
            paymentHistoryLines = listOf("- Paid ₹500.00 on 12 Dec 2026")
        )
        assertTrue(borrowedMsg.contains("REPAYMENT NOTE (BORROWED)"))
        assertTrue(borrowedMsg.contains("Already Repaid:"))
        assertTrue(borrowedMsg.contains(FriendLoanSmsFormatter.AUTO_FOOTER))

        val directBorrowedMsg = FriendLoanSmsFormatter.buildDefaultMessage(
            loanType = FriendLoanType.BORROWED,
            friendName = "Ravi",
            remainingMinorUnits = 50_000L,
            loanDateIso = "2026-12-02",
            reminderDateIso = "2026-12-25",
            isPaidDirectlyForBorrower = true
        )
        assertTrue(directBorrowedMsg.contains("paying this amount directly for me"))
        assertTrue(directBorrowedMsg.contains("was not deposited into my account"))

        // Partial & full settlement flow messages
        val loan = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Dev",
            rawPhoneNumber = "9876511111",
            isFromContacts = false,
            amountMinorUnits = 100_000L,
            accountId = bank.accountId,
            loanDate = "2026-12-01",
            notes = null,
            autoSmsEnabled = false,
            reminderAfterDays = 10,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()
        val afterPart = finRepo.addFriendLoanPayment(loan.loanId, 25_000L, bank.accountId, "2026-12-10", "25% part").getOrThrow()
        val partMsg = FriendLoanSmsFormatter.buildPartialPaymentMessage(afterPart, 25_000L, "2026-12-10")
        assertTrue(partMsg.contains("PARTIAL PAYMENT RECEIVED"))
        assertTrue(partMsg.contains("250.00"))
        assertTrue(partMsg.contains("750.00"))
        assertTrue(partMsg.contains(FriendLoanSmsFormatter.AUTO_FOOTER))

        val afterFull = finRepo.addFriendLoanPayment(loan.loanId, 75_000L, bank.accountId, "2026-12-15", "Final").getOrThrow()
        val settledMsg = FriendLoanSmsFormatter.resolveSmsMessage(afterFull)
        assertTrue(settledMsg.contains("ACCOUNT SETTLED (LENT)"))
        assertTrue(settledMsg.contains("SETTLED"))
        assertTrue(settledMsg.contains(FriendLoanSmsFormatter.AUTO_FOOTER))
    }

    @Test
    fun `exclude from bank works for both lent and borrow and same phone merges with history and sms`() = runTest {
        val sms = FakeSmsSender()
        val (finRepo, _) = createEnv(sms)
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Owner", "9876543288", "pass123".toCharArray()).getOrThrow()

        val bank = finRepo.createAccount("SBI", AccountType.BANK, 500_000L, 0xFF004C8F, "account_balance").getOrThrow()

        // 1. Borrow with blank accountId & excluded from bank -> succeeds, bank untouched
        val directBorrow = finRepo.createFriendLoan(
            loanType = FriendLoanType.BORROWED,
            friendName = "Suman",
            rawPhoneNumber = "9000011111",
            isFromContacts = false,
            amountMinorUnits = 25_000L,
            accountId = "",
            loanDate = "2026-12-19",
            notes = "Direct bill",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false,
            isPaidDirectlyForBorrower = true
        ).getOrThrow()
        assertTrue(directBorrow.isPaidDirectlyForBorrower)
        assertEquals("", directBorrow.accountId)
        assertEquals(500_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)

        // 2. Lent yesterday ₹100 from bank
        val first = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Rohan",
            rawPhoneNumber = "9876543210",
            isFromContacts = true,
            amountMinorUnits = 10_000L,
            accountId = bank.accountId,
            loanDate = "2026-12-20",
            notes = "Snacks",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false,
            isPaidDirectlyForBorrower = false
        ).getOrThrow()
        assertEquals(490_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)

        // 3. Lent today ₹200 to SAME number (with +91 prefix) and excluded from bank (people-to-people)
        val merged = finRepo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Rohan",
            rawPhoneNumber = "+91 98765-43210",
            isFromContacts = true,
            amountMinorUnits = 20_000L,
            accountId = "",
            loanDate = "2026-12-21",
            notes = "Bus fare",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = true,
            isPaidDirectlyForBorrower = true
        ).getOrThrow()

        assertEquals(first.loanId, merged.loanId)
        assertEquals(30_000L, merged.amountMinorUnits)
        assertEquals(2, merged.entries.size)
        // Bank only deducted by ₹100 (the ₹200 excluded entry must NOT touch bank balance)
        assertEquals(490_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)
        // Total active loans should still be 2 (Suman + merged Rohan)
        assertEquals(2, finRepo.snapshot.value.friendLoans.size)

        val addMsg = sms.sentMessages.last().second
        assertTrue(addMsg.contains("ADDITIONAL AMOUNT LENT"))
        assertTrue(addMsg.contains("Previous Amount:"))
        assertTrue(addMsg.contains("100.00"))
        assertTrue(addMsg.contains("Added Again:"))
        assertTrue(addMsg.contains("200.00"))
        assertTrue(addMsg.contains("Bus fare"))
        assertTrue(addMsg.contains("300.00"))

        // 4. Partial repayment ₹50 -> remaining ₹250, running ledger balances: 100 -> 300 -> 250
        val afterRepay = finRepo.addFriendLoanPayment(
            loanId = merged.loanId,
            amountMinorUnits = 5_000L,
            accountId = bank.accountId,
            paymentDate = "2026-12-22",
            note = "UPI return"
        ).getOrThrow()
        assertEquals(25_000L, FriendLoanSmsFormatter.remainingAmountMinorUnits(afterRepay))
        assertEquals(495_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)

        val events = FriendLoanSmsFormatter.buildLedgerEvents(afterRepay)
        assertEquals(3, events.size)
        assertEquals(10_000L, events[0].runningBalanceMinorUnits)
        assertEquals(30_000L, events[1].runningBalanceMinorUnits)
        assertEquals(25_000L, events[2].runningBalanceMinorUnits)

        val repayMsg = FriendLoanSmsFormatter.buildPartialPaymentMessage(
            loan = afterRepay,
            justPaidMinorUnits = 5_000L,
            paymentDateIso = "2026-12-22",
            paymentNote = "UPI return"
        )
        assertTrue(repayMsg.contains("Previous Balance:"))
        assertTrue(repayMsg.contains("Deducted Now:"))
        assertTrue(repayMsg.contains("UPI return"))
        assertTrue(repayMsg.contains("250.00"))
        assertTrue(repayMsg.contains("Full History:"))
    }
}
