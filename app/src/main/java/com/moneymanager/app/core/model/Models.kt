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
    val reversalOfTransactionId: String? = null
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
    val lastAutoDepositMonth: String? = null // e.g. "2026-12"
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
    val currency: CurrencyCode = CurrencyCode.INR,
    val dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MINUTE,
    val biometricEnabled: Boolean = false,
    val hideBalanceOnLaunch: Boolean = false,
    val balanceVisibilityLocked: Boolean = false,
    val hiddenAccountIds: List<String> = emptyList(),
    val screenCaptureProtection: Boolean = true,
    val defaultAccountId: String? = null,
    val defaultExpenseCategoryId: String? = "exp_food",
    val defaultIncomeCategoryId: String? = "inc_salary",
    val seededDefaultCategories: Boolean = false,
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
data class StorageManifest(
    val schemaVersion: Int = 1,
    val formatVersion: Int = 1,
    val transactionMonths: List<String> = emptyList(),
    val accountCount: Int = 0,
    val categoryCount: Int = 0,
    val budgetCount: Int = 0,
    val goalCount: Int = 0,
    val recurringCount: Int = 0,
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
    val recurringCount: Int
)

@Serializable
data class BackupPayload(
    val metadata: BackupMetadata,
    val accounts: List<Account>,
    val categories: List<Category>,
    val budgets: List<Budget>,
    val savingsGoals: List<SavingsGoal>,
    val recurringTransactions: List<RecurringTransaction>,
    val transactionsByMonth: Map<String, List<Transaction>>,
    val settings: AppSettings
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
    val createdAt: String,
    val lastLoginAt: String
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
    val createdAt: String,
    val lastLoginAt: String
)
