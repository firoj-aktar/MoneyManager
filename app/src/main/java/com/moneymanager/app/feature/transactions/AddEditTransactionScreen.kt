package com.moneymanager.app.feature.transactions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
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
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.DynamicWrapExpandableChips
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.NumericAmountKeypad
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.designsystem.paymentMethodAccentColor
import com.moneymanager.app.core.designsystem.paymentMethodIcon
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

@OptIn(ExperimentalLayoutApi::class)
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
    onClose: () -> Unit = {},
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
    val headerGradient = when (form.type) {
        TransactionType.INCOME -> listOf(Color(0xFF0A5C38), AppColors.Income)
        TransactionType.EXPENSE -> listOf(Color(0xFF881337), AppColors.Expense)
        TransactionType.TRANSFER -> listOf(AppColors.DeepNavy, AppColors.Indigo)
    }

    // Popup Modal Layout with FIXED gradient header & FIXED footer (Save/Update + Close always visible!)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 8.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .padding(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Gradient Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(headerGradient))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (form.existingId == null) "Add ${form.type.label}" else "Edit ${form.type.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Save or Close buttons stay pinned at bottom",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Type selector (dynamic-width colorful bordered chips)
            DynamicWrapExpandableChips(
                items = TransactionType.entries.toList(),
                initialVisibleCount = TransactionType.entries.size,
                horizontalSpacing = 8.dp,
                verticalSpacing = 6.dp,
                accentColor = accent
            ) { t ->
                val selected = form.type == t
                ColorfulBorderOptionChip(
                    label = t.label,
                    selected = selected,
                    accent = transactionTypeColor(t),
                    onClick = { onTypeChange(t) }
                )
            }

            // Amount display + custom fintech calculator keypad
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.3.dp, accent.copy(alpha = 0.35f)),
                shadowElevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (form.calculatedPreview != null) "CALCULATOR LIVE" else form.type.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { maskLiveInput = !maskLiveInput },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (maskLiveInput) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (maskLiveInput) "Show amount" else "Hide amount",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            val isExpr = form.calculatedPreview != null || form.amountInput.length > 10
                            Text(
                                text = if (maskLiveInput) "${currency.symbol}••••••" else "${currency.symbol}${form.amountInput.ifEmpty { "0.00" }}",
                                style = (if (isExpr) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall).tabular(),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!maskLiveInput && form.calculatedPreview != null) {
                                Surface(
                                    color = accent,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "= ${currency.symbol}${form.calculatedPreview}",
                                        style = MaterialTheme.typography.titleSmall.tabular(),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (!form.calcError.isNullOrBlank()) {
                                Surface(
                                    color = AppColors.Expense.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = form.calcError,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppColors.Expense,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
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
                    DynamicWrapExpandableChips(
                        items = activeAccounts,
                        initialVisibleCount = 6,
                        horizontalSpacing = 7.dp,
                        verticalSpacing = 7.dp,
                        accentColor = accent
                    ) { acc ->
                        val isCard = acc.accountType == AccountType.CREDIT_CARD
                        val chipLabel = if (isCard && !acc.accountName.contains("card", ignoreCase = true)) {
                            "${acc.accountName} (CARD)"
                        } else acc.accountName
                        val chipColor = if (isCard) Color(0xFF7C3AED) else Color(acc.accountColor)
                        ColorfulBorderOptionChip(
                            label = chipLabel,
                            selected = form.accountId == acc.accountId,
                            accent = chipColor,
                            onClick = { onAccountChange(acc.accountId) },
                            leadingContent = {
                                BankLogoBadge(
                                    bankCode = acc.bankCode,
                                    accountName = acc.accountName,
                                    accountType = acc.accountType,
                                    fallbackColor = acc.accountColor,
                                    cashIconKey = acc.accountIcon,
                                    size = 20.dp
                                )
                            }
                        )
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
                        DynamicWrapExpandableChips(
                            items = destCandidates,
                            initialVisibleCount = 6,
                            horizontalSpacing = 7.dp,
                            verticalSpacing = 7.dp,
                            accentColor = AppColors.Teal
                        ) { acc ->
                            val isCard = acc.accountType == AccountType.CREDIT_CARD
                            val chipColor = if (isCard) Color(0xFF7C3AED) else Color(acc.accountColor)
                            ColorfulBorderOptionChip(
                                label = if (isCard && !acc.accountName.contains("card", ignoreCase = true)) "${acc.accountName} (CARD)" else acc.accountName,
                                selected = form.destinationAccountId == acc.accountId,
                                accent = chipColor,
                                onClick = { onDestAccountChange(acc.accountId) },
                                leadingContent = {
                                    BankLogoBadge(
                                        bankCode = acc.bankCode,
                                        accountName = acc.accountName,
                                        accountType = acc.accountType,
                                        fallbackColor = acc.accountColor,
                                        cashIconKey = acc.accountIcon,
                                        size = 20.dp
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Category selector (responsive grid based on phone width, 3 initial rows + Show More)
            if (form.type != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Category", style = MaterialTheme.typography.titleSmall)
                    DynamicWrapExpandableChips(
                        items = matchingCategories,
                        initialVisibleCount = 10,
                        horizontalSpacing = 7.dp,
                        verticalSpacing = 7.dp,
                        accentColor = accent
                    ) { cat ->
                        val selected = form.categoryId == cat.categoryId
                        val catColor = Color(cat.color)
                        ColorfulBorderOptionChip(
                            label = cat.name,
                            selected = selected,
                            accent = catColor,
                            onClick = { onCategoryChange(cat.categoryId) },
                            leadingContent = {
                                IconBadge(
                                    icon = AppIcons.byKey(cat.icon),
                                    tint = if (selected) catColor else Color.White,
                                    backgroundColor = if (selected) Color.White else catColor,
                                    size = 22.dp,
                                    iconSize = 13.dp
                                )
                            }
                        )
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
                DynamicWrapExpandableChips(
                    items = PaymentMethod.entries.toList(),
                    initialVisibleCount = PaymentMethod.entries.size,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp,
                    accentColor = AppColors.Indigo
                ) { method ->
                    val selected = form.paymentMethod == method
                    val methodColor = paymentMethodAccentColor(method)
                    ColorfulBorderOptionChip(
                        label = method.label,
                        selected = selected,
                        accent = methodColor,
                        onClick = { onPaymentMethodChange(method) },
                        leadingContent = {
                            Icon(
                                imageVector = paymentMethodIcon(method),
                                contentDescription = null,
                                tint = if (selected) Color.White else methodColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple(0L, "Today", AppColors.Rose),
                                Triple(1L, "Tomorrow", Color(0xFFEA580C)),
                                Triple(3L, "3d", Color(0xFFD97706)),
                                Triple(7L, "7d", AppColors.Teal),
                                Triple(15L, "15d", Color(0xFF0284C7)),
                                Triple(30L, "30d", AppColors.Indigo)
                            ).forEach { (days, label, chipColor) ->
                                val iso = LocalDate.now().plusDays(days).toString()
                                ColorfulBorderOptionChip(
                                    label = label,
                                    selected = form.reminderDate == iso,
                                    accent = chipColor,
                                    onClick = { onReminderDateChange(iso) }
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("09:00", "9:00 AM", Color(0xFF0284C7)),
                                Triple("12:00", "12:00 PM", Color(0xFFD97706)),
                                Triple("18:00", "6:00 PM", Color(0xFF7C3AED)),
                                Triple("20:00", "8:00 PM", AppColors.Indigo)
                            ).forEach { (tVal, tLbl, chipColor) ->
                                ColorfulBorderOptionChip(
                                    label = tLbl,
                                    selected = form.reminderTime == tVal,
                                    accent = chipColor,
                                    onClick = { onReminderTimeChange(tVal) }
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
            Spacer(Modifier.height(6.dp))
        }

            // Fixed Footer (Save/Update + Close always visible without scrolling!)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 44.dp)
                ) {
                    Text("Close", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onSave,
                    enabled = !form.isSubmitting && activeAccounts.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 44.dp)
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
            }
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
