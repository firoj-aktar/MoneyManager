# Architecture Documentation

## Overview

Money Manager follows **Clean Architecture + MVVM** with strict **feature-based modular package organization** inside `:app`. Each layer enforces clear dependency boundaries so domain logic and financial calculations remain completely free of Android framework dependencies and easily unit-testable on the JVM.

```
app/src/main/java/com/moneymanager/app/
├── MoneyManagerApp.kt          # HiltApplication, ProcessLifecycle auto-lock, WorkManager scheduling
├── MainActivity.kt             # FragmentActivity host, FLAG_SECURE toggle, Vault/Recovery/AppLock gate
├── di/
│   └── AppModule.kt            # Hilt bindings (Json, AppDispatchers, FileManager, CryptoKeyProvider)
├── core/
│   ├── common/                 # MoneyFormatter, DateTimeUtils, CsvPdfExporter, AppDispatchers
│   ├── model/                  # @Serializable enums, entities, DefaultCatalog (categories only)
│   ├── security/               # CryptoKeyProvider, KeyStoreManager, EncryptionManager, AuthManager
│   ├── storage/                # FileManager, SecureFileStorage, StorageRecoveryManager, StorageRepository, BackupManager
│   ├── domain/                 # FinancialCalculator, TransactionValidator, TransactionFilterEngine, RecurringScheduleEngine
│   ├── data/                   # FinanceRepository (StateFlow SSOT), RecurringWorker (idempotent HiltWorker)
│   └── designsystem/           # Theme, Color, Type (tabular numerals), Icons, Components, Vico Charts
└── feature/
    ├── navigation/             # AppRoutes, MoneyManagerNavHost (bottom nav + saved state + FAB)
    ├── security/               # AppLockScreen, StorageRecoveryScreen, AppLockViewModel
    ├── dashboard/              # DashboardScreen, DashboardViewModel
    ├── transactions/           # TransactionsScreen, AddEditTransactionScreen, TransactionsViewModel
    ├── accounts/               # AccountsScreen, AccountsViewModel
    ├── categories/             # CategoriesScreen, CategoriesViewModel
    ├── budgets/                # BudgetsScreen, BudgetsViewModel
    ├── goals/                  # GoalsScreen, GoalsViewModel
    ├── recurring/              # RecurringScreen, RecurringViewModel
    ├── reports/                # ReportsScreen, ReportsViewModel
    ├── backup/                 # BackupScreen, BackupViewModel
    └── settings/               # SettingsScreen, SettingsViewModel
```

## Storage Layout (No Database)

All primary records live inside Android private internal storage (`context.filesDir/secure-data/`):

```
filesDir/
  secure-data/
    manifest.enc                    # Format version, active month shards, record counts
    accounts.enc                    # Accounts (opening & computed balances)
    categories.enc                  # Default + custom income/expense categories
    budgets.enc                     # Monthly total & per-category budgets
    savings-goals.enc               # Goals & contribution logs
    recurring-transactions.enc      # Recurrence rules
    pending-recurring.enc           # Idempotent review queue
    settings.enc                    # Theme, currency, date format, lock preferences
    auth-config.enc                 # Salted PBKDF2 PIN verifier & lockout state
    transactions/
      YYYY-MM.enc                   # Monthly transaction shards
    .backups/
      <relativePath>.bak            # Previous verified encrypted version for recovery
```

### Why Monthly Sharding?
- Rewriting a single transaction modifies only that month's encrypted file.
- Keeps I/O fast across a full year (and multi-year history) of transactions.
- Cross-month edits cleanly move the record between shards inside a single `Mutex`-guarded operation.
- `manifest.enc` tracks active shards and totals without storing plaintext financial details.

## Monetary & Accounting Invariants

All financial math lives exclusively in `FinancialCalculator.kt` using `Long` minor units (paise/cents) with `Math.addExact` / `Math.subtractExact` overflow protection and `BigDecimal` for percentages:

1. **Account Balance** = `openingBalance + income - expenses + incomingTransfers - outgoingTransfers`
2. **Overall Balance** = sum of active account balances (archived accounts retain full history).
3. **Transfers** are neutral: never counted as income, expense, or budget spending.
4. **Opening Balances** are tracked separately from transaction income.
5. **Savings** = `income - expenses`; **Savings Rate** = `(savings / income) × 100`.
6. **Budget Alerts**: `< 75%` Normal, `75%–89.99%` Warning, `90%–99.99%` Alert, `≥ 100%` Exceeded.
7. **Savings Goals**: tracked separately from accounts and never double-counted in income/expenses.
8. **Recurring Transactions**: `RecurringWorker` and app startup call `RecurringScheduleEngine` idempotently using `${recurringId}_${dueDate}` keys to populate `pending-recurring.enc` for explicit user confirmation or skipping.

## State Management & Concurrency

- `FinanceRepository` exposes reactive `StateFlow<FinanceSnapshot>`, `isLocked`, `pinEnabled`, `privacyMasked`, and `healthReport`.
- All disk operations run off the main thread on `AppDispatchers.io`.
- `SecureFileStorage` guards all reads/writes with a `Mutex` to eliminate concurrent write races.
- `FinanceRepository.clearSensitiveMemoryOnLock()` clears decrypted in-memory caches immediately when the vault locks.
