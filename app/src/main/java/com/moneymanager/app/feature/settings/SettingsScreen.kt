package com.moneymanager.app.feature.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.GradientHeroCard
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.InteractiveRadioOption
import com.moneymanager.app.core.designsystem.LocalAppStrings
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.device.UserProfileAvatar
import com.moneymanager.app.core.model.AppLanguage
import com.moneymanager.app.core.model.AutoLockTimeout
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.ThemeMode

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onOpenAccounts: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenMess: () -> Unit = {},
    onOpenCategories: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenHelp: () -> Unit = {},
    onUpdateProfilePhoto: (Uri) -> Unit = {},
    onRemoveProfilePhoto: () -> Unit = {},
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit = {},
    onSetCurrency: (CurrencyCode) -> Unit,
    onSetDateFormat: (DateFormatPreference) -> Unit,
    onSetAutoLock: (AutoLockTimeout) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetHideBalanceOnLaunch: (Boolean) -> Unit,
    onSetHideBanksByDefault: (Boolean) -> Unit = {},
    onSetHideIncomeByDefault: (Boolean) -> Unit = {},
    onSetHideExpenseByDefault: (Boolean) -> Unit = {},
    onSetHideSavingsByDefault: (Boolean) -> Unit = {},
    onSetHideExpenseHistoryByDefault: (Boolean) -> Unit = {},
    onSetHideIncomeHistoryByDefault: (Boolean) -> Unit = {},
    onSetHideTransferHistoryByDefault: (Boolean) -> Unit = {},
    onSetHideBudgetsByDefault: (Boolean) -> Unit = {},
    onSetHideReportsByDefault: (Boolean) -> Unit = {},
    onSetHideGoalsByDefault: (Boolean) -> Unit = {},
    onSetHideRecurringByDefault: (Boolean) -> Unit = {},
    onSetHideFriendsByDefault: (Boolean) -> Unit = {},
    onSetHideMessByDefault: (Boolean) -> Unit = {},
    onSetScreenCaptureProtection: (Boolean) -> Unit,
    onSetDefaultAccount: (String?) -> Unit,
    onSetDefaultExpenseCategory: (String?) -> Unit,
    onSetupOrChangePin: (String, String) -> Unit,
    onDisablePin: (String) -> Unit,
    onChangePassword: (String, String, String) -> Unit = { _, _, _ -> },
    onUpdateProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onSetDailyExpenseReminder: (Boolean, String) -> Unit = { _, _ -> },
    onLogout: () -> Unit = {},
    onLockNow: () -> Unit,
    onClearAllData: (String) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    val biometricAvailable = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var dialogMode by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onUpdateProfilePhoto(uri)
    }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Signed-in Account Card
            state.activeUser?.let { user ->
                item {
                    GradientHeroCard(
                        gradientColors = AppColors.HeroCardGradient
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserProfileAvatar(
                                displayName = user.displayName,
                                photoBase64 = state.settings.profilePhotoBase64,
                                size = 48.dp,
                                backgroundColor = Color.White,
                                contentColor = AppColors.Teal,
                                borderColor = AppColors.TealLight,
                                onClick = { avatarPickerLauncher.launch("image/*") }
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
                            Column(horizontalAlignment = Alignment.End) {
                                TextButton(
                                    onClick = { dialogMode = "edit_profile" },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 28.dp)
                                ) {
                                    Text("Edit Profile", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = { dialogMode = "confirm_logout" },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 28.dp)
                                ) {
                                    Text("Sign Out", color = AppColors.TealLight, style = MaterialTheme.typography.labelSmall)
                                }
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
                        NavSettingRow(strings.titleAccounts, "Cash, bank, wallet & active/deactivated accounts", Icons.Rounded.AccountBalance, AppColors.DeepNavy, onOpenAccounts)
                        NavSettingRow(strings.titleLentBorrow, strings.lentBorrowSubtitle, Icons.Rounded.Groups, AppColors.Warning, onOpenFriends)
                        NavSettingRow(strings.titleGroupCollections, strings.groupCollectionsSubtitle, Icons.Rounded.Restaurant, AppColors.Rose, onOpenMess)
                        NavSettingRow(strings.titleCategories, "Income & expense categories, icons & colors", Icons.Rounded.Category, AppColors.Teal, onOpenCategories)
                        NavSettingRow(strings.titleGoals, "Targets & non-double-counted contributions", Icons.Rounded.Savings, AppColors.Savings, onOpenGoals)
                        NavSettingRow(strings.titleRecurring, "Schedules & idempotent review queue", Icons.Rounded.EventRepeat, AppColors.Warning, onOpenRecurring)
                        NavSettingRow(strings.titleBackup, "Encrypted .mmbak export, restore & recovery", Icons.Rounded.Backup, AppColors.Income, onOpenBackup)
                    }
                }
            }

            // Preferences
            item { Text("Preferences", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow(
                            strings.labelLanguage,
                            "${state.settings.language.displayLabel} · ${strings.noteBengaliInputSupported}",
                            Icons.Rounded.Language,
                            AppColors.Indigo
                        ) { dialogMode = "language" }
                        NavSettingRow(strings.labelTheme, state.settings.themeMode.label, Icons.Rounded.Palette, AppColors.DeepNavy) { dialogMode = "theme" }
                        val currentFontScale = LocalDensity.current.fontScale
                        val scaleLabel = when {
                            currentFontScale < 0.94f -> "Small"
                            currentFontScale > 1.08f && currentFontScale < 1.24f -> "Large"
                            currentFontScale >= 1.24f -> "Extra Large"
                            else -> "Default"
                        }
                        val scalePercent = kotlin.math.round(currentFontScale * 100f).toInt()
                        NavSettingRow(
                            title = "Text Size (System Setting)",
                            subtitle = "$scaleLabel ($scalePercent%) · Follows phone Display Settings",
                            icon = Icons.Rounded.TextFields,
                            tint = Color(0xFF7C3AED)
                        ) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                            }
                        }
                        NavSettingRow(strings.labelCurrency, state.settings.currency.label, Icons.Rounded.AccountBalance, AppColors.Teal) { dialogMode = "currency" }
                        NavSettingRow(strings.labelDateFormat, state.settings.dateFormat.sampleLabel, Icons.Rounded.Info, AppColors.Savings) { dialogMode = "date" }
                        val defaultAcc = state.accounts.find { it.accountId == state.settings.defaultAccountId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { dialogMode = "default_acc" }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (defaultAcc != null) {
                                BankLogoBadge(
                                    bankCode = defaultAcc.bankCode,
                                    accountName = defaultAcc.accountName,
                                    accountType = defaultAcc.accountType,
                                    fallbackColor = defaultAcc.accountColor,
                                    cashIconKey = defaultAcc.accountIcon,
                                    size = 36.dp
                                )
                            } else {
                                IconBadge(icon = Icons.Rounded.AccountBalance, tint = AppColors.DeepNavy, size = 36.dp, iconSize = 18.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.labelDefaultAccount, style = MaterialTheme.typography.titleSmall)
                                Text(defaultAcc?.accountName ?: "None", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val defaultCat = state.expenseCategories.find { it.categoryId == state.settings.defaultExpenseCategoryId }
                        NavSettingRow(
                            strings.labelDefaultCategory,
                            defaultCat?.name ?: "None",
                            defaultCat?.let { AppIcons.byKey(it.icon) } ?: Icons.Rounded.Category,
                            defaultCat?.let { Color(it.color) } ?: AppColors.Expense
                        ) { dialogMode = "default_cat" }

                        val dailyTimeLabel = PaymentReminderWorker.formatTime12h(state.settings.dailyExpenseReminderTime)
                        SwitchSettingRow(
                            title = "Daily Expense Reminder",
                            subtitle = if (state.settings.dailyExpenseReminderEnabled) {
                                "Every day at $dailyTimeLabel · Tap below to pick time"
                            } else {
                                "Off · Reminds you daily to record today's expenses"
                            },
                            icon = Icons.Rounded.NotificationsActive,
                            checked = state.settings.dailyExpenseReminderEnabled,
                            enabled = true,
                            tint = AppColors.Indigo,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !LocalNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onSetDailyExpenseReminder(enable, state.settings.dailyExpenseReminderTime)
                            }
                        )
                        if (state.settings.dailyExpenseReminderEnabled) {
                            NavSettingRow(
                                title = "Daily Reminder Time",
                                subtitle = "Currently set to $dailyTimeLabel (tap to open clock)",
                                icon = Icons.Rounded.NotificationsActive,
                                tint = AppColors.Teal
                            ) {
                                val parsed = PaymentReminderWorker.parseNotifyTime(state.settings.dailyExpenseReminderTime)
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        val nextTime = PaymentReminderWorker.formatTime24h(h, m)
                                        onSetDailyExpenseReminder(true, nextTime)
                                    },
                                    parsed.hour,
                                    parsed.minute,
                                    false
                                ).show()
                            }
                        }
                    }
                }
            }

            // Security
            item { Text("Security & Privacy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow(
                            "Long-Term Session Active",
                            "Stays signed in until Sign Out or phone restart",
                            Icons.Rounded.Security,
                            AppColors.Income
                        ) {}
                        NavSettingRow(
                            if (state.activeUser?.quickPinEnabled == true) "Change 4-Digit Quick PIN" else "Set Up 4-Digit Quick PIN",
                            if (state.activeUser?.quickPinEnabled == true) "Enabled · Asked when reopening app" else "Optional · Fast 4-digit unlock on reopen",
                            Icons.Rounded.Lock,
                            AppColors.DeepNavy
                        ) { dialogMode = "pin_setup" }
                        if (state.activeUser?.quickPinEnabled == true) {
                            NavSettingRow(
                                "Remove 4-Digit Quick PIN",
                                "Requires current 4-digit PIN verification",
                                Icons.Rounded.Lock,
                                AppColors.Warning
                            ) { dialogMode = "pin_disable" }
                        }
                        SwitchSettingRow(
                            title = "Biometric Unlock on Reopen",
                            subtitle = if (biometricAvailable) "Use fingerprint / face when reopening app" else "No biometric enrolled on device",
                            icon = Icons.Rounded.Fingerprint,
                            checked = state.activeUser?.biometricEnabled == true && biometricAvailable,
                            enabled = biometricAvailable,
                            onCheckedChange = onSetBiometric
                        )
                        if (state.activeUser?.quickPinEnabled == true || state.activeUser?.biometricEnabled == true) {
                            NavSettingRow("Auto-Lock Timeout", state.settings.autoLockTimeout.label, Icons.Rounded.Security, AppColors.Teal) { dialogMode = "autolock" }
                        }
                        NavSettingRow(
                            "Edit Name & Mobile Number",
                            "Update profile without losing any encrypted data",
                            Icons.Rounded.Edit,
                            AppColors.Teal
                        ) { dialogMode = "edit_profile" }
                        NavSettingRow(
                            "Change Account Password",
                            "Re-wraps your private vault encryption key",
                            Icons.Rounded.Lock,
                            AppColors.DeepNavy
                        ) { dialogMode = "change_pwd" }
                        NavSettingRow(
                            "Lock Vault Now",
                            if (state.activeUser?.quickPinEnabled == true || state.activeUser?.biometricEnabled == true)
                                "Locks to 4-digit PIN / Biometric (keeps login)"
                            else "Hides data and returns to sign-in",
                            Icons.Rounded.Lock,
                            AppColors.DeepNavy,
                            onLockNow
                        )
                        NavSettingRow("Sign Out / Switch Account", "Ends long-term login & hides all data", Icons.AutoMirrored.Rounded.Logout, AppColors.Warning) { dialogMode = "confirm_logout" }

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

            // Default Show / Hide Privacy Controls for Every Section
            item { Text("Default Show / Hide (Privacy)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        VisibilityDefaultSwitch("Total / Remaining Money", state.settings.hideBalanceOnLaunch, onSetHideBalanceOnLaunch, tint = AppColors.DeepNavy)
                        VisibilityDefaultSwitch("Bank & Cash Amounts", state.settings.hideBanksByDefault, onSetHideBanksByDefault, "Applies to bank subtotals & all current/new cards", tint = AppColors.Teal)
                        VisibilityDefaultSwitch("Income Summary Card", state.settings.hideIncomeByDefault, onSetHideIncomeByDefault, tint = AppColors.Income)
                        VisibilityDefaultSwitch("Expense Summary Card", state.settings.hideExpenseByDefault, onSetHideExpenseByDefault, tint = AppColors.Expense)
                        VisibilityDefaultSwitch("Net Savings Card", state.settings.hideSavingsByDefault, onSetHideSavingsByDefault, tint = AppColors.Savings)
                        VisibilityDefaultSwitch("History · Expenses", state.settings.hideExpenseHistoryByDefault, onSetHideExpenseHistoryByDefault, "Default for new expenses & updates current list", tint = AppColors.Rose)
                        VisibilityDefaultSwitch("History · Incomes", state.settings.hideIncomeHistoryByDefault, onSetHideIncomeHistoryByDefault, "Default for new incomes & updates current list", tint = AppColors.Emerald)
                        VisibilityDefaultSwitch("History · Transfers", state.settings.hideTransferHistoryByDefault, onSetHideTransferHistoryByDefault, "Default for new transfers & updates current list", tint = AppColors.Indigo)
                        VisibilityDefaultSwitch("Budgets", state.settings.hideBudgetsByDefault, onSetHideBudgetsByDefault, tint = AppColors.Amber)
                        VisibilityDefaultSwitch("Reports & Analytics", state.settings.hideReportsByDefault, onSetHideReportsByDefault, tint = Color(0xFF0284C7))
                        VisibilityDefaultSwitch("Savings Goals", state.settings.hideGoalsByDefault, onSetHideGoalsByDefault, tint = Color(0xFF7C3AED))
                        VisibilityDefaultSwitch("Recurring Rules", state.settings.hideRecurringByDefault, onSetHideRecurringByDefault, tint = Color(0xFFEA580C))
                        VisibilityDefaultSwitch(strings.titleLentBorrow, state.settings.hideFriendsByDefault, onSetHideFriendsByDefault, "Applies to totals & current/new person cards", tint = Color(0xFFEC4899))
                        VisibilityDefaultSwitch(strings.titleGroupCollections, state.settings.hideMessByDefault, onSetHideMessByDefault, tint = AppColors.Rose)
                    }
                }
            }

            // Data & About
            item { Text("Data & About", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                PremiumCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        NavSettingRow("App Guide & Help", "Point-by-point guide for every feature & search", Icons.AutoMirrored.Rounded.HelpOutline, Color(0xFF2563EB), onOpenHelp)
                        NavSettingRow("Privacy & Security Info", "100% offline · AES-256-GCM · No database", Icons.Rounded.Security, AppColors.Income) { dialogMode = "privacy" }
                        NavSettingRow("About Money Manager", "Version ${BuildConfig.VERSION_NAME}", Icons.Rounded.Info, AppColors.Savings) { dialogMode = "about" }
                        NavSettingRow("Clear All Application Data", "Permanently wipe encrypted files & reset key", Icons.Rounded.DeleteForever, AppColors.Expense) { dialogMode = "clear_all" }
                    }
                }
            }
        }
    }

    when (dialogMode) {
        "language" -> RadioPickerDialog(
            title = strings.labelLanguage,
            options = AppLanguage.entries.map { it to it.displayLabel },
            selected = state.settings.language,
            onSelect = { onSetLanguage(it); dialogMode = null },
            onDismiss = { dialogMode = null }
        )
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
            onDismiss = { dialogMode = null },
            leadingIcon = { accId ->
                val acc = state.accounts.find { it.accountId == accId }
                if (acc != null) {
                    BankLogoBadge(
                        bankCode = acc.bankCode,
                        accountName = acc.accountName,
                        accountType = acc.accountType,
                        fallbackColor = acc.accountColor,
                        cashIconKey = acc.accountIcon,
                        size = 24.dp
                    )
                }
            }
        )
        "default_cat" -> RadioPickerDialog(
            title = "Default Expense Category",
            options = listOf(null to "None") + state.expenseCategories.map { it.categoryId to it.name },
            selected = state.settings.defaultExpenseCategoryId,
            onSelect = { onSetDefaultExpenseCategory(it); dialogMode = null },
            onDismiss = { dialogMode = null },
            leadingIcon = { catId ->
                val cat = state.expenseCategories.find { it.categoryId == catId }
                if (cat != null) {
                    IconBadge(icon = AppIcons.byKey(cat.icon), tint = Color(cat.color), size = 26.dp, iconSize = 14.dp)
                }
            }
        )
        "pin_setup" -> {
            var pin by remember { mutableStateOf("") }
            var confirm by remember { mutableStateOf("") }
            CompactInteractiveDialog(
                title = if (state.activeUser?.quickPinEnabled == true) "Change 4-Digit Quick PIN" else "Set Up 4-Digit Quick PIN",
                onDismiss = { dialogMode = null },
                confirmButton = {
                    Button(
                        onClick = { onSetupOrChangePin(pin, confirm); dialogMode = null },
                        enabled = pin.length == 4 && confirm.length == 4,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) { Text("Save 4-Digit PIN", style = MaterialTheme.typography.labelMedium) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a 4-digit PIN to quickly unlock your account when reopening the app (only a salted PBKDF2-HMAC-SHA256 hash is stored).", style = MaterialTheme.typography.bodySmall)
                    AppTextField(
                        value = pin, onValueChange = { if (it.length <= 4) pin = it.filter(Char::isDigit) },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = confirm, onValueChange = { if (it.length <= 4) confirm = it.filter(Char::isDigit) },
                        label = { Text("Confirm 4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        "pin_disable" -> {
            var pin by remember { mutableStateOf("") }
            CompactInteractiveDialog(
                title = "Remove 4-Digit Quick PIN",
                onDismiss = { dialogMode = null },
                headerGradientColors = listOf(Color(0xFF991B1B), AppColors.Expense),
                confirmButton = {
                    Button(
                        onClick = { onDisablePin(pin); dialogMode = null },
                        enabled = pin.length == 4,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense)
                    ) { Text("Verify & Remove", style = MaterialTheme.typography.labelMedium) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                AppTextField(
                    value = pin, onValueChange = { if (it.length <= 4) pin = it.filter(Char::isDigit) },
                    label = { Text("Enter Current 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        "edit_profile" -> {
            var name by remember { mutableStateOf(state.activeUser?.displayName.orEmpty()) }
            var phone by remember { mutableStateOf("") }
            var curPwd by remember { mutableStateOf("") }
            CompactInteractiveDialog(
                title = "Edit Profile (Name & Mobile)",
                onDismiss = { dialogMode = null },
                confirmButton = {
                    Button(
                        onClick = { onUpdateProfile(name, phone, curPwd); dialogMode = null },
                        enabled = name.isNotBlank() && phone.filter(Char::isDigit).length in 10..15 && curPwd.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) { Text("Save Profile", style = MaterialTheme.typography.labelMedium) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserProfileAvatar(
                            displayName = name.ifBlank { state.activeUser?.displayName.orEmpty() },
                            photoBase64 = state.settings.profilePhotoBase64,
                            size = 54.dp,
                            backgroundColor = AppColors.Teal.copy(alpha = 0.14f),
                            contentColor = AppColors.Teal,
                            borderColor = AppColors.Teal,
                            onClick = { avatarPickerLauncher.launch("image/*") }
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                onClick = { avatarPickerLauncher.launch("image/*") },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 28.dp)
                            ) {
                                Text(
                                    if (state.settings.profilePhotoBase64 != null) "Change Photo" else "Upload Photo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppColors.Teal
                                )
                            }
                            if (state.settings.profilePhotoBase64 != null) {
                                TextButton(
                                    onClick = onRemoveProfilePhoto,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 28.dp)
                                ) {
                                    Text("Remove Photo", style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                                }
                            }
                        }
                    }
                    Text(
                        "Current mobile is masked (${state.activeUser?.maskedPhone.orEmpty()}) for privacy. Enter your new (or same) mobile number and current password to save. All financial data stays intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }.take(20) },
                        label = { Text("New / Confirm Mobile Number (10–15 digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = curPwd,
                        onValueChange = { curPwd = it },
                        label = { Text("Current Password (to verify)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        "change_pwd" -> {
            var cur by remember { mutableStateOf("") }
            var nxt by remember { mutableStateOf("") }
            var conf by remember { mutableStateOf("") }
            CompactInteractiveDialog(
                title = "Change Account Password",
                onDismiss = { dialogMode = null },
                confirmButton = {
                    Button(
                        onClick = { onChangePassword(cur, nxt, conf); dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) { Text("Update", style = MaterialTheme.typography.labelMedium) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        value = cur, onValueChange = { cur = it },
                        label = { Text("Current Password / Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = nxt, onValueChange = { nxt = it },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = conf, onValueChange = { conf = it },
                        label = { Text("Confirm New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        "clear_all" -> {
            var pwd by remember { mutableStateOf("") }
            var confirmText by remember { mutableStateOf("") }
            CompactInteractiveDialog(
                title = "Clear This Account's Data?",
                onDismiss = { dialogMode = null },
                headerGradientColors = listOf(Color(0xFF991B1B), AppColors.Expense),
                confirmButton = {
                    Button(
                        onClick = { onClearAllData(pwd); dialogMode = null },
                        enabled = confirmText == "DELETE" && pwd.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense)
                    ) { Text("Erase My Data", style = MaterialTheme.typography.labelMedium) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dialogMode = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This permanently deletes all accounts, transactions, budgets, and goals inside your signed-in account ONLY. Other mobile-number accounts on this device are unaffected. Type DELETE to confirm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Expense
                    )
                    AppTextField(
                        value = pwd, onValueChange = { pwd = it },
                        label = { Text("Account Password / Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = confirmText, onValueChange = { confirmText = it },
                        label = { Text("Type DELETE") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        "privacy" -> CompactInteractiveDialog(
            title = "Privacy & Security Architecture",
            onDismiss = { dialogMode = null },
            confirmButton = {
                TextButton(
                    onClick = { dialogMode = null },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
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
        }
        "confirm_logout" -> ConfirmDialog(
            title = "Sign Out?",
            message = "Signing out ends your long-term session, locks all data, and clears pending auto-SMS schedules for privacy. You can sign back in anytime with your mobile number & password.",
            confirmText = "Sign Out",
            isDestructive = true,
            onConfirm = {
                dialogMode = null
                onLogout()
            },
            onDismiss = { dialogMode = null }
        )
        "about" -> CompactInteractiveDialog(
            title = "Money Manager",
            onDismiss = { dialogMode = null },
            confirmButton = {
                TextButton(
                    onClick = { dialogMode = null },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("OK", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Text(
                "Version ${BuildConfig.VERSION_NAME}\n\n" +
                    "Offline-first personal finance manager built with Kotlin, Jetpack Compose, Material 3, Hilt, Kotlinx Serialization, Vico Charts, and Android Keystore AES-256-GCM encrypted JSON files.",
                style = MaterialTheme.typography.bodySmall
            )
        }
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
private fun VisibilityDefaultSwitch(
    title: String,
    hideByDefault: Boolean,
    onToggle: (Boolean) -> Unit,
    extraNote: String? = null,
    tint: Color = AppColors.Teal
) {
    val stateLabel = if (hideByDefault) "Default: Hidden" else "Default: Shown"
    SwitchSettingRow(
        title = title,
        subtitle = if (extraNote != null) "$stateLabel · $extraNote" else stateLabel,
        icon = if (hideByDefault) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
        tint = tint,
        checked = hideByDefault,
        enabled = true,
        onCheckedChange = onToggle
    )
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    tint: Color = AppColors.Teal,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = highVisibilitySwitchColors(tint)
        )
    }
}

@Composable
private fun <T> RadioPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    leadingIcon: (@Composable (T) -> Unit)? = null
) {
    CompactInteractiveDialog(
        title = title,
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                InteractiveRadioOption(
                    label = label,
                    selected = value == selected,
                    accent = AppColors.Teal,
                    onClick = { onSelect(value) },
                    leadingContent = if (leadingIcon != null) {
                        { leadingIcon(value) }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
