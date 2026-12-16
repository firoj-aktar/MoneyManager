package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.MessDefaultTemplates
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

class MessManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        val sent = mutableListOf<Pair<String, String>>()
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult {
            sent.add(phoneNumber to message)
            return SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
        }
    }

    private fun createEnv(sms: SmsSender): Pair<FinanceRepository, StorageRepository> {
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
        val repo = FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, sms)
        return repo to storageRepo
    }

    @Test
    fun `mess template rendering and auto broadcast schedule idempotency work`() {
        val rendered = MessMessageFormatter.renderMemberMessage(
            template = MessDefaultTemplates.REMINDER_TEMPLATE,
            memberName = "Rohan",
            messName = "Sunrise Mess",
            amountMinorUnits = 350_000L, // ₹3,500
            monthKey = "2026-12",
            dueDayOfMonth = 5
        )
        assertTrue(rendered.contains("Rohan"))
        assertTrue(rendered.contains("Sunrise Mess"))
        assertTrue(rendered.contains("3,500.00"))
        assertTrue(rendered.contains("05 Dec 2026"))

        // Before start day -> false
        assertFalse(MessMessageFormatter.isAutoBroadcastDue(5, 1, null, LocalDate.of(2026, 12, 3)))
        // On start day with no prior send -> true
        assertTrue(MessMessageFormatter.isAutoBroadcastDue(1, 1, null, LocalDate.of(2026, 12, 1)))
        // Same day already sent -> false (idempotent)
        assertFalse(MessMessageFormatter.isAutoBroadcastDue(1, 1, "2026-12-01", LocalDate.of(2026, 12, 1)))
        // Interval 3 days: day 2 false, day 4 true
        assertFalse(MessMessageFormatter.isAutoBroadcastDue(1, 3, "2026-12-01", LocalDate.of(2026, 12, 3)))
        assertTrue(MessMessageFormatter.isAutoBroadcastDue(1, 3, "2026-12-01", LocalDate.of(2026, 12, 4)))
        // One-time per month: false later in same month, true next month
        assertFalse(MessMessageFormatter.isAutoBroadcastDue(1, 0, "2026-12-01", LocalDate.of(2026, 12, 10)))
        assertTrue(MessMessageFormatter.isAutoBroadcastDue(1, 0, "2026-12-01", LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `mess members bulk sms mark paid thank you sms and logout queue cleanup work`() = runTest {
        val sms = FakeSmsSender()
        val (repo, storageRepo) = createEnv(sms)
        repo.initializeSecurityState()
        repo.registerAccount("MessOwner", "9876543299", "pass123".toCharArray()).getOrThrow()

        repo.updateMessConfig(
            messName = "Green Valley Mess",
            defaultMonthlyAmountMinorUnits = 300_000L,
            receiveAccountId = null,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 2,
            autoSmsEnabled = true,
            reminderMessageTemplate = MessDefaultTemplates.REMINDER_TEMPLATE,
            paidMessageTemplate = MessDefaultTemplates.PAID_TEMPLATE
        ).getOrThrow()

        val m1 = repo.saveMessMember(null, "Suresh", "+91 98765 11111", true, 300_000L, "Room 101").getOrThrow()
        val m2 = repo.saveMessMember(null, "Mahesh", "9876522222", false, 350_000L, "Room 102").getOrThrow()

        val monthKey = DateTimeUtils.todayIso().take(7)
        val summaryBefore = MessMessageFormatter.computeMonthSummary(repo.snapshot.value.messData, monthKey)
        assertEquals(2, summaryBefore.activeMemberCount)
        assertEquals(650_000L, summaryBefore.totalExpectedMinorUnits)
        assertEquals(0L, summaryBefore.totalCollectedMinorUnits)

        // Bulk SMS sends personalized amounts to both unpaid members
        val (sent, failed, total) = repo.sendMessReminderToAllUnpaid(monthKey).getOrThrow()
        assertEquals(2, total)
        assertEquals(2, sent)
        assertEquals(0, failed)
        assertTrue(sms.sent.any { it.first == "+919876511111" && it.second.contains("3,000.00") && it.second.contains("Green Valley Mess") })
        assertTrue(sms.sent.any { it.first == "9876522222" && it.second.contains("3,500.00") })

        // Mark Suresh PAID with Thank-You SMS
        sms.sent.clear()
        val paidRes = repo.setMessMemberPaid(m1.memberId, monthKey, true, null, sendPaidSms = true).getOrThrow()
        assertTrue(paidRes is SmsSendResult.Sent)
        assertEquals(1, sms.sent.size)
        assertTrue(sms.sent.first().second.contains("PAID"))

        val summaryAfter = MessMessageFormatter.computeMonthSummary(repo.snapshot.value.messData, monthKey)
        assertEquals(1, summaryAfter.paidCount)
        assertEquals(1, summaryAfter.unpaidCount)
        assertEquals(300_000L, summaryAfter.totalCollectedMinorUnits)
        assertEquals(350_000L, summaryAfter.totalPendingMinorUnits)

        // Only Mahesh remains in auto-SMS queue
        val queue = storageRepo.getMessSmsQueues().first()
        assertEquals(1, queue.unpaidMembers.size)
        assertEquals(m2.memberId, queue.unpaidMembers.first().memberId)

        // Logout scrubs mess SMS queue for privacy
        repo.logout()
        assertEquals(0, storageRepo.getMessSmsQueues().size)
    }

    @Test
    fun `paid group collection updates selected bank balance and reverses on unpaid and delete without inflating income`() = runTest {
        val sms = FakeSmsSender()
        val (repo, _) = createEnv(sms)
        repo.initializeSecurityState()
        repo.registerAccount("GroupAdmin", "9876543288", "pass123".toCharArray()).getOrThrow()

        val sbi = repo.createAccount("SBI Savings", AccountType.BANK, 1_000_000L, 0xFF1D4ED8, "account_balance").getOrThrow()
        val cash = repo.createAccount("Cash", AccountType.CASH, 200_000L, 0xFF16A36A, "payments").getOrThrow()

        val m1 = repo.saveMessMember(null, "Aarav", "9876510001", false, 300_000L, null).getOrThrow()
        val m2 = repo.saveMessMember(null, "Vihaan", "9876510002", false, 250_000L, null).getOrThrow()
        val monthKey = DateTimeUtils.todayIso().take(7)

        // Mark Aarav PAID into SBI -> SBI becomes ₹13,000, regular transactions stay empty
        repo.setMessMemberPaid(m1.memberId, monthKey, true, sbi.accountId, sendPaidSms = false).getOrThrow()
        assertEquals(1_300_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)
        assertEquals(0, repo.snapshot.value.transactions.size)

        // Mark Vihaan PAID into Cash -> Cash becomes ₹4,500
        repo.setMessMemberPaid(m2.memberId, monthKey, true, cash.accountId, sendPaidSms = false).getOrThrow()
        assertEquals(450_000L, repo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        // Unmark Aarav UNPAID -> SBI reverses back to ₹10,000
        repo.setMessMemberPaid(m1.memberId, monthKey, false, sbi.accountId, sendPaidSms = false).getOrThrow()
        assertEquals(1_000_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)

        // Delete Vihaan -> Cash reverses back to ₹2,000
        repo.deleteMessMember(m2.memberId).getOrThrow()
        assertEquals(200_000L, repo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        // Second group with paid member -> deleting group reverses SBI balance cleanly
        val grp2 = repo.createCollectionGroup(
            groupName = "Tuition Batch A",
            groupType = "Tuition",
            defaultMonthlyAmountMinorUnits = 150_000L,
            receiveAccountId = sbi.accountId,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 0,
            autoSmsEnabled = false,
            reminderMessageTemplate = MessDefaultTemplates.REMINDER_TEMPLATE,
            paidMessageTemplate = MessDefaultTemplates.PAID_TEMPLATE,
            customFields = emptyList()
        ).getOrThrow()
        assertTrue(grp2.customFields.isEmpty())

        val student = repo.saveMessMember(null, "Riya", "9876510003", false, 150_000L, null, groupId = grp2.groupId).getOrThrow()
        repo.setMessMemberPaid(student.memberId, monthKey, true, sbi.accountId, sendPaidSms = false).getOrThrow()
        assertEquals(1_150_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)

        repo.deleteCollectionGroup(grp2.groupId).getOrThrow()
        assertEquals(1_000_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)
    }
}
