package com.moneymanager.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.MoneyManagerTheme
import com.moneymanager.app.feature.navigation.MoneyManagerNavHost
import com.moneymanager.app.feature.security.AuthPortalScreen
import com.moneymanager.app.feature.security.AuthPortalViewModel
import com.moneymanager.app.feature.security.StorageRecoveryScreen
import dagger.hilt.android.AndroidEntryPoint

/**
 * Extends FragmentActivity (required by androidx.biometric.BiometricPrompt).
 *
 * Strictly gates the entire app behind [AuthPortalScreen]: no financial screens or
 * decrypted data are ever rendered or kept in memory until a user authenticates.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val authViewModel: AuthPortalViewModel = hiltViewModel()
            val authState by authViewModel.uiState.collectAsStateWithLifecycle()
            val settings by authViewModel.settingsFlow.collectAsStateWithLifecycle()

            LaunchedEffect(settings.screenCaptureProtection, authState.isAuthenticated) {
                if (settings.screenCaptureProtection || !authState.isAuthenticated) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MoneyManagerTheme(themeMode = settings.themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val report = authState.healthReport
                    when {
                        authState.isInitializing -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LoadingView(label = "Preparing encrypted vault...")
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
                                onPhoneChange = authViewModel::onPhoneChange,
                                onPasswordChange = authViewModel::onPasswordChange,
                                onConfirmPasswordChange = authViewModel::onConfirmPasswordChange,
                                onMigrateLegacyToggle = authViewModel::onMigrateLegacyToggle,
                                onSignIn = authViewModel::signIn,
                                onRegister = authViewModel::register,
                                onBiometricSuccess = authViewModel::onBiometricAuthenticated,
                                themeMode = settings.themeMode,
                                onCycleTheme = authViewModel::cycleThemeMode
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
