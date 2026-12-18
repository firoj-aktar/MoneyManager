package com.moneymanager.app.feature.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.device.SafBackupFileEntry
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.storage.FileHealthStatus
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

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
    onEnableAutoBackupFolder: (treeUri: Uri, password: String, confirm: String) -> Unit = { _, _, _ -> },
    onEnableDownloadsAutoBackup: (password: String, confirm: String) -> Unit = { _, _ -> },
    onRunAutoBackupNow: () -> Unit = {},
    onDisableAutoBackup: () -> Unit = {},
    onScanDownloadsForBackups: () -> Unit = {},
    onScanFolderForBackups: (treeUri: Uri) -> Unit = {},
    onReadScannedBackup: (SafBackupFileEntry, onLoaded: (String) -> Unit) -> Unit = { _, _ -> },
    onDismissScannedFiles: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExportDialog by remember { mutableStateOf(false) }
    var showDisableAutoConfirm by remember { mutableStateOf(false) }
    var showDownloadsAutoBackupDialog by remember { mutableStateOf(false) }
    var pendingAutoFolderUri by remember { mutableStateOf<Uri?>(null) }
    var exportPayloadPending by remember { mutableStateOf<String?>(null) }
    var importEnvelopePending by remember { mutableStateOf<String?>(null) }

    val autoFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            pendingAutoFolderUri = uri
        }
    }

    val scanFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onScanFolderForBackups(uri)
        }
    }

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

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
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

            // Auto-Backup Folder (Single lifetime encrypted file in Phone Storage/MoneyManagerBackUps)
            item {
                val cfg = state.autoBackupConfig
                val hasRootAccess = SafBackupFolderHelper.hasRootStorageAccess(context)
                PremiumCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = AppColors.Indigo)
                                Spacer(Modifier.width(8.dp))
                                Text("Auto-Backup Folder", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                label = if (cfg.enabled) "AUTO ON" else "OFF",
                                color = if (cfg.enabled) AppColors.Income else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Auto-saves your single encrypted backup file whenever you make changes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!hasRootAccess && cfg.folderTreeUri.isBlank()) {
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(SafBackupFolderHelper.buildAllFilesAccessIntent(context))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Allow MoneyManagerBackUps", maxLines = 1)
                            }
                        }
                        if (cfg.enabled) {
                            Surface(
                                color = AppColors.Income.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Folder: ${cfg.folderDisplayName.ifBlank { SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH }}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AppColors.Income
                                    )
                                    Text("File: ${SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    cfg.lastBackupAt?.let {
                                        Text(
                                            "Last saved: ${DateTimeUtils.formatDateTime(it)} (${cfg.lastBackupTxCount} tx)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    cfg.lastBackupError?.let {
                                        Text("Last error: $it", style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                                    }
                                }
                            }
                        }
                        val equalBtnShape = RoundedCornerShape(12.dp)
                        val equalBtnPad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        val equalBtnMod = Modifier.height(44.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showDownloadsAutoBackupDialog = true },
                                enabled = !state.isBusy,
                                shape = equalBtnShape,
                                contentPadding = equalBtnPad,
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo),
                                modifier = equalBtnMod.weight(1f)
                            ) {
                                Text("Password", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    autoFolderPickerLauncher.launch(SafBackupFolderHelper.buildInitialDownloadsHintUri())
                                },
                                enabled = !state.isBusy,
                                shape = equalBtnShape,
                                contentPadding = equalBtnPad,
                                modifier = equalBtnMod.weight(1f)
                            ) {
                                Text("Folder", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                        if (cfg.enabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRunAutoBackupNow,
                                    enabled = !state.isBusy,
                                    shape = equalBtnShape,
                                    contentPadding = equalBtnPad,
                                    modifier = equalBtnMod.weight(1f)
                                ) {
                                    Text("Backup Now", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                                Button(
                                    onClick = { showDisableAutoConfirm = true },
                                    enabled = !state.isBusy,
                                    shape = equalBtnShape,
                                    contentPadding = equalBtnPad,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppColors.Expense,
                                        contentColor = Color.White
                                    ),
                                    modifier = equalBtnMod.weight(1f)
                                ) {
                                    Text("Turn Off", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onScanDownloadsForBackups,
                                enabled = !state.isBusy,
                                shape = equalBtnShape,
                                contentPadding = equalBtnPad,
                                modifier = equalBtnMod.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Find Backup", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    scanFolderPickerLauncher.launch(SafBackupFolderHelper.buildInitialDownloadsHintUri())
                                },
                                enabled = !state.isBusy,
                                shape = equalBtnShape,
                                contentPadding = equalBtnPad,
                                modifier = equalBtnMod.weight(1f)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Browse", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                        // Simple plain-English legend explaining what each button does
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("• Password — set or change backup lock password", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Folder — choose a custom folder to save backups", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Backup Now — update your backup file immediately", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Find Backup — check MoneyManagerBackUps to restore", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("• Browse — pick any folder on your phone to restore", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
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
                            "Save a backup file anywhere on your phone, or restore an existing .mmbak file using your backup password.",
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

    if (showDownloadsAutoBackupDialog) {
        EnableAutoBackupPasswordDialog(
            title = "Backup Password",
            description = "Set a password (min 8 chars) to protect ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}/${SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME}. Remember it to restore later.",
            onDismiss = { showDownloadsAutoBackupDialog = false },
            onConfirm = { pwd, confirm ->
                showDownloadsAutoBackupDialog = false
                onEnableDownloadsAutoBackup(pwd, confirm)
            }
        )
    }

    pendingAutoFolderUri?.let { treeUri ->
        val folderName = remember(treeUri) { SafBackupFolderHelper.resolveFolderDisplayName(context, treeUri) }
        EnableAutoBackupPasswordDialog(
            title = "Enable Auto-Backup · $folderName",
            description = "Set a password (min 8 chars) to encrypt automatic backups inside '$folderName'. Remember this password to restore on a fresh install or new phone.",
            onDismiss = { pendingAutoFolderUri = null },
            onConfirm = { pwd, confirm ->
                pendingAutoFolderUri = null
                onEnableAutoBackupFolder(treeUri, pwd, confirm)
            }
        )
    }

    if (state.scannedFiles.isNotEmpty()) {
        CompactInteractiveDialog(
            title = "Backups Found (${state.scannedFiles.size})",
            onDismiss = onDismissScannedFiles,
            headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Teal),
            confirmButton = {
                TextButton(
                    onClick = onDismissScannedFiles,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Tap a backup file from '${state.scannedFolderName ?: "Folder"}' to decrypt & restore:",
                    style = MaterialTheme.typography.bodySmall
                )
                state.scannedFiles.forEach { entry ->
                    val modifiedLabel = if (entry.lastModifiedMs > 0L) {
                        DateTimeUtils.formatDateTime(Instant.ofEpochMilli(entry.lastModifiedMs).toString())
                    } else "Unknown date"
                    val sizeKb = (entry.sizeBytes / 1024L).coerceAtLeast(1L)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onReadScannedBackup(entry) { json ->
                                    importEnvelopePending = json
                                }
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$modifiedLabel · ${sizeKb} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDisableAutoConfirm) {
        ConfirmDialog(
            title = "Turn Off Auto-Backup?",
            message = "Automatic updates will stop, but existing .mmbak files in your folder will NOT be deleted.",
            confirmText = "Turn Off",
            isDestructive = true,
            onConfirm = {
                showDisableAutoConfirm = false
                onDisableAutoBackup()
            },
            onDismiss = { showDisableAutoConfirm = false }
        )
    }

    if (showExportDialog) {
        var pwd by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        CompactInteractiveDialog(
            title = "Protect Backup with Password",
            onDismiss = { showExportDialog = false },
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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Create & Save", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Choose a strong password (minimum 8 characters). Keep it safe — backups cannot be decrypted without it.",
                    style = MaterialTheme.typography.bodySmall
                )
                AppTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Backup Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PasswordStrengthHint(pwd)
                AppTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (importEnvelopePending != null) {
        var pwd by remember { mutableStateOf("") }
        CompactInteractiveDialog(
            title = "Decrypt Backup File",
            onDismiss = { importEnvelopePending = null },
            confirmButton = {
                Button(
                    onClick = {
                        val env = importEnvelopePending ?: return@Button
                        importEnvelopePending = null
                        onDecryptBackup(env, pwd)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Verify Backup", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { importEnvelopePending = null },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            AppTextField(
                value = pwd,
                onValueChange = { pwd = it },
                label = { Text("Backup Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    state.pendingPreview?.let { preview ->
        val m = preview.metadata
        CompactInteractiveDialog(
            title = "Confirm Restore?",
            onDismiss = onDismissPreview,
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Replace & Restore", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissPreview,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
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
        }
    }
}

@Composable
internal fun EnableAutoBackupPasswordDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onConfirm: (password: String, confirm: String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    CompactInteractiveDialog(
        title = title,
        onDismiss = onDismiss,
        headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Indigo),
        confirmButton = {
            Button(
                onClick = { onConfirm(pwd, confirm) },
                enabled = pwd.length >= 8 && pwd == confirm,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo)
            ) { Text("Save & Enable", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(description, style = MaterialTheme.typography.bodySmall)
            AppTextField(
                value = pwd,
                onValueChange = { pwd = it },
                label = { Text("Auto-Backup Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            PasswordStrengthHint(pwd)
            AppTextField(
                value = confirm,
                onValueChange = { confirm = it },
                label = { Text("Confirm Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PasswordStrengthHint(password: String) {
    if (password.isEmpty()) return
    val hasUpper = password.any { it.isUpperCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }
    val (label, color) = when {
        password.length >= 12 && hasUpper && hasDigit && hasSymbol -> "Strong password" to AppColors.Income
        password.length >= 10 && (hasDigit || hasUpper) -> "Good password (12+ with symbol recommended)" to AppColors.Teal
        password.length >= 8 -> "Fair — consider 12+ characters with numbers & symbols" to AppColors.Warning
        else -> "Too short (minimum 8 characters required)" to AppColors.Expense
    }
    Text(label, style = MaterialTheme.typography.labelSmall, color = color)
}
