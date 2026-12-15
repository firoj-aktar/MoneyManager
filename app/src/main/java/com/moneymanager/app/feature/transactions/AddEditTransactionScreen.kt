package com.moneymanager.app.feature.transactions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.NumericAmountKeypad
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.ResponsiveExpandableGrid
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.TransactionType
import java.time.LocalDate

@Composable
fun AddEditTransactionScreen(
    form: AddEditTransactionState,
    accounts: List<Account>,
    categories: List<Category>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onTypeChange: (TransactionType) -> Unit,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearAmount: () -> Unit,
    onOperator: (String) -> Unit = {},
    onEquals: () -> Unit = {},
    onCategoryChange: (String) -> Unit,
    onAccountChange: (String) -> Unit,
    onDestAccountChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onRefundToggle: (Boolean) -> Unit,
    onAmountHiddenToggle: (Boolean) -> Unit = {},
    onSetReminderChange: (Boolean) -> Unit = {},
    onReminderDateChange: (String) -> Unit = {},
    onReminderTimeChange: (String) -> Unit = {},
    onReminderNoteChange: (String) -> Unit = {},
    onSave: () -> Unit,
    onCreateAccountShortcut: () -> Unit
) {
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showReminderDatePicker by remember { mutableStateOf(false) }
    var maskLiveInput by remember(form.isAmountHidden) { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val activeAccounts = remember(accounts) { accounts.filter { it.isActive } }
    val matchingCategories = remember(categories, form.type) {
        categories.filter { it.type == form.type }
    }
    val accent = transactionTypeColor(form.type)

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Type selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionType.entries.forEach { t ->
                    val selected = form.type == t
                    FilterChip(
                        selected = selected,
                        onClick = { onTypeChange(t) },
                        label = {
                            Text(t.label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = transactionTypeColor(t),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Amount display + custom keypad
            PremiumCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isExpr = form.calculatedPreview != null || form.amountInput.length > 10
                        Text(
                            text = if (maskLiveInput) "${currency.symbol}••••" else "${currency.symbol}${form.amountInput.ifEmpty { "0.00" }}",
                            style = if (isExpr) MaterialTheme.typography.headlineSmall.tabular() else MaterialTheme.typography.displaySmall.tabular(),
                            color = accent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { maskLiveInput = !maskLiveInput }) {
                            Icon(
                                imageVector = if (maskLiveInput) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (maskLiveInput) "Show amount" else "Hide amount",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!maskLiveInput && form.calculatedPreview != null) {
                        androidx.compose.material3.Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "= ${currency.symbol}${form.calculatedPreview}",
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (!form.calcError.isNullOrBlank()) {
                        Text(
                            text = form.calcError,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Expense
                        )
                    }
                    NumericAmountKeypad(
                        onDigit = onDigit,
                        onDecimal = onDecimal,
                        onBackspace = onBackspace,
                        onClear = onClearAmount,
                        onOperator = onOperator,
                        onEquals = onEquals,
                        accentColor = accent
                    )
                }
            }

            if (activeAccounts.isEmpty()) {
                PremiumCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Create an account before recording transactions.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = onCreateAccountShortcut) {
                            Text("Create Account")
                        }
                    }
                }
            }

            // Account selector (responsive phone-width grid, 2 initial rows + Show More)
            if (activeAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (form.type == TransactionType.TRANSFER) "From Account" else "Account",
                        style = MaterialTheme.typography.titleSmall
                    )
                    ResponsiveExpandableGrid(
                        items = activeAccounts,
                        minItemWidth = 148.dp,
                        initialRows = 2,
                        minColumns = 2,
                        maxColumns = 3,
                        accentColor = accent
                    ) { acc ->
                        val isCard = acc.accountType == AccountType.CREDIT_CARD
                        val chipLabel = if (isCard && !acc.accountName.contains("card", ignoreCase = true)) {
                            "${acc.accountName} (CARD)"
                        } else acc.accountName
                        val chipColor = if (isCard) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primary
                        val selected = form.accountId == acc.accountId
                        Surface(
                            onClick = { onAccountChange(acc.accountId) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) chipColor else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected || isCard) 1.4.dp else 1.dp,
                                    color = if (selected) chipColor else if (isCard) Color(0xFF7C3AED).copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BankLogoBadge(
                                    bankCode = acc.bankCode,
                                    accountName = acc.accountName,
                                    accountType = acc.accountType,
                                    fallbackColor = acc.accountColor,
                                    cashIconKey = acc.accountIcon,
                                    size = 22.dp
                                )
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Destination account for transfer (responsive grid, 2 initial rows + Show More)
            if (form.type == TransactionType.TRANSFER && activeAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "To Account", style = MaterialTheme.typography.titleSmall)
                    val destCandidates = activeAccounts.filter { it.accountId != form.accountId }
                    if (destCandidates.isEmpty()) {
                        Text(
                            "Add a second active account to make transfers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Warning
                        )
                    } else {
                        ResponsiveExpandableGrid(
                            items = destCandidates,
                            minItemWidth = 148.dp,
                            initialRows = 2,
                            minColumns = 2,
                            maxColumns = 3,
                            accentColor = AppColors.Teal
                        ) { acc ->
                            val isCard = acc.accountType == AccountType.CREDIT_CARD
                            val selected = form.destinationAccountId == acc.accountId
                            val chipColor = if (isCard) Color(0xFF7C3AED) else AppColors.Teal
                            Surface(
                                onClick = { onDestAccountChange(acc.accountId) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) chipColor else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (selected || isCard) 1.4.dp else 1.dp,
                                        color = if (selected) chipColor else if (isCard) Color(0xFF7C3AED).copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BankLogoBadge(
                                        bankCode = acc.bankCode,
                                        accountName = acc.accountName,
                                        accountType = acc.accountType,
                                        fallbackColor = acc.accountColor,
                                        cashIconKey = acc.accountIcon,
                                        size = 22.dp
                                    )
                                    Text(
                                        text = if (isCard && !acc.accountName.contains("card", ignoreCase = true)) "${acc.accountName} (CARD)" else acc.accountName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category selector (responsive grid based on phone width, 3 initial rows + Show More)
            if (form.type != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Category", style = MaterialTheme.typography.titleSmall)
                    ResponsiveExpandableGrid(
                        items = matchingCategories,
                        minItemWidth = 72.dp,
                        initialRows = 3,
                        minColumns = 3,
                        maxColumns = 5,
                        horizontalSpacing = 6.dp,
                        verticalSpacing = 10.dp,
                        accentColor = accent
                    ) { cat ->
                        val selected = form.categoryId == cat.categoryId
                        val catColor = Color(cat.color)
                        Surface(
                            onClick = { onCategoryChange(cat.categoryId) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) catColor.copy(alpha = 0.16f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (selected) Modifier.border(1.4.dp, catColor, RoundedCornerShape(12.dp))
                                    else Modifier
                                )
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconBadge(
                                    icon = AppIcons.byKey(cat.icon),
                                    tint = if (selected) Color.White else catColor,
                                    backgroundColor = if (selected) catColor else catColor.copy(alpha = 0.14f),
                                    size = 40.dp,
                                    iconSize = 20.dp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Interactive colorful Date Picker card
            ColorfulDateFieldCard(
                label = "Transaction Date",
                dateIso = form.transactionDate,
                dateFormat = dateFormat,
                accent = accent,
                onClick = { showDatePicker = true }
            )

            // Payment method (responsive grid, 2 initial rows + Show More)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Payment Method", style = MaterialTheme.typography.titleSmall)
                ResponsiveExpandableGrid(
                    items = PaymentMethod.entries.toList(),
                    minItemWidth = 108.dp,
                    initialRows = 2,
                    minColumns = 2,
                    maxColumns = 4,
                    horizontalSpacing = 8.dp,
                    verticalSpacing = 6.dp,
                    accentColor = AppColors.Indigo
                ) { method ->
                    val selected = form.paymentMethod == method
                    Surface(
                        onClick = { onPaymentMethodChange(method) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AppColors.Indigo else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (selected) 1.3.dp else 1.dp,
                                color = if (selected) AppColors.Indigo else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Text(
                            text = method.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            AppTextField(
                value = form.description,
                onValueChange = onDescriptionChange,
                label = { Text("Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            AppTextField(
                value = form.notes,
                onValueChange = onNotesChange,
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            AppTextField(
                value = form.tagsInput,
                onValueChange = onTagsChange,
                label = { Text("Tags (comma separated, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Single high-visibility Show / Hide amount toggle for history list
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Hide Amount in History List",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        if (form.isAmountHidden) "Saved as Hidden (tap eye anytime in history)" else "Saved as Visible (defaults from Settings)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = form.isAmountHidden,
                    onCheckedChange = onAmountHiddenToggle,
                    colors = highVisibilitySwitchColors(AppColors.Teal)
                )
            }

            if (form.type != TransactionType.TRANSFER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Refund / Reversal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Explicitly tag this transaction as a refund or reversal entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = form.isRefundOrReversal,
                        onCheckedChange = onRefundToggle,
                        colors = highVisibilitySwitchColors(AppColors.Warning)
                    )
                }
            }

            // Local Notification Reminder Checkbox Card (offline phone alert till chosen date)
            PremiumCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !form.setReminder
                                if (next && !LocalNotificationHelper.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onSetReminderChange(next)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = form.setReminder,
                            onCheckedChange = { checked ->
                                if (checked && !LocalNotificationHelper.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onSetReminderChange(checked)
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = AppColors.Indigo,
                                uncheckedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        )
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (form.setReminder) AppColors.Indigo else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Set Notification Reminder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Notify my phone till due date (loan / bill / pay someone)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (form.setReminder) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0L to "Today", 1L to "Tomorrow", 3L to "3d", 7L to "7d", 15L to "15d", 30L to "30d").forEach { (days, label) ->
                                val iso = LocalDate.now().plusDays(days).toString()
                                FilterChip(
                                    selected = form.reminderDate == iso,
                                    onClick = { onReminderDateChange(iso) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        ColorfulDateFieldCard(
                            label = "Remind Till / On Date",
                            dateIso = form.reminderDate,
                            dateFormat = dateFormat,
                            accent = AppColors.Indigo,
                            onClick = { showReminderDatePicker = true }
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("09:00" to "9:00 AM", "12:00" to "12:00 PM", "18:00" to "6:00 PM", "20:00" to "8:00 PM").forEach { (tVal, tLbl) ->
                                FilterChip(
                                    selected = form.reminderTime == tVal,
                                    onClick = { onReminderTimeChange(tVal) },
                                    label = { Text(tLbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        AppTextField(
                            value = form.reminderNote,
                            onValueChange = onReminderNoteChange,
                            label = { Text("Reminder Note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }

            if (!form.errorMessage.isNullOrBlank()) {
                Text(
                    text = form.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Expense
                )
            }

            Button(
                onClick = onSave,
                enabled = !form.isSubmitting && activeAccounts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    when {
                        form.isSubmitting -> "Saving..."
                        form.existingId == null -> "Save ${form.type.label}"
                        else -> "Update ${form.type.label}"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        ColorfulDatePickerDialog(
            title = "Select Transaction Date",
            initialDateIso = form.transactionDate,
            dateFormat = dateFormat,
            accentGradient = when (form.type) {
                TransactionType.INCOME -> listOf(Color(0xFF0A5C38), AppColors.Income)
                TransactionType.EXPENSE -> listOf(Color(0xFF991B1B), AppColors.Expense)
                TransactionType.TRANSFER -> listOf(AppColors.DeepNavy, AppColors.Indigo)
            },
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                onDateChange(it)
                showDatePicker = false
            }
        )
    }

    if (showReminderDatePicker) {
        ColorfulDatePickerDialog(
            title = "Remind Till / On Date",
            initialDateIso = form.reminderDate,
            dateFormat = dateFormat,
            accentGradient = listOf(AppColors.DeepNavy, AppColors.Indigo),
            onDismiss = { showReminderDatePicker = false },
            onDateSelected = {
                onReminderDateChange(it)
                showReminderDatePicker = false
            }
        )
    }
}
