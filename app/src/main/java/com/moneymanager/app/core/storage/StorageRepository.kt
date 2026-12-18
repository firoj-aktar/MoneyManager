package com.moneymanager.app.core.storage

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AuthConfig
import com.moneymanager.app.core.model.AutoBackupConfig
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.DailyExpenseReminderConfig
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.MessData
import com.moneymanager.app.core.model.MessSmsQueueEntry
import com.moneymanager.app.core.model.PaymentReminder
import com.moneymanager.app.core.model.PendingRecurringOccurrence
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.SmsReminderSchedule
import com.moneymanager.app.core.model.StorageManifest
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.UserRegistry
import com.moneymanager.app.core.security.AccountVaultManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level repository backed strictly by encrypted JSON files under `filesDir/secure-data/`.
 *
 * File layout:
 * - manifest.enc
 * - accounts.enc
 * - categories.enc
 * - budgets.enc
 * - savings-goals.enc
 * - recurring-transactions.enc
 * - pending-recurring.enc
 * - settings.enc
 * - auth-config.enc
 * - transactions/YYYY-MM.enc (monthly sharded transaction files)
 *
 * Optional in-memory caches are cleared immediately on app lock / backgrounding via [clearInMemoryCache].
 */
@Singleton
class StorageRepository @Inject constructor(
    private val rootStorage: SecureFileStorage
) {
    private val cacheMutex = Mutex()
    @Volatile
    private var activeVaultStorage: SecureFileStorage? = rootStorage
    @Volatile
    private var multiUserModeEnabled: Boolean = false

    private val storage: SecureFileStorage
        get() = activeVaultStorage
            ?: throw IllegalStateException("No authenticated user account is currently unlocked.")

    fun currentVaultStorage(): SecureFileStorage = storage

    fun rootRegistryStorage(): SecureFileStorage = rootStorage

    suspend fun enableMultiUserIsolation() {
        cacheMutex.withLock {
            multiUserModeEnabled = true
            activeVaultStorage = null
            clearCachesLocked()
        }
    }

    suspend fun attachUserVault(scopedStorage: SecureFileStorage) {
        cacheMutex.withLock {
            multiUserModeEnabled = true
            activeVaultStorage = scopedStorage
            clearCachesLocked()
        }
    }

    suspend fun detachUserVault() {
        cacheMutex.withLock {
            if (multiUserModeEnabled) {
                activeVaultStorage = null
            }
            clearCachesLocked()
        }
    }

    suspend fun getUserRegistry(): UserRegistry? =
        rootStorage.readObjectOrNull(AccountVaultManager.USERS_REGISTRY_FILE, UserRegistry.serializer())

    suspend fun saveUserRegistry(registry: UserRegistry) {
        rootStorage.writeObject(AccountVaultManager.USERS_REGISTRY_FILE, registry, UserRegistry.serializer())
    }

    suspend fun getPersistedSession(): com.moneymanager.app.core.model.PersistedSessionRecord? =
        rootStorage.readObjectOrNull(
            ACTIVE_SESSION_FILE,
            com.moneymanager.app.core.model.PersistedSessionRecord.serializer()
        )

    suspend fun savePersistedSession(record: com.moneymanager.app.core.model.PersistedSessionRecord) {
        rootStorage.writeObject(
            ACTIVE_SESSION_FILE,
            record,
            com.moneymanager.app.core.model.PersistedSessionRecord.serializer()
        )
    }

    suspend fun deletePersistedSession() {
        rootStorage.deleteFile(ACTIVE_SESSION_FILE, deleteBackup = true)
    }

    suspend fun getGlobalThemeMode(): com.moneymanager.app.core.model.ThemeMode {
        return runCatching {
            val raw = rootStorage.readFile(UI_THEME_FILE)
            val obj = rootStorage.json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
            val modeName = (obj?.get("themeMode") as? kotlinx.serialization.json.JsonPrimitive)?.content
            modeName?.let { com.moneymanager.app.core.model.ThemeMode.valueOf(it) }
                ?: com.moneymanager.app.core.model.ThemeMode.SYSTEM
        }.getOrDefault(com.moneymanager.app.core.model.ThemeMode.SYSTEM)
    }

    suspend fun saveGlobalThemeMode(mode: com.moneymanager.app.core.model.ThemeMode) {
        rootStorage.updateFile(UI_THEME_FILE, """{"themeMode":"${mode.name}"}""")
    }

    suspend fun saveRestoreFolder(treeUri: String, displayName: String) {
        val escapedUri = treeUri.replace("\\", "\\\\").replace("\"", "\\\"")
        val escapedName = displayName.replace("\\", "\\\\").replace("\"", "\\\"")
        rootStorage.updateFile(RESTORE_FOLDER_FILE, """{"treeUri":"$escapedUri","displayName":"$escapedName"}""")
    }

    suspend fun getRestoreFolder(): Pair<String, String>? {
        return runCatching {
            val raw = rootStorage.readFile(RESTORE_FOLDER_FILE)
            val obj = rootStorage.json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
            val uri = (obj?.get("treeUri") as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            val name = (obj?.get("displayName") as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            if (uri.isNotBlank()) uri to name.ifBlank { "MoneyManagerBackups" } else null
        }.getOrNull()
    }

    suspend fun saveBiometricWrappedDek(userId: String, dekBase64: String) {
        rootStorage.updateFile(AccountVaultManager.userBiometricKeyFile(userId), """{"dek":"$dekBase64"}""")
    }

    suspend fun readBiometricWrappedDek(userId: String): String? {
        return try {
            val raw = rootStorage.readFile(AccountVaultManager.userBiometricKeyFile(userId))
            val obj = rootStorage.json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
            (obj?.get("dek") as? kotlinx.serialization.json.JsonPrimitive)?.content
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteBiometricWrappedDek(userId: String) {
        rootStorage.deleteFile(AccountVaultManager.userBiometricKeyFile(userId), deleteBackup = true)
    }

    fun hasLegacySingleVaultData(): Boolean {
        val fm = rootStorage.fileManager
        return fm.exists(ACCOUNTS_FILE) ||
            fm.listFilesInDir(TRANSACTIONS_DIR).isNotEmpty() ||
            fm.exists(BUDGETS_FILE) ||
            fm.exists(GOALS_FILE)
    }

    suspend fun deleteLegacySingleVaultFilesAfterMigration() {
        val legacyFiles = listOf(
            MANIFEST_FILE,
            ACCOUNTS_FILE,
            CATEGORIES_FILE,
            BUDGETS_FILE,
            GOALS_FILE,
            RECURRING_FILE,
            PENDING_RECURRING_FILE,
            SETTINGS_FILE,
            AUTH_CONFIG_FILE
        )
        legacyFiles.forEach { rootStorage.deleteFile(it, deleteBackup = true) }
        rootStorage.listFilesInDir(TRANSACTIONS_DIR).forEach {
            rootStorage.deleteFile(it, deleteBackup = true)
        }
    }

    fun isVaultAttached(): Boolean = activeVaultStorage != null
    private var accountsCache: List<Account>? = null
    private var categoriesCache: List<Category>? = null
    private var budgetsCache: List<Budget>? = null
    private var goalsCache: List<SavingsGoal>? = null
    private var recurringCache: List<RecurringTransaction>? = null
    private var pendingRecurringCache: List<PendingRecurringOccurrence>? = null
    private var friendLoansCache: List<FriendLoan>? = null
    private var messDataCache: MessData? = null
    private var settingsCache: AppSettings? = null
    private val monthlyTxCache = mutableMapOf<String, List<Transaction>>()

    private val accountListSerializer = ListSerializer(Account.serializer())
    private val categoryListSerializer = ListSerializer(Category.serializer())
    private val budgetListSerializer = ListSerializer(Budget.serializer())
    private val goalListSerializer = ListSerializer(SavingsGoal.serializer())
    private val recurringListSerializer = ListSerializer(RecurringTransaction.serializer())
    private val pendingListSerializer = ListSerializer(PendingRecurringOccurrence.serializer())
    private val friendLoanListSerializer = ListSerializer(FriendLoan.serializer())
    private val smsScheduleListSerializer = ListSerializer(SmsReminderSchedule.serializer())
    private val messSmsQueueListSerializer = ListSerializer(MessSmsQueueEntry.serializer())
    private val paymentReminderListSerializer = ListSerializer(PaymentReminder.serializer())
    private val txListSerializer = ListSerializer(Transaction.serializer())

    suspend fun clearInMemoryCache() {
        cacheMutex.withLock {
            clearCachesLocked()
        }
    }

    private fun clearCachesLocked() {
        accountsCache = null
        categoriesCache = null
        budgetsCache = null
        goalsCache = null
        recurringCache = null
        pendingRecurringCache = null
        friendLoansCache = null
        messDataCache = null
        settingsCache = null
        monthlyTxCache.clear()
    }

    suspend fun getManifest(): StorageManifest? =
        storage.readObjectOrNull(MANIFEST_FILE, StorageManifest.serializer())

    suspend fun saveManifest(manifest: StorageManifest) {
        storage.writeObject(MANIFEST_FILE, manifest, StorageManifest.serializer())
    }

    suspend fun getAccounts(): List<Account> = cacheMutex.withLock {
        accountsCache ?: (storage.readObjectOrNull(ACCOUNTS_FILE, accountListSerializer) ?: emptyList())
            .also { accountsCache = it }
    }

    suspend fun saveAccounts(accounts: List<Account>) = cacheMutex.withLock {
        storage.writeObject(ACCOUNTS_FILE, accounts, accountListSerializer)
        accountsCache = accounts
        updateManifestCountsLocked(accountCount = accounts.size)
    }

    suspend fun getCategories(): List<Category> = cacheMutex.withLock {
        categoriesCache ?: (storage.readObjectOrNull(CATEGORIES_FILE, categoryListSerializer) ?: emptyList())
            .also { categoriesCache = it }
    }

    suspend fun saveCategories(categories: List<Category>) = cacheMutex.withLock {
        storage.writeObject(CATEGORIES_FILE, categories, categoryListSerializer)
        categoriesCache = categories
        updateManifestCountsLocked(categoryCount = categories.size)
    }

    suspend fun getBudgets(): List<Budget> = cacheMutex.withLock {
        budgetsCache ?: (storage.readObjectOrNull(BUDGETS_FILE, budgetListSerializer) ?: emptyList())
            .also { budgetsCache = it }
    }

    suspend fun saveBudgets(budgets: List<Budget>) = cacheMutex.withLock {
        storage.writeObject(BUDGETS_FILE, budgets, budgetListSerializer)
        budgetsCache = budgets
        updateManifestCountsLocked(budgetCount = budgets.size)
    }

    suspend fun getSavingsGoals(): List<SavingsGoal> = cacheMutex.withLock {
        goalsCache ?: (storage.readObjectOrNull(GOALS_FILE, goalListSerializer) ?: emptyList())
            .also { goalsCache = it }
    }

    suspend fun saveSavingsGoals(goals: List<SavingsGoal>) = cacheMutex.withLock {
        storage.writeObject(GOALS_FILE, goals, goalListSerializer)
        goalsCache = goals
        updateManifestCountsLocked(goalCount = goals.size)
    }

    suspend fun getRecurringTransactions(): List<RecurringTransaction> = cacheMutex.withLock {
        recurringCache ?: (storage.readObjectOrNull(RECURRING_FILE, recurringListSerializer) ?: emptyList())
            .also { recurringCache = it }
    }

    suspend fun saveRecurringTransactions(items: List<RecurringTransaction>) = cacheMutex.withLock {
        storage.writeObject(RECURRING_FILE, items, recurringListSerializer)
        recurringCache = items
        updateManifestCountsLocked(recurringCount = items.size)
    }

    suspend fun getPendingRecurring(): List<PendingRecurringOccurrence> = cacheMutex.withLock {
        pendingRecurringCache ?: (storage.readObjectOrNull(PENDING_RECURRING_FILE, pendingListSerializer) ?: emptyList())
            .also { pendingRecurringCache = it }
    }

    suspend fun savePendingRecurring(items: List<PendingRecurringOccurrence>) = cacheMutex.withLock {
        storage.writeObject(PENDING_RECURRING_FILE, items, pendingListSerializer)
        pendingRecurringCache = items
    }

    suspend fun getFriendLoans(): List<FriendLoan> = cacheMutex.withLock {
        friendLoansCache ?: (storage.readObjectOrNull(FRIEND_LOANS_FILE, friendLoanListSerializer) ?: emptyList())
            .also { friendLoansCache = it }
    }

    suspend fun saveFriendLoans(items: List<FriendLoan>) = cacheMutex.withLock {
        storage.writeObject(FRIEND_LOANS_FILE, items, friendLoanListSerializer)
        friendLoansCache = items
        updateManifestCountsLocked(friendLoanCount = items.size)
    }

    // --- Root Keystore-encrypted SMS schedule queue (used by FriendReminderSmsWorker while locked) ---

    private val smsQueueMutex = Mutex()

    suspend fun getSmsSchedules(): List<SmsReminderSchedule> = smsQueueMutex.withLock {
        rootStorage.readObjectOrNull(SMS_SCHEDULES_FILE, smsScheduleListSerializer) ?: emptyList()
    }

    suspend fun saveSmsSchedules(items: List<SmsReminderSchedule>) = smsQueueMutex.withLock {
        rootStorage.writeObject(SMS_SCHEDULES_FILE, items, smsScheduleListSerializer)
    }

    suspend fun upsertSmsSchedule(item: SmsReminderSchedule) = smsQueueMutex.withLock {
        val current = (rootStorage.readObjectOrNull(SMS_SCHEDULES_FILE, smsScheduleListSerializer) ?: emptyList())
            .toMutableList()
        val idx = current.indexOfFirst { it.loanId == item.loanId && it.userId == item.userId }
        if (idx >= 0) current[idx] = item else current.add(item)
        rootStorage.writeObject(SMS_SCHEDULES_FILE, current, smsScheduleListSerializer)
    }

    suspend fun removeSmsSchedule(loanId: String, userId: String) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(SMS_SCHEDULES_FILE, smsScheduleListSerializer) ?: emptyList()
        val updated = current.filterNot { it.loanId == loanId && it.userId == userId }
        if (updated.size != current.size) {
            rootStorage.writeObject(SMS_SCHEDULES_FILE, updated, smsScheduleListSerializer)
        }
    }

    suspend fun removeSmsSchedulesForUser(userId: String) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(SMS_SCHEDULES_FILE, smsScheduleListSerializer) ?: emptyList()
        val updated = current.filterNot { it.userId == userId }
        if (updated.size != current.size) {
            rootStorage.writeObject(SMS_SCHEDULES_FILE, updated, smsScheduleListSerializer)
        }
    }

    // --- Mess Manager (per-user vault + root Keystore-encrypted auto-SMS queue) ---

    suspend fun getMessData(): MessData = cacheMutex.withLock {
        messDataCache ?: (storage.readObjectOrNull(MESS_DATA_FILE, MessData.serializer()) ?: MessData())
            .also { messDataCache = it }
    }

    suspend fun saveMessData(data: MessData) = cacheMutex.withLock {
        storage.writeObject(MESS_DATA_FILE, data, MessData.serializer())
        messDataCache = data
    }

    suspend fun getMessSmsQueues(): List<MessSmsQueueEntry> = smsQueueMutex.withLock {
        rootStorage.readObjectOrNull(MESS_SMS_QUEUE_FILE, messSmsQueueListSerializer) ?: emptyList()
    }

    suspend fun saveMessSmsQueues(items: List<MessSmsQueueEntry>) = smsQueueMutex.withLock {
        rootStorage.writeObject(MESS_SMS_QUEUE_FILE, items, messSmsQueueListSerializer)
    }

    suspend fun upsertMessSmsQueue(entry: MessSmsQueueEntry) = smsQueueMutex.withLock {
        val current = (rootStorage.readObjectOrNull(MESS_SMS_QUEUE_FILE, messSmsQueueListSerializer) ?: emptyList())
            .toMutableList()
        val idx = current.indexOfFirst { it.userId == entry.userId && it.groupId == entry.groupId }
        if (idx >= 0) current[idx] = entry else current.add(entry)
        rootStorage.writeObject(MESS_SMS_QUEUE_FILE, current, messSmsQueueListSerializer)
    }

    suspend fun removeMessSmsQueueForGroup(userId: String, groupId: String) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(MESS_SMS_QUEUE_FILE, messSmsQueueListSerializer) ?: emptyList()
        val updated = current.filterNot { it.userId == userId && it.groupId == groupId }
        if (updated.size != current.size) {
            rootStorage.writeObject(MESS_SMS_QUEUE_FILE, updated, messSmsQueueListSerializer)
        }
    }

    suspend fun removeMessSmsQueueForUser(userId: String) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(MESS_SMS_QUEUE_FILE, messSmsQueueListSerializer) ?: emptyList()
        val updated = current.filterNot { it.userId == userId }
        if (updated.size != current.size) {
            rootStorage.writeObject(MESS_SMS_QUEUE_FILE, updated, messSmsQueueListSerializer)
        }
    }

    suspend fun getPaymentReminders(): List<PaymentReminder> = smsQueueMutex.withLock {
        rootStorage.readObjectOrNull(PAYMENT_REMINDERS_FILE, paymentReminderListSerializer) ?: emptyList()
    }

    suspend fun savePaymentReminders(reminders: List<PaymentReminder>) = smsQueueMutex.withLock {
        rootStorage.writeObject(PAYMENT_REMINDERS_FILE, reminders, paymentReminderListSerializer)
    }

    suspend fun syncPaymentRemindersQueueForUser(userId: String, activeReminders: List<PaymentReminder>) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(PAYMENT_REMINDERS_FILE, paymentReminderListSerializer) ?: emptyList()
        val others = current.filterNot { it.userId == userId }
        val toAdd = activeReminders.filter { !it.isDone }.map { it.copy(userId = userId) }
        rootStorage.writeObject(PAYMENT_REMINDERS_FILE, others + toAdd, paymentReminderListSerializer)
    }

    suspend fun removePaymentRemindersForUser(userId: String) = smsQueueMutex.withLock {
        val current = rootStorage.readObjectOrNull(PAYMENT_REMINDERS_FILE, paymentReminderListSerializer) ?: emptyList()
        val updated = current.filterNot { it.userId == userId }
        if (updated.size != current.size) {
            rootStorage.writeObject(PAYMENT_REMINDERS_FILE, updated, paymentReminderListSerializer)
        }
    }

    suspend fun getVaultPaymentReminders(): List<PaymentReminder> =
        storage.readObjectOrNull(PAYMENT_REMINDERS_FILE, paymentReminderListSerializer) ?: emptyList()

    suspend fun saveVaultPaymentReminders(reminders: List<PaymentReminder>) {
        storage.writeObject(PAYMENT_REMINDERS_FILE, reminders, paymentReminderListSerializer)
    }

    suspend fun getDailyExpenseReminderConfig(): DailyExpenseReminderConfig = smsQueueMutex.withLock {
        rootStorage.readObjectOrNull(DAILY_EXPENSE_REMINDER_FILE, DailyExpenseReminderConfig.serializer())
            ?: DailyExpenseReminderConfig()
    }

    suspend fun saveDailyExpenseReminderConfig(config: DailyExpenseReminderConfig) = smsQueueMutex.withLock {
        rootStorage.writeObject(DAILY_EXPENSE_REMINDER_FILE, config, DailyExpenseReminderConfig.serializer())
    }

    suspend fun getAutoBackupConfig(): AutoBackupConfig =
        storage.readObjectOrNull(AUTO_BACKUP_CONFIG_FILE, AutoBackupConfig.serializer()) ?: AutoBackupConfig()

    suspend fun saveAutoBackupConfig(config: AutoBackupConfig) {
        storage.writeObject(AUTO_BACKUP_CONFIG_FILE, config, AutoBackupConfig.serializer())
    }

    suspend fun getSettings(): AppSettings = cacheMutex.withLock {
        settingsCache ?: (storage.readObjectOrNull(SETTINGS_FILE, AppSettings.serializer()) ?: AppSettings())
            .also { settingsCache = it }
    }

    suspend fun saveSettings(settings: AppSettings) = cacheMutex.withLock {
        storage.writeObject(SETTINGS_FILE, settings, AppSettings.serializer())
        settingsCache = settings
    }

    // AuthConfig is never cached in memory longer than the call itself.
    suspend fun getAuthConfig(): AuthConfig =
        storage.readObjectOrNull(AUTH_CONFIG_FILE, AuthConfig.serializer()) ?: AuthConfig()

    suspend fun saveAuthConfig(config: AuthConfig) {
        storage.writeObject(AUTH_CONFIG_FILE, config, AuthConfig.serializer())
    }

    suspend fun listTransactionMonths(): List<String> {
        return storage.listFilesInDir(TRANSACTIONS_DIR)
            .map { path -> path.substringAfterLast('/').removeSuffix(".enc") }
            .filter { MONTH_KEY_REGEX.matches(it) }
            .sorted()
    }

    suspend fun getTransactionsForMonth(monthKey: String): List<Transaction> = cacheMutex.withLock {
        require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month shard key: '$monthKey'" }
        monthlyTxCache[monthKey]
            ?: (storage.readObjectOrNull(transactionShardPath(monthKey), txListSerializer) ?: emptyList())
                .also { monthlyTxCache[monthKey] = it }
    }

    suspend fun getAllTransactions(): List<Transaction> {
        val months = listTransactionMonths()
        return cacheMutex.withLock {
            val all = mutableListOf<Transaction>()
            for (month in months) {
                val list = monthlyTxCache[month]
                    ?: (storage.readObjectOrNull(transactionShardPath(month), txListSerializer) ?: emptyList())
                        .also { monthlyTxCache[month] = it }
                all.addAll(list)
            }
            all.sortedWith(
                compareByDescending<Transaction> { it.transactionDate }
                    .thenByDescending { it.createdAt }
            )
        }
    }

    suspend fun saveTransactionsForMonth(monthKey: String, transactions: List<Transaction>) =
        cacheMutex.withLock {
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month shard key: '$monthKey'" }
            val path = transactionShardPath(monthKey)
            if (transactions.isEmpty()) {
                storage.deleteFile(path, deleteBackup = false)
                monthlyTxCache.remove(monthKey)
            } else {
                storage.writeObject(path, transactions, txListSerializer)
                monthlyTxCache[monthKey] = transactions
            }
            refreshTransactionManifestLocked()
        }

    suspend fun upsertTransaction(transaction: Transaction, previousMonthKey: String? = null) {
        val targetMonth = DateTimeUtils.monthShardKey(transaction.transactionDate)
            ?: throw IllegalArgumentException("Invalid transaction date: ${transaction.transactionDate}")

        cacheMutex.withLock {
            if (previousMonthKey != null && previousMonthKey != targetMonth) {
                val oldList = loadMonthLocked(previousMonthKey)
                    .filterNot { it.transactionId == transaction.transactionId }
                writeOrDeleteMonthLocked(previousMonthKey, oldList)
            }
            val currentList = loadMonthLocked(targetMonth).toMutableList()
            val idx = currentList.indexOfFirst { it.transactionId == transaction.transactionId }
            if (idx >= 0) {
                currentList[idx] = transaction
            } else {
                currentList.add(transaction)
            }
            writeOrDeleteMonthLocked(targetMonth, currentList)
            refreshTransactionManifestLocked()
        }
    }

    suspend fun deleteTransaction(transactionId: String, monthKey: String): Boolean =
        cacheMutex.withLock {
            val currentList = loadMonthLocked(monthKey)
            val updated = currentList.filterNot { it.transactionId == transactionId }
            if (updated.size == currentList.size) {
                return@withLock false
            }
            writeOrDeleteMonthLocked(monthKey, updated)
            refreshTransactionManifestLocked()
            true
        }

    suspend fun replaceAllDataForRestore(
        accounts: List<Account>,
        categories: List<Category>,
        budgets: List<Budget>,
        savingsGoals: List<SavingsGoal>,
        recurringTransactions: List<RecurringTransaction>,
        friendLoans: List<FriendLoan> = emptyList(),
        messData: MessData = MessData(),
        transactionsByMonth: Map<String, List<Transaction>>,
        settings: AppSettings
    ) = cacheMutex.withLock {
        val existingMonths = storage.listFilesInDir(TRANSACTIONS_DIR)
            .map { it.substringAfterLast('/').removeSuffix(".enc") }
            .filter { MONTH_KEY_REGEX.matches(it) }

        storage.writeObject(ACCOUNTS_FILE, accounts, accountListSerializer)
        storage.writeObject(CATEGORIES_FILE, categories, categoryListSerializer)
        storage.writeObject(BUDGETS_FILE, budgets, budgetListSerializer)
        storage.writeObject(GOALS_FILE, savingsGoals, goalListSerializer)
        storage.writeObject(RECURRING_FILE, recurringTransactions, recurringListSerializer)
        storage.writeObject(PENDING_RECURRING_FILE, emptyList(), pendingListSerializer)
        storage.writeObject(FRIEND_LOANS_FILE, friendLoans, friendLoanListSerializer)
        storage.writeObject(MESS_DATA_FILE, messData, MessData.serializer())
        storage.writeObject(SETTINGS_FILE, settings, AppSettings.serializer())

        for (month in existingMonths) {
            if (!transactionsByMonth.containsKey(month)) {
                storage.deleteFile(transactionShardPath(month), deleteBackup = false)
            }
        }
        val activeMonths = mutableListOf<String>()
        var totalTx = 0
        for ((month, list) in transactionsByMonth.toSortedMap()) {
            if (MONTH_KEY_REGEX.matches(month) && list.isNotEmpty()) {
                storage.writeObject(transactionShardPath(month), list, txListSerializer)
                activeMonths.add(month)
                totalTx += list.size
            }
        }

        val now = DateTimeUtils.nowUtcIso()
        val existingManifest = storage.readObjectOrNull(MANIFEST_FILE, StorageManifest.serializer())
        storage.writeObject(
            MANIFEST_FILE,
            StorageManifest(
                schemaVersion = 1,
                formatVersion = 1,
                transactionMonths = activeMonths,
                accountCount = accounts.size,
                categoryCount = categories.size,
                budgetCount = budgets.size,
                goalCount = savingsGoals.size,
                recurringCount = recurringTransactions.size,
                friendLoanCount = friendLoans.size,
                totalTransactionCount = totalTx,
                createdAt = existingManifest?.createdAt?.ifBlank { now } ?: now,
                updatedAt = now
            ),
            StorageManifest.serializer()
        )

        accountsCache = accounts
        categoriesCache = categories
        budgetsCache = budgets
        goalsCache = savingsGoals
        recurringCache = recurringTransactions
        pendingRecurringCache = emptyList()
        friendLoansCache = friendLoans
        messDataCache = messData
        settingsCache = settings
        monthlyTxCache.clear()
        monthlyTxCache.putAll(transactionsByMonth.filter { it.value.isNotEmpty() })
    }

    suspend fun clearAllDataForAuthenticatedReset() {
        cacheMutex.withLock {
            if (multiUserModeEnabled) {
                storage.wipeFilesOnly()
            } else {
                storage.wipeAllForAuthenticatedReset()
            }
            clearCachesLocked()
        }
    }

    private suspend fun loadMonthLocked(monthKey: String): List<Transaction> {
        return monthlyTxCache[monthKey]
            ?: (storage.readObjectOrNull(transactionShardPath(monthKey), txListSerializer) ?: emptyList())
                .also { monthlyTxCache[monthKey] = it }
    }

    private suspend fun writeOrDeleteMonthLocked(monthKey: String, transactions: List<Transaction>) {
        val path = transactionShardPath(monthKey)
        if (transactions.isEmpty()) {
            storage.deleteFile(path, deleteBackup = false)
            monthlyTxCache.remove(monthKey)
        } else {
            storage.writeObject(path, transactions, txListSerializer)
            monthlyTxCache[monthKey] = transactions
        }
    }

    private suspend fun refreshTransactionManifestLocked() {
        val months = storage.listFilesInDir(TRANSACTIONS_DIR)
            .map { it.substringAfterLast('/').removeSuffix(".enc") }
            .filter { MONTH_KEY_REGEX.matches(it) }
            .sorted()
        var totalTx = 0
        for (month in months) {
            totalTx += loadMonthLocked(month).size
        }
        updateManifestCountsLocked(
            transactionMonths = months,
            totalTransactionCount = totalTx
        )
    }

    private suspend fun updateManifestCountsLocked(
        transactionMonths: List<String>? = null,
        accountCount: Int? = null,
        categoryCount: Int? = null,
        budgetCount: Int? = null,
        goalCount: Int? = null,
        recurringCount: Int? = null,
        friendLoanCount: Int? = null,
        totalTransactionCount: Int? = null
    ) {
        val existing = storage.readObjectOrNull(MANIFEST_FILE, StorageManifest.serializer())
        val now = DateTimeUtils.nowUtcIso()
        val updated = StorageManifest(
            schemaVersion = 1,
            formatVersion = 1,
            transactionMonths = transactionMonths ?: existing?.transactionMonths ?: emptyList(),
            accountCount = accountCount ?: existing?.accountCount ?: 0,
            categoryCount = categoryCount ?: existing?.categoryCount ?: 0,
            budgetCount = budgetCount ?: existing?.budgetCount ?: 0,
            goalCount = goalCount ?: existing?.goalCount ?: 0,
            recurringCount = recurringCount ?: existing?.recurringCount ?: 0,
            friendLoanCount = friendLoanCount ?: existing?.friendLoanCount ?: 0,
            totalTransactionCount = totalTransactionCount ?: existing?.totalTransactionCount ?: 0,
            createdAt = existing?.createdAt?.ifBlank { now } ?: now,
            updatedAt = now
        )
        storage.writeObject(MANIFEST_FILE, updated, StorageManifest.serializer())
    }

    companion object {
        const val MANIFEST_FILE = "manifest.enc"
        const val ACCOUNTS_FILE = "accounts.enc"
        const val CATEGORIES_FILE = "categories.enc"
        const val BUDGETS_FILE = "budgets.enc"
        const val GOALS_FILE = "savings-goals.enc"
        const val RECURRING_FILE = "recurring-transactions.enc"
        const val PENDING_RECURRING_FILE = "pending-recurring.enc"
        const val FRIEND_LOANS_FILE = "friend-loans.enc"
        const val SMS_SCHEDULES_FILE = "sms-schedules.enc"
        const val MESS_DATA_FILE = "mess-data.enc"
        const val MESS_SMS_QUEUE_FILE = "mess-sms-queue.enc"
        const val PAYMENT_REMINDERS_FILE = "payment-reminders.enc"
        const val DAILY_EXPENSE_REMINDER_FILE = "daily-expense-reminder.enc"
        const val AUTO_BACKUP_CONFIG_FILE = "auto-backup-config.enc"
        const val SETTINGS_FILE = "settings.enc"
        const val AUTH_CONFIG_FILE = "auth-config.enc"
        const val UI_THEME_FILE = "ui-theme.enc"
        const val RESTORE_FOLDER_FILE = "restore-folder.enc"
        const val ACTIVE_SESSION_FILE = "active-session.enc"
        const val TRANSACTIONS_DIR = "transactions"

        private val MONTH_KEY_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])$")

        fun transactionShardPath(monthKey: String): String = "$TRANSACTIONS_DIR/$monthKey.enc"
    }
}
