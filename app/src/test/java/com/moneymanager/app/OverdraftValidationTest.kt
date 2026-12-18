package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.TransactionType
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import javax.crypto.KeyGenerator

class OverdraftValidationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
            SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
    }

    private fun createRepo(): FinanceRepository {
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
        val boot = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), boot, FakeSmsSender())
    }

    @Test
    fun `blocks expense transfer lent and borrowed repayment exceeding bank balance while allowing edits and credit card`() = runTest {
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "StrongPass123".toCharArray()).getOrThrow()

        val sbi = repo.createAccount("SBI", AccountType.SAVINGS, 100_000L, 0xFF1A4E8A, "account_balance", bankCode = "sbi").getOrThrow()
        val cash = repo.createAccount("Cash", AccountType.CASH, 0L, 0xFF16A36A, "payments", bankCode = "cash").getOrThrow()
        val card = repo.createAccount("SBI Credit Card", AccountType.CREDIT_CARD, 0L, 0xFF7C3AED, "credit_card", bankCode = "sbi").getOrThrow()
        val catId = repo.snapshot.value.categories.first { it.type == TransactionType.EXPENSE }.categoryId
        val today = DateTimeUtils.todayIso()

        // 1. Expense > balance (₹1,500 > ₹1,000) rejected
        val expOver = repo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 150_000L,
            categoryId = catId,
            accountId = sbi.accountId,
            description = "Overspend",
            transactionDate = today
        )
        assertTrue(expOver.isFailure)
        assertTrue(expOver.exceptionOrNull()?.message.orEmpty().contains("Insufficient balance"))

        // 2. Transfer > balance rejected
        val trOver = repo.transferBetweenAccounts(sbi.accountId, cash.accountId, 120_000L, "ATM")
        assertTrue(trOver.isFailure)
        assertTrue(trOver.exceptionOrNull()?.message.orEmpty().contains("Insufficient balance"))

        // 3. Lend > balance rejected
        val lendOver = repo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Raju",
            rawPhoneNumber = "",
            isFromContacts = false,
            amountMinorUnits = 120_000L,
            accountId = sbi.accountId,
            loanDate = today,
            notes = null,
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false
        )
        assertTrue(lendOver.isFailure)
        assertTrue(lendOver.exceptionOrNull()?.message.orEmpty().contains("Insufficient balance"))

        // 4. Valid expense ₹800 succeeds; editing same expense to ₹950 succeeds (credits back ₹800!)
        val exp = repo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 80_000L,
            categoryId = catId,
            accountId = sbi.accountId,
            description = "Groceries",
            transactionDate = today
        ).getOrThrow()
        val edited = repo.saveTransaction(
            existingId = exp.transactionId,
            type = TransactionType.EXPENSE,
            amountMinorUnits = 95_000L,
            categoryId = catId,
            accountId = sbi.accountId,
            description = "Groceries Updated",
            transactionDate = today
        ).getOrThrow()
        assertEquals(95_000L, edited.amountMinorUnits)

        // 5. Repaying borrowed loan exceeding Cash balance (₹0) rejected
        val borrowed = repo.createFriendLoan(
            loanType = FriendLoanType.BORROWED,
            friendName = "Amit",
            rawPhoneNumber = "",
            isFromContacts = false,
            amountMinorUnits = 50_000L,
            accountId = cash.accountId,
            loanDate = today,
            notes = null,
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()
        val repayOver = repo.addFriendLoanPayment(borrowed.loanId, 10_000L, sbi.accountId, today, "Part")
        assertTrue(repayOver.isFailure)
        assertTrue(repayOver.exceptionOrNull()?.message.orEmpty().contains("Insufficient balance"))

        // 6. Credit Card allows spending even with ₹0 balance
        val cardExp = repo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 250_000L,
            categoryId = catId,
            accountId = card.accountId,
            description = "Phone bill",
            transactionDate = today
        )
        assertTrue(cardExp.isSuccess)
    }
}
