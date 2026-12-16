package com.moneymanager.app.feature.security

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.model.ThemeMode

/**
 * Offline multi-account authentication portal.
 *
 * Strictly displays ZERO account names, phone numbers, balances, or financial data
 * until the user authenticates with their mobile number + password (or enabled biometric
 * for the previously locked account).
 */
@Composable
fun AuthPortalScreen(
    state: AuthPortalUiState,
    onSelectTab: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onMigrateLegacyToggle: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onBiometricSuccess: () -> Unit,
    onLinkBackupFolder: (Uri) -> Unit = {},
    onPickBackupFile: (Uri) -> Unit = {},
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onCycleTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    var showPassword by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onLinkBackupFolder(uri)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickBackupFile(uri)
    }

    val canBiometric = remember(context, state.biometricQuickUnlockAvailable) {
        if (!state.biometricQuickUnlockAvailable) return@remember false
        val bm = BiometricManager.from(context)
        bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometric() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onBiometricSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Your Vault")
            .setSubtitle("Verify your identity to access your private account")
            .setNegativeButtonText("Use Mobile Number")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(info)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AppColors.DeepNavy, Color(0xFF15375C), Color(0xFF0E4D56))
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                onClick = onCycleTheme,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (themeMode) {
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        },
                        contentDescription = "Switch theme",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = when (themeMode) {
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                            ThemeMode.SYSTEM -> "Auto"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AppColors.Teal.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Secure Vault",
                tint = AppColors.TealLight,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Money Manager",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Private Offline Accounts Â· Isolated AES-256-GCM Vaults",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD8E8),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TabRow(selectedTabIndex = state.selectedTab) {
                    Tab(
                        selected = state.selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        text = { Text("Sign In") }
                    )
                    Tab(
                        selected = state.selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        text = { Text("Create Account") }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.selectedTab == 1) {
                        AppTextField(
                            value = state.displayName,
                            onValueChange = onNameChange,
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AppTextField(
                        value = state.phoneInput,
                        onValueChange = onPhoneChange,
                        label = { Text("Mobile Number") },
                        placeholder = { Text("e.g. 9876543210") },
                        supportingText = { Text("10â€“15 digits Â· stored only as salted SHA-256 hash") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    AppTextField(
                        value = state.passwordInput,
                        onValueChange = onPasswordChange,
                        label = { Text(if (state.selectedTab == 0) "Password / Passcode" else "Create Password / Passcode") },
                        placeholder = { Text(if (state.selectedTab == 0) "Enter your password" else "8+ chars for instant auto-backup") },
                        supportingText = if (state.selectedTab == 1) {
                            { Text("Use 8+ characters to automatically create & update encrypted backup in Downloads/MoneyManagerBackups.") }
                        } else null,
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.selectedTab == 1) {
                        AppTextField(
                            value = state.confirmPasswordInput,
                            onValueChange = onConfirmPasswordChange,
                            label = { Text("Confirm Password / Passcode") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.hasLegacyData) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = state.migrateLegacyData,
                                    onCheckedChange = onMigrateLegacyToggle
                                )
                                Text(
                                    "Move existing offline records on this device into this account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (state.selectedTab == 1 && state.discoveredBackupCount > 0) {
                        Surface(
                            color = AppColors.Indigo.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "${state.discoveredBackupCount} previous backup(s) found! Use Sign In with your old number & password to restore automatically instead of creating a new account.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.Indigo,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onSelectTab(0) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Sign In", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    if (!state.statusMessage.isNullOrBlank()) {
                        Surface(
                            color = AppColors.Income.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.Income,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!state.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (state.duplicatePhoneDetected) {
                                    TextButton(
                                        onClick = { onSelectTab(0) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 30.dp)
                                    ) {
                                        Text("Switch to Sign In â†’", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = if (state.selectedTab == 0) onSignIn else onRegister,
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (state.selectedTab == 0) "Sign In" else "Create Secure Account",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (state.selectedTab == 0 && canBiometric) {
                        OutlinedButton(
                            onClick = { launchBiometric() },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = AppColors.Teal)
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock with Biometrics")
                        }
                    }

                    // Reinstalled app recovery card (1-tap folder grant required by Android 10+ Scoped Storage)
                    Surface(
                        color = AppColors.Teal.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    state.restoreFolderName != null ->
                                        "Backup folder linked: ${state.restoreFolderName} (${state.discoveredBackupCount} file(s))"
                                    state.discoveredBackupCount > 0 ->
                                        "Auto-found ${state.discoveredBackupCount} backup(s) in Downloads/MoneyManagerBackups!"
                                    else ->
                                        "Reinstalled app? Restore Account & Old Data"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = AppColors.Teal
                            )
                            Text(
                                text = if (state.discoveredBackupCount > 0) {
                                    "Sign In automatically loads your matching backup file â€” or pick a file / folder manually below."
                                } else {
                                    "Sign In checks Downloads/MoneyManagerBackups automatically first. If not found, pick your local backup file or link the folder below."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { folderPickerLauncher.launch(SafBackupFolderHelper.buildInitialDownloadsHintUri()) },
                                    enabled = !state.isBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 34.dp)
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (state.restoreFolderName != null) "Change Folder" else "Link Folder", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { filePickerLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                                    enabled = !state.isBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 34.dp)
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pick .mmbak", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Each mobile number gets its own separately encrypted storage folder.\nNo data is displayed until you sign in, and nothing is sent to any server.",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFB5C7DB),
            textAlign = TextAlign.Center
        )
    }
}
