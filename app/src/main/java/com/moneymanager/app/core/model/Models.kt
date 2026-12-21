package com.moneymanager.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Transaction(
    val transactionId: String,
    val transactionType: TransactionType,
    val amountMinorUnits: Long,
    val categoryId: String?,
    val accountId: String,
    val destinationAccountId: String? = null,
    val description: String,
    val notes: String? = null,
    val transactionDate: String, // ISO yyyy-MM-dd
    val createdAt: String,       // ISO UTC Instant
    val updatedAt: String,       // ISO UTC Instant
    val tags: List<String> = emptyList(),
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val recurringSourceId: String? = null,
    val recurringOccurrenceDate: String? = null,
    val isRefundOrReversal: Boolean = false,
    val reversalOfTransactionId: String? = null,
    val isAmountHidden: Boolean = false,
    val cashDenominationBreakdown: CashDenominationBreakdown? = null
)

@Serializable
enum class CashDenominationKind {
    COIN,
    NOTE
}

@Serializable
data class CashDenominationCount(
    val kind: CashDenominationKind,
    val denominationRupees: Int,
    val count: Int
)

@Serializable
data class CashDenominationBreakdown(
    val tendered: List<CashDenominationCount> = emptyList(),
    val changeReturned: List<CashDenominationCount> = emptyList()
)

@Serializable
data class Account(
    val accountId: String,
    val accountName: String,
    val accountType: AccountType,
    val openingBalanceMinorUnits: Long,
    val currentBalanceMinorUnits: Long = openingBalanceMinorUnits,
    val accountColor: Long = 0xFF142B4A,
    val accountIcon: String = "account_balance",
    val createdAt: String,
    val updatedAt: String,
    val isActive: Boolean = true,
    val bankCode: String? = null,
    val autoDepositEnabled: Boolean = false,
    val autoMonthlyDepositMinorUnits: Long? = null,
    val autoMonthlyDepositDay: Int? = null, // 1..28
    val lastAutoDepositMonth: String? = null, // e.g. "2026-12"
    val includeInTotal: Boolean = true
)

@Serializable
data class Category(
    val categoryId: String,
    val name: String,
    val type: TransactionType, // INCOME or EXPENSE only
    val icon: String,
    val color: Long,
    val isDefault: Boolean = false,
    val monthlyBudgetMinorUnits: Long? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class CategoryBudget(
    val categoryId: String,
    val limitMinorUnits: Long
)

@Serializable
data class Budget(
    val budgetId: String,
    val budgetName: String,
    val month: Int, // 1..12
    val year: Int,
    val totalLimitMinorUnits: Long,
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class GoalContribution(
    val contributionId: String,
    val amountMinorUnits: Long, // positive add, negative withdrawal
    val note: String? = null,
    val date: String,
    val createdAt: String
)

@Serializable
data class SavingsGoal(
    val goalId: String,
    val goalName: String,
    val targetAmountMinorUnits: Long,
    val savedAmountMinorUnits: Long,
    val targetDate: String? = null,
    val description: String? = null,
    val icon: String = "savings",
    val color: Long = 0xFF3F7FE8,
    val isCompleted: Boolean = false,
    val contributions: List<GoalContribution> = emptyList(),
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class RecurringTransaction(
    val recurringId: String,
    val title: String,
    val transactionType: TransactionType,
    val amountMinorUnits: Long,
    val categoryId: String?,
    val accountId: String,
    val destinationAccountId: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    val recurrenceType: RecurrenceType,
    val customIntervalDays: Int = 30,
    val startDate: String,
    val endDate: String? = null,
    val nextExecutionDate: String,
    val lastGeneratedDate: String? = null,
    val skippedOccurrenceDates: List<String> = emptyList(),
    val isActive: Boolean = true,
    val notes: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class PendingRecurringOccurrence(
    val occurrenceKey: String, // "${recurringId}_${dueDate}" for idempotency
    val recurringId: String,
    val dueDate: String,
    val title: String,
    val transactionType: TransactionType,
    val amountMinorUnits: Long,
    val categoryId: String?,
    val accountId: String,
    val destinationAccountId: String? = null,
    val paymentMethod: PaymentMethod,
    val notes: String? = null
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val currency: CurrencyCode = CurrencyCode.INR,
    val dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MINUTE,
    val biometricEnabled: Boolean = false,
    val hideBalanceOnLaunch: Boolean = false,
    val hideBanksByDefault: Boolean = false,
    val hideIncomeByDefault: Boolean = false,
    val hideExpenseByDefault: Boolean = false,
    val hideSavingsByDefault: Boolean = false,
    val hideExpenseHistoryByDefault: Boolean = false,
    val hideIncomeHistoryByDefault: Boolean = false,
    val hideTransferHistoryByDefault: Boolean = false,
    val hideBudgetsByDefault: Boolean = false,
    val hideReportsByDefault: Boolean = false,
    val hideGoalsByDefault: Boolean = false,
    val hideRecurringByDefault: Boolean = false,
    val hideFriendsByDefault: Boolean = false,
    val hideMessByDefault: Boolean = false,
    val balanceVisibilityLocked: Boolean = false,
    val hiddenAccountIds: List<String> = emptyList(),
    val screenCaptureProtection: Boolean = true,
    val defaultAccountId: String? = null,
    val defaultExpenseCategoryId: String? = "exp_food",
    val defaultIncomeCategoryId: String? = "inc_salary",
    val seededDefaultCategories: Boolean = false,
    val dailyExpenseReminderEnabled: Boolean = false,
    val dailyExpenseReminderTime: String = "20:00", // 24h HH:mm; displayed in 12-hour format
    val profilePhotoBase64: String? = null,
    val schemaVersion: Int = 1,
    val updatedAt: String = ""
)

@Serializable
data class AuthConfig(
    val isPinEnabled: Boolean = false,
    val pinLength: Int = 4,
    val saltBase64: String? = null,
    val verifierBase64: String? = null,
    val kdfAlgorithm: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val updatedAt: String = ""
)

@Serializable
data class FriendLoanEntry(
    val entryId: String,
    val amountMinorUnits: Long,
    val accountId: String = "",
    val entryDate: String, // ISO yyyy-MM-dd
    val note: String? = null,
    val excludedFromBank: Boolean = false,
    val createdAt: String
)

@Serializable
data class FriendLoanPayment(
    val paymentId: String,
    val amountMinorUnits: Long,
    val accountId: String,
    val paymentDate: String, // ISO yyyy-MM-dd
    val note: String? = null,
    val createdAt: String
)

@Serializable
data class FriendLoan(
    val loanId: String,
    val loanType: FriendLoanType,
    val friendName: String,
    val phoneNumber: String,
    val isFromContacts: Boolean = false,
    val amountMinorUnits: Long,
    val accountId: String = "",
    val loanDate: String, // ISO yyyy-MM-dd
    val dueDate: String? = null, // ISO yyyy-MM-dd optional pay/collect due date
    val notes: String? = null,
    val autoSmsEnabled: Boolean = false,
    val reminderAfterDays: Int = 7,
    val reminderDate: String? = null, // ISO yyyy-MM-dd (loanDate + reminderAfterDays)
    val autoSmsTimes: List<String> = listOf("09:00"), // 1..6 distinct 24h HH:mm slots per day
    val sentSlotKeys: List<String> = emptyList(), // e.g. "2026-12-20_09:00" for strict idempotency
    val customSmsMessage: String? = null,
    val smsStatus: SmsDeliveryStatus = SmsDeliveryStatus.NOT_SENT,
    val smsSendCount: Int = 0,
    val lastSmsSentAt: String? = null, // ISO UTC Instant
    val lastAutoSmsDate: String? = null, // ISO yyyy-MM-dd for strict idempotency
    val lastSmsError: String? = null,
    val isPaidDirectlyForBorrower: Boolean = false, // Used as "exclude from bank/cash" for both BORROWED and LENT
    val isSettled: Boolean = false,
    val isAmountHidden: Boolean = false,
    val entries: List<FriendLoanEntry> = emptyList(),
    val payments: List<FriendLoanPayment> = emptyList(),
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class SmsReminderSchedule(
    val loanId: String,
    val userId: String,
    val friendName: String,
    val phoneNumber: String,
    val message: String,
    val dueDate: String, // ISO yyyy-MM-dd
    val sendTimes: List<String> = listOf("09:00"), // 1..6 distinct 24h HH:mm slots per day
    val sentSlotKeys: List<String> = emptyList(), // e.g. "2026-12-20_09:00"
    val enabled: Boolean = true,
    val sent: Boolean = false,
    val sentAt: String? = null,
    val lastStatus: SmsDeliveryStatus = SmsDeliveryStatus.SCHEDULED,
    val lastError: String? = null,
    val updatedAt: String
)

@Serializable
data class StorageManifest(
    val schemaVersion: Int = 1,
    val formatVersion: Int = 1,
    val transactionMonths: List<String> = emptyList(),
    val accountCount: Int = 0,
    val categoryCount: Int = 0,
    val budgetCount: Int = 0,
    val goalCount: Int = 0,
    val recurringCount: Int = 0,
    val friendLoanCount: Int = 0,
    val totalTransactionCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class BackupMetadata(
    val backupId: String,
    val createdAt: String,
    val appVersion: String,
    val schemaVersion: Int,
    val accountCount: Int,
    val categoryCount: Int,
    val transactionCount: Int,
    val budgetCount: Int,
    val goalCount: Int,
    val recurringCount: Int,
    val friendLoanCount: Int = 0
)

@Serializable
data class MessConfig(
    val messName: String = "My Group",
    val groupType: String = "Mess", // School, Mess, Tuition, Hostel, Society, Gym, Office, Club, Custom
    val defaultMonthlyAmountMinorUnits: Long = 0L,
    val receiveAccountId: String? = null,
    val reminderStartDay: Int = 1, // 1..28
    val dueDayOfMonth: Int = 5,    // 1..28
    val repeatIntervalDays: Int = 1, // 0 = one-time on reminderStartDay, 1 = daily, 2/3/5/7 = every N days
    val autoSmsEnabled: Boolean = false,
    val reminderMessageTemplate: String = MessDefaultTemplates.REMINDER_TEMPLATE,
    val paidMessageTemplate: String = MessDefaultTemplates.PAID_TEMPLATE,
    val lastAutoBroadcastDate: String? = null,
    val updatedAt: String = ""
)

object MessDefaultTemplates {
    const val REMINDER_TEMPLATE =
        "Hi {name}, gentle reminder for {mess} ({month}): please pay your total amount {amount} within {dueDate}. Thank you!"
    const val PAID_TEMPLATE =
        "Hi {name}, thank you! Your {mess} payment of {amount} for {month} is received and marked PAID. Thanks!"
}

object MessDefaults {
    const val DEFAULT_GROUP_ID = "default_group"

    fun normalizeGroupName(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    /**
     * Generates a clean, stable snake_case field key from any label.
     * Supports English directly and falls back to `field_<n>` if the label uses non-ASCII scripts only.
     */
    fun generateFieldKey(label: String, existingKeys: Set<String> = emptySet()): String {
        val base = label.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "field" }
        var candidate = base
        var suffix = 2
        while (candidate in existingKeys) {
            candidate = "${base}_$suffix"
            suffix++
        }
        return candidate
    }

    fun sanitizeFieldKey(raw: String): String =
        raw.trim().lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')

    fun presetFieldsForType(groupType: String): List<GroupCustomField> = when (groupType.trim().lowercase()) {
        "school" -> listOf(
            GroupCustomField(key = "class_name", label = "Class", required = true),
            GroupCustomField(key = "roll_no", label = "Roll No"),
            GroupCustomField(key = "section", label = "Section")
        )
        "tuition" -> listOf(
            GroupCustomField(key = "batch", label = "Batch", required = true),
            GroupCustomField(key = "subject", label = "Subject")
        )
        "mess" -> listOf(
            GroupCustomField(key = "room_no", label = "Room No"),
            GroupCustomField(key = "bed_no", label = "Bed No")
        )
        "hostel" -> listOf(
            GroupCustomField(key = "room_no", label = "Room No", required = true),
            GroupCustomField(key = "floor", label = "Floor")
        )
        "society" -> listOf(
            GroupCustomField(key = "flat_no", label = "Flat No", required = true),
            GroupCustomField(key = "tower", label = "Tower / Block")
        )
        "gym" -> listOf(
            GroupCustomField(key = "plan", label = "Plan"),
            GroupCustomField(key = "slot", label = "Slot / Timing")
        )
        "office", "club" -> listOf(
            GroupCustomField(key = "member_code", label = "ID / Code"),
            GroupCustomField(key = "department", label = "Department / Unit")
        )
        else -> emptyList()
    }
}

@Serializable
data class GroupCustomField(
    val key: String,
    val label: String,
    val required: Boolean = false
)

@Serializable
data class CollectionGroup(
    val groupId: String,
    val config: MessConfig = MessConfig(),
    val customFields: List<GroupCustomField> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class MessMember(
    val memberId: String,
    val name: String,
    val phoneNumber: String,
    val isFromContacts: Boolean = false,
    val monthlyAmountMinorUnits: Long,
    val roomOrNote: String? = null,
    val isActive: Boolean = true,
    val createdAt: String,
    val updatedAt: String,
    val groupId: String = MessDefaults.DEFAULT_GROUP_ID,
    val customFieldValues: Map<String, String> = emptyMap()
)

@Serializable
data class MessPaymentRecord(
    val memberId: String,
    val monthKey: String, // YYYY-MM
    val expectedAmountMinorUnits: Long,
    val isPaid: Boolean = false,
    val paidAt: String? = null,
    val paidAmountMinorUnits: Long = 0L,
    val paidAccountId: String? = null,
    val reminderSmsCount: Int = 0,
    val lastReminderSmsAt: String? = null,
    val paidSmsSentAt: String? = null,
    val lastSmsStatus: SmsDeliveryStatus = SmsDeliveryStatus.NOT_SENT,
    val lastSmsError: String? = null,
    val groupId: String = MessDefaults.DEFAULT_GROUP_ID
)

@Serializable
data class MessData(
    val config: MessConfig = MessConfig(),
    val members: List<MessMember> = emptyList(),
    val payments: List<MessPaymentRecord> = emptyList(),
    val groups: List<CollectionGroup> = emptyList()
) {
    /**
     * Backward-compatible resolver: returns explicit [groups] when present,
     * otherwise exposes the legacy single [config] as the default group.
     */
    fun resolvedGroups(): List<CollectionGroup> =
        if (groups.isNotEmpty()) {
            groups
        } else {
            listOf(
                CollectionGroup(
                    groupId = MessDefaults.DEFAULT_GROUP_ID,
                    config = config,
                    customFields = emptyList(),
                    createdAt = config.updatedAt,
                    updatedAt = config.updatedAt
                )
            )
        }

    fun groupById(groupId: String?): CollectionGroup {
        val list = resolvedGroups()
        return if (groupId.isNullOrBlank()) list.first()
        else list.find { it.groupId == groupId } ?: list.first()
    }
}

@Serializable
data class MessQueueMember(
    val memberId: String,
    val name: String,
    val phoneNumber: String,
    val formattedAmount: String,
    val lastSentDate: String? = null,
    val lastSentAt: String? = null,
    val lastStatus: SmsDeliveryStatus = SmsDeliveryStatus.SCHEDULED,
    val lastError: String? = null,
    val customFieldValues: Map<String, String> = emptyMap()
)

@Serializable
data class MessSmsQueueEntry(
    val userId: String,
    val messName: String,
    val monthKey: String,
    val dueDateLabel: String,
    val monthLabel: String,
    val reminderStartDay: Int,
    val repeatIntervalDays: Int,
    val autoSmsEnabled: Boolean,
    val reminderTemplate: String,
    val lastBroadcastDate: String? = null,
    val unpaidMembers: List<MessQueueMember> = emptyList(),
    val updatedAt: String = "",
    val groupId: String = MessDefaults.DEFAULT_GROUP_ID
)

@Serializable
data class PortableAccountProfile(
    val userId: String,
    val displayName: String,
    val phoneHashBase64: String,
    val registrySaltBase64: String,
    val maskedPhone: String,
    val biometricEnabled: Boolean = false,
    val createdAt: String = ""
)

@Serializable
data class BackupPayload(
    val metadata: BackupMetadata,
    val accounts: List<Account>,
    val categories: List<Category>,
    val budgets: List<Budget>,
    val savingsGoals: List<SavingsGoal>,
    val recurringTransactions: List<RecurringTransaction>,
    val friendLoans: List<FriendLoan> = emptyList(),
    val messData: MessData = MessData(),
    val paymentReminders: List<PaymentReminder> = emptyList(),
    val transactionsByMonth: Map<String, List<Transaction>>,
    val settings: AppSettings,
    val accountProfile: PortableAccountProfile? = null
)

@Serializable
data class AutoBackupConfig(
    val enabled: Boolean = false,
    val useDownloadsMediaStore: Boolean = false,
    val mediaStoreFileUri: String = "",
    val folderTreeUri: String = "",
    val folderDisplayName: String = "",
    val fileName: String = "money_manager_auto_backup.mmbak",
    val backupPassword: String = "",
    val lastBackupAt: String? = null,
    val lastBackupTxCount: Int = 0,
    val lastBackupError: String? = null,
    val dismissedRestorePrompt: Boolean = false,
    val dismissedAutoBackupPrompt: Boolean = false,
    val updatedAt: String = ""
)

@Serializable
data class FinanceSnapshot(
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val recurringTransactions: List<RecurringTransaction> = emptyList(),
    val pendingRecurring: List<PendingRecurringOccurrence> = emptyList(),
    val friendLoans: List<FriendLoan> = emptyList(),
    val messData: MessData = MessData(),
    val settings: AppSettings = AppSettings(),
    val isLoaded: Boolean = false
)

@Serializable
data class UserAccountRecord(
    val userId: String,
    val displayName: String,
    val phoneHashBase64: String,
    val maskedPhone: String,
    val saltBase64: String,
    val verifierBase64: String,
    val wrappedDekIvBase64: String,
    val wrappedDekCiphertextBase64: String,
    val kdfAlgorithm: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val biometricEnabled: Boolean = false,
    val quickPinEnabled: Boolean = false,
    val createdAt: String,
    val lastLoginAt: String
)

@Serializable
data class PersistedSessionRecord(
    val userId: String,
    val bootCount: Int,
    val bootEpochApproxMs: Long,
    val dekBase64: String,
    val createdAtIso: String
)

@Serializable
data class UserRegistry(
    val schemaVersion: Int = 1,
    val registrySaltBase64: String,
    val users: List<UserAccountRecord> = emptyList(),
    val lastBiometricUserId: String? = null,
    val updatedAt: String = ""
)

data class ActiveUserSession(
    val userId: String,
    val displayName: String,
    val maskedPhone: String,
    val biometricEnabled: Boolean,
    val quickPinEnabled: Boolean = false,
    val createdAt: String,
    val lastLoginAt: String
)

@Serializable
data class PaymentReminder(
    val reminderId: String,
    val userId: String = "",
    val title: String,
    val amountMinorUnits: Long? = null,
    val dueDate: String, // ISO yyyy-MM-dd
    val notifyTime: String = "09:00", // Primary 24h HH:mm stored; displayed in 12-hour format
    val notifyTimes: List<String> = listOf("09:00"), // 1..6 daily clock times (24h HH:mm)
    val note: String? = null,
    val linkedType: String = "CUSTOM", // CUSTOM, EXPENSE, INCOME, TRANSFER, LOAN_BORROWED, LOAN_LENT
    val linkedId: String? = null,
    val isDone: Boolean = false,
    val notifiedDate: String? = null, // ISO yyyy-MM-dd for backward compatibility
    val notifiedSlotKeys: List<String> = emptyList(), // e.g. ["2026-12-20_09:00", "2026-12-20_18:30"]
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class DailyExpenseReminderConfig(
    val enabled: Boolean = false,
    val notifyTime: String = "20:00", // 24h HH:mm
    val lastNotifiedDate: String? = null, // ISO yyyy-MM-dd for strict idempotency
    val updatedAt: String = ""
)

/**
 * Independent live show/hide visibility state for every section in the app.
 * Initialized from [AppSettings] defaults on unlock and updated live from eye toggles or Settings.
 */
data class PrivacyVisibilityState(
    val totalBalanceHidden: Boolean = false,
    val banksSubtotalHidden: Boolean = false,
    val cashSubtotalHidden: Boolean = false,
    val incomeSummaryHidden: Boolean = false,
    val expenseSummaryHidden: Boolean = false,
    val savingsSummaryHidden: Boolean = false,
    val budgetsHidden: Boolean = false,
    val reportsHidden: Boolean = false,
    val goalsHidden: Boolean = false,
    val recurringHidden: Boolean = false,
    val friendsTotalHidden: Boolean = false,
    val friendsLentHidden: Boolean = false,
    val friendsBorrowedHidden: Boolean = false,
    val messHidden: Boolean = false
) {
    companion object {
        fun fromSettings(s: AppSettings): PrivacyVisibilityState = PrivacyVisibilityState(
            totalBalanceHidden = s.hideBalanceOnLaunch,
            banksSubtotalHidden = s.hideBanksByDefault,
            cashSubtotalHidden = s.hideBanksByDefault,
            incomeSummaryHidden = s.hideIncomeByDefault,
            expenseSummaryHidden = s.hideExpenseByDefault,
            savingsSummaryHidden = s.hideSavingsByDefault,
            budgetsHidden = s.hideBudgetsByDefault,
            reportsHidden = s.hideReportsByDefault,
            goalsHidden = s.hideGoalsByDefault,
            recurringHidden = s.hideRecurringByDefault,
            friendsTotalHidden = s.hideFriendsByDefault,
            friendsLentHidden = s.hideFriendsByDefault,
            friendsBorrowedHidden = s.hideFriendsByDefault,
            messHidden = s.hideMessByDefault
        )
    }
}
