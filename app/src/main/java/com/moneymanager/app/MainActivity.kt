package com.moneymanager.app

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.MoneyManagerTheme
import com.moneymanager.app.feature.navigation.MoneyManagerNavHost
import com.moneymanager.app.feature.security.AppLockScreen
import com.moneymanager.app.feature.security.AppLockUiState
import com.moneymanager.app.feature.security.AuthPortalScreen
import com.moneymanager.app.feature.security.AuthPortalViewModel
import com.moneymanager.app.feature.security.StorageRecoveryScreen
import dagger.hilt.android.AndroidEntryPoint

/**
 * Extends FragmentActivity (required by androidx.biometric.BiometricPrompt).
 *
 * Session gating:
 * - Logged out (no session, manual Sign Out, or after phone restart) -> [AuthPortalScreen]
 * - Long-term session active + Quick PIN / Biometric enabled -> [AppLockScreen]
 * - Long-term session active + unlocked -> [MoneyManagerNavHost]
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 12+ tapjacking defense: block non-system overlay windows from obscuring PIN/vault UI.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setHideOverlayWindows(true)
        }
        enableEdgeToEdge()
        setContent {
            val authViewModel: AuthPortalViewModel = hiltViewModel()
            val authState by authViewModel.uiState.collectAsStateWithLifecycle()
            val settings by authViewModel.settingsFlow.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        authViewModel.refreshBackupDiscovery()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val isProtectedScreen = !authState.isAuthenticated || authState.isQuickLocked
            LaunchedEffect(settings.screenCaptureProtection, isProtectedScreen) {
                if (settings.screenCaptureProtection || isProtectedScreen) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MoneyManagerTheme(
                themeMode = settings.themeMode,
                language = settings.language
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val report = authState.healthReport
                    when {
                        authState.isInitializing -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LoadingView(label = "Opening encrypted vault...")
                            }
                        }
                        report != null && (report.keyLostWithExistingData || report.hasIssues) -> {
                            StorageRecoveryScreen(
                                report = report,
                                errorMessage = authState.errorMessage,
                                statusMessage = authState.statusMessage,
                                onRecoverAll = authViewModel::recoverAllBackups,
                                onRestoreBackup = authViewModel::restoreFromBackup,
                                onResetFresh = authViewModel::resetStorageAfterKeyLoss
                            )
                        }
                        !authState.isAuthenticated -> {
                            AuthPortalScreen(
                                state = authState,
                                onSelectTab = authViewModel::selectTab,
                                onNameChange = authViewModel::onNameChange,
                                onPickProfilePhoto = authViewModel::onProfilePhotoPicked,
                                onRemoveProfilePhoto = authViewModel::onRemoveProfilePhoto,
                                onPhoneChange = authViewModel::onPhoneChange,
                                onPasswordChange = authViewModel::onPasswordChange,
                                onConfirmPasswordChange = authViewModel::onConfirmPasswordChange,
                                onMigrateLegacyToggle = authViewModel::onMigrateLegacyToggle,
                                onSignIn = authViewModel::signIn,
                                onRegister = authViewModel::register,
                                onBiometricSuccess = authViewModel::onBiometricAuthenticated,
                                onLinkBackupFolder = authViewModel::linkRestoreBackupFolder,
                                onPickBackupFile = authViewModel::restoreFromPickedBackupFile,
                                onResetPasswordFromBackup = authViewModel::resetPasswordFromBackup,
                                onDeleteLockedAccountStartFresh = authViewModel::deleteLockedAccountStartFresh,
                                themeMode = settings.themeMode,
                                onCycleTheme = authViewModel::cycleThemeMode
                            )
                        }
                        authState.isQuickLocked -> {
                            AppLockScreen(
                                state = AppLockUiState(
                                    isInitializing = false,
                                    isLocked = true,
                                    pinEnabled = authState.quickPinEnabled,
                                    expectedPinLength = 4,
                                    biometricEnabled = authState.quickBiometricEnabled,
                                    enteredPin = authState.quickEnteredPin,
                                    errorMessage = authState.quickErrorMessage,
                                    lockoutRemainingSeconds = authState.quickLockoutSeconds
                                ),
                                userDisplayName = authState.quickUserDisplayName,
                                userPhotoBase64 = settings.profilePhotoBase64,
                                onDigit = authViewModel::onQuickPinDigit,
                                onBackspace = authViewModel::onQuickPinBackspace,
                                onBiometricSuccess = authViewModel::onQuickBiometricSuccess,
                                onSignOut = authViewModel::onSignOutFromQuickLock
                            )
                        }
                        else -> {
                            MoneyManagerNavHost()
                        }
                    }
                }
            }
        }
    }
}
