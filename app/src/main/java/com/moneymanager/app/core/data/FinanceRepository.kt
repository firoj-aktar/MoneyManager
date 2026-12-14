package com.moneymanager.app.core.data

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.RecurringScheduleEngine
import com.moneymanager.app.core.domain.TransactionValidator
import com.moneymanager.app.core.domain.ValidationResult
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AuthConfig
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CategoryBudget
import com.moneymanager.app.core.model.DefaultCatalog
import com.moneymanager.app.core.model.FinanceSnapshot
import com.moneymanager.app.core.model.GoalContribution
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.PendingRecurringOccurrence
import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.model.UserAccountRecord
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.ActiveDekKeyProvider
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.KeyStatus
import com.moneymanager.app.core.security.PinVerifyResult
import com.moneymanager.app.core.security.VaultAuthResult
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.DecryptedBackupPreview
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageHealthReport
import com.moneymanager.app.core.storage.StorageRecoveryManager
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth coordinating multi-account mobile-number authentication,
 * per-user isolated encrypted JSON file vaults, domain validation, financial balance
 * recalculation, and reactive StateFlow emissions.
 *
 * Strictly guarantees that when no user is logged in (or after logout/lock),
 * in-memory financial state and active DEK material are completely wiped.
 */
@Singleton
class FinanceRepository @Inject constructor(
    private val storageRepository: StorageRepository,
    private val secureFileStorage: SecureFileStorage,
    private val recoveryManager: StorageRecoveryManager,
    private val authManager: AuthManager,
    private val backupManager: BackupManager,
    private val accountVaultManager: AccountVaultManager
) {
    private val opMutex = Mutex()
    private var activeDekProvider: ActiveDekKeyProvider? = null
    private var activeScopedStorage: SecureFileStorage? = null

    private val _snapshot = MutableStateFlow(FinanceSnapshot())
    val snapshot: StateFlow<FinanceSnapshot> = _snapshot.asStateFlow()

    private val _healthReport = MutableStateFlow<StorageHealthReport?>(null)
    val healthReport: StateFlow<StorageHealthReport?> = _healthReport.asStateFlow()

    private val _settingsOnly = MutableStateFlow(AppSettings())
    val settingsOnly: StateFlow<AppSettings> = _settingsOnly.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _activeUser = MutableStateFlow<ActiveUserSession?>(null)
    val activeUser: StateFlow<ActiveUserSession?> = _activeUser.asStateFlow()

    private val _biometricQuickUnlockAvailable = MutableStateFlow(false)
    val biometricQuickUnlockAvailable: StateFlow<Boolean> = _biometricQuickUnlockAvailable.asStateFlow()

    private val _hasLegacyData = MutableStateFlow(false)
    val hasLegacyData: StateFlow<Boolean> = _hasLegacyData.asStateFlow()

    private val _pinEnabled = MutableStateFlow(false)
    val pinEnabled: StateFlow<Boolean> = _pinEnabled.asStateFlow()

    private val _privacyMasked = MutableStateFlow(false)
    val privacyMasked: StateFlow<Boolean> = _privacyMasked.asStateFlow()

    private val _lastBackgroundEpochMs = MutableStateFlow<Long?>(null)

    suspend fun initializeSecurityState(): StorageHealthReport = opMutex.withLock {
        val report = recoveryManager.runRootRegistryHealthCheck()
        _healthReport.value = report
        // Enforce strict zero-data state until a user explicitly signs in.
        storageRepository.enableMultiUserIsolation()
        _isAuthenticated.value = false
        _isLocked.value = true
        _activeUser.value = null
        _snapshot.value = FinanceSnapshot()
        _privacyMasked.value = false

        if (!report.keyLostWithExistingData) {
            when (secureFileStorage.ensureKeyReady()) {
                KeyStatus.Ready, KeyStatus.CreatedNew -> {
                    val savedGlobalTheme = runCatching { storageRepository.getGlobalThemeMode() }
                        .getOrDefault(com.moneymanager.app.core.model.ThemeMode.SYSTEM)
                    _settingsOnly.value = AppSettings(themeMode = savedGlobalTheme)
                    val registry = runCatching { storageRepository.getUserRegistry() }.getOrNull()
                    _hasLegacyData.value = storageRepository.hasLegacySingleVaultData()
                    val bioUserId = registry?.lastBiometricUserId
                    _biometricQuickUnlockAvailable.value = if (!bioUserId.isNullOrBlank()) {
                        val user = registry.users.find { it.userId == bioUserId }
                        user?.biometricEnabled == true &&
                            storageRepository.readBiometricWrappedDek(bioUserId) != null
                    } else {
                        false
                    }
                }
                else -> Unit
            }
        }
        report
    }

    /**
     * Registers a brand-new offline account identified by a normalized mobile number
     * and protected by its own random 256-bit AES DEK wrapped by PBKDF2(password).
     */
    suspend fun registerAccount(
        displayName: String,
        rawPhone: String,
        password: CharArray,
        migrateLegacyDataIfPresent: Boolean = false
    ): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val registry = storageRepository.getUserRegistry()
                ?: accountVaultManager.createEmptyRegistry()
            val (updatedRegistry, record, dekBytes) = accountVaultManager.registerUser(
                registry = registry,
                displayName = displayName,
                rawPhone = rawPhone,
                password = password
            )
            try {
                // Save legacy snapshot first only if migrating into this first account.
                val legacyBundle = if (migrateLegacyDataIfPresent && storageRepository.hasLegacySingleVaultData()) {
                    readLegacyBundleLocked()
                } else null

                storageRepository.saveUserRegistry(updatedRegistry)
                attachAuthenticatedSessionLocked(record, dekBytes)

                if (legacyBundle != null) {
                    storageRepository.replaceAllDataForRestore(
                        accounts = legacyBundle.accounts,
                        categories = legacyBundle.categories,
                        budgets = legacyBundle.budgets,
                        savingsGoals = legacyBundle.savingsGoals,
                        recurringTransactions = legacyBundle.recurringTransactions,
                        transactionsByMonth = legacyBundle.transactionsByMonth,
                        settings = legacyBundle.settings.copy(seededDefaultCategories = true)
                    )
                    storageRepository.deleteLegacySingleVaultFilesAfterMigration()
                    _hasLegacyData.value = false
                }

                loadSnapshotLocked().getOrThrow()
                _activeUser.value ?: error("Session initialization failed.")
            } finally {
                dekBytes.fill(0)
            }
        }
    }

    /**
     * Authenticates a user by mobile number + password, unwraps ONLY their DEK,
     * attaches their isolated vault directory, and loads strictly their data.
     */
    suspend fun loginWithPhone(
        rawPhone: String,
        password: CharArray
    ): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val registry = storageRepository.getUserRegistry()
                ?: throw IllegalArgumentException("Invalid mobile number or password.")
            when (val result = accountVaultManager.authenticateUser(registry, rawPhone, password)) {
                is VaultAuthResult.Success -> {
                    try {
                        storageRepository.saveUserRegistry(result.updatedRegistry)
                        attachAuthenticatedSessionLocked(result.record, result.dekBytes)
                        loadSnapshotLocked().getOrThrow()
                        _activeUser.value ?: error("Session initialization failed.")
                    } finally {
                        result.dekBytes.fill(0)
                    }
                }
                is VaultAuthResult.InvalidCredentials -> {
                    result.updatedRegistry?.let { storageRepository.saveUserRegistry(it) }
                    throw IllegalArgumentException(result.message)
                }
                is VaultAuthResult.LockedOut -> {
                    throw IllegalStateException("Too many failed attempts. Try again in ${result.remainingSeconds}s.")
                }
            }
        }
    }

    /**
     * Unlocks the last biometric-enabled account on this device after BiometricPrompt succeeds.
     * Fails closed if biometric unlock is not explicitly enabled or the wrapped DEK is absent.
     */
    suspend fun unlockWithBiometricSession(): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val registry = storageRepository.getUserRegistry()
                ?: error("Biometric unlock is not available. Please sign in with your mobile number.")
            val userId = registry.lastBiometricUserId
                ?: error("Please sign in with your mobile number first.")
            val record = registry.users.find { it.userId == userId && it.biometricEnabled }
                ?: error("Biometric unlock is not enabled for this account.")
            val dekB64 = storageRepository.readBiometricWrappedDek(userId)
                ?: error("Biometric key not found. Sign in with your mobile number and password.")
            val dekBytes = Base64.getDecoder().decode(dekB64)
            try {
                attachAuthenticatedSessionLocked(record, dekBytes)
                loadSnapshotLocked().getOrThrow()
                _activeUser.value ?: error("Session initialization failed.")
            } finally {
                dekBytes.fill(0)
            }
        }
    }

    /**
     * Locks the active session (wiping decrypted data & DEK from memory).
     * If the user enabled biometric unlock, keeps biometric quick-unlock available.
     */
    suspend fun lockCurrentSession() = opMutex.withLock {
        wipeActiveSessionMemoryLocked(clearBiometricPointer = false)
    }

    /**
     * Fully signs out the current user: wipes DEK, caches, snapshot, and clears
     * biometric quick-unlock pointer so the app returns to a completely blank login screen.
     */
    suspend fun logout() = opMutex.withLock {
        wipeActiveSessionMemoryLocked(clearBiometricPointer = true)
    }

    suspend fun setAccountBiometricEnabled(enabled: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("Not signed in.")
            val registry = storageRepository.getUserRegistry() ?: error("Registry missing.")
            val dekProvider = activeDekProvider ?: error("Active vault key missing.")
            if (enabled) {
                val dekCopy = dekProvider.copyDekForBiometricWrap()
                try {
                    val b64 = Base64.getEncoder().encodeToString(dekCopy)
                    storageRepository.saveBiometricWrappedDek(session.userId, b64)
                } finally {
                    dekCopy.fill(0)
                }
            } else {
                storageRepository.deleteBiometricWrappedDek(session.userId)
            }
            val updatedUsers = registry.users.map {
                if (it.userId == session.userId) it.copy(biometricEnabled = enabled) else it
            }
            val updatedRegistry = registry.copy(
                users = updatedUsers,
                lastBiometricUserId = if (enabled) session.userId else registry.lastBiometricUserId.takeIf { it != session.userId },
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveUserRegistry(updatedRegistry)
            _activeUser.value = session.copy(biometricEnabled = enabled)
            _biometricQuickUnlockAvailable.value = enabled
            val updatedSettings = storageRepository.getSettings().copy(
                biometricEnabled = enabled,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveSettings(updatedSettings)
            _settingsOnly.value = updatedSettings
            if (_snapshot.value.isLoaded) {
                _snapshot.value = _snapshot.value.copy(settings = updatedSettings)
            }
        }
    }

    suspend fun changeAccountPassword(
        currentPassword: CharArray,
        newPassword: CharArray
    ): Result<Unit> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("Not signed in.")
            val registry = storageRepository.getUserRegistry() ?: error("Registry missing.")
            val (updatedRegistry, _) = accountVaultManager.changePassword(
                registry = registry,
                userId = session.userId,
                currentPassword = currentPassword,
                newPassword = newPassword
            )
            storageRepository.saveUserRegistry(updatedRegistry)
        }
    }

    suspend fun verifyCurrentAccountPassword(password: CharArray): Boolean = opMutex.withLock {
        val session = _activeUser.value ?: return@withLock false
        val registry = storageRepository.getUserRegistry() ?: return@withLock false
        val record = registry.users.find { it.userId == session.userId } ?: return@withLock false
        val salt = Base64.getDecoder().decode(record.saltBase64)
        val expected = Base64.getDecoder().decode(record.verifierBase64)
        val spec = javax.crypto.spec.PBEKeySpec(password, salt, record.iterations, 256)
        val master = try {
            javax.crypto.SecretKeyFactory.getInstance(AccountVaultManager.KDF_ALGORITHM)
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update("MM_AUTH_VERIFIER_V1|".toByteArray(java.nio.charset.StandardCharsets.UTF_8))
        md.update(master)
        val candidate = md.digest()
        return try {
            java.security.MessageDigest.isEqual(expected, candidate)
        } finally {
            master.fill(0)
            candidate.fill(0)
            expected.fill(0)
        }
    }

    private suspend fun attachAuthenticatedSessionLocked(
        record: UserAccountRecord,
        dekBytes: ByteArray
    ) {
        activeDekProvider?.wipe()
        val provider = ActiveDekKeyProvider(dekBytes)
        val scopedStorage = secureFileStorage.createScoped(
            subDir = AccountVaultManager.userVaultSubDir(record.userId),
            keyProvider = provider
        )
        activeDekProvider = provider
        activeScopedStorage = scopedStorage
        storageRepository.attachUserVault(scopedStorage)
        _activeUser.value = ActiveUserSession(
            userId = record.userId,
            displayName = record.displayName,
            maskedPhone = record.maskedPhone,
            biometricEnabled = record.biometricEnabled,
            createdAt = record.createdAt,
            lastLoginAt = record.lastLoginAt
        )
        _isAuthenticated.value = true
        _isLocked.value = false
        _pinEnabled.value = true
        if (record.biometricEnabled) {
            val registry = storageRepository.getUserRegistry()
            if (registry != null && registry.lastBiometricUserId != record.userId) {
                storageRepository.saveUserRegistry(
                    registry.copy(lastBiometricUserId = record.userId)
                )
            }
            _biometricQuickUnlockAvailable.value =
                storageRepository.readBiometricWrappedDek(record.userId) != null
        } else {
            _biometricQuickUnlockAvailable.value = false
        }
    }

    private suspend fun wipeActiveSessionMemoryLocked(clearBiometricPointer: Boolean) {
        if (clearBiometricPointer) {
            val registry = runCatching { storageRepository.getUserRegistry() }.getOrNull()
            if (registry != null && registry.lastBiometricUserId != null) {
                runCatching {
                    storageRepository.saveUserRegistry(registry.copy(lastBiometricUserId = null))
                }
            }
            _biometricQuickUnlockAvailable.value = false
        }
        activeDekProvider?.wipe()
        activeDekProvider = null
        activeScopedStorage = null
        storageRepository.detachUserVault()
        _isAuthenticated.value = false
        _isLocked.value = true
        _activeUser.value = null
        _privacyMasked.value = false
        _snapshot.value = FinanceSnapshot()
        val globalTheme = runCatching { storageRepository.getGlobalThemeMode() }
            .getOrDefault(_settingsOnly.value.themeMode)
        _settingsOnly.value = AppSettings(themeMode = globalTheme)
    }

    private suspend fun readLegacyBundleLocked(): LegacyBundle? = runCatching {
        val root = storageRepository.rootRegistryStorage()
        val accounts = root.readObjectOrNull(
            StorageRepository.ACCOUNTS_FILE,
            kotlinx.serialization.builtins.ListSerializer(com.moneymanager.app.core.model.Account.serializer())
        ) ?: emptyList()
        val categories = root.readObjectOrNull(
            StorageRepository.CATEGORIES_FILE,
            kotlinx.serialization.builtins.ListSerializer(Category.serializer())
        ) ?: emptyList()
        val budgets = root.readObjectOrNull(
            StorageRepository.BUDGETS_FILE,
            kotlinx.serialization.builtins.ListSerializer(Budget.serializer())
        ) ?: emptyList()
        val goals = root.readObjectOrNull(
            StorageRepository.GOALS_FILE,
            kotlinx.serialization.builtins.ListSerializer(SavingsGoal.serializer())
        ) ?: emptyList()
        val recurring = root.readObjectOrNull(
            StorageRepository.RECURRING_FILE,
            kotlinx.serialization.builtins.ListSerializer(RecurringTransaction.serializer())
        ) ?: emptyList()
        val settings = root.readObjectOrNull(StorageRepository.SETTINGS_FILE, AppSettings.serializer())
            ?: AppSettings()
        val txSer = kotlinx.serialization.builtins.ListSerializer(Transaction.serializer())
        val txByMonth = root.listFilesInDir(StorageRepository.TRANSACTIONS_DIR)
            .associate { path ->
                val monthKey = path.substringAfterLast('/').removeSuffix(".enc")
                monthKey to (root.readObjectOrNull(path, txSer) ?: emptyList())
            }
        LegacyBundle(accounts, categories, budgets, goals, recurring, txByMonth, settings)
    }.getOrNull()

    private data class LegacyBundle(
        val accounts: List<Account>,
        val categories: List<Category>,
        val budgets: List<Budget>,
        val savingsGoals: List<SavingsGoal>,
        val recurringTransactions: List<RecurringTransaction>,
        val transactionsByMonth: Map<String, List<Transaction>>,
        val settings: AppSettings
    )

    suspend fun unlockAndLoad(): Result<Unit> = opMutex.withLock {
        _isLocked.value = false
        loadSnapshotLocked()
    }

    suspend fun reloadAll(): Result<Unit> = opMutex.withLock {
        loadSnapshotLocked()
    }

    private suspend fun loadSnapshotLocked(): Result<Unit> = runCatching {
        val targetStorage = activeScopedStorage ?: secureFileStorage
        val report = recoveryManager.runHealthCheck(targetStorage)
        _healthReport.value = report
        if (report.keyLostWithExistingData) {
            error("Encryption key is unavailable. Please restore from an encrypted backup.")
        }
        if (report.hasIssues) {
            // Do NOT silently overwrite corrupted files; let UI show recovery screen.
            val settings = runCatching { storageRepository.getSettings() }.getOrDefault(AppSettings())
            _settingsOnly.value = settings
            return@runCatching
        }

        val now = DateTimeUtils.nowUtcIso()
        var settings = storageRepository.getSettings()
        var categories = storageRepository.getCategories()

        // Seed default structural categories only once on a fresh install / new user vault.
        if (!settings.seededDefaultCategories && categories.isEmpty()) {
            categories = DefaultCatalog.defaultCategories(now)
            storageRepository.saveCategories(categories)
            val preLoginTheme = runCatching { storageRepository.getGlobalThemeMode() }
                .getOrDefault(_settingsOnly.value.themeMode)
            settings = settings.copy(
                themeMode = preLoginTheme,
                seededDefaultCategories = true,
                updatedAt = now
            )
            storageRepository.saveSettings(settings)
        }

        val rawAccounts = storageRepository.getAccounts()
        var transactions = storageRepository.getAllTransactions()
        val autoAppliedAccounts = processDueAutoMonthlyDepositsLocked(rawAccounts, transactions, LocalDate.now())
        if (autoAppliedAccounts != null) {
            transactions = storageRepository.getAllTransactions()
        }
        val accounts = FinancialCalculator.recomputeAccountBalances(
            autoAppliedAccounts ?: rawAccounts,
            transactions
        )
        val budgets = storageRepository.getBudgets()
        val goals = storageRepository.getSavingsGoals()
        val recurring = storageRepository.getRecurringTransactions()
        val existingPending = storageRepository.getPendingRecurring()

        // Compute any due recurring occurrences idempotently for user review.
        val updatedPending = RecurringScheduleEngine.computeDuePendingOccurrences(
            rules = recurring,
            existingTransactions = transactions,
            existingPending = existingPending,
            asOfDate = LocalDate.now()
        )
        if (updatedPending.size != existingPending.size) {
            storageRepository.savePendingRecurring(updatedPending)
        }

        _settingsOnly.value = settings
        _privacyMasked.value = settings.hideBalanceOnLaunch
        _snapshot.value = FinanceSnapshot(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            savingsGoals = goals,
            recurringTransactions = recurring,
            pendingRecurring = updatedPending,
            settings = settings,
            isLoaded = true
        )
    }

    suspend fun clearSensitiveMemoryOnLock() = opMutex.withLock {
        wipeActiveSessionMemoryLocked(clearBiometricPointer = false)
    }

    fun markAppBackgrounded() {
        if (_isAuthenticated.value) {
            _lastBackgroundEpochMs.value = System.currentTimeMillis()
        }
    }

    suspend fun onAppForegrounded() {
        val bgTime = _lastBackgroundEpochMs.value ?: return
        _lastBackgroundEpochMs.value = null
        if (!_isAuthenticated.value) return
        val timeoutSec = _settingsOnly.value.autoLockTimeout.seconds
        if (timeoutSec < 0) return // NEVER
        val elapsedMs = System.currentTimeMillis() - bgTime
        if (timeoutSec == 0 || elapsedMs >= timeoutSec * 1000L) {
            clearSensitiveMemoryOnLock()
        }
    }

    fun togglePrivacyMask() {
        _privacyMasked.value = !_privacyMasked.value
    }

    suspend fun toggleAccountBalanceVisibility(accountId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getSettings()
            val updatedSet = current.hiddenAccountIds.toMutableSet()
            if (!updatedSet.add(accountId)) {
                updatedSet.remove(accountId)
            }
            val updated = current.copy(
                hiddenAccountIds = updatedSet.toList(),
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveSettings(updated)
            _settingsOnly.value = updated
            if (_snapshot.value.isLoaded) {
                _snapshot.value = _snapshot.value.copy(settings = updated)
            }
        }
    }

    // --- Authentication ---

    suspend fun getAuthConfig(): AuthConfig = storageRepository.getAuthConfig()

    suspend fun setupPin(pin: CharArray): Result<Unit> = runCatching {
        val config = authManager.createPinConfig(pin)
        storageRepository.saveAuthConfig(config)
        _pinEnabled.value = true
        _isLocked.value = false
    }

    suspend fun verifyPin(pin: CharArray): PinVerifyResult {
        val config = storageRepository.getAuthConfig()
        val (result, updated) = authManager.verifyPin(pin, config)
        if (updated != config) {
            storageRepository.saveAuthConfig(updated)
        }
        if (result is PinVerifyResult.Success) {
            unlockAndLoad()
        }
        return result
    }

    suspend fun verifyPinWithoutUnlockChange(pin: CharArray): PinVerifyResult {
        val config = storageRepository.getAuthConfig()
        val (result, updated) = authManager.verifyPin(pin, config)
        if (updated != config) {
            storageRepository.saveAuthConfig(updated)
        }
        return result
    }

    suspend fun disablePin(): Result<Unit> = runCatching {
        val updated = authManager.disablePin()
        storageRepository.saveAuthConfig(updated)
        val settings = storageRepository.getSettings().copy(
            biometricEnabled = false,
            balanceVisibilityLocked = false,
            updatedAt = DateTimeUtils.nowUtcIso()
        )
        storageRepository.saveSettings(settings)
        _pinEnabled.value = false
        _isLocked.value = false
        _settingsOnly.value = settings
        _snapshot.value = _snapshot.value.copy(settings = settings)
    }

    suspend fun remainingLockoutSeconds(): Long {
        val config = storageRepository.getAuthConfig()
        return authManager.remainingLockoutSeconds(config)
    }

    // --- Recovery ---

    suspend fun runHealthCheck(): StorageHealthReport {
        val target = activeScopedStorage ?: secureFileStorage
        val report = if (activeScopedStorage != null) {
            recoveryManager.runHealthCheck(target)
        } else {
            recoveryManager.runRootRegistryHealthCheck()
        }
        _healthReport.value = report
        return report
    }

    suspend fun recoverCorruptedFile(relativePath: String): Boolean {
        val target = activeScopedStorage ?: secureFileStorage
        val ok = recoveryManager.recoverCorruptedFile(relativePath, target)
        runHealthCheck()
        if (ok && _healthReport.value?.hasIssues == false && _isAuthenticated.value) {
            reloadAll()
        }
        return ok
    }

    suspend fun recoverAllRecoverable(): Int {
        val target = activeScopedStorage ?: secureFileStorage
        val report = _healthReport.value ?: runHealthCheck()
        val count = recoveryManager.recoverAllRecoverableFiles(report, target)
        runHealthCheck()
        if (_healthReport.value?.hasIssues == false && _isAuthenticated.value) {
            reloadAll()
        }
        return count
    }

    // --- Accounts ---

    suspend fun createAccount(
        name: String,
        type: AccountType,
        openingBalanceMinorUnits: Long,
        color: Long,
        icon: String,
        bankCode: String? = null,
        autoDepositEnabled: Boolean = false,
        autoMonthlyDepositMinorUnits: Long? = null,
        autoMonthlyDepositDay: Int? = null
    ): Result<Account> = opMutex.withLock {
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Account / bank name is required." }
            if (autoDepositEnabled) {
                require(autoMonthlyDepositMinorUnits != null && autoMonthlyDepositMinorUnits > 0L) {
                    "Auto monthly deposit amount must be greater than zero."
                }
                require(autoMonthlyDepositDay != null && autoMonthlyDepositDay in 1..28) {
                    "Auto monthly deposit day must be between 1 and 28."
                }
            }
            val now = DateTimeUtils.nowUtcIso()
            val account = Account(
                accountId = "acc_${UUID.randomUUID()}",
                accountName = trimmed,
                accountType = type,
                openingBalanceMinorUnits = openingBalanceMinorUnits,
                currentBalanceMinorUnits = openingBalanceMinorUnits,
                accountColor = color,
                accountIcon = icon,
                createdAt = now,
                updatedAt = now,
                isActive = true,
                bankCode = bankCode,
                autoDepositEnabled = autoDepositEnabled,
                autoMonthlyDepositMinorUnits = if (autoDepositEnabled) autoMonthlyDepositMinorUnits else null,
                autoMonthlyDepositDay = if (autoDepositEnabled) autoMonthlyDepositDay else null,
                lastAutoDepositMonth = null
            )
            var updatedList = storageRepository.getAccounts() + account
            storageRepository.saveAccounts(updatedList)
            var settings = storageRepository.getSettings()
            if (settings.defaultAccountId == null) {
                settings = settings.copy(defaultAccountId = account.accountId, updatedAt = now)
                storageRepository.saveSettings(settings)
                _settingsOnly.value = settings
            }
            // If auto deposit day has already arrived this month, apply it idempotently right away?
            // Keep opening balance pure; future or current-month auto deposit runs via helper below only if explicitly due on creation:
            refreshSnapshotLocked(settingsOverride = settings)
            account
        }
    }

    suspend fun updateAccount(
        accountId: String,
        name: String,
        type: AccountType,
        openingBalanceMinorUnits: Long,
        color: Long,
        icon: String,
        bankCode: String? = null,
        autoDepositEnabled: Boolean? = null,
        autoMonthlyDepositMinorUnits: Long? = null,
        autoMonthlyDepositDay: Int? = null
    ): Result<Account> = opMutex.withLock {
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Account name is required." }
            val existing = storageRepository.getAccounts()
            val target = existing.find { it.accountId == accountId }
                ?: error("Account not found.")
            val nextAutoEnabled = autoDepositEnabled ?: target.autoDepositEnabled
            val nextAutoAmount = if (autoDepositEnabled != null) autoMonthlyDepositMinorUnits else target.autoMonthlyDepositMinorUnits
            val nextAutoDay = if (autoDepositEnabled != null) autoMonthlyDepositDay else target.autoMonthlyDepositDay
            if (nextAutoEnabled) {
                require(nextAutoAmount != null && nextAutoAmount > 0L) {
                    "Auto monthly deposit amount must be greater than zero."
                }
                require(nextAutoDay != null && nextAutoDay in 1..28) {
                    "Auto monthly deposit day must be between 1 and 28."
                }
            }
            val updated = target.copy(
                accountName = trimmed,
                accountType = type,
                openingBalanceMinorUnits = openingBalanceMinorUnits,
                accountColor = color,
                accountIcon = icon,
                bankCode = bankCode ?: target.bankCode,
                autoDepositEnabled = nextAutoEnabled,
                autoMonthlyDepositMinorUnits = if (nextAutoEnabled) nextAutoAmount else null,
                autoMonthlyDepositDay = if (nextAutoEnabled) nextAutoDay else null,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            val newList = existing.map { if (it.accountId == accountId) updated else it }
            storageRepository.saveAccounts(newList)
            refreshSnapshotLocked()
            updated
        }
    }

    /**
     * Manually adds money to a specific bank or cash account and stores the exact date & timestamp.
     */
    suspend fun addManualAmountToAccount(
        accountId: String,
        amountMinorUnits: Long,
        note: String = "",
        categoryId: String = "inc_other"
    ): Result<Transaction> = opMutex.withLock {
        runCatching {
            require(amountMinorUnits > 0L) { "Amount must be greater than zero." }
            val accounts = storageRepository.getAccounts()
            val account = accounts.find { it.accountId == accountId && it.isActive }
                ?: throw IllegalArgumentException("Active account not found.")
            val categories = storageRepository.getCategories()
            val resolvedCatId = categories.find { it.categoryId == categoryId && it.type == TransactionType.INCOME }?.categoryId
                ?: categories.firstOrNull { it.type == TransactionType.INCOME }?.categoryId
                ?: throw IllegalArgumentException("No income category available.")
            val now = DateTimeUtils.nowUtcIso()
            val today = DateTimeUtils.todayIso()
            val tx = Transaction(
                transactionId = "tx_${UUID.randomUUID()}",
                transactionType = TransactionType.INCOME,
                amountMinorUnits = amountMinorUnits,
                categoryId = resolvedCatId,
                accountId = account.accountId,
                description = note.trim().ifBlank { "Added to ${account.accountName}" },
                notes = "Manual deposit at ${DateTimeUtils.formatDateTime(now)}",
                transactionDate = today,
                createdAt = now,
                updatedAt = now,
                tags = listOf("Manual Add"),
                paymentMethod = if (account.accountType == AccountType.CASH) PaymentMethod.CASH else PaymentMethod.BANK_TRANSFER
            )
            storageRepository.upsertTransaction(tx)
            // Touch account updatedAt to preserve last added date/time
            val touched = accounts.map {
                if (it.accountId == accountId) it.copy(updatedAt = now) else it
            }
            storageRepository.saveAccounts(touched)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            tx
        }
    }

    /**
     * Transfers money between any two active accounts (Bank→Bank, Bank→Cash, Cash→Bank/Online)
     * preserving total wealth and recording exact date & timestamp.
     */
    suspend fun transferBetweenAccounts(
        sourceAccountId: String,
        destinationAccountId: String,
        amountMinorUnits: Long,
        note: String = ""
    ): Result<Transaction> = opMutex.withLock {
        runCatching {
            require(amountMinorUnits > 0L) { "Transfer amount must be greater than zero." }
            require(sourceAccountId != destinationAccountId) { "Source and destination must be different." }
            val accounts = storageRepository.getAccounts()
            val src = accounts.find { it.accountId == sourceAccountId && it.isActive }
                ?: throw IllegalArgumentException("Source account not found or archived.")
            val dst = accounts.find { it.accountId == destinationAccountId && it.isActive }
                ?: throw IllegalArgumentException("Destination account not found or archived.")
            val now = DateTimeUtils.nowUtcIso()
            val today = DateTimeUtils.todayIso()
            val directionLabel = when {
                src.accountType == AccountType.CASH && dst.accountType != AccountType.CASH -> "Cash → Online"
                src.accountType != AccountType.CASH && dst.accountType == AccountType.CASH -> "Online → Cash"
                else -> "Bank Transfer"
            }
            val method = when {
                src.accountType == AccountType.CASH -> PaymentMethod.CASH
                dst.accountType == AccountType.CASH -> PaymentMethod.CASH
                else -> PaymentMethod.BANK_TRANSFER
            }
            val tx = Transaction(
                transactionId = "tx_${UUID.randomUUID()}",
                transactionType = TransactionType.TRANSFER,
                amountMinorUnits = amountMinorUnits,
                categoryId = null,
                accountId = src.accountId,
                destinationAccountId = dst.accountId,
                description = note.trim().ifBlank { "${src.accountName} → ${dst.accountName}" },
                notes = "$directionLabel recorded at ${DateTimeUtils.formatDateTime(now)}",
                transactionDate = today,
                createdAt = now,
                updatedAt = now,
                tags = listOf(directionLabel),
                paymentMethod = method
            )
            storageRepository.upsertTransaction(tx)
            val touched = accounts.map {
                if (it.accountId == sourceAccountId || it.accountId == destinationAccountId) {
                    it.copy(updatedAt = now)
                } else it
            }
            storageRepository.saveAccounts(touched)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            tx
        }
    }

    /**
     * Public helper for testing or manual "Process Auto Deposits" trigger.
     * Strictly idempotent per (accountId, YYYY-MM).
     */
    suspend fun processDueAutoMonthlyDeposits(asOfDate: LocalDate = LocalDate.now()): Result<Int> = opMutex.withLock {
        runCatching {
            val rawAccounts = storageRepository.getAccounts()
            val existingTx = storageRepository.getAllTransactions()
            val updatedAccounts = processDueAutoMonthlyDepositsLocked(rawAccounts, existingTx, asOfDate)
            if (updatedAccounts != null) {
                refreshSnapshotLocked()
                rawAccounts.zip(updatedAccounts).count { (old, new) -> old.lastAutoDepositMonth != new.lastAutoDepositMonth }
            } else {
                0
            }
        }
    }

    private suspend fun processDueAutoMonthlyDepositsLocked(
        accounts: List<Account>,
        existingTransactions: List<Transaction>,
        asOfDate: LocalDate
    ): List<Account>? {
        val monthKey = DateTimeUtils.monthShardKey(java.time.YearMonth.from(asOfDate))
        val categories = storageRepository.getCategories()
        val defaultIncomeCat = categories.find { it.categoryId == "inc_salary" }?.categoryId
            ?: categories.firstOrNull { it.type == TransactionType.INCOME }?.categoryId
            ?: return null

        val now = DateTimeUtils.nowUtcIso()
        var anyApplied = false
        val updated = accounts.map { account ->
            val amt = account.autoMonthlyDepositMinorUnits
            val day = account.autoMonthlyDepositDay
            if (!account.isActive || !account.autoDepositEnabled || amt == null || amt <= 0L || day == null || day !in 1..28) {
                return@map account
            }
            if (asOfDate.dayOfMonth < day || account.lastAutoDepositMonth == monthKey) {
                return@map account
            }
            val occDate = "$monthKey-${day.toString().padStart(2, '0')}"
            val sourceId = "auto_monthly_${account.accountId}"
            val alreadyExists = existingTransactions.any {
                it.recurringSourceId == sourceId && it.recurringOccurrenceDate == occDate
            }
            if (!alreadyExists) {
                val tx = Transaction(
                    transactionId = "tx_${UUID.randomUUID()}",
                    transactionType = TransactionType.INCOME,
                    amountMinorUnits = amt,
                    categoryId = defaultIncomeCat,
                    accountId = account.accountId,
                    description = "Auto Monthly Add · ${account.accountName}",
                    notes = "Fixed monthly deposit for $monthKey (day $day) applied at ${DateTimeUtils.formatDateTime(now)}",
                    transactionDate = occDate,
                    createdAt = now,
                    updatedAt = now,
                    tags = listOf("Auto Monthly"),
                    paymentMethod = if (account.accountType == AccountType.CASH) PaymentMethod.CASH else PaymentMethod.BANK_TRANSFER,
                    recurringSourceId = sourceId,
                    recurringOccurrenceDate = occDate
                )
                storageRepository.upsertTransaction(tx)
            }
            anyApplied = true
            account.copy(lastAutoDepositMonth = monthKey, updatedAt = now)
        }

        if (anyApplied) {
            storageRepository.saveAccounts(updated)
            return updated
        }
        return null
    }

    suspend fun setAccountArchived(accountId: String, archived: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val existing = storageRepository.getAccounts()
            val updated = existing.map {
                if (it.accountId == accountId) {
                    it.copy(isActive = !archived, updatedAt = DateTimeUtils.nowUtcIso())
                } else it
            }
            storageRepository.saveAccounts(updated)
            refreshSnapshotLocked()
        }
    }

    // --- Transactions ---

    suspend fun saveTransaction(
        existingId: String? = null,
        type: TransactionType,
        amountMinorUnits: Long,
        categoryId: String?,
        accountId: String,
        destinationAccountId: String? = null,
        description: String,
        notes: String? = null,
        transactionDate: String,
        tags: List<String> = emptyList(),
        paymentMethod: PaymentMethod = PaymentMethod.UPI,
        recurringSourceId: String? = null,
        recurringOccurrenceDate: String? = null,
        isRefundOrReversal: Boolean = false,
        reversalOfTransactionId: String? = null,
        allowRapidDuplicate: Boolean = false
    ): Result<Transaction> = opMutex.withLock {
        runCatching {
            val accounts = storageRepository.getAccounts()
            val categories = storageRepository.getCategories()
            val allTx = storageRepository.getAllTransactions()

            val validation = TransactionValidator.validate(
                type = type,
                amountMinorUnits = amountMinorUnits,
                categoryId = categoryId,
                accountId = accountId,
                destinationAccountId = destinationAccountId,
                transactionDate = transactionDate,
                description = description,
                accounts = accounts,
                categories = categories,
                existingTransactionId = existingId
            )
            if (validation is ValidationResult.Invalid) {
                throw IllegalArgumentException(validation.message)
            }

            if (existingId == null && !allowRapidDuplicate) {
                val isDup = TransactionValidator.isLikelyRapidDuplicate(
                    existing = allTx,
                    type = type,
                    amountMinorUnits = amountMinorUnits,
                    accountId = accountId,
                    destinationAccountId = destinationAccountId,
                    transactionDate = transactionDate,
                    description = description
                )
                if (isDup) {
                    throw IllegalStateException("Duplicate submission prevented. An identical transaction was just saved.")
                }
            }

            val now = DateTimeUtils.nowUtcIso()
            val existingTx = existingId?.let { id -> allTx.find { it.transactionId == id } }
            val previousMonthKey = existingTx?.let { DateTimeUtils.monthShardKey(it.transactionDate) }

            val tx = Transaction(
                transactionId = existingId ?: "tx_${UUID.randomUUID()}",
                transactionType = type,
                amountMinorUnits = amountMinorUnits,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                accountId = accountId,
                destinationAccountId = if (type == TransactionType.TRANSFER) destinationAccountId else null,
                description = description.trim(),
                notes = notes?.trim()?.ifEmpty { null },
                transactionDate = transactionDate,
                createdAt = existingTx?.createdAt ?: now,
                updatedAt = now,
                tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                paymentMethod = paymentMethod,
                recurringSourceId = recurringSourceId ?: existingTx?.recurringSourceId,
                recurringOccurrenceDate = recurringOccurrenceDate ?: existingTx?.recurringOccurrenceDate,
                isRefundOrReversal = isRefundOrReversal || (existingTx?.isRefundOrReversal ?: false),
                reversalOfTransactionId = reversalOfTransactionId ?: existingTx?.reversalOfTransactionId
            )

            storageRepository.upsertTransaction(tx, previousMonthKey = previousMonthKey)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            tx
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val allTx = storageRepository.getAllTransactions()
            val tx = allTx.find { it.transactionId == transactionId }
                ?: throw IllegalArgumentException("Transaction not found.")
            val monthKey = DateTimeUtils.monthShardKey(tx.transactionDate)
                ?: throw IllegalArgumentException("Invalid transaction date.")
            storageRepository.deleteTransaction(transactionId, monthKey)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
        }
    }

    // --- Categories ---

    suspend fun saveCategory(
        existingId: String? = null,
        name: String,
        type: TransactionType,
        icon: String,
        color: Long,
        monthlyBudgetMinorUnits: Long? = null
    ): Result<Category> = opMutex.withLock {
        runCatching {
            require(type == TransactionType.INCOME || type == TransactionType.EXPENSE) {
                "Categories must be INCOME or EXPENSE."
            }
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Category name is required." }
            val existing = storageRepository.getCategories()
            val duplicate = existing.any {
                it.categoryId != existingId &&
                    it.type == type &&
                    it.name.equals(trimmed, ignoreCase = true)
            }
            require(!duplicate) { "A ${type.label.lowercase()} category named '$trimmed' already exists." }

            val now = DateTimeUtils.nowUtcIso()
            val prior = existingId?.let { id -> existing.find { it.categoryId == id } }
            val category = Category(
                categoryId = existingId ?: "cat_${UUID.randomUUID()}",
                name = trimmed,
                type = prior?.type ?: type,
                icon = icon,
                color = color,
                isDefault = prior?.isDefault ?: false,
                monthlyBudgetMinorUnits = monthlyBudgetMinorUnits,
                createdAt = prior?.createdAt ?: now,
                updatedAt = now
            )
            val newList = if (prior != null) {
                existing.map { if (it.categoryId == existingId) category else it }
            } else {
                existing + category
            }
            storageRepository.saveCategories(newList)
            refreshSnapshotLocked()
            category
        }
    }

    suspend fun deleteCategory(
        categoryId: String,
        reassignToCategoryId: String? = null
    ): Result<Unit> = opMutex.withLock {
        runCatching {
            val categories = storageRepository.getCategories()
            val target = categories.find { it.categoryId == categoryId }
                ?: error("Category not found.")
            val transactions = storageRepository.getAllTransactions()
            val referenced = transactions.filter { it.categoryId == categoryId }

            if (referenced.isNotEmpty()) {
                require(!reassignToCategoryId.isNullOrBlank()) {
                    "This category is used by ${referenced.size} transaction(s). Choose a replacement category to reassign them first."
                }
                require(reassignToCategoryId != categoryId) {
                    "Replacement category must be different."
                }
                val replacement = categories.find { it.categoryId == reassignToCategoryId }
                    ?: error("Replacement category not found.")
                require(replacement.type == target.type) {
                    "Replacement category must have the same type (${target.type.label})."
                }
                // Reassign all referenced transactions atomically per month.
                val affectedMonths = referenced.mapNotNull { DateTimeUtils.monthShardKey(it.transactionDate) }.toSet()
                for (month in affectedMonths) {
                    val monthTx = storageRepository.getTransactionsForMonth(month)
                    val updated = monthTx.map { tx ->
                        if (tx.categoryId == categoryId) {
                            tx.copy(
                                categoryId = reassignToCategoryId,
                                updatedAt = DateTimeUtils.nowUtcIso()
                            )
                        } else tx
                    }
                    storageRepository.saveTransactionsForMonth(month, updated)
                }
            }

            // Also remove from any category budget entries
            val budgets = storageRepository.getBudgets()
            val updatedBudgets = budgets.map { b ->
                b.copy(categoryBudgets = b.categoryBudgets.filterNot { it.categoryId == categoryId })
            }
            if (updatedBudgets != budgets) {
                storageRepository.saveBudgets(updatedBudgets)
            }

            storageRepository.saveCategories(categories.filterNot { it.categoryId == categoryId })
            refreshSnapshotLocked()
        }
    }

    // --- Budgets ---

    suspend fun saveBudget(
        existingId: String? = null,
        name: String,
        month: Int,
        year: Int,
        totalLimitMinorUnits: Long,
        categoryBudgets: List<CategoryBudget>
    ): Result<Budget> = opMutex.withLock {
        runCatching {
            require(month in 1..12) { "Month must be between 1 and 12." }
            require(totalLimitMinorUnits > 0L) { "Total budget limit must be greater than zero." }
            require(categoryBudgets.all { it.limitMinorUnits > 0L }) {
                "Category budget limits must be greater than zero."
            }
            val now = DateTimeUtils.nowUtcIso()
            val existing = storageRepository.getBudgets()
            val matchByPeriod = existing.find { it.month == month && it.year == year && it.budgetId != existingId }
            val prior = existingId?.let { id -> existing.find { it.budgetId == id } } ?: matchByPeriod
            val budget = Budget(
                budgetId = prior?.budgetId ?: "bud_${UUID.randomUUID()}",
                budgetName = name.trim().ifBlank { "Monthly Budget" },
                month = month,
                year = year,
                totalLimitMinorUnits = totalLimitMinorUnits,
                categoryBudgets = categoryBudgets.distinctBy { it.categoryId },
                createdAt = prior?.createdAt ?: now,
                updatedAt = now
            )
            val newList = if (prior != null) {
                existing.map { if (it.budgetId == prior.budgetId) budget else it }
            } else {
                existing + budget
            }
            storageRepository.saveBudgets(newList)
            refreshSnapshotLocked()
            budget
        }
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val updated = storageRepository.getBudgets().filterNot { it.budgetId == budgetId }
            storageRepository.saveBudgets(updated)
            refreshSnapshotLocked()
        }
    }

    // --- Savings Goals ---

    suspend fun saveGoal(
        existingId: String? = null,
        name: String,
        targetAmountMinorUnits: Long,
        initialSavedMinorUnits: Long = 0L,
        targetDate: String? = null,
        description: String? = null,
        icon: String = "savings",
        color: Long = 0xFF3F7FE8
    ): Result<SavingsGoal> = opMutex.withLock {
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Goal name is required." }
            require(targetAmountMinorUnits > 0L) { "Target amount must be greater than zero." }
            require(initialSavedMinorUnits >= 0L) { "Saved amount cannot be negative." }

            val now = DateTimeUtils.nowUtcIso()
            val existing = storageRepository.getSavingsGoals()
            val prior = existingId?.let { id -> existing.find { it.goalId == id } }
            val saved = prior?.savedAmountMinorUnits ?: initialSavedMinorUnits
            val goal = SavingsGoal(
                goalId = prior?.goalId ?: "goal_${UUID.randomUUID()}",
                goalName = trimmed,
                targetAmountMinorUnits = targetAmountMinorUnits,
                savedAmountMinorUnits = saved,
                targetDate = targetDate?.ifBlank { null },
                description = description?.trim()?.ifEmpty { null },
                icon = icon,
                color = color,
                isCompleted = saved >= targetAmountMinorUnits,
                contributions = prior?.contributions ?: if (initialSavedMinorUnits > 0L) {
                    listOf(
                        GoalContribution(
                            contributionId = "gc_${UUID.randomUUID()}",
                            amountMinorUnits = initialSavedMinorUnits,
                            note = "Initial balance",
                            date = DateTimeUtils.todayIso(),
                            createdAt = now
                        )
                    )
                } else emptyList(),
                createdAt = prior?.createdAt ?: now,
                updatedAt = now
            )
            val newList = if (prior != null) {
                existing.map { if (it.goalId == prior.goalId) goal else it }
            } else {
                existing + goal
            }
            storageRepository.saveSavingsGoals(newList)
            refreshSnapshotLocked()
            goal
        }
    }

    suspend fun adjustGoalContribution(
        goalId: String,
        deltaMinorUnits: Long,
        note: String?
    ): Result<SavingsGoal> = opMutex.withLock {
        runCatching {
            require(deltaMinorUnits != 0L) { "Contribution amount must not be zero." }
            val existing = storageRepository.getSavingsGoals()
            val goal = existing.find { it.goalId == goalId } ?: error("Savings goal not found.")
            val newSaved = FinancialCalculator.safeAdd(goal.savedAmountMinorUnits, deltaMinorUnits)
            require(newSaved >= 0L) { "Saved amount cannot go below zero." }
            val now = DateTimeUtils.nowUtcIso()
            val contribution = GoalContribution(
                contributionId = "gc_${UUID.randomUUID()}",
                amountMinorUnits = deltaMinorUnits,
                note = note?.trim()?.ifEmpty { null },
                date = DateTimeUtils.todayIso(),
                createdAt = now
            )
            val updated = goal.copy(
                savedAmountMinorUnits = newSaved,
                isCompleted = newSaved >= goal.targetAmountMinorUnits,
                contributions = listOf(contribution) + goal.contributions,
                updatedAt = now
            )
            storageRepository.saveSavingsGoals(existing.map { if (it.goalId == goalId) updated else it })
            refreshSnapshotLocked()
            updated
        }
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            storageRepository.saveSavingsGoals(storageRepository.getSavingsGoals().filterNot { it.goalId == goalId })
            refreshSnapshotLocked()
        }
    }

    // --- Recurring Transactions ---

    suspend fun saveRecurring(
        existingId: String? = null,
        title: String,
        type: TransactionType,
        amountMinorUnits: Long,
        categoryId: String?,
        accountId: String,
        destinationAccountId: String? = null,
        paymentMethod: PaymentMethod,
        recurrenceType: RecurrenceType,
        customIntervalDays: Int = 30,
        startDate: String,
        endDate: String? = null,
        notes: String? = null,
        isActive: Boolean = true
    ): Result<RecurringTransaction> = opMutex.withLock {
        runCatching {
            require(title.trim().isNotEmpty()) { "Title is required." }
            require(amountMinorUnits > 0L) { "Amount must be greater than zero." }
            require(DateTimeUtils.parseLocalDate(startDate) != null) { "Valid start date is required." }
            if (recurrenceType == RecurrenceType.CUSTOM_DAYS) {
                require(customIntervalDays >= 1) { "Custom interval must be at least 1 day." }
            }
            if (type == TransactionType.TRANSFER) {
                require(!destinationAccountId.isNullOrBlank() && destinationAccountId != accountId) {
                    "Select a different destination account for transfers."
                }
            } else {
                require(!categoryId.isNullOrBlank()) { "Category is required." }
            }

            val now = DateTimeUtils.nowUtcIso()
            val existing = storageRepository.getRecurringTransactions()
            val prior = existingId?.let { id -> existing.find { it.recurringId == id } }
            val item = RecurringTransaction(
                recurringId = prior?.recurringId ?: "rec_${UUID.randomUUID()}",
                title = title.trim(),
                transactionType = type,
                amountMinorUnits = amountMinorUnits,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                accountId = accountId,
                destinationAccountId = if (type == TransactionType.TRANSFER) destinationAccountId else null,
                paymentMethod = paymentMethod,
                recurrenceType = recurrenceType,
                customIntervalDays = customIntervalDays.coerceAtLeast(1),
                startDate = startDate,
                endDate = endDate?.ifBlank { null },
                nextExecutionDate = prior?.nextExecutionDate ?: startDate,
                lastGeneratedDate = prior?.lastGeneratedDate,
                skippedOccurrenceDates = prior?.skippedOccurrenceDates ?: emptyList(),
                isActive = isActive,
                notes = notes?.trim()?.ifEmpty { null },
                createdAt = prior?.createdAt ?: now,
                updatedAt = now
            )
            val newList = if (prior != null) {
                existing.map { if (it.recurringId == prior.recurringId) item else it }
            } else {
                existing + item
            }
            storageRepository.saveRecurringTransactions(newList)
            syncPendingRecurringLocked()
            refreshSnapshotLocked()
            item
        }
    }

    suspend fun setRecurringActive(recurringId: String, active: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val updated = storageRepository.getRecurringTransactions().map {
                if (it.recurringId == recurringId) it.copy(isActive = active, updatedAt = DateTimeUtils.nowUtcIso())
                else it
            }
            storageRepository.saveRecurringTransactions(updated)
            refreshSnapshotLocked()
        }
    }

    suspend fun deleteRecurring(recurringId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            storageRepository.saveRecurringTransactions(
                storageRepository.getRecurringTransactions().filterNot { it.recurringId == recurringId }
            )
            storageRepository.savePendingRecurring(
                storageRepository.getPendingRecurring().filterNot { it.recurringId == recurringId }
            )
            refreshSnapshotLocked()
        }
    }

    /**
     * Called by WorkManager and on app load. Idempotently queues due occurrences for review
     * and never creates silent duplicate financial transactions.
     */
    suspend fun checkDueRecurringOccurrences(): Int = opMutex.withLock {
        // Closed/locked per-user vaults are encrypted with the user's DEK and cannot be decrypted
        // while logged out. Due recurring items are checked immediately upon authenticated login.
        val scoped = activeScopedStorage ?: return@withLock 0
        if (!scoped.encryptionManager.hasKey() || !_isAuthenticated.value) return@withLock 0
        val before = storageRepository.getPendingRecurring().size
        syncPendingRecurringLocked()
        val after = storageRepository.getPendingRecurring().size
        if (_snapshot.value.isLoaded) {
            refreshSnapshotLocked()
        }
        (after - before).coerceAtLeast(0)
    }

    suspend fun confirmPendingRecurring(occurrenceKey: String): Result<Transaction> = opMutex.withLock {
        runCatching {
            val pendingList = storageRepository.getPendingRecurring()
            val pending = pendingList.find { it.occurrenceKey == occurrenceKey }
                ?: error("Pending occurrence no longer exists.")
            val allTx = storageRepository.getAllTransactions()
            // Strict idempotency check
            val alreadyCreated = allTx.find {
                it.recurringSourceId == pending.recurringId &&
                    it.recurringOccurrenceDate == pending.dueDate
            }
            val now = DateTimeUtils.nowUtcIso()
            val tx = alreadyCreated ?: Transaction(
                transactionId = "tx_${UUID.randomUUID()}",
                transactionType = pending.transactionType,
                amountMinorUnits = pending.amountMinorUnits,
                categoryId = pending.categoryId,
                accountId = pending.accountId,
                destinationAccountId = pending.destinationAccountId,
                description = pending.title,
                notes = pending.notes,
                transactionDate = pending.dueDate,
                createdAt = now,
                updatedAt = now,
                tags = listOf("Recurring"),
                paymentMethod = pending.paymentMethod,
                recurringSourceId = pending.recurringId,
                recurringOccurrenceDate = pending.dueDate
            ).also {
                storageRepository.upsertTransaction(it)
            }

            // Advance rule's nextExecutionDate past the confirmed due date
            val rules = storageRepository.getRecurringTransactions().map { rule ->
                if (rule.recurringId == pending.recurringId) {
                    val dueLocal = DateTimeUtils.parseLocalDate(pending.dueDate) ?: LocalDate.now()
                    val currentNext = DateTimeUtils.parseLocalDate(rule.nextExecutionDate) ?: dueLocal
                    val advanced = if (!currentNext.isAfter(dueLocal)) {
                        RecurringScheduleEngine.nextOccurrenceDate(dueLocal, rule.recurrenceType, rule.customIntervalDays)
                    } else currentNext
                    rule.copy(
                        lastGeneratedDate = pending.dueDate,
                        nextExecutionDate = advanced.toString(),
                        updatedAt = now
                    )
                } else rule
            }
            storageRepository.saveRecurringTransactions(rules)
            storageRepository.savePendingRecurring(pendingList.filterNot { it.occurrenceKey == occurrenceKey })
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            tx
        }
    }

    suspend fun skipPendingRecurring(occurrenceKey: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val pendingList = storageRepository.getPendingRecurring()
            val pending = pendingList.find { it.occurrenceKey == occurrenceKey } ?: return@runCatching
            val now = DateTimeUtils.nowUtcIso()
            val rules = storageRepository.getRecurringTransactions().map { rule ->
                if (rule.recurringId == pending.recurringId) {
                    val dueLocal = DateTimeUtils.parseLocalDate(pending.dueDate) ?: LocalDate.now()
                    val currentNext = DateTimeUtils.parseLocalDate(rule.nextExecutionDate) ?: dueLocal
                    val advanced = if (!currentNext.isAfter(dueLocal)) {
                        RecurringScheduleEngine.nextOccurrenceDate(dueLocal, rule.recurrenceType, rule.customIntervalDays)
                    } else currentNext
                    rule.copy(
                        skippedOccurrenceDates = (rule.skippedOccurrenceDates + pending.dueDate).distinct(),
                        nextExecutionDate = advanced.toString(),
                        updatedAt = now
                    )
                } else rule
            }
            storageRepository.saveRecurringTransactions(rules)
            storageRepository.savePendingRecurring(pendingList.filterNot { it.occurrenceKey == occurrenceKey })
            refreshSnapshotLocked()
        }
    }

    // --- Settings ---

    suspend fun updateGlobalThemeMode(mode: com.moneymanager.app.core.model.ThemeMode) {
        runCatching { storageRepository.saveGlobalThemeMode(mode) }
        val nextOnly = _settingsOnly.value.copy(themeMode = mode)
        _settingsOnly.value = nextOnly
        if (_isAuthenticated.value && _snapshot.value.isLoaded) {
            updateSettings { it.copy(themeMode = mode) }
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<AppSettings> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getSettings()
            val updated = transform(current).copy(updatedAt = DateTimeUtils.nowUtcIso())
            storageRepository.saveSettings(updated)
            if (updated.themeMode != current.themeMode) {
                runCatching { storageRepository.saveGlobalThemeMode(updated.themeMode) }
            }
            _settingsOnly.value = updated
            if (_snapshot.value.isLoaded) {
                _snapshot.value = _snapshot.value.copy(settings = updated)
            }
            updated
        }
    }

    // --- Backup & Restore ---

    suspend fun exportEncryptedBackup(password: CharArray, appVersion: String) =
        backupManager.createEncryptedBackupJson(password, appVersion)

    suspend fun previewBackup(envelopeJson: String, password: CharArray): DecryptedBackupPreview =
        backupManager.decryptAndVerifyBackup(envelopeJson, password)

    suspend fun applyBackupRestore(
        preview: DecryptedBackupPreview,
        recreateKeyIfLost: Boolean = false
    ): Result<Unit> = opMutex.withLock {
        runCatching {
            backupManager.restoreFromVerifiedPayload(preview.payload, recreateKeyIfLost)
            _healthReport.value = recoveryManager.runHealthCheck()
            loadSnapshotLocked().getOrThrow()
        }
    }

    suspend fun clearAllDataAuthenticated(): Result<Unit> = opMutex.withLock {
        runCatching {
            val activeSession = _activeUser.value
            if (activeSession != null && activeScopedStorage != null) {
                // Scoped reset: wipes ONLY the currently signed-in user's account vault!
                // Other users' accounts and encrypted vaults remain completely untouched.
                storageRepository.clearAllDataForAuthenticatedReset()
                _privacyMasked.value = false
                _settingsOnly.value = AppSettings()
                _healthReport.value = recoveryManager.runHealthCheck(activeScopedStorage!!)
                loadSnapshotLocked().getOrThrow()
            } else {
                storageRepository.clearAllDataForAuthenticatedReset()
                _pinEnabled.value = false
                _isLocked.value = false
                _isAuthenticated.value = false
                _activeUser.value = null
                _privacyMasked.value = false
                _settingsOnly.value = AppSettings()
                _healthReport.value = recoveryManager.runRootRegistryHealthCheck()
            }
        }
    }

    // --- Internal helpers ---

    private suspend fun syncPendingRecurringLocked() {
        val rules = storageRepository.getRecurringTransactions()
        val tx = storageRepository.getAllTransactions()
        val existingPending = storageRepository.getPendingRecurring()
        val updated = RecurringScheduleEngine.computeDuePendingOccurrences(
            rules = rules,
            existingTransactions = tx,
            existingPending = existingPending,
            asOfDate = LocalDate.now()
        )
        if (updated != existingPending) {
            storageRepository.savePendingRecurring(updated)
        }
    }

    private suspend fun persistRecomputedBalancesLocked() {
        val accounts = storageRepository.getAccounts()
        val tx = storageRepository.getAllTransactions()
        val recomputed = FinancialCalculator.recomputeAccountBalances(accounts, tx)
        storageRepository.saveAccounts(recomputed)
    }

    private suspend fun refreshSnapshotLocked(settingsOverride: AppSettings? = null) {
        val accounts = FinancialCalculator.recomputeAccountBalances(
            storageRepository.getAccounts(),
            storageRepository.getAllTransactions()
        )
        val categories = storageRepository.getCategories()
        val transactions = storageRepository.getAllTransactions()
        val budgets = storageRepository.getBudgets()
        val goals = storageRepository.getSavingsGoals()
        val recurring = storageRepository.getRecurringTransactions()
        val pending = storageRepository.getPendingRecurring()
        val settings = settingsOverride ?: storageRepository.getSettings()
        _settingsOnly.value = settings
        _snapshot.value = FinanceSnapshot(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            savingsGoals = goals,
            recurringTransactions = recurring,
            pendingRecurring = pending,
            settings = settings,
            isLoaded = true
        )
    }
}
