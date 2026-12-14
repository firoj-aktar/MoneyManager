package com.moneymanager.app.feature.settings

import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.model.AutoLockTimeout
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.ThemeMode

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onOpenAccounts: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBackup: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetCurrency: (CurrencyCode) -> Unit,
    onSetDateFormat: (DateFormatPreference) -> Unit,
    onSetAutoLock: (AutoLockTimeout) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetHideBalanceOnLaunch: (Boolean) -> Unit,
    onSetScreenCaptureProtection: (Boolean) -> Unit,
    onSetDefaultAccount: (String?) -> Unit,
    onSetDefaultExpenseCategory: (String?) -> Unit,
    onSetupOrChangePin: (String, String) -> Unit,
    onDisablePin: (String) -> Unit,
    onChangePassword: (String, String, String) -> Unit = { _, _, _ -> },
    onLogout: () -> Unit = {},
    onLockNow: () -> Unit,
    onClearAllData: (String) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val biometricAvailable = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var dialogMode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Settings", style = MaterialTheme.typography.headlineSmall) }

            // Signed-in Account Card
            state.activeUser?.let { user ->
                item {
                    PremiumCard(containerColor = AppColors.DeepNavy) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.Person,
                                tint = AppColors.TealLight,
                                backgroundColor = AppColors.Teal.copy(alpha = 0.25f)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "Mobile: ${user.maskedPhone} · Isolated vault",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD8E8)
                                )
                            }
                            TextButton(onClick = onLogout) {
                                Text("Sign Out", color = AppColors.TealLight)
                            }
                        }
                    }
                }
            }

            // Management Modules
            item { Text("Manage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow("Accounts", "Cash, bank, wallet & archived accounts", Icons.Rounded.AccountBalance, AppColors.DeepNavy, onOpenAccounts)
                        NavSettingRow("Categories", "Income & expense categories, icons & colors", Icons.Rounded.Category, AppColors.Teal, onOpenCategories)
                        NavSettingRow("Savings Goals", "Targets & non-double-counted contributions", Icons.Rounded.Savings, AppColors.Savings, onOpenGoals)
                        NavSettingRow("Recurring Rules", "Schedules & idempotent review queue", Icons.Rounded.EventRepeat, AppColors.Warning, onOpenRecurring)
                        NavSettingRow("Backup & Storage Health", "Encrypted .mmbak export, restore & recovery", Icons.Rounded.Backup, AppColors.Income, onOpenBackup)
                    }
                }
            }

            // Preferences
            item { Text("Preferences", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow("Theme", state.settings.themeMode.label, Icons.Rounded.Palette, AppColors.DeepNavy) { dialogMode = "theme" }
                        NavSettingRow("Currency", state.settings.currency.label, Icons.Rounded.AccountBalance, AppColors.Teal) { dialogMode = "currency" }
                        NavSettingRow("Date Format", state.settings.dateFormat.sampleLabel, Icons.Rounded.Info, AppColors.Savings) { dialogMode = "date" }
                        NavSettingRow(
                            "Default Account",
                            state.accounts.find { it.accountId == state.settings.defaultAccountId }?.accountName ?: "None",
                            Icons.Rounded.AccountBalance,
                            AppColors.DeepNavy
                        ) { dialogMode = "default_acc" }
                        NavSettingRow(
                            "Default Expense Category",
                            state.expenseCategories.find { it.categoryId == state.settings.defaultExpenseCategoryId }?.name ?: "None",
                            Icons.Rounded.Category,
                            AppColors.Expense
                        ) { dialogMode = "default_cat" }
                    }
                }
            }

            // Security
            item { Text("Security & Privacy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow(
                            "Change Account Password",
                            "Re-wraps your private vault encryption key",
                            Icons.Rounded.Lock,
                            AppColors.DeepNavy
                        ) { dialogMode = "change_pwd" }
                        NavSettingRow("Auto-Lock Timeout", state.settings.autoLockTimeout.label, Icons.Rounded.Security, AppColors.Teal) { dialogMode = "autolock" }
                        SwitchSettingRow(
                            title = "Biometric Quick Unlock",
                            subtitle = if (biometricAvailable) "Unlock this account using fingerprint / face" else "No biometric enrolled on device",
                            icon = Icons.Rounded.Fingerprint,
                            checked = state.activeUser?.biometricEnabled == true && biometricAvailable,
                            enabled = biometricAvailable,
                            onCheckedChange = onSetBiometric
                        )
                        NavSettingRow("Lock Vault Now", "Wipes decrypted data & key from memory", Icons.Rounded.Lock, AppColors.DeepNavy, onLockNow)
                        NavSettingRow("Sign Out / Switch Account", "Hides all data until next sign-in", Icons.AutoMirrored.Rounded.Logout, AppColors.Warning, onLogout)

                        SwitchSettingRow(
                            title = "Hide Balance on Launch",
                            subtitle = "Mask balances until you tap the eye toggle",
                            icon = Icons.Rounded.Security,
                            checked = state.settings.hideBalanceOnLaunch,
                            enabled = true,
                            onCheckedChange = onSetHideBalanceOnLaunch
                        )
                        SwitchSettingRow(
                            title = "Block Screenshots & Recents",
                            subtitle = "Enables Android FLAG_SECURE protection",
                            icon = Icons.Rounded.Security,
                            checked = state.settings.screenCaptureProtection,
                            enabled = true,
                            onCheckedChange = onSetScreenCaptureProtection
                        )
                    }
                }
            }

            // Data & About
            item { Text("Data & About", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow("Privacy & Security Info", "100% offline · AES-256-GCM · No database", Icons.Rounded.Security, AppColors.Income) { dialogMode = "privacy" }
                        NavSettingRow("About Money Manager", "Version ${BuildConfig.VERSION_NAME}", Icons.Rounded.Info, AppColors.Savings) { dialogMode = "about" }
                        NavSettingRow("Clear All Application Data", "Permanently wipe encrypted files & reset key", Icons.Rounded.DeleteForever, AppColors.Expense) { dialogMode = "clear_all" }
                    }
                }
            }
        }
    }

    when (dialogMode) {
        "theme" -> RadioPickerDialog(
            title = "Application Theme",
            options = ThemeMode.entries.map { it to it.label },
            selected = state.settings.themeMode,
            onSelect = { onSetTheme(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "currency" -> RadioPickerDialog(
            title = "Currency",
            options = CurrencyCode.entries.map { it to it.label },
            selected = state.settings.currency,
            onSelect = { onSetCurrency(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "date" -> RadioPickerDialog(
            title = "Date Format",
            options = DateFormatPreference.entries.map { it to it.sampleLabel },
            selected = state.settings.dateFormat,
            onSelect = { onSetDateFormat(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "autolock" -> RadioPickerDialog(
            title = "Auto-Lock Timeout",
            options = AutoLockTimeout.entries.map { it to it.label },
            selected = state.settings.autoLockTimeout,
            onSelect = { onSetAutoLock(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "default_acc" -> RadioPickerDialog(
            title = "Default Account",
            options = listOf(null to "None") + state.accounts.map { it.accountId to it.accountName },
            selected = state.settings.defaultAccountId,
            onSelect = { onSetDefaultAccount(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "default_cat" -> RadioPickerDialog(
            title = "Default Expense Category",
            options = listOf(null to "None") + state.expenseCategories.map { it.categoryId to it.name },
            selected = state.settings.defaultExpenseCategoryId,
            onSelect = { onSetDefaultExpenseCategory(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
        "pin_setup" -> {
            var pin by remember { mutableStateOf("") }
            var confirm by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogMode = null },
                title = { Text(if (state.pinEnabled) "Change PIN" else "Create App PIN") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Enter a 4–6 digit PIN. Only a salted PBKDF2-HMAC-SHA256 verifier is stored.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = pin, onValueChange = { if (it.length <= 6) pin = it.filter(Char::isDigit) },
                            label = { Text("New PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirm, onValueChange = { if (it.length <= 6) confirm = it.filter(Char::isDigit) },
                            label = { Text("Confirm PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { onSetupOrChangePin(pin, confirm); dialogMode = null }) { Text("Save PIN") }
                },
                dismissButton = { TextButton(onClick = { dialogMode = null }) { Text("Cancel") } }
            )
        }
        "pin_disable" -> {
            var pin by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogMode = null },
                title = { Text("Disable PIN Lock") },
                text = {
                    OutlinedTextField(
                        value = pin, onValueChange = { if (it.length <= 6) pin = it.filter(Char::isDigit) },
                        label = { Text("Enter Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = { onDisablePin(pin); dialogMode = null }) { Text("Verify & Disable") }
                },
                dismissButton = { TextButton(onClick = { dialogMode = null }) { Text("Cancel") } }
            )
        }
        "change_pwd" -> {
            var cur by remember { mutableStateOf("") }
            var nxt by remember { mutableStateOf("") }
            var conf by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogMode = null },
                title = { Text("Change Account Password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cur, onValueChange = { cur = it },
                            label = { Text("Current Password / Passcode") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = nxt, onValueChange = { nxt = it },
                            label = { Text("New Password (min 6 chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = conf, onValueChange = { conf = it },
                            label = { Text("Confirm New Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { onChangePassword(cur, nxt, conf); dialogMode = null }) { Text("Update") }
                },
                dismissButton = { TextButton(onClick = { dialogMode = null }) { Text("Cancel") } }
            )
        }
        "clear_all" -> {
            var pwd by remember { mutableStateOf("") }
            var confirmText by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogMode = null },
                title = { Text("Clear This Account's Data?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "This permanently deletes all accounts, transactions, budgets, and goals inside your signed-in account ONLY. Other mobile-number accounts on this device are unaffected. Type DELETE to confirm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Expense
                        )
                        OutlinedTextField(
                            value = pwd, onValueChange = { pwd = it },
                            label = { Text("Account Password / Passcode") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmText, onValueChange = { confirmText = it },
                            label = { Text("Type DELETE") },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onClearAllData(pwd); dialogMode = null },
                        enabled = confirmText == "DELETE" && pwd.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense)
                    ) { Text("Erase My Data") }
                },
                dismissButton = { TextButton(onClick = { dialogMode = null }) { Text("Cancel") } }
            )
        }
        "privacy" -> AlertDialog(
            onDismissRequest = { dialogMode = null },
            title = { Text("Privacy & Security Architecture") },
            text = {
                Text(
                        "• 100% offline: no INTERNET permission is declared.\n" +
                        "• Multi-account isolation: each mobile number is stored only as a salted SHA-256 hash and gets its own encrypted vault folder (users/<userId>/) protected by a unique random 256-bit DEK.\n" +
                        "• Strict privacy gate: no financial data is loaded or shown while signed out or locked; DEKs & caches are wiped on logout.\n" +
                        "• Zero databases: no SQLite, Room, Realm, or cloud backend.\n" +
                        "• Atomic writes with fsync, post-write validation, and .bak recovery.\n" +
                        "• Android Auto Backup and cloud extraction are disabled.\n" +
                        "• Login passwords use PBKDF2-HMAC-SHA256 (120,000 iterations) + per-account exponential lockout.\n" +
                        "• Manual backups use a separate password + PBKDF2 (210,000 iterations).",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { dialogMode = null }) { Text("Close") } }
        )
        "about" -> AlertDialog(
            onDismissRequest = { dialogMode = null },
            title = { Text("Money Manager") },
            text = {
                Text(
                    "Version ${BuildConfig.VERSION_NAME}\n\n" +
                        "Offline-first personal finance manager built with Kotlin, Jetpack Compose, Material 3, Hilt, Kotlinx Serialization, Vico Charts, and Android Keystore AES-256-GCM encrypted JSON files.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { dialogMode = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun NavSettingRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = AppColors.Teal, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun <T> RadioPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(Modifier.width(6.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
