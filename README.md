# Money Manager (Android)

A 100% offline, privacy-first personal finance Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Hilt**, **Vico Charts**, and **AES-256-GCM encrypted JSON file storage** (zero database, zero backend, zero network permissions).

## Key Features

- **100% Offline & Private**: No `INTERNET` permission is declared. No SQLite, Room, Realm, Firebase, Supabase, DataStore, SharedPreferences, or cloud storage is used for financial records.
- **Encrypted Local File Storage**: Every record is stored as an AES-256-GCM encrypted JSON envelope in Android private internal storage (`Context.filesDir/secure-data/`), protected by an Android Keystore master key with unique 12-byte random IVs, AAD path binding, atomic writes (`tmp -> flush/fsync -> validate -> .bak -> atomic rename`), and monthly transaction sharding (`transactions/YYYY-MM.enc`).
- **Dashboard**: Total active balance with privacy mask toggle, income/expense/savings summaries with previous-period comparison, time filters (Today, This Week, This Month, This Year, Custom), Vico Income vs Expenses & Monthly Expense Trend charts, category-wise expense donut chart, quick actions, pending recurring review banner, and recent transactions.
- **Transactions**: Full CRUD for Income, Expense, and Transfer transactions; custom numeric keypad; date picker; tags; notes; payment method; explicit refund/reversal flag; search, filter (type, category, account, date range), sort, duplicate-submission prevention, and safe cross-month editing.
- **Accounts**: Cash, Bank, Savings, Wallet, and Other accounts with opening balances tracked separately from income, archiving (preserving history), computed real-time balances, and inter-account transfers.
- **Categories**: 7 default income categories and 19 default expense categories, plus custom category creation/editing with icons, colors, default monthly budgets, and deletion protection with transaction reassignment.
- **Budgets**: Monthly spending limits and per-category budgets with real-time progress bars and alerts at 75% (Warning), 90% (Alert), and 100%+ (Exceeded). Excludes income and transfers strictly.
- **Savings Goals**: Goal tracking with target dates, contributions, withdrawals, completion indicators, and strict separation from account balances (never double-counted as income/expense).
- **Recurring Transactions**: Daily, Weekly, Monthly, Yearly, and Custom-day schedules backed by WorkManager. Uses an idempotent pending-review queue so transactions are never silently duplicated.
- **Reports & Exports**: Monthly, Yearly, Category, Account, Payment Method, and Custom reports with interactive charts and direct Storage Access Framework (SAF) export to **CSV** and **PDF**.
- **Offline Mobile-Number Login & Multi-Account Isolation**: Register and sign in offline using a mobile number + password/passcode (min 6 characters). Each account owns a separate private folder (`users/<userId>/`) encrypted with its own random 256-bit AES DEK wrapped by `PBKDF2-HMAC-SHA256`. While signed out or locked, zero account names, numbers, balances, or transactions are displayed or kept in memory.
- **Security & App Lock**: Salted SHA-256 mobile-number hashing, PBKDF2-HMAC-SHA256 (`120,000` iterations) password verification with per-account exponential lockout, password change (DEK re-wrap), optional per-account `BiometricPrompt` quick unlock, configurable auto-lock timeout, and `FLAG_SECURE` screenshot/Recents protection.
- **Encrypted Backup & Restore**: Manual `.mmbak` export/restore via SAF encrypted with a separate user password (PBKDF2-HMAC-SHA256, 210,000 iterations, AES-256-GCM, SHA-256 checksum) plus staged rollback-safe restoration and storage health diagnostics.
- **Exact Monetary Arithmetic**: All amounts use `Long` minor units (paise/cents) with checked `Math.addExact`/`Math.subtractExact` and `BigDecimal` percentages — never `Double` or `Float` for financial math.

## Technology Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.1.21 |
| UI | Jetpack Compose (BOM 2025.05.00), Material 3 |
| Charts | Vico Charts (`compose-m3` 2.1.3) + Compose Canvas |
| Architecture | MVVM, Clean Architecture, Repository & UseCase patterns |
| State | `StateFlow`, `MutableStateFlow`, Kotlin Coroutines 1.10.2 |
| DI | Hilt 2.56.2 (KSP 2.1.21-2.0.2) |
| Navigation | Navigation Compose 2.9.0 |
| Serialization | Kotlinx Serialization JSON 1.8.1 |
| Background | WorkManager 2.10.1 (`HiltWorker`) |
| Security | Android Keystore, AES-256-GCM, PBKDF2WithHmacSHA256, AndroidX Biometric 1.1.0 |
| Testing | JUnit 4.13.2, MockK 1.14.2, Coroutines Test, Compose UI Test |
| Build | Gradle 8.11.1 (Kotlin DSL + Version Catalog), AGP 8.10.1, Min SDK 26, Compile/Target SDK 35 |

## Setup & Prerequisites

1. JDK 17 or JDK 21 installed (`JAVA_HOME` configured).
2. Android SDK with `platforms;android-35`, `build-tools;35.0.0`, and `platform-tools`.
3. Configure `local.properties` in the project root:
   ```properties
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```
4. Open the project in Android Studio or build from the command line using Gradle Wrapper.

## Build & Run Commands

```powershell
# Run JVM unit, security, and repository tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug

# Build release APK (R8 minified & resource shrunk)
.\gradlew.bat assembleRelease

# Compile Compose UI instrumentation tests (requires device/emulator to run)
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

> **Release Signing Note:** For production distribution on Google Play or sideloading, replace the default debug signing config fallback in `app/build.gradle.kts` with your release keystore injected via environment variables or an untracked `keystore.properties` file.

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md) — Modular Clean Architecture, data flow, monthly sharding, and financial calculation invariants.
- [SECURITY.md](SECURITY.md) — Threat model, encryption envelope format, Keystore lifecycle, authentication, corruption recovery, and backup security.

## Backup & Restore Instructions

1. Go to **Settings → Backup & Storage Health**.
2. Tap **Export Encrypted Backup**, choose a strong password (≥ 8 characters), and select a destination using Android's file picker.
3. To restore, tap **Restore from Encrypted Backup**, pick the `.mmbak` file, enter its backup password, verify the decrypted record summary (date, accounts, transactions, budgets, goals), and confirm replacement.
4. Keep your backup password separately; without it, encrypted backups cannot be decrypted.
