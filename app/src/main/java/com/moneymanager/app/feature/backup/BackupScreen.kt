package com.moneymanager.app.feature.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.storage.FileHealthStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    state: BackupUiState,
    onCreateBackup: (password: String, confirm: String, onReady: (String) -> Unit) -> Unit,
    onDecryptBackup: (json: String, password: String) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissPreview: () -> Unit,
    onRunHealthCheck: () -> Unit,
    onRecoverAll: () -> Unit,
    onSetStatus: (String) -> Unit,
    onSetError: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExportDialog by remember { mutableStateOf(false) }
    var exportPayloadPending by remember { mutableStateOf<String?>(null) }
    var importEnvelopePending by remember { mutableStateOf<String?>(null) }

    val saveSafLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val content = exportPayloadPending
        exportPayloadPending = null
        if (uri != null && content != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            os.write(content.toByteArray(StandardCharsets.UTF_8))
                            os.flush()
                        } ?: error("Could not open destination URI.")
                    }
                }
                if (res.isSuccess) {
                    onSetStatus("Encrypted backup saved successfully.")
                } else {
                    onSetError("Failed to write backup: ${res.exceptionOrNull()?.message}")
                }
            }
        }
    }

    val openSafLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(StandardCharsets.UTF_8)
                            ?.use { it.readText() }
                    }
                }.getOrNull()
                if (!content.isNullOrBlank()) {
                    importEnvelopePending = content
                } else {
                    onSetError("Could not read selected backup file.")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup & Security Health") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (!state.statusMessage.isNullOrBlank()) {
                item {
                    PremiumCard(containerColor = AppColors.Income.copy(alpha = 0.14f)) {
                        Text(state.statusMessage, style = MaterialTheme.typography.bodySmall, color = AppColors.Income)
                    }
                }
            }
            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    PremiumCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(state.errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            // Export / Restore actions
            item {
                PremiumCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = AppColors.Teal)
                            Spacer(Modifier.width(8.dp))
                            Text("Encrypted Manual Backup (.mmbak)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Backups are encrypted with AES-256-GCM and a separate user password using PBKDF2-HMAC-SHA256 (210,000 iterations), independent of your device Keystore. Nothing is ever uploaded automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showExportDialog = true },
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Export Encrypted Backup")
                        }
                        OutlinedButton(
                            onClick = { openSafLauncher.launch(arrayOf("*/*")) },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Restore from Encrypted Backup")
                        }
                    }
                }
            }

            // Storage Health Report
            val report = state.healthReport
            if (report != null) {
                item {
                    PremiumCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Storage Integrity Diagnostics", style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    label = if (report.hasIssues) "Issues Found" else "Healthy",
                                    color = if (report.hasIssues) AppColors.Expense else AppColors.Income
                                )
                            }
                            Text(
                                "Keystore Key: ${if (report.keyPresent) "Present" else "MISSING"}  ·  Hardware-backed: ${if (report.isHardwareBacked) "Yes" else "Standard Keystore"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Encrypted files: ${report.entries.size}  ·  Orphaned temp files cleaned: ${report.orphanedTempFilesRemoved}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onRunHealthCheck, modifier = Modifier.weight(1f)) {
                                    Text("Re-verify Files")
                                }
                                if (report.corruptedFiles.any { it.hasValidBackup }) {
                                    Button(
                                        onClick = onRecoverAll,
                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Recover All") }
                                }
                            }
                        }
                    }
                }

                items(report.entries, key = { it.relativePath }) { entry ->
                    PremiumCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (entry.status == FileHealthStatus.HEALTHY) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (entry.status == FileHealthStatus.HEALTHY) AppColors.Income else AppColors.Expense
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(entry.relativePath, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        entry.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (entry.fileVersion != null) {
                                StatusPill("v${entry.fileVersion}", AppColors.DeepNavy)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showExportDialog) {
        var pwd by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Protect Backup with Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose a strong password (minimum 8 characters). Keep it safe — backups cannot be decrypted without it.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text("Backup Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("Confirm Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        onCreateBackup(pwd, confirm) { jsonStr ->
                            exportPayloadPending = jsonStr
                            saveSafLauncher.launch("money_manager_backup_${DateTimeUtils.todayIso()}.mmbak")
                        }
                    },
                    enabled = pwd.isNotBlank() && confirm.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Create & Save") }
            },
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("Cancel") } }
        )
    }

    if (importEnvelopePending != null) {
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importEnvelopePending = null },
            title = { Text("Decrypt Backup File") },
            text = {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Backup Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val env = importEnvelopePending ?: return@Button
                    importEnvelopePending = null
                    onDecryptBackup(env, pwd)
                }) { Text("Verify Backup") }
            },
            dismissButton = { TextButton(onClick = { importEnvelopePending = null }) { Text("Cancel") } }
        )
    }

    state.pendingPreview?.let { preview ->
        val m = preview.metadata
        AlertDialog(
            onDismissRequest = onDismissPreview,
            title = { Text("Confirm Restore?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup verified cleanly via SHA-256 and AES-256-GCM.", color = AppColors.Income, style = MaterialTheme.typography.labelMedium)
                    Text("Created: ${DateTimeUtils.formatDateTime(m.createdAt)}")
                    Text("Accounts: ${m.accountCount}")
                    Text("Categories: ${m.categoryCount}")
                    Text("Transactions: ${m.transactionCount}")
                    Text("Budgets: ${m.budgetCount}  ·  Goals: ${m.goalCount}  ·  Recurring: ${m.recurringCount}")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Your current dataset is snapshotted and preserved if restore fails.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Replace & Restore") }
            },
            dismissButton = { TextButton(onClick = onDismissPreview) { Text("Cancel") } }
        )
    }
}
