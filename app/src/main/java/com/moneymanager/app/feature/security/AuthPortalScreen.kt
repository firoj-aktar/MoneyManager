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
import androidx.compose.foundation.shape.CircleShape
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
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.device.UserProfileAvatar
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
    onPickProfilePhoto: (Uri) -> Unit = {},
    onRemoveProfilePhoto: () -> Unit = {},
    onPhoneChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onMigrateLegacyToggle: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onBiometricSuccess: () -> Unit,
    onLinkBackupFolder: (Uri) -> Unit = {},
    onPickBackupFile: (Uri) -> Unit = {},
    onResetPasswordFromBackup: (rawPhone: String, backupPassword: String, newPassword: String, confirmPassword: String, fileUri: Uri?, onDone: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteLockedAccountStartFresh: (rawPhone: String, onDone: () -> Unit) -> Unit = { _, _ -> },
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onCycleTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    var showPassword by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var pickedResetUri by remember { mutableStateOf<Uri?>(null) }

    val resetFilePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pickedResetUri = uri
    }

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

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onPickProfilePhoto(uri)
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
                    colors = AppColors.HeaderGradient
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AppColors.Teal.copy(alpha = 0.16f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AppColors.TealLight.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = AppColors.TealLight, modifier = Modifier.size(13.dp))
                    Text("100% Offline", style = MaterialTheme.typography.labelSmall, color = AppColors.TealLight)
                }
            }
            Surface(
                onClick = onCycleTheme,
                color = Color.White.copy(alpha = 0.10f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.2f))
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
                        modifier = Modifier.size(15.dp)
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
        Spacer(Modifier.height(14.dp))
        if (state.selectedTab == 1 && !state.profilePhotoBase64.isNullOrBlank()) {
            UserProfileAvatar(
                displayName = state.displayName.ifBlank { "MM" },
                photoBase64 = state.profilePhotoBase64,
                size = 72.dp,
                backgroundColor = Color.White,
                contentColor = AppColors.Teal,
                borderColor = AppColors.TealLight,
                borderWidth = 2.5.dp,
                onClick = { avatarPickerLauncher.launch("image/*") }
            )
        } else {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(AppColors.EmeraldGradient)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Secure Vault",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Money Manager",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Private Neo-Bank Vault · AES-256-GCM Encrypted",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA7F3D0),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Sleek Segmented Pill Tab Toggle
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        listOf("Sign In", "Create Account").forEachIndexed { idx, label ->
                            val active = state.selectedTab == idx
                            Surface(
                                onClick = { onSelectTab(idx) },
                                shape = CircleShape,
                                color = if (active) AppColors.Teal else Color.Transparent,
                                shadowElevation = if (active) 3.dp else 0.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.selectedTab == 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserProfileAvatar(
                                displayName = state.displayName.ifBlank { "MM" },
                                photoBase64 = state.profilePhotoBase64,
                                size = 56.dp,
                                backgroundColor = AppColors.Teal.copy(alpha = 0.14f),
                                contentColor = AppColors.Teal,
                                borderColor = AppColors.Teal,
                                onClick = { avatarPickerLauncher.launch("image/*") }
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Profile Photo (optional)", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = { avatarPickerLauncher.launch("image/*") },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.heightIn(min = 28.dp)
                                    ) {
                                        Text(
                                            if (state.profilePhotoBase64 != null) "Change Photo" else "Upload Photo",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AppColors.Teal
                                        )
                                    }
                                    if (state.profilePhotoBase64 != null) {
                                        TextButton(
                                            onClick = onRemoveProfilePhoto,
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            modifier = Modifier.heightIn(min = 28.dp)
                                        ) {
                                            Text("Remove", style = MaterialTheme.typography.labelMedium, color = AppColors.Expense)
                                        }
                                    }
                                }
                            }
                        }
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
                        supportingText = { Text("10–15 digits · stored only as salted SHA-256 hash") },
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
                            { Text("Use 8+ characters to auto-save ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}/${SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME}.") }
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
                                        Text("Switch to Sign In →", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = if (state.selectedTab == 0) onSignIn else onRegister,
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.Teal,
                            contentColor = Color.White
                        ),
                        shape = CircleShape,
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

                    if (state.selectedTab == 0) {
                        TextButton(
                            onClick = { showForgotDialog = true },
                            enabled = !state.isBusy,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                "Forgot Password? Reset Options",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppColors.Indigo
                            )
                        }
                    }

                    // Strictly hide manual backup upload buttons/messages whenever a backup file
                    // is already discovered internally inside MoneyManagerBackUps/!
                    // Only show manual upload options when NO backup file is found (or decryption failed).
                    if (state.discoveredBackupCount == 0 || state.backupAttemptFailedRevealManual) {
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
                                    text = if (state.backupAttemptFailedRevealManual) {
                                        "Pick a Different Backup File"
                                    } else {
                                        "No Backup Found · Upload Manually"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppColors.Teal
                                )
                                Text(
                                    text = if (!state.hasRootStorageAccess) {
                                        "Allow storage access so MoneyManagerBackUps can be checked & auto-updated automatically, or pick your .mmbak file manually below."
                                    } else {
                                        "No backup file found in ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}. Choose your .mmbak backup file or folder manually."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!state.hasRootStorageAccess) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(SafBackupFolderHelper.buildAllFilesAccessIntent(context))
                                            }
                                        },
                                        enabled = !state.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp)
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Allow MoneyManagerBackUps Folder", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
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
                                        Text(if (state.restoreFolderName != null) "Change Folder" else "Choose Folder", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { filePickerLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                                        enabled = !state.isBusy,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Upload .mmbak", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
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

    if (showForgotDialog) {
        var resetMode by remember { mutableStateOf(0) } // 0 = Backup Restore, 1 = Start Fresh
        var resetPhone by remember { mutableStateOf(state.phoneInput) }
        var backupPwd by remember { mutableStateOf("") }
        var newPwd by remember { mutableStateOf("") }
        var confPwd by remember { mutableStateOf("") }
        var wipeConfirm by remember { mutableStateOf("") }

        CompactInteractiveDialog(
            title = "Reset Password (Offline Vault)",
            onDismiss = {
                showForgotDialog = false
                pickedResetUri = null
            },
            headerGradientColors = if (resetMode == 0) {
                listOf(AppColors.DeepNavy, AppColors.Indigo)
            } else {
                listOf(Color(0xFF991B1B), AppColors.Expense)
            },
            confirmButton = {
                if (resetMode == 0) {
                    Button(
                        onClick = {
                            onResetPasswordFromBackup(resetPhone, backupPwd, newPwd, confPwd, pickedResetUri) {
                                showForgotDialog = false
                                pickedResetUri = null
                            }
                        },
                        enabled = !state.isBusy && resetPhone.isNotBlank() && backupPwd.length >= 8 && newPwd.length >= 6 && newPwd == confPwd,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) { Text("Reset & Restore", style = MaterialTheme.typography.labelMedium) }
                } else {
                    Button(
                        onClick = {
                            onDeleteLockedAccountStartFresh(resetPhone) {
                                showForgotDialog = false
                                pickedResetUri = null
                            }
                        },
                        enabled = !state.isBusy && resetPhone.isNotBlank() && wipeConfirm == "RESET",
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense)
                    ) { Text("Delete & Start Fresh", style = MaterialTheme.typography.labelMedium) }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showForgotDialog = false
                        pickedResetUri = null
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { resetMode = 0 },
                        modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (resetMode == 0) "• From Backup" else "From Backup",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (resetMode == 0) AppColors.Teal else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { resetMode = 1 },
                        modifier = Modifier.weight(1f).heightIn(min = 36.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (resetMode == 1) "• Start Fresh" else "Start Fresh",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (resetMode == 1) AppColors.Expense else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (resetMode == 0) {
                    Text(
                        "Because Money Manager is 100% offline with zero servers, encrypted vault data can only be unlocked using your Backup Password (.mmbak). Your records stay intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppTextField(
                        value = resetPhone,
                        onValueChange = { resetPhone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }.take(20) },
                        label = { Text("Registered Mobile Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { resetFilePickerLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (pickedResetUri != null) "Backup File Selected ✓ (Tap to change)"
                            else "Pick .mmbak File (or leave blank to auto-find)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    AppTextField(
                        value = backupPwd,
                        onValueChange = { backupPwd = it },
                        label = { Text("Backup Password (8+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        label = { Text("New Login Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = confPwd,
                        onValueChange = { confPwd = it },
                        label = { Text("Confirm New Login Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "WARNING: Without your password or an encrypted .mmbak backup, your old local vault cannot be decrypted. Proceeding permanently deletes ONLY that locked local account so you can register again fresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Expense
                    )
                    AppTextField(
                        value = resetPhone,
                        onValueChange = { resetPhone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }.take(20) },
                        label = { Text("Locked Mobile Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = wipeConfirm,
                        onValueChange = { wipeConfirm = it },
                        label = { Text("Type RESET to confirm deletion") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Text(state.errorMessage, style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                }
            }
        }
    }
}
