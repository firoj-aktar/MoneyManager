package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.designsystem.AppStrings
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.model.AppLanguage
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
import java.time.LocalDate
import java.time.LocalTime
import javax.crypto.KeyGenerator

class PaymentReminderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
            SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
    }

    private fun createEnv(): Pair<FinanceRepository, StorageRepository> {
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
        val repo = FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, FakeSmsSender())
        return repo to storageRepo
    }

    @Test
    fun `payment reminders persist encrypted sync root queue clear on logout and localize`() = runTest {
        val (repo, storageRepo) = createEnv()
        repo.initializeSecurityState()
        val user = repo.registerAccount("Firoj", "9876543210", "pass123".toCharArray()).getOrThrow()

        val due = LocalDate.now().plusDays(3).toString()
        val rem = repo.savePaymentReminder(
            title = "Pay Bike EMI (কিস্তি)",
            amountMinorUnits = 350_000L,
            dueDate = due,
            notifyTime = "18:00",
            note = "Till due date",
            linkedType = "EXPENSE"
        ).getOrThrow()

        assertEquals(1, repo.paymentReminders.value.size)
        assertEquals(1, storageRepo.getPaymentReminders().size)
        assertEquals("Pay Bike EMI (কিস্তি)", storageRepo.getPaymentReminders().single().title)
        assertEquals(LocalTime.of(18, 0), PaymentReminderWorker.parseNotifyTime("18:00"))
        assertEquals(LocalTime.of(9, 0), PaymentReminderWorker.parseNotifyTime("bad"))

        // Marking done removes it from active root notification queue while keeping vault record
        repo.setPaymentReminderDone(rem.reminderId, true).getOrThrow()
        assertTrue(repo.paymentReminders.value.single().isDone)
        assertEquals(0, storageRepo.getPaymentReminders().size)

        // Reopen -> returns to root queue; Logout -> clears in-memory & root queue while preserving vault on re-login
        repo.setPaymentReminderDone(rem.reminderId, false).getOrThrow()
        assertEquals(1, storageRepo.getPaymentReminders().size)
        repo.logout()
        assertEquals(0, repo.paymentReminders.value.size)
        assertEquals(0, storageRepo.getPaymentReminders().count { it.userId == user.userId })

        // Localized strings exist for Reminders
        assertTrue(AppStrings.forLanguage(AppLanguage.ENGLISH).titleReminders.contains("Reminders"))
        assertTrue(AppStrings.forLanguage(AppLanguage.HINDI).titleReminders.isNotBlank())
        assertTrue(AppStrings.forLanguage(AppLanguage.BENGALI).titleReminders.isNotBlank())
    }

    @Test
    fun `multi-slot future validation and daily expense reminder config persist encrypted`() = runTest {
        val (repo, storageRepo) = createEnv()
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543211", "pass123".toCharArray()).getOrThrow()

        val yesterday = LocalDate.now().minusDays(1).toString()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1).toString()

        // Past date rejected
        assertTrue(PaymentReminderWorker.validateFutureDateTime(yesterday, listOf("09:00"), today, LocalTime.of(10, 0)) != null)
        // Today with all past times rejected
        assertTrue(PaymentReminderWorker.validateFutureDateTime(today.toString(), listOf("08:00", "09:30"), today, LocalTime.of(10, 0)) != null)
        // Today with at least one future time allowed
        assertEquals(null, PaymentReminderWorker.validateFutureDateTime(today.toString(), listOf("08:00", "14:45"), today, LocalTime.of(10, 0)))

        // Multi-slot reminder saved, sorted & deduplicated
        val multi = repo.savePaymentReminder(
            title = "Pay Electricity Bill",
            amountMinorUnits = 150_000L,
            dueDate = tomorrow,
            notifyTimes = listOf("18:30", "09:15", "09:15", "13:05"),
            note = "3 custom clock slots",
            linkedType = "CUSTOM"
        ).getOrThrow()
        assertEquals(listOf("09:15", "13:05", "18:30"), multi.notifyTimes)
        assertEquals("09:15", multi.notifyTime)
        assertEquals("1:05 PM", PaymentReminderWorker.formatTime12h("13:05"))

        // Daily Expense Reminder toggle & custom clock time sync to root-encrypted config
        repo.updateSettings {
            it.copy(dailyExpenseReminderEnabled = true, dailyExpenseReminderTime = "21:15")
        }.getOrThrow()
        val dailyCfg = storageRepo.getDailyExpenseReminderConfig()
        assertTrue(dailyCfg.enabled)
        assertEquals("21:15", dailyCfg.notifyTime)
    }
}
