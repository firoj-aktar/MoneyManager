package com.moneymanager.app.core.data

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.domain.RecurringScheduleEngine
import com.moneymanager.app.core.domain.TransactionValidator
import com.moneymanager.app.core.domain.ValidationResult
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AuthConfig
import com.moneymanager.app.core.model.AutoBackupConfig
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CategoryBudget
import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.DefaultCatalog
import com.moneymanager.app.core.model.FinanceSnapshot
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanEntry
import com.moneymanager.app.core.model.FriendLoanPayment
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.GoalContribution
import com.moneymanager.app.core.model.MessConfig
import com.moneymanager.app.core.model.MessData
import com.moneymanager.app.core.model.MessDefaultTemplates
import com.moneymanager.app.core.model.MessMember
import com.moneymanager.app.core.model.MessPaymentRecord
import com.moneymanager.app.core.model.MessQueueMember
import com.moneymanager.app.core.model.MessSmsQueueEntry
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.PaymentReminder
import com.moneymanager.app.core.model.PendingRecurringOccurrence
import com.moneymanager.app.core.model.PersistedSessionRecord
import com.moneymanager.app.core.model.PortableAccountProfile
import com.moneymanager.app.core.model.PrivacyVisibilityState
import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.SmsDeliveryStatus
import com.moneymanager.app.core.model.SmsReminderSchedule
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.model.UserAccountRecord
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.ActiveDekKeyProvider
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootStateProvider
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
    private val accountVaultManager: AccountVaultManager,
    private val bootStateProvider: BootStateProvider,
    private val smsSender: SmsSender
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

    private val _isQuickLocked = MutableStateFlow(false)
    val isQuickLocked: StateFlow<Boolean> = _isQuickLocked.asStateFlow()

    private val _quickPinEnabled = MutableStateFlow(false)
    val quickPinEnabled: StateFlow<Boolean> = _quickPinEnabled.asStateFlow()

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

    private val _visibility = MutableStateFlow(PrivacyVisibilityState())
    val visibility: StateFlow<PrivacyVisibilityState> = _visibility.asStateFlow()

    private val _paymentReminders = MutableStateFlow<List<PaymentReminder>>(emptyList())
    val paymentReminders: StateFlow<List<PaymentReminder>> = _paymentReminders.asStateFlow()

    private val _autoBackupConfig = MutableStateFlow(AutoBackupConfig())
    val autoBackupConfig: StateFlow<AutoBackupConfig> = _autoBackupConfig.asStateFlow()

    private val _autoBackupVersion = MutableStateFlow(0L)
    val autoBackupVersion: StateFlow<Long> = _autoBackupVersion.asStateFlow()

    private val _snapshotLoadError = MutableStateFlow<String?>(null)
    val snapshotLoadError: StateFlow<String?> = _snapshotLoadError.asStateFlow()

    private val _lastBackgroundEpochMs = MutableStateFlow<Long?>(null)

    suspend fun initializeSecurityState(): StorageHealthReport = opMutex.withLock {
        // Preserve an already-active live session on this singleton (e.g. duplicate Activity launch,
        // notification tap, or re-bound ViewModel) so Dashboard is never wiped back to loading.
        if (_isAuthenticated.value && activeScopedStorage != null) {
            if (!_isQuickLocked.value && !_snapshot.value.isLoaded) {
                loadSnapshotLocked()
            }
            return@withLock _healthReport.value ?: recoveryManager.runRootRegistryHealthCheck().also {
                _healthReport.value = it
            }
        }

        val report = recoveryManager.runRootRegistryHealthCheck()
        _healthReport.value = report
        // Start with empty in-memory financial state.
        storageRepository.enableMultiUserIsolation()
        _isAuthenticated.value = false
        _isQuickLocked.value = false
        _isLocked.value = true
        _quickPinEnabled.value = false
        _pinEnabled.value = false
        _activeUser.value = null
        _snapshot.value = FinanceSnapshot()
        _snapshotLoadError.value = null
        _privacyMasked.value = false
        _visibility.value = PrivacyVisibilityState()

        if (!report.keyLostWithExistingData) {
            when (secureFileStorage.ensureKeyReady()) {
                KeyStatus.Ready, KeyStatus.CreatedNew -> {
                    val savedGlobalTheme = runCatching { storageRepository.getGlobalThemeMode() }
                        .getOrDefault(com.moneymanager.app.core.model.ThemeMode.SYSTEM)
                    _settingsOnly.value = AppSettings(themeMode = savedGlobalTheme)
                    val registry = runCatching { storageRepository.getUserRegistry() }.getOrNull()
                    _hasLegacyData.value = storageRepository.hasLegacySingleVaultData()

                    // Restore long-term session ONLY if phone has NOT rebooted and user did NOT log out.
                    val persisted = runCatching { storageRepository.getPersistedSession() }.getOrNull()
                    if (persisted != null && registry != null) {
                        val sameBoot = bootStateProvider.isSameBoot(
                            persisted.bootCount,
                            persisted.bootEpochApproxMs
                        )
                        val record = registry.users.find { it.userId == persisted.userId }
                        if (!sameBoot || record == null) {
                            // Phone rebooted or account missing -> clear long-term session & require full login.
                            runCatching { storageRepository.deletePersistedSession() }
                            _biometricQuickUnlockAvailable.value = false
                        } else {
                            val dekBytes = runCatching {
                                Base64.getDecoder().decode(persisted.dekBase64)
                            }.getOrNull()
                            if (dekBytes != null && dekBytes.size == 32) {
                                try {
                                    val requireQuickLock = record.quickPinEnabled || record.biometricEnabled
                                    attachAuthenticatedSessionLocked(
                                        record = record,
                                        dekBytes = dekBytes,
                                        persistLongTermSession = false,
                                        startQuickLocked = requireQuickLock
                                    )
                                    if (!requireQuickLock) {
                                        loadSnapshotLocked().getOrThrow()
                                    } else {
                                        // Only load theme/lock timeout preference, NOT financial records.
                                        val userSettings = runCatching { storageRepository.getSettings() }
                                            .getOrDefault(AppSettings(themeMode = savedGlobalTheme))
                                        _settingsOnly.value = userSettings.copy(themeMode = savedGlobalTheme)
                                    }
                                } catch (_: Exception) {
                                    runCatching { storageRepository.deletePersistedSession() }
                                    wipeActiveSessionMemoryLocked(clearBiometricPointer = false, deletePersistedSession = true)
                                } finally {
                                    dekBytes.fill(0)
                                }
                            } else {
                                runCatching { storageRepository.deletePersistedSession() }
                            }
                        }
                    } else {
                        val bioUserId = registry?.lastBiometricUserId
                        _biometricQuickUnlockAvailable.value = if (!bioUserId.isNullOrBlank()) {
                            val user = registry.users.find { it.userId == bioUserId }
                            user?.biometricEnabled == true &&
                                storageRepository.readBiometricWrappedDek(bioUserId) != null
                        } else {
                            false
                        }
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
        migrateLegacyDataIfPresent: Boolean = false,
        profilePhotoBase64: String? = null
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
                if (!profilePhotoBase64.isNullOrBlank()) {
                    val curSettings = storageRepository.getSettings()
                    storageRepository.saveSettings(
                        curSettings.copy(
                            profilePhotoBase64 = profilePhotoBase64,
                            updatedAt = DateTimeUtils.nowUtcIso()
                        )
                    )
                }

                // Immediately auto-create & enable per-user encrypted backup in Downloads/MoneyManagerBackups
                // (or the remembered SAF folder) right when the user creates their account.
                autoEnableBackupOnAuthLocked(record.userId, password)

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
                        autoEnableBackupOnAuthLocked(result.record.userId, password)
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
     * Locks the active session:
     * - If 4-digit Quick PIN or Biometric unlock is enabled, engages the fast AppLockScreen
     *   (keeping the long-term login alive while hiding & wiping financial data from memory).
     * - Otherwise performs a full logout so tapping Lock always protects the user's data.
     */
    suspend fun lockCurrentSession() = opMutex.withLock {
        val session = _activeUser.value
        if (session != null && (session.quickPinEnabled || session.biometricEnabled)) {
            engageQuickLockLocked()
        } else {
            wipeActiveSessionMemoryLocked(clearBiometricPointer = false, deletePersistedSession = true)
        }
    }

    /**
     * Fully signs out the current user: deletes persisted long-term session, wipes DEK,
     * caches, snapshot, and clears biometric quick-unlock pointer.
     */
    suspend fun logout() = opMutex.withLock {
        _activeUser.value?.userId?.let { userId ->
            runCatching { storageRepository.removeSmsSchedulesForUser(userId) }
            runCatching { storageRepository.removeMessSmsQueueForUser(userId) }
            runCatching { storageRepository.removePaymentRemindersForUser(userId) }
        }
        _paymentReminders.value = emptyList()
        _autoBackupConfig.value = AutoBackupConfig()
        wipeActiveSessionMemoryLocked(clearBiometricPointer = true, deletePersistedSession = true)
    }

    suspend fun unlockQuickSessionWithBiometric(): Result<Unit> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("No active session.")
            if (!session.biometricEnabled) error("Biometric unlock is not enabled for this account.")
            loadSnapshotLocked().getOrThrow()
            _isQuickLocked.value = false
            _isLocked.value = false
        }
    }

    private suspend fun engageQuickLockLocked() {
        _isQuickLocked.value = true
        _isLocked.value = true
        _privacyMasked.value = false
        storageRepository.clearInMemoryCache()
        _snapshot.value = FinanceSnapshot()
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
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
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

    /**
     * Updates the signed-in user's Display Name and/or Mobile Number after re-verifying their
     * current password. Preserves `userId` and DEK — zero data loss.
     */
    suspend fun updateUserProfile(
        newDisplayName: String,
        newRawPhone: String,
        currentPassword: CharArray
    ): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("Not signed in.")
            val registry = storageRepository.getUserRegistry() ?: error("Registry missing.")
            val (updatedRegistry, updatedRecord) = accountVaultManager.updateUserProfile(
                registry = registry,
                userId = session.userId,
                newDisplayName = newDisplayName,
                newRawPhone = newRawPhone,
                currentPassword = currentPassword
            )
            storageRepository.saveUserRegistry(updatedRegistry)
            val updatedSession = session.copy(
                displayName = updatedRecord.displayName,
                maskedPhone = updatedRecord.maskedPhone
            )
            _activeUser.value = updatedSession
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
            updatedSession
        }
    }

    /**
     * Forgot Password Option 1 (100% offline, preserves ALL data):
     * Decrypts a `.mmbak` backup using the user's Backup Password, verifies phone ownership
     * (when present), resets the local account's login password to [newLoginPassword],
     * restores every encrypted collection, and signs the user straight into Dashboard.
     */
    suspend fun resetPasswordFromBackupEnvelope(
        envelopeJson: String,
        rawPhone: String,
        backupPassword: CharArray,
        newLoginPassword: CharArray,
        sourceFolderTreeUri: String? = null,
        sourceFolderDisplayName: String? = null
    ): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val normalizedPhone = accountVaultManager.normalizePhoneNumber(rawPhone)
                ?: throw IllegalArgumentException("Enter a valid mobile number (10–15 digits).")
            accountVaultManager.validatePassword(newLoginPassword)?.let {
                throw IllegalArgumentException(it)
            }
            val preview = backupManager.decryptAndVerifyBackup(envelopeJson, backupPassword)
            val profile = preview.payload.accountProfile
            if (profile != null) {
                val matches = accountVaultManager.matchesPhoneHash(
                    rawPhone = normalizedPhone,
                    registrySaltBase64 = profile.registrySaltBase64,
                    expectedPhoneHashBase64 = profile.phoneHashBase64
                )
                require(matches) { "This backup belongs to a different mobile number." }
            }

            var registry = storageRepository.getUserRegistry() ?: accountVaultManager.createEmptyRegistry()
            val existingRecord = registry.users.find {
                accountVaultManager.matchesPhoneHash(normalizedPhone, registry.registrySaltBase64, it.phoneHashBase64)
            }
            if (existingRecord != null) {
                runCatching { storageRepository.removeSmsSchedulesForUser(existingRecord.userId) }
                runCatching { storageRepository.removeMessSmsQueueForUser(existingRecord.userId) }
                runCatching { storageRepository.removePaymentRemindersForUser(existingRecord.userId) }
                runCatching { storageRepository.deleteBiometricWrappedDek(existingRecord.userId) }
                runCatching { secureFileStorage.deleteSubDirectory(AccountVaultManager.userVaultSubDir(existingRecord.userId)) }
                registry = accountVaultManager.removeUserFromRegistry(registry, existingRecord.userId)
            }

            val displayName = existingRecord?.displayName
                ?: profile?.displayName?.ifBlank { "Restored Account" }
                ?: "Restored Account"
            val (updatedRegistry, record, dekBytes) = accountVaultManager.registerUser(
                registry = registry,
                displayName = displayName,
                rawPhone = normalizedPhone,
                password = newLoginPassword
            )
            try {
                storageRepository.saveUserRegistry(updatedRegistry)
                attachAuthenticatedSessionLocked(record, dekBytes)
                backupManager.restoreFromVerifiedPayload(preview.payload, recreateKeyIfLost = false)
                if (!sourceFolderTreeUri.isNullOrBlank()) {
                    storageRepository.saveRestoreFolder(
                        sourceFolderTreeUri,
                        sourceFolderDisplayName.orEmpty().ifBlank { "MoneyManagerBackups" }
                    )
                }
                val fileName = com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME
                saveAutoBackupConfigLocked(
                    useDownloadsMediaStore = sourceFolderTreeUri.isNullOrBlank(),
                    folderTreeUri = sourceFolderTreeUri.orEmpty(),
                    folderDisplayName = if (!sourceFolderTreeUri.isNullOrBlank()) {
                        sourceFolderDisplayName.orEmpty().ifBlank { com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_SUBDIR }
                    } else com.moneymanager.app.core.device.SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                    backupPassword = String(newLoginPassword),
                    fileName = fileName
                )
                _healthReport.value = recoveryManager.runHealthCheck()
                loadSnapshotLocked().getOrThrow()
                _activeUser.value ?: error("Session initialization failed.")
            } finally {
                dekBytes.fill(0)
            }
        }
    }

    /**
     * Forgot Password Option 2 (explicit double-confirmed reset when no backup exists):
     * Permanently deletes ONLY the locked local account matching [rawPhone] so the user
     * can register again with a new password. Never affects any other local user's vault.
     */
    suspend fun deleteLockedLocalAccountByPhone(rawPhone: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val normalizedPhone = accountVaultManager.normalizePhoneNumber(rawPhone)
                ?: throw IllegalArgumentException("Enter a valid mobile number (10–15 digits).")
            val registry = storageRepository.getUserRegistry()
                ?: throw IllegalArgumentException("No local account found for this mobile number.")
            val target = registry.users.find {
                accountVaultManager.matchesPhoneHash(normalizedPhone, registry.registrySaltBase64, it.phoneHashBase64)
            } ?: throw IllegalArgumentException("No local account found for this mobile number.")
            runCatching { storageRepository.removeSmsSchedulesForUser(target.userId) }
            runCatching { storageRepository.removeMessSmsQueueForUser(target.userId) }
            runCatching { storageRepository.removePaymentRemindersForUser(target.userId) }
            runCatching { storageRepository.deleteBiometricWrappedDek(target.userId) }
            runCatching { secureFileStorage.deleteSubDirectory(AccountVaultManager.userVaultSubDir(target.userId)) }
            val updatedRegistry = accountVaultManager.removeUserFromRegistry(registry, target.userId)
            storageRepository.saveUserRegistry(updatedRegistry)
            if (storageRepository.getPersistedSession()?.userId == target.userId) {
                storageRepository.deletePersistedSession()
            }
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
        dekBytes: ByteArray,
        persistLongTermSession: Boolean = true,
        startQuickLocked: Boolean = false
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

        // Persist Keystore-encrypted long-term session bound to the current phone boot count.
        if (persistLongTermSession) {
            val boot = bootStateProvider.currentBootSnapshot()
            storageRepository.savePersistedSession(
                PersistedSessionRecord(
                    userId = record.userId,
                    bootCount = boot.bootCount,
                    bootEpochApproxMs = boot.bootEpochApproxMs,
                    dekBase64 = Base64.getEncoder().encodeToString(dekBytes),
                    createdAtIso = DateTimeUtils.nowUtcIso()
                )
            )
        }

        _activeUser.value = ActiveUserSession(
            userId = record.userId,
            displayName = record.displayName,
            maskedPhone = record.maskedPhone,
            biometricEnabled = record.biometricEnabled,
            quickPinEnabled = record.quickPinEnabled,
            createdAt = record.createdAt,
            lastLoginAt = record.lastLoginAt
        )
        _isAuthenticated.value = true
        _isQuickLocked.value = startQuickLocked
        _isLocked.value = startQuickLocked
        _quickPinEnabled.value = record.quickPinEnabled
        _pinEnabled.value = record.quickPinEnabled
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

    private suspend fun wipeActiveSessionMemoryLocked(
        clearBiometricPointer: Boolean,
        deletePersistedSession: Boolean = true
    ) {
        if (deletePersistedSession) {
            runCatching { storageRepository.deletePersistedSession() }
        }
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
        _isQuickLocked.value = false
        _isLocked.value = true
        _quickPinEnabled.value = false
        _pinEnabled.value = false
        _activeUser.value = null
        _privacyMasked.value = false
        _visibility.value = PrivacyVisibilityState()
        _paymentReminders.value = emptyList()
        _autoBackupConfig.value = AutoBackupConfig()
        _snapshot.value = FinanceSnapshot()
        _snapshotLoadError.value = null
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
        val res = loadSnapshotLocked()
        if (res.isSuccess) {
            _isLocked.value = false
        }
        res
    }

    suspend fun ensureSnapshotLoaded(): Result<Unit> = opMutex.withLock {
        if (!_isAuthenticated.value || _isQuickLocked.value || _snapshot.value.isLoaded) {
            Result.success(Unit)
        } else {
            loadSnapshotLocked()
        }
    }

    suspend fun reloadAll(): Result<Unit> = opMutex.withLock {
        loadSnapshotLocked()
    }

    private suspend fun loadSnapshotLocked(): Result<Unit> {
        val res = runCatching {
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
            } else {
                // One-time safe upgrade so existing default categories gain distinct vibrant colors.
                val defaultCats = categories.filter { it.isDefault }
                if (defaultCats.isNotEmpty() && defaultCats.map { it.color }.distinct().size < defaultCats.size) {
                    val upgraded = categories.map { cat ->
                        val vivid = DefaultCatalog.defaultCategoryColorMap[cat.categoryId]
                        if (cat.isDefault && vivid != null) cat.copy(color = vivid, updatedAt = now) else cat
                    }
                    if (upgraded != categories) {
                        categories = upgraded
                        storageRepository.saveCategories(categories)
                    }
                }
            }

            val rawAccounts = storageRepository.getAccounts()
            var transactions = storageRepository.getAllTransactions()
            val autoAppliedAccounts = processDueAutoMonthlyDepositsLocked(rawAccounts, transactions, LocalDate.now())
            if (autoAppliedAccounts != null) {
                transactions = storageRepository.getAllTransactions()
            }
            val friendLoans = syncFriendSmsStatusesLocked(storageRepository.getFriendLoans())
            val messData = syncMessSmsStatusesLocked(storageRepository.getMessData())
            val accounts = FinancialCalculator.recomputeAccountBalances(
                autoAppliedAccounts ?: rawAccounts,
                transactions,
                friendLoans,
                messData.payments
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
            _visibility.value = PrivacyVisibilityState.fromSettings(settings)
            val reminders = runCatching { storageRepository.getVaultPaymentReminders() }.getOrDefault(emptyList())
            _paymentReminders.value = reminders
            _autoBackupConfig.value = runCatching { storageRepository.getAutoBackupConfig() }.getOrDefault(AutoBackupConfig())
            _activeUser.value?.userId?.let { uid ->
                runCatching { storageRepository.syncPaymentRemindersQueueForUser(uid, reminders) }
            }
            _snapshot.value = FinanceSnapshot(
                accounts = accounts,
                categories = categories,
                transactions = transactions,
                budgets = budgets,
                savingsGoals = goals,
                recurringTransactions = recurring,
                pendingRecurring = updatedPending,
                friendLoans = friendLoans,
                messData = messData,
                settings = settings,
                isLoaded = true
            )
            _snapshotLoadError.value = null
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
        res.onFailure { err ->
            _snapshotLoadError.value = err.message ?: "Failed to load encrypted financial records."
        }
        return res
    }

    suspend fun clearSensitiveMemoryOnLock() = opMutex.withLock {
        val session = _activeUser.value
        if (session != null && (session.quickPinEnabled || session.biometricEnabled)) {
            engageQuickLockLocked()
        }
    }

    fun markAppBackgrounded() {
        if (_isAuthenticated.value && !_isQuickLocked.value) {
            _lastBackgroundEpochMs.value = System.currentTimeMillis()
        }
    }

    suspend fun onAppForegrounded() {
        val bgTime = _lastBackgroundEpochMs.value ?: return
        _lastBackgroundEpochMs.value = null
        val session = _activeUser.value ?: return
        if (!_isAuthenticated.value || _isQuickLocked.value) return
        // NEVER log out automatically! Only engage 4-digit PIN / Biometric quick lock if enabled.
        if (!session.quickPinEnabled && !session.biometricEnabled) return
        val timeoutSec = _settingsOnly.value.autoLockTimeout.seconds
        if (timeoutSec < 0) return // NEVER
        val elapsedMs = System.currentTimeMillis() - bgTime
        if (timeoutSec == 0 || elapsedMs >= timeoutSec * 1000L) {
            clearSensitiveMemoryOnLock()
        }
    }

    fun togglePrivacyMask() {
        val next = !_visibility.value.totalBalanceHidden
        _visibility.value = _visibility.value.copy(totalBalanceHidden = next)
        _privacyMasked.value = next
    }

    fun updateVisibility(transform: (PrivacyVisibilityState) -> PrivacyVisibilityState) {
        val updated = transform(_visibility.value)
        _visibility.value = updated
        _privacyMasked.value = updated.totalBalanceHidden
    }

    fun toggleBanksSubtotalVisibility() = updateVisibility { it.copy(banksSubtotalHidden = !it.banksSubtotalHidden) }
    fun toggleCashSubtotalVisibility() = updateVisibility { it.copy(cashSubtotalHidden = !it.cashSubtotalHidden) }
    fun toggleIncomeSummaryVisibility() = updateVisibility { it.copy(incomeSummaryHidden = !it.incomeSummaryHidden) }
    fun toggleExpenseSummaryVisibility() = updateVisibility { it.copy(expenseSummaryHidden = !it.expenseSummaryHidden) }
    fun toggleSavingsSummaryVisibility() = updateVisibility { it.copy(savingsSummaryHidden = !it.savingsSummaryHidden) }
    fun toggleBudgetsVisibility() = updateVisibility { it.copy(budgetsHidden = !it.budgetsHidden) }
    fun toggleReportsVisibility() = updateVisibility { it.copy(reportsHidden = !it.reportsHidden) }
    fun toggleGoalsVisibility() = updateVisibility { it.copy(goalsHidden = !it.goalsHidden) }
    fun toggleRecurringVisibility() = updateVisibility { it.copy(recurringHidden = !it.recurringHidden) }
    fun toggleFriendsTotalVisibility() = updateVisibility { it.copy(friendsTotalHidden = !it.friendsTotalHidden) }
    fun toggleFriendsLentVisibility() = updateVisibility { it.copy(friendsLentHidden = !it.friendsLentHidden) }
    fun toggleFriendsBorrowedVisibility() = updateVisibility { it.copy(friendsBorrowedHidden = !it.friendsBorrowedHidden) }
    fun toggleMessVisibility() = updateVisibility { it.copy(messHidden = !it.messHidden) }

    suspend fun toggleTransactionAmountVisibility(transactionId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val allTx = storageRepository.getAllTransactions()
            val tx = allTx.find { it.transactionId == transactionId }
                ?: throw IllegalArgumentException("Transaction not found.")
            val updated = tx.copy(
                isAmountHidden = !tx.isAmountHidden,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.upsertTransaction(updated)
            refreshSnapshotLocked()
        }
    }

    suspend fun setAllTransactionsVisibility(type: TransactionType?, hidden: Boolean): Result<Int> = opMutex.withLock {
        runCatching {
            val allTx = storageRepository.getAllTransactions()
            val now = DateTimeUtils.nowUtcIso()
            val byMonth = allTx.groupBy { DateTimeUtils.monthShardKey(it.transactionDate) }
            var changed = 0
            for ((monthKey, list) in byMonth) {
                if (monthKey == null) continue
                var monthChanged = false
                val updatedList = list.map { tx ->
                    if ((type == null || tx.transactionType == type) && tx.isAmountHidden != hidden) {
                        monthChanged = true
                        changed++
                        tx.copy(isAmountHidden = hidden, updatedAt = now)
                    } else tx
                }
                if (monthChanged) {
                    storageRepository.saveTransactionsForMonth(monthKey, updatedList)
                }
            }
            if (changed > 0) refreshSnapshotLocked()
            changed
        }
    }

    suspend fun toggleFriendLoanAmountVisibility(loanId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val loans = storageRepository.getFriendLoans()
            val updated = loans.map {
                if (it.loanId == loanId) it.copy(isAmountHidden = !it.isAmountHidden, updatedAt = DateTimeUtils.nowUtcIso()) else it
            }
            storageRepository.saveFriendLoans(updated)
            refreshSnapshotLocked()
        }
    }

    suspend fun updateDefaultFriendsHidden(hidden: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getSettings()
            val updatedSettings = current.copy(hideFriendsByDefault = hidden, updatedAt = DateTimeUtils.nowUtcIso())
            storageRepository.saveSettings(updatedSettings)
            _settingsOnly.value = updatedSettings
            val now = DateTimeUtils.nowUtcIso()
            val loans = storageRepository.getFriendLoans()
            if (loans.any { it.isAmountHidden != hidden }) {
                storageRepository.saveFriendLoans(loans.map { it.copy(isAmountHidden = hidden, updatedAt = now) })
            }
            _visibility.value = _visibility.value.copy(
                friendsTotalHidden = hidden,
                friendsLentHidden = hidden,
                friendsBorrowedHidden = hidden
            )
            refreshSnapshotLocked(settingsOverride = updatedSettings)
        }
    }

    suspend fun updateDefaultBankAmountsHidden(hidden: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getSettings()
            val allIds = storageRepository.getAccounts().map { it.accountId }
            val updated = current.copy(
                hideBanksByDefault = hidden,
                hiddenAccountIds = if (hidden) allIds else emptyList(),
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveSettings(updated)
            _settingsOnly.value = updated
            _visibility.value = _visibility.value.copy(
                banksSubtotalHidden = hidden,
                cashSubtotalHidden = hidden
            )
            if (_snapshot.value.isLoaded) {
                _snapshot.value = _snapshot.value.copy(settings = updated)
            }
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
    }

    suspend fun updateDefaultTransactionHistoryHidden(
        type: TransactionType,
        hidden: Boolean
    ): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getSettings()
            val updated = when (type) {
                TransactionType.EXPENSE -> current.copy(hideExpenseHistoryByDefault = hidden)
                TransactionType.INCOME -> current.copy(hideIncomeHistoryByDefault = hidden)
                TransactionType.TRANSFER -> current.copy(hideTransferHistoryByDefault = hidden)
            }.copy(updatedAt = DateTimeUtils.nowUtcIso())
            storageRepository.saveSettings(updated)
            _settingsOnly.value = updated
            // Apply to existing transactions of that type as well so the toggle matches immediately.
            val allTx = storageRepository.getAllTransactions()
            val now = DateTimeUtils.nowUtcIso()
            val byMonth = allTx.groupBy { DateTimeUtils.monthShardKey(it.transactionDate) }
            for ((monthKey, list) in byMonth) {
                if (monthKey == null) continue
                var monthChanged = false
                val updatedList = list.map { tx ->
                    if (tx.transactionType == type && tx.isAmountHidden != hidden) {
                        monthChanged = true
                        tx.copy(isAmountHidden = hidden, updatedAt = now)
                    } else tx
                }
                if (monthChanged) {
                    storageRepository.saveTransactionsForMonth(monthKey, updatedList)
                }
            }
            refreshSnapshotLocked(settingsOverride = updated)
        }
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
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
    }

    // --- Authentication ---

    suspend fun getAuthConfig(): AuthConfig = storageRepository.getAuthConfig()

    suspend fun setupPin(pin: CharArray): Result<Unit> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("Sign in before setting up a Quick PIN.")
            val config = authManager.createPinConfig(pin)
            storageRepository.saveAuthConfig(config)
            val registry = storageRepository.getUserRegistry()
            if (registry != null) {
                val updatedRegistry = registry.copy(
                    users = registry.users.map {
                        if (it.userId == session.userId) it.copy(quickPinEnabled = true) else it
                    },
                    updatedAt = DateTimeUtils.nowUtcIso()
                )
                storageRepository.saveUserRegistry(updatedRegistry)
            }
            _activeUser.value = session.copy(quickPinEnabled = true)
            _quickPinEnabled.value = true
            _pinEnabled.value = true
            _isQuickLocked.value = false
            _isLocked.value = false
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
    }

    suspend fun verifyPin(pin: CharArray): PinVerifyResult {
        val config = storageRepository.getAuthConfig()
        val (result, updated) = authManager.verifyPin(pin, config)
        if (updated != config) {
            storageRepository.saveAuthConfig(updated)
        }
        if (result is PinVerifyResult.Success) {
            opMutex.withLock {
                // Load encrypted snapshot BEFORE exposing the Dashboard so UI never flashes/strands unloaded.
                val loadResult = loadSnapshotLocked()
                if (loadResult.isSuccess || _healthReport.value?.hasIssues == true) {
                    _isQuickLocked.value = false
                    _isLocked.value = false
                }
            }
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

    suspend fun disablePin(): Result<Unit> = opMutex.withLock {
        runCatching {
            val session = _activeUser.value ?: error("Not signed in.")
            val updated = authManager.disablePin()
            storageRepository.saveAuthConfig(updated)
            val registry = storageRepository.getUserRegistry()
            if (registry != null) {
                val updatedRegistry = registry.copy(
                    users = registry.users.map {
                        if (it.userId == session.userId) it.copy(quickPinEnabled = false) else it
                    },
                    updatedAt = DateTimeUtils.nowUtcIso()
                )
                storageRepository.saveUserRegistry(updatedRegistry)
            }
            _activeUser.value = session.copy(quickPinEnabled = false)
            _quickPinEnabled.value = false
            _pinEnabled.value = false
            _isQuickLocked.value = false
            _isLocked.value = false
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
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

    private fun normalizeAccountName(name: String): String =
        name.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun accountKindGroup(type: AccountType): String =
        if (type == AccountType.CREDIT_CARD) "CARD" else "BANK"

    private fun validateUniqueAccount(
        existing: List<Account>,
        trimmedName: String,
        type: AccountType,
        bankCode: String?,
        excludeAccountId: String? = null
    ) {
        val normName = normalizeAccountName(trimmedName)
        val nameConflict = existing.find {
            it.accountId != excludeAccountId && normalizeAccountName(it.accountName) == normName
        }
        require(nameConflict == null) {
            "An account named '$trimmedName' already exists. Names must be different."
        }
        if (bankCode != null && bankCode != "cash") {
            val group = accountKindGroup(type)
            val bankConflict = existing.find {
                it.accountId != excludeAccountId &&
                    it.bankCode?.equals(bankCode, ignoreCase = true) == true &&
                    accountKindGroup(it.accountType) == group
            }
            if (bankConflict != null) {
                if (group == "CARD") {
                    throw IllegalArgumentException(
                        "A Credit Card for this bank ('${bankConflict.accountName}') already exists. Please use a different card/bank entry."
                    )
                } else {
                    throw IllegalArgumentException(
                        "'${bankConflict.accountName}' is already added. To add its Credit Card, choose 'Credit Card' as account type with a distinct name."
                    )
                }
            }
        }
    }

    suspend fun createAccount(
        name: String,
        type: AccountType,
        openingBalanceMinorUnits: Long,
        color: Long,
        icon: String,
        bankCode: String? = null,
        autoDepositEnabled: Boolean = false,
        autoMonthlyDepositMinorUnits: Long? = null,
        autoMonthlyDepositDay: Int? = null,
        includeInTotal: Boolean = true
    ): Result<Account> = opMutex.withLock {
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Account / bank name is required." }
            val existing = storageRepository.getAccounts()
            validateUniqueAccount(existing, trimmed, type, bankCode)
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
                lastAutoDepositMonth = null,
                includeInTotal = includeInTotal
            )
            var updatedList = existing + account
            storageRepository.saveAccounts(updatedList)
            var settings = storageRepository.getSettings()
            var settingsChanged = false
            if (settings.defaultAccountId == null) {
                settings = settings.copy(defaultAccountId = account.accountId, updatedAt = now)
                settingsChanged = true
            }
            if (settings.hideBanksByDefault && account.accountId !in settings.hiddenAccountIds) {
                settings = settings.copy(
                    hiddenAccountIds = settings.hiddenAccountIds + account.accountId,
                    updatedAt = now
                )
                settingsChanged = true
            }
            if (settingsChanged) {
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
        autoMonthlyDepositDay: Int? = null,
        includeInTotal: Boolean? = null
    ): Result<Account> = opMutex.withLock {
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Account name is required." }
            val existing = storageRepository.getAccounts()
            val target = existing.find { it.accountId == accountId }
                ?: error("Account not found.")
            validateUniqueAccount(
                existing = existing,
                trimmedName = trimmed,
                type = type,
                bankCode = bankCode ?: target.bankCode,
                excludeAccountId = accountId
            )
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
                includeInTotal = includeInTotal ?: target.includeInTotal,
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
        categoryId: String = "inc_other",
        cashDenominationBreakdown: CashDenominationBreakdown? = null
    ): Result<Transaction> = opMutex.withLock {
        runCatching {
            require(amountMinorUnits > 0L) { "Amount must be greater than zero." }
            val accounts = storageRepository.getAccounts()
            val account = accounts.find { it.accountId == accountId && it.isActive }
                ?: throw IllegalArgumentException("Active account not found.")
            if (cashDenominationBreakdown != null) {
                require(account.accountType == AccountType.CASH) {
                    "Cash denominations can only be recorded for a Cash account."
                }
                require(cashDenominationBreakdown.changeReturned.isEmpty()) {
                    "A cash deposit cannot include change returned."
                }
                require(
                    CashDenominationCalculator.totalMinorUnits(cashDenominationBreakdown.tendered) == amountMinorUnits
                ) {
                    "Cash denomination total must match the amount added."
                }
            }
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
                paymentMethod = if (account.accountType == AccountType.CASH) PaymentMethod.CASH else PaymentMethod.BANK_TRANSFER,
                cashDenominationBreakdown = cashDenominationBreakdown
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
    private suspend fun assertSufficientBalanceLocked(
        account: Account,
        outgoingMinorUnits: Long,
        creditBackMinorUnits: Long = 0L,
        actionLabel: String
    ) {
        if (account.accountType == AccountType.CREDIT_CARD) return
        val live = FinancialCalculator.calculateAccountBalance(
            account = account,
            allTransactions = storageRepository.getAllTransactions(),
            friendLoans = storageRepository.getFriendLoans(),
            messPayments = storageRepository.getMessData().payments
        )
        val available = FinancialCalculator.safeAdd(live, creditBackMinorUnits)
        if (outgoingMinorUnits > available) {
            val currency = storageRepository.getSettings().currency
            val availText = com.moneymanager.app.core.common.MoneyFormatter.format(
                available.coerceAtLeast(0L),
                currency,
                maskBalance = false
            )
            throw IllegalArgumentException(
                "Insufficient balance in ${account.accountName} for $actionLabel. Available: $availText"
            )
        }
    }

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
                ?: throw IllegalArgumentException("Source account not found or deactivated.")
            val dst = accounts.find { it.accountId == destinationAccountId && it.isActive }
                ?: throw IllegalArgumentException("Destination account not found or deactivated.")
            assertSufficientBalanceLocked(src, amountMinorUnits, actionLabel = "this transfer")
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

    /**
     * Counts all transactions, loans/repayments, and recurring rules referencing [accountId].
     */
    fun countLinkedRecordsForAccount(accountId: String): Int {
        val snap = _snapshot.value
        val txCount = snap.transactions.count {
            it.accountId == accountId || it.destinationAccountId == accountId
        }
        val loanCount = snap.friendLoans.count { loan ->
            loan.accountId == accountId || loan.payments.any { it.accountId == accountId }
        }
        val recCount = snap.recurringTransactions.count {
            it.accountId == accountId || it.destinationAccountId == accountId
        }
        return txCount + loanCount + recCount
    }

    /**
     * Resets an account's opening / added money amount to zero (0) without deleting history.
     */
    suspend fun resetAccountOpeningBalance(accountId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val existing = storageRepository.getAccounts()
            if (existing.none { it.accountId == accountId }) error("Account not found.")
            val updated = existing.map {
                if (it.accountId == accountId) {
                    it.copy(openingBalanceMinorUnits = 0L, updatedAt = DateTimeUtils.nowUtcIso())
                } else it
            }
            storageRepository.saveAccounts(updated)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
        }
    }

    /**
     * Safely deletes an unreferenced bank/cash/credit card account and cleans up settings references.
     * Blocks deletion when linked transactions, loans, or recurring rules exist so balances stay exact.
     */
    suspend fun deleteAccount(accountId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val existing = storageRepository.getAccounts()
            val target = existing.find { it.accountId == accountId }
                ?: error("Account not found.")
            val allTx = storageRepository.getAllTransactions()
            val txCount = allTx.count {
                it.accountId == accountId || it.destinationAccountId == accountId
            }
            val loans = storageRepository.getFriendLoans()
            val loanCount = loans.count { loan ->
                loan.accountId == accountId || loan.payments.any { it.accountId == accountId }
            }
            val rec = storageRepository.getRecurringTransactions()
            val recCount = rec.count {
                it.accountId == accountId || it.destinationAccountId == accountId
            }
            val totalLinked = txCount + loanCount + recCount
            if (totalLinked > 0) {
                throw IllegalStateException(
                    "'${target.accountName}' has $totalLinked linked record(s). Deactivate it to keep history accurate, or reset its added money to ₹0."
                )
            }
            val remaining = existing.filterNot { it.accountId == accountId }
            storageRepository.saveAccounts(remaining)

            val settings = storageRepository.getSettings()
            val newHidden = settings.hiddenAccountIds.filterNot { it == accountId }
            val newDefault = if (settings.defaultAccountId == accountId) remaining.firstOrNull { it.isActive }?.accountId else settings.defaultAccountId
            if (newHidden.size != settings.hiddenAccountIds.size || newDefault != settings.defaultAccountId) {
                val updatedSettings = settings.copy(
                    hiddenAccountIds = newHidden,
                    defaultAccountId = newDefault,
                    updatedAt = DateTimeUtils.nowUtcIso()
                )
                storageRepository.saveSettings(updatedSettings)
                _settingsOnly.value = updatedSettings
                refreshSnapshotLocked(settingsOverride = updatedSettings)
            } else {
                refreshSnapshotLocked()
            }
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
        cashDenominationBreakdown: CashDenominationBreakdown? = null,
        recurringSourceId: String? = null,
        recurringOccurrenceDate: String? = null,
        isRefundOrReversal: Boolean = false,
        reversalOfTransactionId: String? = null,
        isAmountHidden: Boolean? = null,
        allowRapidDuplicate: Boolean = false
    ): Result<Transaction> = opMutex.withLock {
        runCatching {
            if (cashDenominationBreakdown != null) {
                require(paymentMethod == PaymentMethod.CASH) {
                    "Cash denominations require the Cash payment method."
                }
                require(
                    CashDenominationCalculator.transactionAmountMinorUnits(type, cashDenominationBreakdown) == amountMinorUnits
                ) {
                    "Cash denomination total must match the transaction amount."
                }
            }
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
            val settings = storageRepository.getSettings()
            val existingTx = existingId?.let { id -> allTx.find { it.transactionId == id } }
            if (type == TransactionType.EXPENSE || type == TransactionType.TRANSFER) {
                val srcAcc = accounts.find { it.accountId == accountId }
                if (srcAcc != null) {
                    val creditBack = if (
                        existingTx != null &&
                        existingTx.accountId == accountId &&
                        (existingTx.transactionType == TransactionType.EXPENSE || existingTx.transactionType == TransactionType.TRANSFER)
                    ) existingTx.amountMinorUnits else 0L
                    assertSufficientBalanceLocked(
                        account = srcAcc,
                        outgoingMinorUnits = amountMinorUnits,
                        creditBackMinorUnits = creditBack,
                        actionLabel = if (type == TransactionType.TRANSFER) "this transfer" else "this expense"
                    )
                }
            }
            val previousMonthKey = existingTx?.let { DateTimeUtils.monthShardKey(it.transactionDate) }
            val defaultHiddenForType = when (type) {
                TransactionType.EXPENSE -> settings.hideExpenseHistoryByDefault
                TransactionType.INCOME -> settings.hideIncomeHistoryByDefault
                TransactionType.TRANSFER -> settings.hideTransferHistoryByDefault
            }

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
                cashDenominationBreakdown = cashDenominationBreakdown,
                recurringSourceId = recurringSourceId ?: existingTx?.recurringSourceId,
                recurringOccurrenceDate = recurringOccurrenceDate ?: existingTx?.recurringOccurrenceDate,
                isRefundOrReversal = isRefundOrReversal,
                reversalOfTransactionId = reversalOfTransactionId ?: existingTx?.reversalOfTransactionId,
                isAmountHidden = isAmountHidden ?: existingTx?.isAmountHidden ?: defaultHiddenForType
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
        if (!scoped.encryptionManager.hasKey() || !_isAuthenticated.value || _isQuickLocked.value) return@withLock 0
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
            if (updated.dailyExpenseReminderEnabled != current.dailyExpenseReminderEnabled ||
                updated.dailyExpenseReminderTime != current.dailyExpenseReminderTime
            ) {
                runCatching {
                    val existingDaily = storageRepository.getDailyExpenseReminderConfig()
                    storageRepository.saveDailyExpenseReminderConfig(
                        existingDaily.copy(
                            enabled = updated.dailyExpenseReminderEnabled,
                            notifyTime = updated.dailyExpenseReminderTime,
                            lastNotifiedDate = if (updated.dailyExpenseReminderTime != current.dailyExpenseReminderTime) null else existingDaily.lastNotifiedDate,
                            updatedAt = updated.updatedAt
                        )
                    )
                }
            }
            _settingsOnly.value = updated
            // Keep live section visibility synced immediately when a default changes in Settings.
            val prevVis = _visibility.value
            _visibility.value = prevVis.copy(
                totalBalanceHidden = if (updated.hideBalanceOnLaunch != current.hideBalanceOnLaunch) updated.hideBalanceOnLaunch else prevVis.totalBalanceHidden,
                incomeSummaryHidden = if (updated.hideIncomeByDefault != current.hideIncomeByDefault) updated.hideIncomeByDefault else prevVis.incomeSummaryHidden,
                expenseSummaryHidden = if (updated.hideExpenseByDefault != current.hideExpenseByDefault) updated.hideExpenseByDefault else prevVis.expenseSummaryHidden,
                savingsSummaryHidden = if (updated.hideSavingsByDefault != current.hideSavingsByDefault) updated.hideSavingsByDefault else prevVis.savingsSummaryHidden,
                budgetsHidden = if (updated.hideBudgetsByDefault != current.hideBudgetsByDefault) updated.hideBudgetsByDefault else prevVis.budgetsHidden,
                reportsHidden = if (updated.hideReportsByDefault != current.hideReportsByDefault) updated.hideReportsByDefault else prevVis.reportsHidden,
                goalsHidden = if (updated.hideGoalsByDefault != current.hideGoalsByDefault) updated.hideGoalsByDefault else prevVis.goalsHidden,
                recurringHidden = if (updated.hideRecurringByDefault != current.hideRecurringByDefault) updated.hideRecurringByDefault else prevVis.recurringHidden,
                friendsTotalHidden = if (updated.hideFriendsByDefault != current.hideFriendsByDefault) updated.hideFriendsByDefault else prevVis.friendsTotalHidden,
                friendsLentHidden = if (updated.hideFriendsByDefault != current.hideFriendsByDefault) updated.hideFriendsByDefault else prevVis.friendsLentHidden,
                friendsBorrowedHidden = if (updated.hideFriendsByDefault != current.hideFriendsByDefault) updated.hideFriendsByDefault else prevVis.friendsBorrowedHidden,
                messHidden = if (updated.hideMessByDefault != current.hideMessByDefault) updated.hideMessByDefault else prevVis.messHidden
            )
            _privacyMasked.value = _visibility.value.totalBalanceHidden
            if (_snapshot.value.isLoaded) {
                _snapshot.value = _snapshot.value.copy(settings = updated)
                _autoBackupVersion.value = _autoBackupVersion.value + 1L
            }
            updated
        }
    }

    // --- Local Notification Payment Reminders (100% offline, encrypted) ---

    suspend fun savePaymentReminder(
        existingId: String? = null,
        title: String,
        amountMinorUnits: Long?,
        dueDate: String,
        notifyTime: String = "09:00",
        notifyTimes: List<String> = listOf(notifyTime),
        note: String? = null,
        linkedType: String = "CUSTOM",
        linkedId: String? = null
    ): Result<PaymentReminder> = opMutex.withLock {
        runCatching {
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty()) { "Enter a reminder title." }
            require(DateTimeUtils.parseLocalDate(dueDate) != null) { "Pick a valid reminder date." }
            val normalizedSlots = notifyTimes
                .mapNotNull { com.moneymanager.app.core.data.PaymentReminderWorker.normalizeHHmm(it) }
                .distinct()
                .sorted()
                .take(6)
                .ifEmpty {
                    listOf(com.moneymanager.app.core.data.PaymentReminderWorker.normalizeHHmm(notifyTime) ?: "09:00")
                }
            if (linkedType == "CUSTOM") {
                val futureErr = com.moneymanager.app.core.data.PaymentReminderWorker.validateFutureDateTime(
                    dueDateIso = dueDate,
                    notifyTimes = normalizedSlots
                )
                require(futureErr == null) { futureErr ?: "Pick a future date and time." }
            }
            val now = DateTimeUtils.nowUtcIso()
            val uid = _activeUser.value?.userId.orEmpty()
            val current = storageRepository.getVaultPaymentReminders()
            val old = existingId?.let { id -> current.find { it.reminderId == id } }
                ?: linkedId?.let { lid -> current.find { it.linkedId == lid && it.linkedType == linkedType } }
            val reminder = PaymentReminder(
                reminderId = old?.reminderId ?: "rem_${UUID.randomUUID()}",
                userId = uid,
                title = cleanTitle,
                amountMinorUnits = amountMinorUnits?.takeIf { it > 0L },
                dueDate = dueDate,
                notifyTime = normalizedSlots.first(),
                notifyTimes = normalizedSlots,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                linkedType = linkedType,
                linkedId = linkedId,
                isDone = false,
                notifiedDate = if (old?.dueDate == dueDate && old.notifyTimes == normalizedSlots) old.notifiedDate else null,
                notifiedSlotKeys = if (old?.dueDate == dueDate) old.notifiedSlotKeys.filter { key ->
                    normalizedSlots.any { slot -> key == "${dueDate}_$slot" }
                } else emptyList(),
                createdAt = old?.createdAt ?: now,
                updatedAt = now
            )
            val updated = if (old != null) {
                current.map { if (it.reminderId == old.reminderId) reminder else it }
            } else {
                current + reminder
            }.sortedBy { it.dueDate }
            storageRepository.saveVaultPaymentReminders(updated)
            _paymentReminders.value = updated
            if (uid.isNotEmpty()) {
                storageRepository.syncPaymentRemindersQueueForUser(uid, updated)
            }
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
            reminder
        }
    }

    suspend fun setPaymentReminderDone(reminderId: String, done: Boolean): Result<PaymentReminder> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getVaultPaymentReminders()
            val target = current.find { it.reminderId == reminderId } ?: error("Reminder not found.")
            val next = target.copy(isDone = done, updatedAt = DateTimeUtils.nowUtcIso())
            val updated = current.map { if (it.reminderId == reminderId) next else it }
            storageRepository.saveVaultPaymentReminders(updated)
            _paymentReminders.value = updated
            _activeUser.value?.userId?.let { uid ->
                storageRepository.syncPaymentRemindersQueueForUser(uid, updated)
            }
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
            next
        }
    }

    suspend fun deletePaymentReminder(reminderId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getVaultPaymentReminders()
            val updated = current.filterNot { it.reminderId == reminderId }
            storageRepository.saveVaultPaymentReminders(updated)
            _paymentReminders.value = updated
            _activeUser.value?.userId?.let { uid ->
                storageRepository.syncPaymentRemindersQueueForUser(uid, updated)
            }
            _autoBackupVersion.value = _autoBackupVersion.value + 1L
        }
    }

    // --- Encrypted Auto-Backup Folder Settings (100% offline SAF) ---

    suspend fun enableAutoBackup(
        folderTreeUri: String,
        folderDisplayName: String,
        backupPassword: String,
        fileName: String = "money_manager_auto_backup.mmbak"
    ): Result<AutoBackupConfig> = opMutex.withLock {
        runCatching {
            require(folderTreeUri.isNotBlank()) { "Select a backup folder first." }
            saveAutoBackupConfigLocked(
                useDownloadsMediaStore = false,
                folderTreeUri = folderTreeUri,
                folderDisplayName = folderDisplayName.ifBlank { "Selected Backup Folder" },
                backupPassword = backupPassword,
                fileName = fileName
            )
        }
    }

    suspend fun enableDownloadsAutoBackup(
        backupPassword: String,
        fileName: String = com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME
    ): Result<AutoBackupConfig> = opMutex.withLock {
        runCatching {
            saveAutoBackupConfigLocked(
                useDownloadsMediaStore = true,
                folderTreeUri = "",
                folderDisplayName = com.moneymanager.app.core.device.SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                backupPassword = backupPassword,
                fileName = fileName
            )
        }
    }

    private suspend fun saveAutoBackupConfigLocked(
        useDownloadsMediaStore: Boolean,
        folderTreeUri: String,
        folderDisplayName: String,
        backupPassword: String,
        fileName: String
    ): AutoBackupConfig {
        require(backupPassword.length >= 8) { "Backup password must be at least 8 characters." }
        val current = storageRepository.getAutoBackupConfig()
        val updated = current.copy(
            enabled = true,
            useDownloadsMediaStore = useDownloadsMediaStore,
            folderTreeUri = folderTreeUri,
            folderDisplayName = folderDisplayName,
            fileName = com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME,
            backupPassword = backupPassword,
            lastBackupError = null,
            dismissedRestorePrompt = true,
            dismissedAutoBackupPrompt = true,
            updatedAt = DateTimeUtils.nowUtcIso()
        )
        storageRepository.saveAutoBackupConfig(updated)
        _autoBackupConfig.value = updated
        return updated
    }

    suspend fun updateAutoBackupMediaStoreUri(uriString: String) = opMutex.withLock {
        runCatching {
            if (!storageRepository.isVaultAttached()) return@runCatching
            val current = storageRepository.getAutoBackupConfig()
            if (current.mediaStoreFileUri == uriString) return@runCatching
            val updated = current.copy(
                mediaStoreFileUri = uriString,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveAutoBackupConfig(updated)
            _autoBackupConfig.value = updated
        }
    }

    suspend fun dismissAutoBackupSetupPrompt() = opMutex.withLock {
        runCatching {
            if (!storageRepository.isVaultAttached()) return@runCatching
            val current = storageRepository.getAutoBackupConfig()
            if (current.dismissedAutoBackupPrompt) return@runCatching
            val updated = current.copy(
                dismissedAutoBackupPrompt = true,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveAutoBackupConfig(updated)
            _autoBackupConfig.value = updated
        }
    }

    suspend fun disableAutoBackup(): Result<Unit> = opMutex.withLock {
        runCatching {
            val current = storageRepository.getAutoBackupConfig()
            val updated = current.copy(
                enabled = false,
                backupPassword = "",
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveAutoBackupConfig(updated)
            _autoBackupConfig.value = updated
        }
    }

    suspend fun markAutoBackupResult(txCount: Int, errorMessage: String?) = opMutex.withLock {
        runCatching {
            if (!storageRepository.isVaultAttached()) return@runCatching
            val current = storageRepository.getAutoBackupConfig()
            val updated = current.copy(
                lastBackupAt = if (errorMessage == null) DateTimeUtils.nowUtcIso() else current.lastBackupAt,
                lastBackupTxCount = if (errorMessage == null) txCount else current.lastBackupTxCount,
                lastBackupError = errorMessage,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveAutoBackupConfig(updated)
            _autoBackupConfig.value = updated
        }
    }

    suspend fun dismissRestorePrompt() = opMutex.withLock {
        runCatching {
            if (!storageRepository.isVaultAttached()) return@runCatching
            val current = storageRepository.getAutoBackupConfig()
            val updated = current.copy(
                dismissedRestorePrompt = true,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
            storageRepository.saveAutoBackupConfig(updated)
            _autoBackupConfig.value = updated
        }
    }

    private fun perUserAutoBackupFileName(@Suppress("UNUSED_PARAMETER") userId: String): String =
        com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME

    private suspend fun autoEnableBackupOnAuthLocked(userId: String, password: CharArray) {
        if (password.size < BackupManager.MIN_PASSWORD_LENGTH) return
        val existingCfg = runCatching { storageRepository.getAutoBackupConfig() }.getOrDefault(AutoBackupConfig())
        // Migrate any existing install from old mm_auto_*.mmbak to the single lifetime backup file
        if (existingCfg.enabled) {
            if (existingCfg.fileName != com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME) {
                val migrated = existingCfg.copy(
                    fileName = com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME,
                    folderDisplayName = if (existingCfg.folderTreeUri.isBlank()) {
                        com.moneymanager.app.core.device.SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH
                    } else existingCfg.folderDisplayName,
                    updatedAt = DateTimeUtils.nowUtcIso()
                )
                storageRepository.saveAutoBackupConfig(migrated)
                _autoBackupConfig.value = migrated
            }
            return
        }
        // Respect users who explicitly turned auto-backup off.
        if (existingCfg.dismissedAutoBackupPrompt) return
        val savedFolder = runCatching { storageRepository.getRestoreFolder() }.getOrNull()
        val fileName = perUserAutoBackupFileName(userId)
        val pwdString = String(password)
        if (savedFolder != null) {
            saveAutoBackupConfigLocked(
                useDownloadsMediaStore = false,
                folderTreeUri = savedFolder.first,
                folderDisplayName = savedFolder.second,
                backupPassword = pwdString,
                fileName = fileName
            )
        } else {
            saveAutoBackupConfigLocked(
                useDownloadsMediaStore = true,
                folderTreeUri = "",
                folderDisplayName = com.moneymanager.app.core.device.SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                backupPassword = pwdString,
                fileName = fileName
            )
        }
    }

    suspend fun saveRestoreFolder(treeUri: String, displayName: String) = opMutex.withLock {
        runCatching { storageRepository.saveRestoreFolder(treeUri, displayName) }
    }

    suspend fun getRestoreFolder(): Pair<String, String>? =
        runCatching { storageRepository.getRestoreFolder() }.getOrNull()

    suspend fun hasLocalAccountForPhone(rawPhone: String): Boolean {
        val registry = runCatching { storageRepository.getUserRegistry() }.getOrNull() ?: return false
        return registry.users.any {
            accountVaultManager.matchesPhoneHash(rawPhone, registry.registrySaltBase64, it.phoneHashBase64)
        }
    }

    suspend fun isLocalUserRegistryEmpty(): Boolean =
        runCatching { storageRepository.getUserRegistry()?.users.isNullOrEmpty() }.getOrDefault(true)

    // --- Backup & Restore ---

    suspend fun exportEncryptedBackup(password: CharArray, appVersion: String): Pair<String, com.moneymanager.app.core.model.BackupMetadata> {
        val profile = runCatching {
            val session = _activeUser.value ?: return@runCatching null
            val registry = storageRepository.getUserRegistry() ?: return@runCatching null
            val record = registry.users.find { it.userId == session.userId } ?: return@runCatching null
            PortableAccountProfile(
                userId = record.userId,
                displayName = record.displayName,
                phoneHashBase64 = record.phoneHashBase64,
                registrySaltBase64 = registry.registrySaltBase64,
                maskedPhone = record.maskedPhone,
                biometricEnabled = record.biometricEnabled,
                createdAt = record.createdAt
            )
        }.getOrNull()
        return backupManager.createEncryptedBackupJson(
            password = password,
            appVersion = appVersion,
            accountProfile = profile
        )
    }

    /**
     * Reinstall recovery flow: decrypts a `.mmbak` file with the user's password, verifies the
     * mobile number matches the encrypted [PortableAccountProfile] (when present), registers or
     * reuses the local account, restores every encrypted collection (accounts, transactions,
     * budgets, goals, recurring, loans, multi-group collections, reminders, settings),
     * re-enables auto-backup into the same folder, and signs the user straight into Dashboard.
     */
    suspend fun restoreAndLoginFromBackupEnvelope(
        envelopeJson: String,
        rawPhone: String,
        password: CharArray,
        sourceFolderTreeUri: String? = null,
        sourceFolderDisplayName: String? = null
    ): Result<ActiveUserSession> = opMutex.withLock {
        runCatching {
            val normalizedPhone = accountVaultManager.normalizePhoneNumber(rawPhone)
                ?: throw IllegalArgumentException("Enter a valid mobile number (10–15 digits).")
            val preview = backupManager.decryptAndVerifyBackup(envelopeJson, password)
            val profile = preview.payload.accountProfile
            if (profile != null) {
                val matches = accountVaultManager.matchesPhoneHash(
                    rawPhone = normalizedPhone,
                    registrySaltBase64 = profile.registrySaltBase64,
                    expectedPhoneHashBase64 = profile.phoneHashBase64
                )
                require(matches) { "This backup belongs to a different mobile number." }
            }

            val registry = storageRepository.getUserRegistry() ?: accountVaultManager.createEmptyRegistry()
            val existingRecord = registry.users.find {
                accountVaultManager.matchesPhoneHash(normalizedPhone, registry.registrySaltBase64, it.phoneHashBase64)
            }

            val (updatedRegistry, record, dekBytes) = if (existingRecord == null) {
                accountVaultManager.registerUser(
                    registry = registry,
                    displayName = profile?.displayName?.ifBlank { "Restored Account" } ?: "Restored Account",
                    rawPhone = normalizedPhone,
                    password = password
                )
            } else {
                when (val authRes = accountVaultManager.authenticateUser(registry, normalizedPhone, password)) {
                    is VaultAuthResult.Success -> Triple(authRes.updatedRegistry, authRes.record, authRes.dekBytes)
                    is VaultAuthResult.InvalidCredentials -> throw IllegalArgumentException(authRes.message)
                    is VaultAuthResult.LockedOut -> throw IllegalStateException("Locked. Try again in ${authRes.remainingSeconds}s.")
                }
            }

            try {
                storageRepository.saveUserRegistry(updatedRegistry)
                attachAuthenticatedSessionLocked(record, dekBytes)
                backupManager.restoreFromVerifiedPayload(preview.payload, recreateKeyIfLost = false)
                if (!sourceFolderTreeUri.isNullOrBlank()) {
                    storageRepository.saveRestoreFolder(
                        sourceFolderTreeUri,
                        sourceFolderDisplayName.orEmpty().ifBlank { "MoneyManagerBackups" }
                    )
                }
                if (password.size >= BackupManager.MIN_PASSWORD_LENGTH) {
                    val fileName = perUserAutoBackupFileName(record.userId)
                    saveAutoBackupConfigLocked(
                        useDownloadsMediaStore = sourceFolderTreeUri.isNullOrBlank(),
                        folderTreeUri = sourceFolderTreeUri.orEmpty(),
                        folderDisplayName = if (!sourceFolderTreeUri.isNullOrBlank()) {
                            sourceFolderDisplayName.orEmpty().ifBlank { com.moneymanager.app.core.device.SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_SUBDIR }
                        } else com.moneymanager.app.core.device.SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                        backupPassword = String(password),
                        fileName = fileName
                    )
                }
                _healthReport.value = recoveryManager.runHealthCheck()
                loadSnapshotLocked().getOrThrow()
                _activeUser.value ?: error("Session initialization failed.")
            } finally {
                dekBytes.fill(0)
            }
        }
    }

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
                runCatching { storageRepository.removeSmsSchedulesForUser(activeSession.userId) }
                runCatching { storageRepository.removeMessSmsQueueForUser(activeSession.userId) }
                storageRepository.clearAllDataForAuthenticatedReset()
                val registry = storageRepository.getUserRegistry()
                if (registry != null) {
                    storageRepository.saveUserRegistry(
                        registry.copy(
                            users = registry.users.map {
                                if (it.userId == activeSession.userId) it.copy(quickPinEnabled = false) else it
                            },
                            updatedAt = DateTimeUtils.nowUtcIso()
                        )
                    )
                }
                _activeUser.value = activeSession.copy(quickPinEnabled = false)
                _quickPinEnabled.value = false
                _pinEnabled.value = false
                _isQuickLocked.value = false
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

    // --- Friends: Lent & Borrow + SIM SMS Reminders ---

    suspend fun createFriendLoan(
        loanType: FriendLoanType,
        friendName: String,
        rawPhoneNumber: String,
        isFromContacts: Boolean,
        amountMinorUnits: Long,
        accountId: String,
        loanDate: String,
        notes: String?,
        autoSmsEnabled: Boolean,
        reminderAfterDays: Int,
        customSmsMessage: String?,
        sendSmsNow: Boolean,
        autoSmsTimes: List<String> = listOf("09:00"),
        isPaidDirectlyForBorrower: Boolean = false,
        dueDate: String? = null
    ): Result<FriendLoan> = opMutex.withLock {
        runCatching {
            val cleanName = friendName.trim()
            require(cleanName.isNotEmpty()) { "Enter friend / person name." }
            require(amountMinorUnits > 0L) { "Amount must be greater than zero." }
            val normalizedPhone = FriendLoanSmsFormatter.normalizePhoneNumber(rawPhoneNumber)
            if (normalizedPhone.isNotEmpty()) {
                require(FriendLoanSmsFormatter.isValidPhoneNumber(normalizedPhone)) {
                    "Enter a valid phone number (7-15 digits) or leave blank."
                }
            }
            val effectiveAutoSms = autoSmsEnabled && normalizedPhone.isNotEmpty()
            val effectiveSendNow = sendSmsNow && normalizedPhone.isNotEmpty()
            val recordOnly = isPaidDirectlyForBorrower
            val account = if (recordOnly && accountId.isBlank()) {
                null
            } else if (recordOnly) {
                storageRepository.getAccounts().find { it.accountId == accountId && it.isActive }
            } else {
                storageRepository.getAccounts().find { it.accountId == accountId && it.isActive }
                    ?: error("Select an active bank or cash account.")
            }
            if (loanType == FriendLoanType.LENT && !recordOnly) {
                assertSufficientBalanceLocked(account ?: error("Select an active bank or cash account."), amountMinorUnits, actionLabel = "this lent entry")
            }
            require(DateTimeUtils.parseLocalDate(loanDate) != null) { "Select a valid date." }
            val cleanDueDate = dueDate?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanDueDate != null) {
                require(DateTimeUtils.parseLocalDate(cleanDueDate) != null) { "Select a valid due date." }
            }
            val cleanNote = notes?.trim()?.takeIf { it.isNotEmpty() }
            val clampedDays = reminderAfterDays.coerceIn(1, 365)
            val reminderDate = FriendLoanSmsFormatter.computeReminderDate(loanDate, clampedDays)
            val cleanTimes = normalizeSmsTimes(autoSmsTimes)
            val now = DateTimeUtils.nowUtcIso()
            val settings = storageRepository.getSettings()
            val existingLoans = storageRepository.getFriendLoans()
            val matchedExisting = FriendLoanSmsFormatter.findMatchingActiveLoan(
                loans = existingLoans,
                loanType = loanType,
                rawPhoneNumber = normalizedPhone
            )

            val newEntry = FriendLoanEntry(
                entryId = "lent_${UUID.randomUUID()}",
                amountMinorUnits = amountMinorUnits,
                accountId = if (recordOnly) "" else account?.accountId.orEmpty(),
                entryDate = loanDate,
                note = cleanNote,
                excludedFromBank = recordOnly,
                createdAt = now
            )

            var loan: FriendLoan
            val updatedList: List<FriendLoan>
            var forceRearmSchedule = false

            if (matchedExisting != null) {
                val prevTotal = matchedExisting.amountMinorUnits
                val baseEntries = FriendLoanSmsFormatter.effectiveEntries(matchedExisting)
                val mergedEntries = baseEntries + newEntry
                val mergedTotal = mergedEntries.fold(0L) { acc, e ->
                    FinancialCalculator.safeAdd(acc, e.amountMinorUnits)
                }
                val mergedAllExcluded = mergedEntries.all { it.excludedFromBank }
                val mergedAccountId = if (!recordOnly && account != null) {
                    account.accountId
                } else {
                    matchedExisting.accountId
                }
                val enableAuto = (effectiveAutoSms || matchedExisting.autoSmsEnabled) && normalizedPhone.isNotEmpty()
                val nextReminderDate = if (effectiveAutoSms) reminderDate else (matchedExisting.reminderDate ?: reminderDate)
                val nextTimes = if (effectiveAutoSms) cleanTimes else matchedExisting.autoSmsTimes
                forceRearmSchedule = enableAuto
                val mergedNote = listOfNotNull(
                    matchedExisting.notes?.takeIf { it.isNotBlank() },
                    cleanNote
                ).distinct().joinToString(" · ").takeIf { it.isNotBlank() }

                loan = matchedExisting.copy(
                    friendName = cleanName,
                    phoneNumber = normalizedPhone,
                    isFromContacts = isFromContacts || matchedExisting.isFromContacts,
                    amountMinorUnits = mergedTotal,
                    accountId = mergedAccountId,
                    dueDate = cleanDueDate ?: matchedExisting.dueDate,
                    notes = mergedNote,
                    autoSmsEnabled = enableAuto,
                    reminderAfterDays = if (effectiveAutoSms) clampedDays else matchedExisting.reminderAfterDays,
                    reminderDate = if (enableAuto) nextReminderDate else null,
                    autoSmsTimes = nextTimes,
                    sentSlotKeys = if (forceRearmSchedule) emptyList() else matchedExisting.sentSlotKeys,
                    customSmsMessage = customSmsMessage?.trim()?.takeIf { it.isNotEmpty() } ?: matchedExisting.customSmsMessage,
                    isPaidDirectlyForBorrower = mergedAllExcluded,
                    smsStatus = if (enableAuto) SmsDeliveryStatus.SCHEDULED else matchedExisting.smsStatus,
                    entries = mergedEntries,
                    updatedAt = now
                )
                if (effectiveSendNow) {
                    val msg = customSmsMessage?.trim()?.takeIf { it.isNotEmpty() }
                        ?: FriendLoanSmsFormatter.buildAdditionUpdateMessage(
                            loan = loan,
                            previousTotalMinorUnits = prevTotal,
                            addedAmountMinorUnits = amountMinorUnits,
                            addedDateIso = loanDate,
                            addedNote = cleanNote,
                            currency = settings.currency,
                            dateFormat = settings.dateFormat
                        )
                    loan = applySmsDispatchResult(loan, smsSender.sendSms(normalizedPhone, msg), isAuto = false)
                }
                updatedList = existingLoans.map { if (it.loanId == matchedExisting.loanId) loan else it }
            } else {
                val loanId = "loan_${UUID.randomUUID()}"
                loan = FriendLoan(
                    loanId = loanId,
                    loanType = loanType,
                    friendName = cleanName,
                    phoneNumber = normalizedPhone,
                    isFromContacts = isFromContacts,
                    amountMinorUnits = amountMinorUnits,
                    accountId = if (recordOnly) "" else account?.accountId.orEmpty(),
                    loanDate = loanDate,
                    dueDate = cleanDueDate,
                    notes = cleanNote,
                    autoSmsEnabled = effectiveAutoSms,
                    reminderAfterDays = clampedDays,
                    reminderDate = if (effectiveAutoSms) reminderDate else null,
                    autoSmsTimes = cleanTimes,
                    customSmsMessage = customSmsMessage?.trim()?.takeIf { it.isNotEmpty() },
                    isPaidDirectlyForBorrower = recordOnly,
                    smsStatus = if (effectiveAutoSms) SmsDeliveryStatus.SCHEDULED else SmsDeliveryStatus.NOT_SENT,
                    isAmountHidden = settings.hideFriendsByDefault,
                    entries = listOf(newEntry),
                    createdAt = now,
                    updatedAt = now
                )
                if (effectiveSendNow) {
                    val msg = FriendLoanSmsFormatter.resolveSmsMessage(loan, settings.currency, settings.dateFormat)
                    loan = applySmsDispatchResult(loan, smsSender.sendSms(normalizedPhone, msg), isAuto = false)
                }
                updatedList = listOf(loan) + existingLoans
            }

            storageRepository.saveFriendLoans(updatedList)
            syncSmsScheduleEntryLocked(loan, settings, forceRearm = forceRearmSchedule)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            loan
        }
    }

    suspend fun updateFriendLoan(
        loanId: String,
        loanType: FriendLoanType,
        friendName: String,
        rawPhoneNumber: String,
        isFromContacts: Boolean,
        amountMinorUnits: Long,
        accountId: String,
        loanDate: String,
        notes: String?,
        autoSmsEnabled: Boolean,
        reminderAfterDays: Int,
        customSmsMessage: String?,
        autoSmsTimes: List<String> = listOf("09:00"),
        isPaidDirectlyForBorrower: Boolean? = null,
        dueDate: String? = null
    ): Result<FriendLoan> = opMutex.withLock {
        runCatching {
            val cleanName = friendName.trim()
            require(cleanName.isNotEmpty()) { "Enter friend / person name." }
            require(amountMinorUnits > 0L) { "Amount must be greater than zero." }
            val normalizedPhone = FriendLoanSmsFormatter.normalizePhoneNumber(rawPhoneNumber)
            if (normalizedPhone.isNotEmpty()) {
                require(FriendLoanSmsFormatter.isValidPhoneNumber(normalizedPhone)) {
                    "Enter a valid phone number (7–15 digits) or leave blank."
                }
            }
            require(DateTimeUtils.parseLocalDate(loanDate) != null) { "Select a valid date." }
            val cleanDueDate = dueDate?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanDueDate != null) {
                require(DateTimeUtils.parseLocalDate(cleanDueDate) != null) { "Select a valid due date." }
            }
            val existingList = storageRepository.getFriendLoans()
            val idx = existingList.indexOfFirst { it.loanId == loanId }
            require(idx >= 0) { "Record not found." }
            val old = existingList[idx]
            val effectivePaidDirectly = isPaidDirectlyForBorrower ?: old.isPaidDirectlyForBorrower
            val targetAcc = if (effectivePaidDirectly && accountId.isBlank()) {
                null
            } else if (effectivePaidDirectly) {
                storageRepository.getAccounts().find { it.accountId == accountId && it.isActive }
            } else {
                storageRepository.getAccounts().find { it.accountId == accountId && it.isActive }
                    ?: error("Select an active bank or cash account.")
            }
            if (loanType == FriendLoanType.LENT && !effectivePaidDirectly) {
                val acc = targetAcc ?: error("Select an active bank or cash account.")
                val creditBack = if (old.loanType == FriendLoanType.LENT) {
                    if (old.entries.isNotEmpty()) {
                        old.entries
                            .filter { !it.excludedFromBank && it.accountId == acc.accountId }
                            .fold(0L) { sum, e -> FinancialCalculator.safeAdd(sum, e.amountMinorUnits) }
                    } else if (!old.isPaidDirectlyForBorrower && old.accountId == acc.accountId) {
                        old.amountMinorUnits
                    } else 0L
                } else 0L
                assertSufficientBalanceLocked(acc, amountMinorUnits, creditBack, actionLabel = "this lent entry")
            }
            val clampedDays = reminderAfterDays.coerceIn(1, 365)
            val reminderDate = FriendLoanSmsFormatter.computeReminderDate(loanDate, clampedDays)
            val cleanTimes = normalizeSmsTimes(autoSmsTimes)
            val cleanNote = notes?.trim()?.takeIf { it.isNotEmpty() }
            val now = DateTimeUtils.nowUtcIso()
            val paid = FriendLoanSmsFormatter.paidAmountMinorUnits(old)
            val settled = paid >= amountMinorUnits
            val enableAuto = autoSmsEnabled && !settled && normalizedPhone.isNotEmpty()
            val resetSchedule = enableAuto && (
                old.reminderDate != reminderDate ||
                    old.autoSmsTimes != cleanTimes ||
                    old.phoneNumber != normalizedPhone ||
                    old.customSmsMessage != customSmsMessage?.trim()?.takeIf { it.isNotEmpty() } ||
                    !old.autoSmsEnabled
                )
            val updatedEntries = if (old.entries.size <= 1) {
                val first = old.entries.firstOrNull()
                listOf(
                    FriendLoanEntry(
                        entryId = first?.entryId ?: "lent_${UUID.randomUUID()}",
                        amountMinorUnits = amountMinorUnits,
                        accountId = if (effectivePaidDirectly) "" else targetAcc?.accountId.orEmpty(),
                        entryDate = loanDate,
                        note = cleanNote,
                        excludedFromBank = effectivePaidDirectly,
                        createdAt = first?.createdAt ?: old.createdAt
                    )
                )
            } else {
                old.entries
            }
            val finalAmount = if (old.entries.size <= 1) {
                amountMinorUnits
            } else {
                old.entries.fold(0L) { sum, e -> FinancialCalculator.safeAdd(sum, e.amountMinorUnits) }
            }
            val updated = old.copy(
                loanType = loanType,
                friendName = cleanName,
                phoneNumber = normalizedPhone,
                isFromContacts = isFromContacts,
                amountMinorUnits = finalAmount,
                accountId = if (effectivePaidDirectly) "" else targetAcc?.accountId.orEmpty(),
                loanDate = loanDate,
                dueDate = cleanDueDate,
                notes = cleanNote,
                autoSmsEnabled = enableAuto,
                reminderAfterDays = clampedDays,
                reminderDate = if (enableAuto) reminderDate else null,
                autoSmsTimes = cleanTimes,
                sentSlotKeys = if (resetSchedule) emptyList() else old.sentSlotKeys,
                customSmsMessage = customSmsMessage?.trim()?.takeIf { it.isNotEmpty() },
                isPaidDirectlyForBorrower = if (old.entries.size <= 1) effectivePaidDirectly else old.entries.all { it.excludedFromBank },
                isSettled = settled,
                entries = updatedEntries,
                lastAutoSmsDate = if (resetSchedule) null else old.lastAutoSmsDate,
                smsStatus = when {
                    resetSchedule -> SmsDeliveryStatus.SCHEDULED
                    !enableAuto && old.smsStatus == SmsDeliveryStatus.SCHEDULED -> SmsDeliveryStatus.NOT_SENT
                    else -> old.smsStatus
                },
                updatedAt = now
            )
            val mutable = existingList.toMutableList()
            mutable[idx] = updated
            storageRepository.saveFriendLoans(mutable)
            val settings = storageRepository.getSettings()
            syncSmsScheduleEntryLocked(updated, settings, forceRearm = resetSchedule)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            updated
        }
    }

    suspend fun addFriendLoanPayment(
        loanId: String,
        amountMinorUnits: Long,
        accountId: String,
        paymentDate: String,
        note: String?
    ): Result<FriendLoan> = opMutex.withLock {
        runCatching {
            require(amountMinorUnits > 0L) { "Payment amount must be greater than zero." }
            require(DateTimeUtils.parseLocalDate(paymentDate) != null) { "Select a valid date." }
            val account = storageRepository.getAccounts().find { it.accountId == accountId && it.isActive }
                ?: error("Select an active bank or cash account.")
            val list = storageRepository.getFriendLoans()
            val idx = list.indexOfFirst { it.loanId == loanId }
            require(idx >= 0) { "Record not found." }
            val old = list[idx]
            val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(old)
            require(remaining > 0L) { "This record is already settled." }
            require(amountMinorUnits <= remaining) { "Payment exceeds remaining balance." }
            if (old.loanType == FriendLoanType.BORROWED) {
                assertSufficientBalanceLocked(account, amountMinorUnits, actionLabel = "this repayment")
            }

            val now = DateTimeUtils.nowUtcIso()
            val payment = FriendLoanPayment(
                paymentId = "lpay_${UUID.randomUUID()}",
                amountMinorUnits = amountMinorUnits,
                accountId = account.accountId,
                paymentDate = paymentDate,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = now
            )
            val newPayments = old.payments + payment
            val newRemaining = FinancialCalculator.safeSubtract(remaining, amountMinorUnits)
            val fullySettled = newRemaining <= 0L
            val updated = old.copy(
                payments = newPayments,
                isSettled = fullySettled,
                autoSmsEnabled = if (fullySettled) false else old.autoSmsEnabled,
                smsStatus = if (fullySettled && old.smsStatus == SmsDeliveryStatus.SCHEDULED) SmsDeliveryStatus.NOT_SENT else old.smsStatus,
                updatedAt = now
            )
            val mutable = list.toMutableList()
            mutable[idx] = updated
            storageRepository.saveFriendLoans(mutable)
            val settings = storageRepository.getSettings()
            syncSmsScheduleEntryLocked(updated, settings)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            updated
        }
    }

    suspend fun deleteFriendLoan(loanId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val existing = storageRepository.getFriendLoans()
            val target = existing.find { it.loanId == loanId } ?: error("Record not found.")
            val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(target)
            if (!target.isSettled && remaining > 0L) {
                throw IllegalStateException("Pending amount for '${target.friendName}' cannot be deleted. Please settle the full amount first.")
            }
            val updated = existing.filterNot { it.loanId == loanId }
            storageRepository.saveFriendLoans(updated)
            _activeUser.value?.userId?.let { userId ->
                runCatching { storageRepository.removeSmsSchedule(loanId, userId) }
            }
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
        }
    }

    suspend fun sendFriendLoanSmsNow(
        loanId: String,
        messageOverride: String? = null
    ): Result<SmsSendResult> = opMutex.withLock {
        runCatching {
            val list = storageRepository.getFriendLoans()
            val idx = list.indexOfFirst { it.loanId == loanId }
            require(idx >= 0) { "Record not found." }
            val loan = list[idx]
            require(FriendLoanSmsFormatter.isValidPhoneNumber(loan.phoneNumber)) {
                "No valid phone number saved for ${loan.friendName}."
            }
            val settings = storageRepository.getSettings()
            val message = messageOverride?.trim()?.takeIf { it.isNotEmpty() }
                ?: FriendLoanSmsFormatter.resolveSmsMessage(loan, settings.currency, settings.dateFormat)
            val sendResult = smsSender.sendSms(loan.phoneNumber, message)
            val updated = applySmsDispatchResult(loan, sendResult, isAuto = false)
            val mutable = list.toMutableList()
            mutable[idx] = updated
            storageRepository.saveFriendLoans(mutable)
            if (sendResult is SmsSendResult.Sent) {
                syncSmsScheduleEntryLocked(updated, settings)
            }
            refreshSnapshotLocked()
            sendResult
        }
    }

    suspend fun syncFriendSmsStatusesIfUnlocked() = opMutex.withLock {
        if (!_isAuthenticated.value || _isQuickLocked.value || !storageRepository.isVaultAttached()) return@withLock
        val loans = storageRepository.getFriendLoans()
        syncFriendSmsStatusesLocked(loans)
        if (_snapshot.value.isLoaded) {
            refreshSnapshotLocked()
        }
    }

    private fun applySmsDispatchResult(
        loan: FriendLoan,
        result: SmsSendResult,
        isAuto: Boolean
    ): FriendLoan {
        val now = DateTimeUtils.nowUtcIso()
        return when (result) {
            is SmsSendResult.Sent -> loan.copy(
                smsStatus = SmsDeliveryStatus.SENT,
                smsSendCount = loan.smsSendCount + 1,
                lastSmsSentAt = result.sentAtIso,
                lastAutoSmsDate = if (isAuto) DateTimeUtils.todayIso() else loan.lastAutoSmsDate,
                lastSmsError = null,
                updatedAt = result.sentAtIso
            )
            SmsSendResult.PermissionDenied -> loan.copy(
                smsStatus = SmsDeliveryStatus.PERMISSION_REQUIRED,
                lastSmsError = "SMS permission not granted.",
                updatedAt = now
            )
            is SmsSendResult.Failed -> loan.copy(
                smsStatus = SmsDeliveryStatus.FAILED,
                lastSmsError = result.reason,
                updatedAt = now
            )
        }
    }

    private fun normalizeSmsTimes(raw: List<String>): List<String> = raw
        .map { it.trim() }
        .filter { Regex("^\\d{2}:\\d{2}$").matches(it) }
        .distinct()
        .sorted()
        .take(6)
        .ifEmpty { listOf("09:00") }

    private suspend fun syncSmsScheduleEntryLocked(
        loan: FriendLoan,
        settings: AppSettings,
        forceRearm: Boolean = false
    ) {
        val userId = _activeUser.value?.userId ?: return
        val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
        if (!loan.autoSmsEnabled || loan.isSettled || remaining <= 0L || loan.reminderDate == null ||
            !FriendLoanSmsFormatter.isValidPhoneNumber(loan.phoneNumber)
        ) {
            runCatching { storageRepository.removeSmsSchedule(loan.loanId, userId) }
            return
        }
        val existingSchedule = storageRepository.getSmsSchedules()
            .find { it.loanId == loan.loanId && it.userId == userId }
        val cleanTimes = normalizeSmsTimes(loan.autoSmsTimes)
        val mergedSentSlots = if (forceRearm) {
            emptyList()
        } else {
            (existingSchedule?.sentSlotKeys.orEmpty() + loan.sentSlotKeys).distinct().sorted()
        }
        val allSent = if (forceRearm) {
            false
        } else {
            cleanTimes.all { "${loan.reminderDate}_$it" in mergedSentSlots } ||
                (existingSchedule?.sent == true && existingSchedule.dueDate == loan.reminderDate)
        }
        val msg = FriendLoanSmsFormatter.resolveSmsMessage(loan, settings.currency, settings.dateFormat)
        storageRepository.upsertSmsSchedule(
            SmsReminderSchedule(
                loanId = loan.loanId,
                userId = userId,
                friendName = loan.friendName,
                phoneNumber = loan.phoneNumber,
                message = msg,
                dueDate = loan.reminderDate,
                sendTimes = cleanTimes,
                sentSlotKeys = mergedSentSlots,
                enabled = true,
                sent = allSent,
                sentAt = if (mergedSentSlots.isNotEmpty() || allSent) (existingSchedule?.sentAt ?: loan.lastSmsSentAt) else null,
                lastStatus = if (allSent) SmsDeliveryStatus.SENT else if (existingSchedule?.lastStatus == SmsDeliveryStatus.FAILED || existingSchedule?.lastStatus == SmsDeliveryStatus.PERMISSION_REQUIRED) existingSchedule.lastStatus else SmsDeliveryStatus.SCHEDULED,
                lastError = if (allSent) null else existingSchedule?.lastError,
                updatedAt = DateTimeUtils.nowUtcIso()
            )
        )
    }

    private suspend fun syncFriendSmsStatusesLocked(loans: List<FriendLoan>): List<FriendLoan> {
        val userId = _activeUser.value?.userId ?: return loans
        val schedules = runCatching { storageRepository.getSmsSchedules() }
            .getOrDefault(emptyList())
            .filter { it.userId == userId }
            .associateBy { it.loanId }
        if (schedules.isEmpty() || loans.isEmpty()) return loans

        var changed = false
        val merged = loans.map { loan ->
            val sched = schedules[loan.loanId] ?: return@map loan
            val newSlotsCount = sched.sentSlotKeys.count { it !in loan.sentSlotKeys }
            if (newSlotsCount > 0 || (sched.sent && loan.lastAutoSmsDate == null)) {
                changed = true
                loan.copy(
                    smsStatus = SmsDeliveryStatus.SENT,
                    smsSendCount = loan.smsSendCount + newSlotsCount.coerceAtLeast(if (sched.sent && loan.lastAutoSmsDate == null) 1 else 0),
                    sentSlotKeys = (loan.sentSlotKeys + sched.sentSlotKeys).distinct().sorted(),
                    lastSmsSentAt = sched.sentAt ?: loan.lastSmsSentAt,
                    lastAutoSmsDate = if (sched.sent) (sched.sentAt?.take(10) ?: DateTimeUtils.todayIso()) else loan.lastAutoSmsDate,
                    lastSmsError = null,
                    updatedAt = sched.updatedAt
                )
            } else if (!sched.sent && sched.lastStatus != SmsDeliveryStatus.SCHEDULED && sched.lastStatus != loan.smsStatus) {
                changed = true
                loan.copy(
                    smsStatus = sched.lastStatus,
                    lastSmsError = sched.lastError,
                    updatedAt = sched.updatedAt
                )
            } else loan
        }
        if (changed) {
            storageRepository.saveFriendLoans(merged)
        }
        return merged
    }

    // --- Group Collections (Multiple groups with dynamic custom fields, tracking & SIM SMS) ---

    private fun normalizeAndValidateCustomFields(
        rawFields: List<com.moneymanager.app.core.model.GroupCustomField>
    ): List<com.moneymanager.app.core.model.GroupCustomField> {
        val seenKeys = mutableSetOf<String>()
        return rawFields.mapNotNull { f ->
            val label = f.label.trim()
            if (label.isEmpty()) return@mapNotNull null
            val key = com.moneymanager.app.core.model.MessDefaults.sanitizeFieldKey(f.key)
                .ifBlank { com.moneymanager.app.core.model.MessDefaults.generateFieldKey(label, seenKeys) }
            require(seenKeys.add(key)) { "Duplicate field key '$key'. Every dynamic field must have a unique key." }
            com.moneymanager.app.core.model.GroupCustomField(key = key, label = label, required = f.required)
        }
    }

    private fun persistGroupsUpdate(
        data: MessData,
        groups: List<com.moneymanager.app.core.model.CollectionGroup>,
        members: List<MessMember> = data.members,
        payments: List<MessPaymentRecord> = data.payments
    ): MessData {
        val primaryConfig = groups.firstOrNull()?.config ?: data.config
        return data.copy(
            config = primaryConfig,
            members = members,
            payments = payments,
            groups = groups
        )
    }

    suspend fun createCollectionGroup(
        groupName: String,
        groupType: String,
        defaultMonthlyAmountMinorUnits: Long,
        receiveAccountId: String?,
        reminderStartDay: Int,
        dueDayOfMonth: Int,
        repeatIntervalDays: Int,
        autoSmsEnabled: Boolean,
        reminderMessageTemplate: String,
        paidMessageTemplate: String,
        customFields: List<com.moneymanager.app.core.model.GroupCustomField>
    ): Result<com.moneymanager.app.core.model.CollectionGroup> = opMutex.withLock {
        runCatching {
            val cleanName = groupName.trim()
            require(cleanName.isNotEmpty()) { "Enter a group name." }
            val normalizedNew = com.moneymanager.app.core.model.MessDefaults.normalizeGroupName(cleanName)
            val data = storageRepository.getMessData()
            val existingGroups = data.resolvedGroups()
            val duplicate = existingGroups.any {
                com.moneymanager.app.core.model.MessDefaults.normalizeGroupName(it.config.messName) == normalizedNew
            }
            require(!duplicate) { "A group named '$cleanName' already exists. Duplicate groups are not allowed." }

            val cleanFields = normalizeAndValidateCustomFields(customFields)
            val now = DateTimeUtils.nowUtcIso()
            val newGroup = com.moneymanager.app.core.model.CollectionGroup(
                groupId = "grp_${UUID.randomUUID()}",
                config = MessConfig(
                    messName = cleanName,
                    groupType = groupType.trim().ifBlank { "Custom" },
                    defaultMonthlyAmountMinorUnits = defaultMonthlyAmountMinorUnits.coerceAtLeast(0L),
                    receiveAccountId = receiveAccountId?.takeIf { it.isNotBlank() },
                    reminderStartDay = reminderStartDay.coerceIn(1, 28),
                    dueDayOfMonth = dueDayOfMonth.coerceIn(1, 28),
                    repeatIntervalDays = repeatIntervalDays.coerceIn(0, 30),
                    autoSmsEnabled = autoSmsEnabled,
                    reminderMessageTemplate = reminderMessageTemplate.trim().ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE },
                    paidMessageTemplate = paidMessageTemplate.trim().ifBlank { MessDefaultTemplates.PAID_TEMPLATE },
                    updatedAt = now
                ),
                customFields = cleanFields,
                createdAt = now,
                updatedAt = now
            )
            val updated = persistGroupsUpdate(data, existingGroups + newGroup)
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), newGroup.groupId)
            refreshSnapshotLocked()
            newGroup
        }
    }

    suspend fun deleteCollectionGroup(groupId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val existingGroups = data.resolvedGroups()
            require(existingGroups.size > 1) { "At least one group must exist. Edit it or create another group first." }
            require(existingGroups.any { it.groupId == groupId }) { "Group not found." }
            val updatedGroups = existingGroups.filterNot { it.groupId == groupId }
            val updatedMembers = data.members.filterNot { it.groupId == groupId }
            val updatedPayments = data.payments.filterNot { it.groupId == groupId }
            val updated = persistGroupsUpdate(data, updatedGroups, updatedMembers, updatedPayments)
            storageRepository.saveMessData(updated)
            _activeUser.value?.userId?.let { uid ->
                runCatching { storageRepository.removeMessSmsQueueForGroup(uid, groupId) }
            }
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
        }
    }

    suspend fun updateMessConfig(
        messName: String,
        defaultMonthlyAmountMinorUnits: Long,
        receiveAccountId: String?,
        reminderStartDay: Int,
        dueDayOfMonth: Int,
        repeatIntervalDays: Int,
        autoSmsEnabled: Boolean,
        reminderMessageTemplate: String,
        paidMessageTemplate: String,
        groupType: String = "Mess",
        groupId: String? = null,
        customFields: List<com.moneymanager.app.core.model.GroupCustomField>? = null
    ): Result<MessConfig> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val existingGroups = data.resolvedGroups()
            val target = data.groupById(groupId)
            val cleanName = messName.trim().ifBlank { "My Group" }
            val normalizedNew = com.moneymanager.app.core.model.MessDefaults.normalizeGroupName(cleanName)
            val duplicate = existingGroups.any {
                it.groupId != target.groupId &&
                    com.moneymanager.app.core.model.MessDefaults.normalizeGroupName(it.config.messName) == normalizedNew
            }
            require(!duplicate) { "A group named '$cleanName' already exists. Duplicate groups are not allowed." }

            val now = DateTimeUtils.nowUtcIso()
            val updatedConfig = target.config.copy(
                messName = cleanName,
                groupType = groupType.trim().ifBlank { "Custom" },
                defaultMonthlyAmountMinorUnits = defaultMonthlyAmountMinorUnits.coerceAtLeast(0L),
                receiveAccountId = receiveAccountId?.takeIf { it.isNotBlank() },
                reminderStartDay = reminderStartDay.coerceIn(1, 28),
                dueDayOfMonth = dueDayOfMonth.coerceIn(1, 28),
                repeatIntervalDays = repeatIntervalDays.coerceIn(0, 30),
                autoSmsEnabled = autoSmsEnabled,
                reminderMessageTemplate = reminderMessageTemplate.trim().ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE },
                paidMessageTemplate = paidMessageTemplate.trim().ifBlank { MessDefaultTemplates.PAID_TEMPLATE },
                updatedAt = now
            )
            val updatedFields = customFields?.let { normalizeAndValidateCustomFields(it) } ?: target.customFields
            val updatedGroup = target.copy(config = updatedConfig, customFields = updatedFields, updatedAt = now)
            val updatedGroups = existingGroups.map { if (it.groupId == target.groupId) updatedGroup else it }
            val updated = persistGroupsUpdate(data, updatedGroups)
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), target.groupId)
            refreshSnapshotLocked()
            updatedConfig
        }
    }

    suspend fun saveMessMember(
        existingId: String?,
        name: String,
        rawPhoneNumber: String,
        isFromContacts: Boolean,
        monthlyAmountMinorUnits: Long,
        roomOrNote: String?,
        groupId: String? = null,
        customFieldValues: Map<String, String> = emptyMap()
    ): Result<MessMember> = opMutex.withLock {
        runCatching {
            val cleanName = name.trim()
            require(cleanName.isNotEmpty()) { "Enter member name." }
            require(monthlyAmountMinorUnits > 0L) { "Monthly amount must be greater than zero." }
            val normalizedPhone = FriendLoanSmsFormatter.normalizePhoneNumber(rawPhoneNumber)
            require(FriendLoanSmsFormatter.isValidPhoneNumber(normalizedPhone)) {
                "Enter a valid phone number (7–15 digits)."
            }
            val now = DateTimeUtils.nowUtcIso()
            val data = storageRepository.getMessData()
            val targetGroup = data.groupById(groupId)
            val resolvedGroupId = existingId?.let { id -> data.members.find { it.memberId == id }?.groupId }
                ?: targetGroup.groupId

            // Enforce required dynamic fields defined on the group.
            val cleanedFields = linkedMapOf<String, String>()
            for (field in targetGroup.customFields) {
                val value = customFieldValues[field.key].orEmpty().trim()
                if (field.required && value.isEmpty()) {
                    throw IllegalArgumentException("Please fill required field '${field.label}'.")
                }
                if (value.isNotEmpty()) cleanedFields[field.key] = value
            }
            // Preserve any extra legacy keys if provided.
            for ((k, v) in customFieldValues) {
                if (k !in cleanedFields && v.isNotBlank()) cleanedFields[k] = v.trim()
            }

            // Block duplicate phone number within the same group only.
            val duplicateInGroup = data.members.any {
                it.groupId == resolvedGroupId &&
                    it.memberId != existingId &&
                    FriendLoanSmsFormatter.normalizePhoneNumber(it.phoneNumber) == normalizedPhone
            }
            require(!duplicateInGroup) { "A member with phone '$normalizedPhone' already exists in ${targetGroup.config.messName}." }

            val old = existingId?.let { id -> data.members.find { it.memberId == id } }
            val member = MessMember(
                memberId = existingId ?: "mess_m_${UUID.randomUUID()}",
                name = cleanName,
                phoneNumber = normalizedPhone,
                isFromContacts = isFromContacts,
                monthlyAmountMinorUnits = monthlyAmountMinorUnits,
                roomOrNote = roomOrNote?.trim()?.takeIf { it.isNotEmpty() },
                isActive = old?.isActive ?: true,
                createdAt = old?.createdAt ?: now,
                updatedAt = now,
                groupId = resolvedGroupId,
                customFieldValues = cleanedFields
            )
            val updatedMembers = if (old != null) {
                data.members.map { if (it.memberId == existingId) member else it }
            } else {
                data.members + member
            }
            val updated = data.copy(members = updatedMembers)
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), resolvedGroupId)
            refreshSnapshotLocked()
            member
        }
    }

    /**
     * Atomically imports multiple members/students from an Excel (.xlsx) or CSV sheet
     * into the specified [groupId] in a single encrypted write, skipping duplicate normalized
     * phone numbers within that group. Returns Pair(addedCount, skippedDuplicateCount).
     */
    suspend fun bulkImportMessMembers(
        entries: List<com.moneymanager.app.core.domain.ImportedGroupMember>,
        groupId: String? = null
    ): Result<Pair<Int, Int>> = opMutex.withLock {
        runCatching {
            require(entries.isNotEmpty()) { "No valid members to import." }
            val now = DateTimeUtils.nowUtcIso()
            val data = storageRepository.getMessData()
            val targetGroup = data.groupById(groupId)
            val existingPhones = data.members
                .filter { it.groupId == targetGroup.groupId }
                .map { FriendLoanSmsFormatter.normalizePhoneNumber(it.phoneNumber) }
                .toMutableSet()

            val toAdd = mutableListOf<MessMember>()
            var skipped = 0
            for (item in entries) {
                val cleanName = item.name.trim()
                val normalizedPhone = FriendLoanSmsFormatter.normalizePhoneNumber(item.phoneNumber)
                if (cleanName.isEmpty() ||
                    item.amountMinorUnits <= 0L ||
                    !FriendLoanSmsFormatter.isValidPhoneNumber(normalizedPhone) ||
                    !existingPhones.add(normalizedPhone)
                ) {
                    skipped++
                    continue
                }
                toAdd.add(
                    MessMember(
                        memberId = "mess_m_${UUID.randomUUID()}",
                        name = cleanName,
                        phoneNumber = normalizedPhone,
                        isFromContacts = false,
                        monthlyAmountMinorUnits = item.amountMinorUnits,
                        roomOrNote = item.note?.trim()?.takeIf { it.isNotEmpty() },
                        isActive = true,
                        createdAt = now,
                        updatedAt = now,
                        groupId = targetGroup.groupId,
                        customFieldValues = item.customFieldValues.filterValues { it.isNotBlank() }
                    )
                )
            }
            if (toAdd.isNotEmpty()) {
                val updated = data.copy(members = data.members + toAdd)
                storageRepository.saveMessData(updated)
                syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), targetGroup.groupId)
                refreshSnapshotLocked()
            }
            toAdd.size to skipped
        }
    }

    suspend fun setMessMemberActive(memberId: String, active: Boolean): Result<Unit> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val member = data.members.find { it.memberId == memberId }
            val now = DateTimeUtils.nowUtcIso()
            val updated = data.copy(
                members = data.members.map {
                    if (it.memberId == memberId) it.copy(isActive = active, updatedAt = now) else it
                }
            )
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), member?.groupId)
            refreshSnapshotLocked()
        }
    }

    suspend fun deleteMessMember(memberId: String): Result<Unit> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val member = data.members.find { it.memberId == memberId }
            val updated = data.copy(
                members = data.members.filterNot { it.memberId == memberId },
                payments = data.payments.filterNot { it.memberId == memberId }
            )
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), member?.groupId)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
        }
    }

    suspend fun setMessMemberPaid(
        memberId: String,
        monthKey: String,
        paid: Boolean,
        accountId: String?,
        sendPaidSms: Boolean,
        customPaidMessage: String? = null
    ): Result<SmsSendResult?> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val member = data.members.find { it.memberId == memberId } ?: error("Member not found.")
            val group = data.groupById(member.groupId)
            val existing = MessMessageFormatter.paymentForMember(data.payments, member, monthKey)
            val now = DateTimeUtils.nowUtcIso()
            val settings = storageRepository.getSettings()
            var smsResult: SmsSendResult? = null

            var updatedRecord = if (paid) {
                existing.copy(
                    isPaid = true,
                    paidAt = now,
                    paidAmountMinorUnits = existing.expectedAmountMinorUnits.takeIf { it > 0L } ?: member.monthlyAmountMinorUnits,
                    paidAccountId = accountId?.takeIf { it.isNotBlank() } ?: group.config.receiveAccountId,
                    groupId = member.groupId
                )
            } else {
                existing.copy(
                    isPaid = false,
                    paidAt = null,
                    paidAmountMinorUnits = 0L,
                    paidAccountId = null,
                    groupId = member.groupId
                )
            }

            if (paid && sendPaidSms && FriendLoanSmsFormatter.isValidPhoneNumber(member.phoneNumber)) {
                val template = customPaidMessage?.trim()?.takeIf { it.isNotEmpty() }
                    ?: group.config.paidMessageTemplate.ifBlank { MessDefaultTemplates.PAID_TEMPLATE }
                val message = MessMessageFormatter.renderMemberMessage(
                    template = template,
                    memberName = member.name,
                    messName = group.config.messName,
                    amountMinorUnits = updatedRecord.paidAmountMinorUnits,
                    monthKey = monthKey,
                    dueDayOfMonth = group.config.dueDayOfMonth,
                    currency = settings.currency,
                    dateFormat = settings.dateFormat,
                    customFieldValues = member.customFieldValues
                )
                smsResult = smsSender.sendSms(member.phoneNumber, message)
                updatedRecord = when (smsResult) {
                    is SmsSendResult.Sent -> updatedRecord.copy(
                        paidSmsSentAt = smsResult.sentAtIso,
                        lastSmsStatus = SmsDeliveryStatus.SENT,
                        lastSmsError = null
                    )
                    SmsSendResult.PermissionDenied -> updatedRecord.copy(
                        lastSmsStatus = SmsDeliveryStatus.PERMISSION_REQUIRED,
                        lastSmsError = "SMS permission not granted."
                    )
                    is SmsSendResult.Failed -> updatedRecord.copy(
                        lastSmsStatus = SmsDeliveryStatus.FAILED,
                        lastSmsError = smsResult.reason
                    )
                }
            }

            val updatedPayments = data.payments.filterNot { it.memberId == memberId && it.monthKey == monthKey } + updatedRecord
            val updated = data.copy(payments = updatedPayments)
            storageRepository.saveMessData(updated)
            syncMessSmsQueueLocked(updated, DateTimeUtils.todayIso().take(7), member.groupId)
            persistRecomputedBalancesLocked()
            refreshSnapshotLocked()
            smsResult
        }
    }

    suspend fun sendMessSmsToMember(
        memberId: String,
        monthKey: String,
        isPaidThankYou: Boolean,
        customMessageOverride: String? = null
    ): Result<SmsSendResult> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val member = data.members.find { it.memberId == memberId } ?: error("Member not found.")
            val group = data.groupById(member.groupId)
            require(FriendLoanSmsFormatter.isValidPhoneNumber(member.phoneNumber)) {
                "No valid phone number for ${member.name}."
            }
            val settings = storageRepository.getSettings()
            val existing = MessMessageFormatter.paymentForMember(data.payments, member, monthKey)
            val amt = existing.expectedAmountMinorUnits.takeIf { it > 0L } ?: member.monthlyAmountMinorUnits
            val template = customMessageOverride?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (isPaidThankYou) group.config.paidMessageTemplate else group.config.reminderMessageTemplate
            val message = MessMessageFormatter.renderMemberMessage(
                template = template,
                memberName = member.name,
                messName = group.config.messName,
                amountMinorUnits = amt,
                monthKey = monthKey,
                dueDayOfMonth = group.config.dueDayOfMonth,
                currency = settings.currency,
                dateFormat = settings.dateFormat,
                customFieldValues = member.customFieldValues
            )
            val res = smsSender.sendSms(member.phoneNumber, message)
            val updatedRecord = when (res) {
                is SmsSendResult.Sent -> existing.copy(
                    reminderSmsCount = if (isPaidThankYou) existing.reminderSmsCount else existing.reminderSmsCount + 1,
                    lastReminderSmsAt = if (isPaidThankYou) existing.lastReminderSmsAt else res.sentAtIso,
                    paidSmsSentAt = if (isPaidThankYou) res.sentAtIso else existing.paidSmsSentAt,
                    lastSmsStatus = SmsDeliveryStatus.SENT,
                    lastSmsError = null,
                    groupId = member.groupId
                )
                SmsSendResult.PermissionDenied -> existing.copy(
                    lastSmsStatus = SmsDeliveryStatus.PERMISSION_REQUIRED,
                    lastSmsError = "SMS permission needed.",
                    groupId = member.groupId
                )
                is SmsSendResult.Failed -> existing.copy(
                    lastSmsStatus = SmsDeliveryStatus.FAILED,
                    lastSmsError = res.reason,
                    groupId = member.groupId
                )
            }
            val updatedPayments = data.payments.filterNot { it.memberId == memberId && it.monthKey == monthKey } + updatedRecord
            storageRepository.saveMessData(data.copy(payments = updatedPayments))
            refreshSnapshotLocked()
            res
        }
    }

    suspend fun sendMessReminderToAllUnpaid(
        monthKey: String,
        templateOverride: String? = null,
        groupId: String? = null,
        onProgress: (sent: Int, failed: Int, total: Int) -> Unit = { _, _, _ -> }
    ): Result<Triple<Int, Int, Int>> = opMutex.withLock {
        runCatching {
            val data = storageRepository.getMessData()
            val group = data.groupById(groupId)
            val settings = storageRepository.getSettings()
            val template = templateOverride?.trim()?.takeIf { it.isNotEmpty() }
                ?: group.config.reminderMessageTemplate.ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE }
            val activeMembers = data.members.filter { it.isActive && it.groupId == group.groupId }
            val unpaidTargets = activeMembers.filter { m ->
                val rec = MessMessageFormatter.paymentForMember(data.payments, m, monthKey)
                !rec.isPaid && FriendLoanSmsFormatter.isValidPhoneNumber(m.phoneNumber)
            }
            var sent = 0
            var failed = 0
            val total = unpaidTargets.size
            val paymentsMutable = data.payments.toMutableList()
            for (member in unpaidTargets) {
                val existing = MessMessageFormatter.paymentForMember(paymentsMutable, member, monthKey)
                val amt = existing.expectedAmountMinorUnits.takeIf { it > 0L } ?: member.monthlyAmountMinorUnits
                val msg = MessMessageFormatter.renderMemberMessage(
                    template = template,
                    memberName = member.name,
                    messName = group.config.messName,
                    amountMinorUnits = amt,
                    monthKey = monthKey,
                    dueDayOfMonth = group.config.dueDayOfMonth,
                    currency = settings.currency,
                    dateFormat = settings.dateFormat,
                    customFieldValues = member.customFieldValues
                )
                val res = smsSender.sendSms(member.phoneNumber, msg)
                val updatedRec = when (res) {
                    is SmsSendResult.Sent -> {
                        sent++
                        existing.copy(
                            reminderSmsCount = existing.reminderSmsCount + 1,
                            lastReminderSmsAt = res.sentAtIso,
                            lastSmsStatus = SmsDeliveryStatus.SENT,
                            lastSmsError = null,
                            groupId = member.groupId
                        )
                    }
                    SmsSendResult.PermissionDenied -> {
                        failed++
                        existing.copy(
                            lastSmsStatus = SmsDeliveryStatus.PERMISSION_REQUIRED,
                            lastSmsError = "SMS permission not granted.",
                            groupId = member.groupId
                        )
                    }
                    is SmsSendResult.Failed -> {
                        failed++
                        existing.copy(
                            lastSmsStatus = SmsDeliveryStatus.FAILED,
                            lastSmsError = res.reason,
                            groupId = member.groupId
                        )
                    }
                }
                paymentsMutable.removeAll { it.memberId == member.memberId && it.monthKey == monthKey }
                paymentsMutable.add(updatedRec)
                onProgress(sent, failed, total)
            }
            val updatedConfig = if (sent > 0) {
                group.config.copy(
                    lastAutoBroadcastDate = DateTimeUtils.todayIso(),
                    reminderMessageTemplate = template,
                    updatedAt = DateTimeUtils.nowUtcIso()
                )
            } else group.config
            val updatedGroups = data.resolvedGroups().map {
                if (it.groupId == group.groupId) it.copy(config = updatedConfig, updatedAt = updatedConfig.updatedAt) else it
            }
            val updatedData = persistGroupsUpdate(data, updatedGroups, payments = paymentsMutable)
            storageRepository.saveMessData(updatedData)
            syncMessSmsQueueLocked(updatedData, monthKey, group.groupId)
            refreshSnapshotLocked()
            Triple(sent, failed, total)
        }
    }

    suspend fun syncMessSmsStatusesIfUnlocked() = opMutex.withLock {
        if (!_isAuthenticated.value || _isQuickLocked.value || !storageRepository.isVaultAttached()) return@withLock
        val data = storageRepository.getMessData()
        syncMessSmsStatusesLocked(data)
        if (_snapshot.value.isLoaded) refreshSnapshotLocked()
    }

    private suspend fun syncMessSmsQueueLocked(
        data: MessData,
        monthKey: String,
        groupId: String? = null
    ) {
        val userId = _activeUser.value?.userId ?: return
        val group = data.groupById(groupId)
        val cfg = group.config
        if (!cfg.autoSmsEnabled) {
            runCatching { storageRepository.removeMessSmsQueueForGroup(userId, group.groupId) }
            return
        }
        val settings = storageRepository.getSettings()
        val unpaid = data.members.filter { m ->
            val rec = MessMessageFormatter.paymentForMember(data.payments, m, monthKey)
            m.groupId == group.groupId && m.isActive && !rec.isPaid && FriendLoanSmsFormatter.isValidPhoneNumber(m.phoneNumber)
        }.map { m ->
            val rec = MessMessageFormatter.paymentForMember(data.payments, m, monthKey)
            val amt = rec.expectedAmountMinorUnits.takeIf { it > 0L } ?: m.monthlyAmountMinorUnits
            MessQueueMember(
                memberId = m.memberId,
                name = m.name,
                phoneNumber = m.phoneNumber,
                formattedAmount = com.moneymanager.app.core.common.MoneyFormatter.format(amt, settings.currency, maskBalance = false),
                customFieldValues = m.customFieldValues
            )
        }
        storageRepository.upsertMessSmsQueue(
            MessSmsQueueEntry(
                userId = userId,
                messName = cfg.messName,
                monthKey = monthKey,
                dueDateLabel = MessMessageFormatter.formatDueDateLabel(monthKey, cfg.dueDayOfMonth, settings.dateFormat),
                monthLabel = MessMessageFormatter.formatMonthLabel(monthKey),
                reminderStartDay = cfg.reminderStartDay,
                repeatIntervalDays = cfg.repeatIntervalDays,
                autoSmsEnabled = true,
                reminderTemplate = cfg.reminderMessageTemplate.ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE },
                lastBroadcastDate = cfg.lastAutoBroadcastDate,
                unpaidMembers = unpaid,
                updatedAt = DateTimeUtils.nowUtcIso(),
                groupId = group.groupId
            )
        )
    }

    private suspend fun syncMessSmsStatusesLocked(data: MessData): MessData {
        val userId = _activeUser.value?.userId ?: return data
        val queues = runCatching { storageRepository.getMessSmsQueues() }
            .getOrDefault(emptyList())
            .filter { it.userId == userId }
        if (queues.isEmpty()) return data

        var changed = false
        val paymentsMutable = data.payments.toMutableList()
        val groupsMutable = data.resolvedGroups().toMutableList()
        for (queue in queues) {
            if (queue.unpaidMembers.isEmpty()) continue
            for (qm in queue.unpaidMembers) {
                if (qm.lastSentAt == null && qm.lastStatus == SmsDeliveryStatus.SCHEDULED) continue
                val member = data.members.find { it.memberId == qm.memberId } ?: continue
                val existing = MessMessageFormatter.paymentForMember(paymentsMutable, member, queue.monthKey)
                if (qm.lastSentAt != null && qm.lastSentAt != existing.lastReminderSmsAt) {
                    changed = true
                    val updatedRec = existing.copy(
                        reminderSmsCount = existing.reminderSmsCount + 1,
                        lastReminderSmsAt = qm.lastSentAt,
                        lastSmsStatus = qm.lastStatus,
                        lastSmsError = qm.lastError,
                        groupId = member.groupId
                    )
                    paymentsMutable.removeAll { it.memberId == member.memberId && it.monthKey == queue.monthKey }
                    paymentsMutable.add(updatedRec)
                }
            }
            val gIdx = groupsMutable.indexOfFirst { it.groupId == queue.groupId }
            if (gIdx >= 0 && queue.lastBroadcastDate != null && queue.lastBroadcastDate != groupsMutable[gIdx].config.lastAutoBroadcastDate) {
                changed = true
                val g = groupsMutable[gIdx]
                groupsMutable[gIdx] = g.copy(config = g.config.copy(lastAutoBroadcastDate = queue.lastBroadcastDate))
            }
        }
        if (!changed) return data
        val merged = persistGroupsUpdate(data, groupsMutable, payments = paymentsMutable)
        storageRepository.saveMessData(merged)
        return merged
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
        val friendLoans = storageRepository.getFriendLoans()
        val messPayments = storageRepository.getMessData().payments
        val recomputed = FinancialCalculator.recomputeAccountBalances(accounts, tx, friendLoans, messPayments)
        storageRepository.saveAccounts(recomputed)
    }

    private suspend fun refreshSnapshotLocked(settingsOverride: AppSettings? = null) {
        val tx = storageRepository.getAllTransactions()
        val friendLoans = storageRepository.getFriendLoans()
        val messData = storageRepository.getMessData()
        val accounts = FinancialCalculator.recomputeAccountBalances(
            storageRepository.getAccounts(),
            tx,
            friendLoans,
            messData.payments
        )
        val categories = storageRepository.getCategories()
        val budgets = storageRepository.getBudgets()
        val goals = storageRepository.getSavingsGoals()
        val recurring = storageRepository.getRecurringTransactions()
        val pending = storageRepository.getPendingRecurring()
        val settings = settingsOverride ?: storageRepository.getSettings()
        _settingsOnly.value = settings
        _snapshot.value = FinanceSnapshot(
            accounts = accounts,
            categories = categories,
            transactions = tx,
            budgets = budgets,
            savingsGoals = goals,
            recurringTransactions = recurring,
            pendingRecurring = pending,
            friendLoans = friendLoans,
            messData = messData,
            settings = settings,
            isLoaded = true
        )
        _autoBackupVersion.value = _autoBackupVersion.value + 1L
    }
}
