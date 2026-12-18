package com.moneymanager.app.feature.security

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.AutoBackupCoordinator
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.ProfilePhotoHelper
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.security.PinVerifyResult
import com.moneymanager.app.core.storage.StorageHealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthPortalUiState(
    val isInitializing: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isQuickLocked: Boolean = false,
    val quickPinEnabled: Boolean = false,
    val quickBiometricEnabled: Boolean = false,
    val quickUserDisplayName: String = "",
    val quickEnteredPin: String = "",
    val quickLockoutSeconds: Long = 0L,
    val quickErrorMessage: String? = null,
    val isBusy: Boolean = false,
    val selectedTab: Int = 0, // 0 = Sign In, 1 = Create Account
    val displayName: String = "",
    val profilePhotoBase64: String? = null,
    val phoneInput: String = "",
    val passwordInput: String = "",
    val confirmPasswordInput: String = "",
    val migrateLegacyData: Boolean = false,
    val hasLegacyData: Boolean = false,
    val biometricQuickUnlockAvailable: Boolean = false,
    val restoreFolderName: String? = null,
    val hasRootStorageAccess: Boolean = false,
    val discoveredBackupCount: Int = 0,
    val backupAttemptFailedRevealManual: Boolean = false,
    val duplicatePhoneDetected: Boolean = false,
    val isLocalRegistryEmpty: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val healthReport: StorageHealthReport? = null
)

@HiltViewModel
class AuthPortalViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository,
    private val autoBackupCoordinator: AutoBackupCoordinator
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthPortalUiState())
    val uiState: StateFlow<AuthPortalUiState> = _uiState.asStateFlow()

    val settingsFlow = financeRepository.settingsOnly

    init {
        observeSession()
        initialize()
    }

    private fun observeSession() {
        viewModelScope.launch {
            financeRepository.isAuthenticated.collect { authed ->
                _uiState.value = _uiState.value.copy(
                    isAuthenticated = authed,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    phoneInput = if (!authed && _uiState.value.isAuthenticated) "" else _uiState.value.phoneInput,
                    displayName = if (!authed && _uiState.value.isAuthenticated) "" else _uiState.value.displayName
                )
            }
        }
        viewModelScope.launch {
            financeRepository.isQuickLocked.collect { locked ->
                _uiState.value = _uiState.value.copy(
                    isQuickLocked = locked,
                    quickEnteredPin = if (locked) "" else _uiState.value.quickEnteredPin,
                    quickErrorMessage = if (!locked) null else _uiState.value.quickErrorMessage
                )
            }
        }
        viewModelScope.launch {
            financeRepository.activeUser.collect { session ->
                _uiState.value = _uiState.value.copy(
                    quickPinEnabled = session?.quickPinEnabled == true,
                    quickBiometricEnabled = session?.biometricEnabled == true,
                    quickUserDisplayName = session?.displayName.orEmpty()
                )
            }
        }
        viewModelScope.launch {
            financeRepository.biometricQuickUnlockAvailable.collect { available ->
                _uiState.value = _uiState.value.copy(biometricQuickUnlockAvailable = available)
            }
        }
        viewModelScope.launch {
            financeRepository.hasLegacyData.collect { hasLegacy ->
                _uiState.value = _uiState.value.copy(hasLegacyData = hasLegacy)
            }
        }
        viewModelScope.launch {
            financeRepository.healthReport.collect { report ->
                _uiState.value = _uiState.value.copy(healthReport = report)
            }
        }
    }

    fun initialize() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isInitializing = true, errorMessage = null)
            val report = financeRepository.initializeSecurityState()
            val authed = financeRepository.isAuthenticated.value
            val quickLocked = financeRepository.isQuickLocked.value
            val session = financeRepository.activeUser.value
            val lockout = if (authed && quickLocked && session?.quickPinEnabled == true) {
                runCatching { financeRepository.remainingLockoutSeconds() }.getOrDefault(0L)
            } else 0L

            val hasRootAccess = SafBackupFolderHelper.hasRootStorageAccess(appContext)
            if (hasRootAccess) {
                SafBackupFolderHelper.ensureRootBackupDirExists(appContext)
            }
            val savedFolder = financeRepository.getRestoreFolder()
            val backupCount = countDiscoverableBackups(savedFolder?.first)
            val registryEmpty = financeRepository.isLocalUserRegistryEmpty()

            _uiState.value = _uiState.value.copy(
                isInitializing = false,
                isAuthenticated = authed,
                isQuickLocked = quickLocked,
                quickPinEnabled = session?.quickPinEnabled == true,
                quickBiometricEnabled = session?.biometricEnabled == true,
                quickLockoutSeconds = lockout,
                hasLegacyData = financeRepository.hasLegacyData.value,
                biometricQuickUnlockAvailable = financeRepository.biometricQuickUnlockAvailable.value,
                restoreFolderName = savedFolder?.second,
                hasRootStorageAccess = hasRootAccess,
                discoveredBackupCount = backupCount,
                isLocalRegistryEmpty = registryEmpty,
                healthReport = report
            )
            if (lockout > 0L) {
                startQuickLockoutTicker()
            }
        }
    }

    /**
     * Re-checks `Phone Storage/MoneyManagerBackUps/` silently when returning from
     * Android Settings (All Files Access toggle). Creates the folder if granted.
     */
    fun refreshBackupDiscovery() {
        viewModelScope.launch {
            val hasRootAccess = SafBackupFolderHelper.hasRootStorageAccess(appContext)
            if (hasRootAccess) {
                SafBackupFolderHelper.ensureRootBackupDirExists(appContext)
            }
            val savedFolder = financeRepository.getRestoreFolder()
            val backupCount = countDiscoverableBackups(savedFolder?.first)
            _uiState.value = _uiState.value.copy(
                hasRootStorageAccess = hasRootAccess,
                restoreFolderName = savedFolder?.second,
                discoveredBackupCount = backupCount
            )
            // If user just granted permission while already signed in, immediately flush pending backup!
            if (hasRootAccess && financeRepository.isAuthenticated.value && financeRepository.autoBackupConfig.value.enabled) {
                autoBackupCoordinator.runNow()
            }
        }
    }

    fun selectTab(tab: Int) {
        _uiState.value = _uiState.value.copy(
            selectedTab = tab,
            errorMessage = null,
            statusMessage = null,
            duplicatePhoneDetected = false,
            passwordInput = "",
            confirmPasswordInput = ""
        )
    }

    fun linkRestoreBackupFolder(treeUri: Uri) {
        viewModelScope.launch {
            SafBackupFolderHelper.takePersistableReadWrite(appContext, treeUri)
            val displayName = SafBackupFolderHelper.resolveFolderDisplayName(appContext, treeUri)
            financeRepository.saveRestoreFolder(treeUri.toString(), displayName)
            val count = countDiscoverableBackups(treeUri.toString())
            _uiState.value = _uiState.value.copy(
                restoreFolderName = displayName,
                discoveredBackupCount = count,
                errorMessage = null,
                statusMessage = if (count > 0) {
                    "Linked '$displayName' ($count backup file(s) found). Sign In with your mobile number & password to auto-restore!"
                } else {
                    "Linked '$displayName'. No .mmbak backup files found yet."
                }
            )
            // If user already typed their mobile number & password, attempt auto-restore immediately!
            val current = _uiState.value
            if (count > 0 && current.selectedTab == 0 && current.phoneInput.isNotBlank() && current.passwordInput.length >= 8) {
                signIn()
            }
        }
    }

    fun restoreFromPickedBackupFile(fileUri: Uri) {
        val state = _uiState.value
        if (state.phoneInput.isBlank() || state.passwordInput.length < 8) {
            _uiState.value = state.copy(
                selectedTab = 0,
                errorMessage = "Enter your mobile number and backup password (8+ chars) first, then pick your .mmbak file."
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val jsonRes = SafBackupFolderHelper.readBackupFile(appContext, fileUri)
            val json = jsonRes.getOrNull()
            if (json == null) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = jsonRes.exceptionOrNull()?.message ?: "Could not read backup file."
                )
                return@launch
            }
            val pwd = state.passwordInput.toCharArray()
            val savedFolder = financeRepository.getRestoreFolder()
            val res = try {
                financeRepository.restoreAndLoginFromBackupEnvelope(
                    envelopeJson = json,
                    rawPhone = state.phoneInput,
                    password = pwd,
                    sourceFolderTreeUri = savedFolder?.first,
                    sourceFolderDisplayName = savedFolder?.second
                )
            } finally {
                pwd.fill('\u0000')
            }
            res.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    isLocalRegistryEmpty = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    errorMessage = null,
                    statusMessage = "Account & all previous data restored!"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Could not decrypt backup with that mobile number & password."
                )
            }
        }
    }

    /**
     * Forgot Password Option 1 (100% offline, preserves ALL data):
     * Decrypts a picked `.mmbak` file (or auto-discovers one in linked/Downloads folders),
     * resets the account login password to [newLoginPassword], and signs the user in.
     */
    fun resetPasswordFromBackup(
        rawPhone: String,
        backupPassword: String,
        newLoginPassword: String,
        confirmNewPassword: String,
        pickedFileUri: Uri?,
        onDone: () -> Unit = {}
    ) {
        if (rawPhone.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter your registered mobile number.")
            return
        }
        if (backupPassword.length < 8) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter your backup password (8+ characters).")
            return
        }
        if (newLoginPassword.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "New login password must be at least 6 characters.")
            return
        }
        if (newLoginPassword != confirmNewPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "New password confirmation does not match.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val savedFolder = financeRepository.getRestoreFolder()
            val candidateJsons: List<Triple<String, String?, String?>> = if (pickedFileUri != null) {
                val content = SafBackupFolderHelper.readBackupFile(appContext, pickedFileUri).getOrNull()
                if (content == null) {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = "Could not read selected .mmbak backup file."
                    )
                    return@launch
                }
                listOf(Triple(content, savedFolder?.first, savedFolder?.second))
            } else {
                val safEntries = if (savedFolder != null && SafBackupFolderHelper.hasPersistedPermission(appContext, savedFolder.first)) {
                    SafBackupFolderHelper.findBackupFiles(appContext, savedFolder.first).mapNotNull { entry ->
                        SafBackupFolderHelper.readBackupFile(appContext, entry.uri).getOrNull()?.let {
                            Triple(it, savedFolder.first, savedFolder.second)
                        }
                    }
                } else emptyList()
                val dlEntries = SafBackupFolderHelper.findAllLocalBackupFilesBestEffort(appContext).mapNotNull { entry ->
                    SafBackupFolderHelper.readBackupFile(appContext, entry.uri).getOrNull()?.let {
                        Triple(it, null, null)
                    }
                }
                safEntries + dlEntries
            }
            if (candidateJsons.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = "No .mmbak backup file found automatically. Tap 'Pick .mmbak File' to choose it manually."
                )
                return@launch
            }
            var lastErr: String? = null
            for ((json, treeUri, folderName) in candidateJsons) {
                val backupPwdChars = backupPassword.toCharArray()
                val newPwdChars = newLoginPassword.toCharArray()
                val res = try {
                    financeRepository.resetPasswordFromBackupEnvelope(
                        envelopeJson = json,
                        rawPhone = rawPhone,
                        backupPassword = backupPwdChars,
                        newLoginPassword = newPwdChars,
                        sourceFolderTreeUri = treeUri,
                        sourceFolderDisplayName = folderName
                    )
                } finally {
                    backupPwdChars.fill('\u0000')
                    newPwdChars.fill('\u0000')
                }
                if (res.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        isAuthenticated = true,
                        isQuickLocked = false,
                        isLocalRegistryEmpty = false,
                        passwordInput = "",
                        confirmPasswordInput = "",
                        errorMessage = null,
                        statusMessage = "Password reset and all data restored! Auto-backup updated to your new password."
                    )
                    onDone()
                    return@launch
                } else {
                    lastErr = res.exceptionOrNull()?.message
                }
            }
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                errorMessage = lastErr ?: "Could not decrypt backup with that mobile number and backup password."
            )
        }
    }

    /**
     * Forgot Password Option 2 (explicit double-confirmed reset when no backup exists).
     */
    fun deleteLockedAccountStartFresh(rawPhone: String, onDone: () -> Unit = {}) {
        if (rawPhone.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter the locked mobile number to reset.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            financeRepository.deleteLockedLocalAccountByPhone(rawPhone)
                .onSuccess {
                    val empty = financeRepository.isLocalUserRegistryEmpty()
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        isLocalRegistryEmpty = empty,
                        selectedTab = 1,
                        phoneInput = rawPhone,
                        passwordInput = "",
                        confirmPasswordInput = "",
                        errorMessage = null,
                        statusMessage = "Locked local account removed. You can now create a fresh account with a new password."
                    )
                    onDone()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "No matching local account found."
                    )
                }
        }
    }

    private suspend fun countDiscoverableBackups(savedTreeUri: String?): Int {
        val safCount = if (!savedTreeUri.isNullOrBlank()) {
            SafBackupFolderHelper.findBackupFiles(appContext, savedTreeUri).size
        } else 0
        val localCount = SafBackupFolderHelper.findAllLocalBackupFilesBestEffort(appContext).size
        return safCount + localCount
    }

    private suspend fun tryAutoRestoreFromFolders(rawPhone: String, password: CharArray): Pair<Boolean, Int> {
        if (password.size < 8) return false to 0
        val savedFolder = financeRepository.getRestoreFolder()
        val safEntries = if (savedFolder != null && SafBackupFolderHelper.hasPersistedPermission(appContext, savedFolder.first)) {
            SafBackupFolderHelper.findBackupFiles(appContext, savedFolder.first).map { it to savedFolder }
        } else emptyList()
        val localEntries = SafBackupFolderHelper.findAllLocalBackupFilesBestEffort(appContext)
            .map { it to null }
        val candidates = localEntries + safEntries
        if (candidates.isEmpty()) return false to 0
        for ((entry, folderMeta) in candidates) {
            val json = SafBackupFolderHelper.readBackupFile(appContext, entry.uri).getOrNull() ?: continue
            val pwdCopy = password.copyOf()
            val res = try {
                financeRepository.restoreAndLoginFromBackupEnvelope(
                    envelopeJson = json,
                    rawPhone = rawPhone,
                    password = pwdCopy,
                    sourceFolderTreeUri = folderMeta?.first,
                    sourceFolderDisplayName = folderMeta?.second
                )
            } finally {
                pwdCopy.fill('\u0000')
            }
            if (res.isSuccess) return true to candidates.size
        }
        return false to candidates.size
    }

    fun onNameChange(value: String) {
        _uiState.value = _uiState.value.copy(displayName = value, errorMessage = null)
    }

    fun onProfilePhotoPicked(uri: Uri) {
        viewModelScope.launch {
            ProfilePhotoHelper.loadAndEncodeAvatar(appContext, uri)
                .onSuccess { b64 ->
                    _uiState.value = _uiState.value.copy(profilePhotoBase64 = b64, errorMessage = null)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.message ?: "Could not load selected photo.")
                }
        }
    }

    fun onRemoveProfilePhoto() {
        _uiState.value = _uiState.value.copy(profilePhotoBase64 = null)
    }

    fun onPhoneChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
        _uiState.value = _uiState.value.copy(phoneInput = filtered, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(passwordInput = value, errorMessage = null)
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(confirmPasswordInput = value, errorMessage = null)
    }

    fun onMigrateLegacyToggle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(migrateLegacyData = enabled)
    }

    fun signIn() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.phoneInput.isBlank() || state.passwordInput.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Enter your mobile number and password.")
            return
        }
        _uiState.value = state.copy(isBusy = true, errorMessage = null, statusMessage = null, duplicatePhoneDetected = false)
        viewModelScope.launch {
            val pwd = state.passwordInput.toCharArray()
            val result = try {
                financeRepository.loginWithPhone(state.phoneInput, pwd)
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (result.isSuccess) {
                pwd.fill('\u0000')
                autoBackupCoordinator.flushIfPending()
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    isLocalRegistryEmpty = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    errorMessage = null
                )
                return@launch
            }

            // Automatically check the static Downloads/MoneyManagerBackups folder (even if user didn't link manually)
            // plus any linked SAF folder for this user's encrypted backup.
            val existsLocally = financeRepository.hasLocalAccountForPhone(state.phoneInput)
            val (autoRestored, scannedCount) = try {
                if (!existsLocally && pwd.size >= 8) {
                    tryAutoRestoreFromFolders(state.phoneInput, pwd)
                } else false to 0
            } finally {
                pwd.fill('\u0000')
            }

            if (autoRestored) {
                // Silent internal restore — no extra banners or prompts shown!
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    isLocalRegistryEmpty = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    backupAttemptFailedRevealManual = false,
                    errorMessage = null,
                    statusMessage = null
                )
            } else {
                val hint = when {
                    !existsLocally && scannedCount == 0 ->
                        "No backup file found in ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}. Use 'Pick .mmbak' or 'Link Folder' below to choose your backup manually."
                    !existsLocally && scannedCount > 0 ->
                        "Invalid mobile number or password for the backup in ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}. You can also pick another .mmbak file manually."
                    else -> result.exceptionOrNull()?.message ?: "Invalid mobile number or password."
                }
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    passwordInput = "",
                    discoveredBackupCount = scannedCount.coerceAtLeast(_uiState.value.discoveredBackupCount),
                    backupAttemptFailedRevealManual = !existsLocally,
                    errorMessage = hint
                )
            }
        }
    }

    fun register() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.displayName.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Please enter your name.")
            return
        }
        if (state.passwordInput.length < 6) {
            _uiState.value = state.copy(errorMessage = "Password / passcode must be at least 6 characters.")
            return
        }
        if (state.passwordInput != state.confirmPasswordInput) {
            _uiState.value = state.copy(errorMessage = "Passwords do not match.")
            return
        }
        _uiState.value = state.copy(isBusy = true, errorMessage = null, statusMessage = null, duplicatePhoneDetected = false)
        viewModelScope.launch {
            val alreadyLocal = financeRepository.hasLocalAccountForPhone(state.phoneInput)
            if (alreadyLocal) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    duplicatePhoneDetected = true,
                    errorMessage = "This mobile number is already registered. Please Sign In or use a different mobile number."
                )
                return@launch
            }

            val pwd = state.passwordInput.toCharArray()
            // Guard against creating a duplicate fresh account when a matching backup already exists in the folder!
            val (backupExistsForSameUser, _) = try {
                if (pwd.size >= 8) tryAutoRestoreFromFolders(state.phoneInput, pwd) else false to 0
            } catch (_: Exception) {
                false to 0
            }
            if (backupExistsForSameUser) {
                pwd.fill('\u0000')
                // Silent internal restore directly without showing upload prompts or banners.
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    isLocalRegistryEmpty = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    backupAttemptFailedRevealManual = false,
                    errorMessage = null,
                    statusMessage = null
                )
                return@launch
            }

            val result = try {
                financeRepository.registerAccount(
                    displayName = state.displayName,
                    rawPhone = state.phoneInput,
                    password = pwd,
                    migrateLegacyDataIfPresent = state.migrateLegacyData,
                    profilePhotoBase64 = state.profilePhotoBase64
                )
            } finally {
                pwd.fill('\u0000')
            }
            result.onSuccess {
                // Immediately create Phone Storage/MoneyManagerBackUps/ and write the single lifetime backup file!
                if (SafBackupFolderHelper.hasRootStorageAccess(appContext)) {
                    SafBackupFolderHelper.ensureRootBackupDirExists(appContext)
                }
                if (financeRepository.autoBackupConfig.value.enabled) {
                    autoBackupCoordinator.flushIfPending()
                }
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    isLocalRegistryEmpty = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    errorMessage = null
                )
            }.onFailure { err ->
                val msg = err.message ?: "Could not create account."
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    duplicatePhoneDetected = msg.contains("already registered", ignoreCase = true),
                    errorMessage = msg
                )
            }
        }
    }

    fun onBiometricAuthenticated() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            financeRepository.unlockWithBiometricSession()
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        isAuthenticated = true,
                        isQuickLocked = false,
                        errorMessage = null
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Biometric unlock unavailable. Please sign in with your mobile number."
                    )
                }
        }
    }

    // --- 4-Digit Quick PIN & Biometric on Reopen ---

    fun onQuickPinDigit(digit: String) {
        val current = _uiState.value
        if (!current.quickPinEnabled || current.quickLockoutSeconds > 0L) return
        if (current.quickEnteredPin.length >= 4) return
        val next = current.quickEnteredPin + digit
        _uiState.value = current.copy(quickEnteredPin = next, quickErrorMessage = null)
        if (next.length == 4) {
            submitQuickPin(next)
        }
    }

    fun onQuickPinBackspace() {
        val current = _uiState.value
        if (current.quickEnteredPin.isEmpty()) return
        _uiState.value = current.copy(
            quickEnteredPin = current.quickEnteredPin.dropLast(1),
            quickErrorMessage = null
        )
    }

    private fun submitQuickPin(pinStr: String) {
        viewModelScope.launch {
            val chars = pinStr.toCharArray()
            val result = try {
                financeRepository.verifyPin(chars)
            } finally {
                chars.fill('\u0000')
            }
            when (result) {
                PinVerifyResult.Success -> {
                    val stillLocked = financeRepository.isQuickLocked.value
                    val loadErr = financeRepository.snapshotLoadError.value
                    _uiState.value = _uiState.value.copy(
                        isQuickLocked = stillLocked,
                        quickEnteredPin = "",
                        quickErrorMessage = if (stillLocked) loadErr ?: "Could not load your vault. Please try again." else null,
                        quickLockoutSeconds = 0L
                    )
                }
                is PinVerifyResult.InvalidPin -> {
                    val msg = if (result.lockoutSeconds > 0L) {
                        "Too many incorrect attempts. Try again in ${result.lockoutSeconds}s."
                    } else {
                        "Incorrect PIN. ${result.remainingAttemptsBeforeDelay} attempt(s) before cooldown."
                    }
                    _uiState.value = _uiState.value.copy(
                        quickEnteredPin = "",
                        quickErrorMessage = msg,
                        quickLockoutSeconds = result.lockoutSeconds
                    )
                    if (result.lockoutSeconds > 0L) {
                        startQuickLockoutTicker()
                    }
                }
                is PinVerifyResult.LockedOut -> {
                    _uiState.value = _uiState.value.copy(
                        quickEnteredPin = "",
                        quickErrorMessage = "Locked temporarily. Try again in ${result.remainingSeconds}s.",
                        quickLockoutSeconds = result.remainingSeconds
                    )
                    startQuickLockoutTicker()
                }
                PinVerifyResult.PinNotConfigured -> {
                    _uiState.value = _uiState.value.copy(isQuickLocked = false)
                }
            }
        }
    }

    fun onQuickBiometricSuccess() {
        viewModelScope.launch {
            financeRepository.unlockQuickSessionWithBiometric()
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isQuickLocked = false,
                        quickEnteredPin = "",
                        quickErrorMessage = null
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        quickErrorMessage = err.message ?: "Biometric unlock failed."
                    )
                }
        }
    }

    fun onSignOutFromQuickLock() {
        viewModelScope.launch {
            financeRepository.logout()
            _uiState.value = _uiState.value.copy(
                isAuthenticated = false,
                isQuickLocked = false,
                quickEnteredPin = "",
                quickErrorMessage = null,
                errorMessage = null
            )
        }
    }

    private fun startQuickLockoutTicker() {
        viewModelScope.launch {
            while (_uiState.value.quickLockoutSeconds > 0L) {
                delay(1000L)
                val next = (_uiState.value.quickLockoutSeconds - 1L).coerceAtLeast(0L)
                _uiState.value = _uiState.value.copy(
                    quickLockoutSeconds = next,
                    quickErrorMessage = if (next > 0L) "Locked temporarily. Try again in ${next}s." else null
                )
            }
        }
    }

    fun cycleThemeMode() {
        val current = financeRepository.settingsOnly.value.themeMode
        val next = when (current) {
            com.moneymanager.app.core.model.ThemeMode.SYSTEM -> com.moneymanager.app.core.model.ThemeMode.LIGHT
            com.moneymanager.app.core.model.ThemeMode.LIGHT -> com.moneymanager.app.core.model.ThemeMode.DARK
            com.moneymanager.app.core.model.ThemeMode.DARK -> com.moneymanager.app.core.model.ThemeMode.SYSTEM
        }
        viewModelScope.launch {
            financeRepository.updateGlobalThemeMode(next)
        }
    }

    fun recoverAllBackups() {
        viewModelScope.launch {
            val count = financeRepository.recoverAllRecoverable()
            _uiState.value = _uiState.value.copy(
                statusMessage = if (count > 0) "Recovered $count file(s) from backups." else "No recoverable backups available."
            )
        }
    }

    fun resetStorageAfterKeyLoss() {
        viewModelScope.launch {
            financeRepository.clearAllDataAuthenticated()
            _uiState.value = _uiState.value.copy(
                statusMessage = "Storage reset complete. You can now create a new account."
            )
        }
    }

    fun restoreFromBackup(envelopeJson: String, password: String) {
        viewModelScope.launch {
            try {
                val chars = password.toCharArray()
                val preview = try {
                    financeRepository.previewBackup(envelopeJson, chars)
                } finally {
                    chars.fill('\u0000')
                }
                financeRepository.applyBackupRestore(preview, recreateKeyIfLost = true)
                    .onSuccess {
                        _uiState.value = _uiState.value.copy(
                            statusMessage = "Backup restored (${preview.metadata.transactionCount} transactions).",
                            errorMessage = null
                        )
                    }
                    .onFailure { e ->
                        _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Restore failed.")
                    }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Failed to decrypt backup.")
            }
        }
    }
}
