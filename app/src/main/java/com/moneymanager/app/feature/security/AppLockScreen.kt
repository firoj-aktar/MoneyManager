package com.moneymanager.app.feature.security

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.device.UserProfileAvatar
import com.moneymanager.app.core.storage.StorageHealthReport

@Composable
fun AppLockScreen(
    state: AppLockUiState,
    userDisplayName: String = "",
    userPhotoBase64: String? = null,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricSuccess: () -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val canBiometric = remember(context, state.biometricEnabled) {
        if (!state.biometricEnabled) return@remember false
        val bm = BiometricManager.from(context)
        bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt() {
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
            .setTitle("Unlock Money Manager")
            .setSubtitle("Authenticate to access your encrypted finances")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(canBiometric, state.isLocked) {
        if (canBiometric && state.isLocked && state.lockoutRemainingSeconds == 0L) {
            showBiometricPrompt()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    AppColors.HeaderGradient
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            if (!userPhotoBase64.isNullOrBlank()) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UserProfileAvatar(
                        displayName = userDisplayName.ifBlank { "MM" },
                        photoBase64 = userPhotoBase64,
                        size = 78.dp,
                        backgroundColor = Color.White,
                        contentColor = AppColors.Teal,
                        borderColor = AppColors.TealLight,
                        borderWidth = 2.5.dp
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AppColors.Teal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(AppColors.EmeraldGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = userDisplayName.ifBlank { "Money Manager" },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.pinEnabled) "Enter your ${state.expectedPinLength}-digit PIN to unlock"
                else "Verify with biometrics to reopen",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB8C7DC)
            )
            Spacer(Modifier.height(28.dp))

            if (state.pinEnabled) {
                // PIN dots
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(state.expectedPinLength) { idx ->
                        val filled = idx < state.enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) AppColors.TealLight else Color.White.copy(alpha = 0.25f))
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = state.errorMessage ?: "Session active · Encrypted offline vault",
                style = MaterialTheme.typography.bodySmall,
                color = if (state.errorMessage != null) Color(0xFFFF8A8A) else Color(0xFF9FB2CC),
                textAlign = TextAlign.Center
            )
        }

        if (state.pinEnabled) {
            // Numeric PIN Pad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(if (canBiometric) "BIO" else "", "0", "DEL")
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (row in rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (key in row) {
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(72.dp))
                            } else {
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "DEL" -> onBackspace()
                                            "BIO" -> showBiometricPrompt()
                                            else -> onDigit(key)
                                        }
                                    },
                                    enabled = state.lockoutRemainingSeconds == 0L || key == "BIO",
                                    shape = CircleShape,
                                    color = when (key) {
                                        "BIO" -> AppColors.Teal.copy(alpha = 0.22f)
                                        "DEL" -> AppColors.Warning.copy(alpha = 0.16f)
                                        else -> Color.White.copy(alpha = 0.13f)
                                    },
                                    border = BorderStroke(
                                        1.1.dp,
                                        when (key) {
                                            "BIO" -> AppColors.TealLight.copy(alpha = 0.65f)
                                            "DEL" -> AppColors.Warning.copy(alpha = 0.55f)
                                            else -> Color.White.copy(alpha = 0.22f)
                                        }
                                    ),
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Backspace",
                                                tint = Color(0xFFFCD34D)
                                            )
                                            "BIO" -> Icon(
                                                imageVector = Icons.Rounded.Fingerprint,
                                                contentDescription = "Unlock with biometrics",
                                                tint = AppColors.TealLight,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            else -> Text(
                                                text = key,
                                                color = Color.White,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (onSignOut != null) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Sign Out / Use Mobile Number", color = Color(0xFF9FB2CC))
                    }
                }
            }
        } else {
            // Biometric-only reopen unlock mode
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { showBiometricPrompt() },
                    enabled = canBiometric,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Biometrics")
                }
                if (onSignOut != null) {
                    TextButton(onClick = onSignOut) {
                        Text("Sign Out / Use Mobile Number", color = Color(0xFF9FB2CC))
                    }
                }
            }
        }
    }
}

@Composable
fun StorageRecoveryScreen(
    report: StorageHealthReport,
    errorMessage: String?,
    statusMessage: String?,
    onRecoverAll: () -> Unit,
    onRestoreBackup: (envelopeJson: String, password: String) -> Unit,
    onResetFresh: () -> Unit
) {
    val context = LocalContext.current
    var pendingJson by remember { mutableStateOf<String?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (content != null) {
                pendingJson = content
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = AppColors.Expense,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (report.keyLostWithExistingData) "Encryption Key Unavailable" else "Storage Integrity Alert",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        PremiumCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (report.keyLostWithExistingData) {
                        "Encrypted financial files exist on this device, but the Android Keystore master key is missing. Original encrypted files cannot be decrypted without the original key and will NOT be silently overwritten."
                    } else {
                        "One or more encrypted data files failed integrity verification. Damaged files are preserved safely for inspection."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = AppColors.Income)
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = AppColors.Expense)
                }
            }
        }

        report.corruptedFiles.forEach { entry ->
            PremiumCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entry.relativePath, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${entry.status.name}: ${entry.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Expense
                    )
                    if (entry.hasValidBackup) {
                        Text(
                            "Verified local .bak recovery snapshot available.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Income
                        )
                    }
                }
            }
        }

        if (!report.keyLostWithExistingData && report.corruptedFiles.any { it.hasValidBackup }) {
            Button(
                onClick = onRecoverAll,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Recover from Verified Local Backups")
            }
        }

        OutlinedButton(
            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Restore from Encrypted Backup (.mmbak)")
        }

        TextButton(
            onClick = { showResetConfirm = true },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Erase Encrypted Data & Start Fresh", color = AppColors.Expense)
        }
    }

    if (pendingJson != null) {
        CompactInteractiveDialog(
            title = "Enter Backup Password",
            onDismiss = { pendingJson = null; backupPassword = "" },
            confirmButton = {
                Button(
                    onClick = {
                        val jsonData = pendingJson ?: return@Button
                        val pwd = backupPassword
                        pendingJson = null
                        backupPassword = ""
                        onRestoreBackup(jsonData, pwd)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) {
                    Text("Decrypt & Restore", style = MaterialTheme.typography.labelMedium)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingJson = null; backupPassword = "" },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            AppTextField(
                value = backupPassword,
                onValueChange = { backupPassword = it },
                label = { Text("Backup Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Start Fresh?",
            message = "This permanently deletes existing encrypted files that cannot be opened and creates a new Android Keystore key. Only proceed if you have no backup to restore.",
            confirmText = "Erase & Reset",
            isDestructive = true,
            onConfirm = {
                showResetConfirm = false
                onResetFresh()
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}
