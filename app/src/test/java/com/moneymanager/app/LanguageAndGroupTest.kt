package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.designsystem.AppStrings
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.AppLanguage
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.MessDefaultTemplates
import com.moneymanager.app.core.model.PaymentMethod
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

class LanguageAndGroupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult {
            return SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
        }
    }

    private fun createEnv(): FinanceRepository {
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
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, FakeSmsSender())
    }

    @Test
    fun `app languages return distinct localized strings for English Hindi and Bengali`() {
        val en = AppStrings.forLanguage(AppLanguage.ENGLISH)
        val hi = AppStrings.forLanguage(AppLanguage.HINDI)
        val bn = AppStrings.forLanguage(AppLanguage.BENGALI)

        assertEquals("Money Manager", en.appName)
        assertTrue(bn.appName.contains("ম্যা"))
        assertTrue(hi.appName.contains("मनी"))
        assertTrue(hi.navSettings.isNotBlank() && hi.navSettings != en.navSettings)
        assertTrue(bn.navSettings.isNotBlank() && bn.navSettings != en.navSettings)
        assertTrue(bn.titleGroupCollections != en.titleGroupCollections)
        assertTrue(hi.titleLentBorrow != en.titleLentBorrow)
        assertTrue(en.titleLentBorrow.contains("People"))
        assertTrue(en.titleGroupCollections.contains("Group"))
    }

    @Test
    fun `language setting group type and Bengali Unicode entries persist without double counting`() = runTest {
        val repo = createEnv()
        repo.initializeSecurityState()
        repo.registerAccount("ফিরোজ", "9876543210", "pass123".toCharArray()).getOrThrow()

        // Keep UI language English while storing Bengali & Hindi Unicode names/notes
        repo.updateSettings { it.copy(language = AppLanguage.ENGLISH) }.getOrThrow()
        assertEquals(AppLanguage.ENGLISH, repo.snapshot.value.settings.language)

        val acc = repo.createAccount("SBI Savings", AccountType.BANK, 1_000_000L, 0xFF16A6A1, "bank").getOrThrow()
        repo.saveTransaction(
            existingId = null,
            type = TransactionType.INCOME,
            amountMinorUnits = 500_000L,
            categoryId = repo.snapshot.value.categories.first { it.type == TransactionType.INCOME }.categoryId,
            accountId = acc.accountId,
            destinationAccountId = null,
            description = "বেতন (Salary)",
            notes = "মাসের আয় — हिन्दी नोट",
            transactionDate = DateTimeUtils.todayIso(),
            tags = listOf("বাংলা"),
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            isRefundOrReversal = false
        ).getOrThrow()

        // Group Collection configured for a School with Bengali school name & student
        repo.updateMessConfig(
            messName = "আদর্শ বিদ্যালয়",
            defaultMonthlyAmountMinorUnits = 150_000L,
            receiveAccountId = acc.accountId,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 2,
            autoSmsEnabled = false,
            reminderMessageTemplate = MessDefaultTemplates.REMINDER_TEMPLATE,
            paidMessageTemplate = MessDefaultTemplates.PAID_TEMPLATE,
            groupType = "School"
        ).getOrThrow()

        val student = repo.saveMessMember(null, "রাহুল দাস", "9876512345", false, 150_000L, "Class 6 · Roll 12").getOrThrow()
        val monthKey = DateTimeUtils.todayIso().take(7)
        repo.setMessMemberPaid(student.memberId, monthKey, true, acc.accountId, false, null).getOrThrow()

        // Lent entry for a non-friend person with Bengali note
        val loan = repo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "করিম চাচা",
            rawPhoneNumber = "9876500001",
            isFromContacts = false,
            amountMinorUnits = 200_000L,
            accountId = acc.accountId,
            loanDate = DateTimeUtils.todayIso(),
            notes = "দোকানের জন্য",
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()

        // Switch UI language to Bengali and verify persisted state
        repo.updateSettings { it.copy(language = AppLanguage.BENGALI) }.getOrThrow()
        val snap = repo.snapshot.value
        assertEquals(AppLanguage.BENGALI, snap.settings.language)
        assertEquals("School", snap.messData.config.groupType)
        assertEquals("আদর্শ বিদ্যালয়", snap.messData.config.messName)
        assertEquals("রাহুল দাস", snap.messData.members.single().name)
        assertEquals("করিম চাচা", snap.friendLoans.single().friendName)
        assertEquals("বেতন (Salary)", snap.transactions.single().description)

        // Verify SMS renders Unicode cleanly with {mess} mapped to School name
        val rendered = MessMessageFormatter.renderMemberMessage(
            template = MessDefaultTemplates.REMINDER_TEMPLATE,
            memberName = student.name,
            messName = snap.messData.config.messName,
            amountMinorUnits = 150_000L,
            monthKey = monthKey,
            dueDayOfMonth = 5
        )
        assertTrue(rendered.contains("রাহুল দাস"))
        assertTrue(rendered.contains("আদর্শ বিদ্যালয়"))

        // Verify unified display sources exist in snapshot WITHOUT double-counting into Income/Expense totals
        val incomeSum = snap.transactions
            .filter { it.transactionType == TransactionType.INCOME }
            .sumOf { it.amountMinorUnits }
        assertEquals(500_000L, incomeSum)
        assertEquals(1, snap.friendLoans.size)
        assertEquals(loan.loanId, snap.friendLoans.single().loanId)
        assertTrue(snap.messData.payments.any { it.isPaid })
        val totalBal = FinancialCalculator.calculateTotalActiveBalance(
            snap.accounts,
            snap.transactions,
            snap.friendLoans
        )
        assertEquals(1_300_000L, totalBal) // 10,000 + 5,000 income - 2,000 lent
    }
}
