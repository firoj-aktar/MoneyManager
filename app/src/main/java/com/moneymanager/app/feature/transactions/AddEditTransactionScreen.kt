package com.moneymanager.app.feature.transactions

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.AppTextAreaField
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.CashDenominationCountFields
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
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.device.ContactsReader
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.domain.AmountExpressionEvaluator
import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.CashDenominationKind
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.friends.ContactPickerDialog
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionScreen(
    form: AddEditTransactionState,
    accounts: List<Account>,
    categories: List<Category>,
    recentSuggestions: List<Transaction> = emptyList(),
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
    onLoanModeChange: (FriendLoanType) -> Unit = {},
    onPersonNameChange: (String) -> Unit = {},
    onPhoneChange: (String) -> Unit = {},
    onPickContact: (ContactEntry) -> Unit = {},
    onLoadContacts: (String) -> Unit = {},
    onAutoSmsEnabledChange: (Boolean) -> Unit = {},
    onDirectBorrowPaidChange: (Boolean) -> Unit = {},
    onSendLoanSmsNowChange: (Boolean) -> Unit = {},
    onReminderDaysChange: (String) -> Unit = {},
    onAutoSmsTimesChange: (List<String>) -> Unit = {},
    onApplySuggestion: (Transaction) -> Unit = {},
    onSave: () -> Unit,
    onClose: () -> Unit = {},
    onCreateAccountShortcut: () -> Unit,
    onCreateCategoryShortcut: () -> Unit = {},
    onCashDenominationCountChange: (CashDenominationKind, Int, String, Boolean) -> Unit = { _, _, _, _ -> },
    onUseCashTotal: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }
    var showReminderDatePicker by remember { mutableStateOf(false) }
    var showLoanSmsDatePicker by remember { mutableStateOf(false) }
    var showContactSearch by remember { mutableStateOf(false) }
    var maskLiveInput by remember(form.isAmountHidden) { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val directPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    fun requestDirectBorrowPermissions(requestSms: Boolean, requestNotifications: Boolean) {
        val permissions = mutableListOf<String>()
        if (requestNotifications &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !LocalNotificationHelper.hasNotificationPermission(context)
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (requestSms && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.SEND_SMS)
        }
        if (permissions.isNotEmpty()) {
            directPermissionsLauncher.launch(permissions.toTypedArray())
        }
    }
    fun setDirectBorrowPaid(enabled: Boolean) {
        if (enabled) {
            requestDirectBorrowPermissions(
                requestSms = form.phoneNumber.isNotBlank(),
                requestNotifications = true
            )
        }
        onDirectBorrowPaidChange(enabled)
    }
    fun onLoanContactSelected(entry: ContactEntry) {
        onPickContact(entry)
        if (form.isPaidDirectlyForMe && entry.phoneNumber.isNotBlank()) {
            requestDirectBorrowPermissions(requestSms = true, requestNotifications = false)
        }
    }
    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onLoadContacts("")
            showContactSearch = true
        }
    }
    val systemPhonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            ContactsReader.readContactFromPhoneUri(context, uri)?.let(::onLoanContactSelected)
        }
    }
    val activeAccounts = remember(accounts) { accounts.filter { it.isActive } }
    val matchingCategories = remember(categories, form.type) {
        categories.filter { it.type == form.type }
    }
    val isLoanMode = form.loanMode != null
    val activeLoanMode = form.loanMode
    val modeLabel = when (activeLoanMode) {
        FriendLoanType.LENT -> "Lend"
        FriendLoanType.BORROWED -> "Borrow"
        null -> form.type.label
    }
    val accent = when (activeLoanMode) {
        FriendLoanType.LENT -> Color(0xFFD97706)
        FriendLoanType.BORROWED -> Color(0xFF0D9488)
        null -> transactionTypeColor(form.type)
    }
    val headerGradient = when (activeLoanMode) {
        FriendLoanType.LENT -> listOf(Color(0xFF92400E), Color(0xFFD97706))
        FriendLoanType.BORROWED -> listOf(Color(0xFF0F766E), Color(0xFF0D9488))
        null -> when (form.type) {
            TransactionType.INCOME -> listOf(Color(0xFF064E3B), AppColors.Income)
            TransactionType.EXPENSE -> listOf(Color(0xFF7F1D1D), AppColors.Expense)
            TransactionType.TRANSFER -> listOf(AppColors.DeepNavy, AppColors.Transfer)
        }
    }
    val isEditing = form.existingId != null || form.existingLoanId != null
    val selectedAcc = activeAccounts.find { it.accountId == form.accountId }
    val selectedDestinationAcc = activeAccounts.find { it.accountId == form.destinationAccountId }
    val isOutgoingMode = (isLoanMode && activeLoanMode == FriendLoanType.LENT && !form.isPaidDirectlyForMe) ||
        (!isLoanMode && (form.type == TransactionType.EXPENSE || form.type == TransactionType.TRANSFER))
    val availableMinorForOutgoing: Long? = if (
        isOutgoingMode && selectedAcc != null && selectedAcc.accountType != AccountType.CREDIT_CARD
    ) {
        val creditBack = if (form.originalOutgoingAccountId == selectedAcc.accountId) {
            form.originalOutgoingAmountMinorUnits
        } else 0L
        selectedAcc.currentBalanceMinorUnits + creditBack
    } else null
    val typedAmountMinor = AmountExpressionEvaluator.toMinorUnits(form.amountInput) ?: 0L
    val exceedsAvailableBalance = availableMinorForOutgoing != null && typedAmountMinor > availableMinorForOutgoing
    val availableBalanceMessage = if (availableMinorForOutgoing != null && selectedAcc != null) {
        val availableText = MoneyFormatter.format(
            availableMinorForOutgoing.coerceAtLeast(0L),
            currency,
            maskBalance = maskLiveInput
        )
        if (exceedsAvailableBalance) {
            "Insufficient balance in ${selectedAcc.accountName}! Available: $availableText"
        } else {
            "Available in ${selectedAcc.accountName}: $availableText"
        }
    } else null

    // Premium popup modal with FIXED gradient header & FIXED footer
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .imePadding()
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .padding(horizontal = 8.dp, vertical = 12.dp)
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
                        text = if (!isEditing) "Add $modeLabel" else "Edit $modeLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (isLoanMode) {
                            "Synced with Lent & Borrow and History"
                        } else {
                            "Smart calculator & instant account sync"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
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
            // Mode selector: Income | Expense | Transfer | Lend | Borrow
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (form.existingLoanId == null) {
                    TransactionType.entries.forEach { t ->
                        ColorfulBorderOptionChip(
                            label = t.label,
                            selected = !isLoanMode && form.type == t,
                            accent = transactionTypeColor(t),
                            onClick = { onTypeChange(t) }
                        )
                    }
                }
                if (form.existingId == null) {
                    ColorfulBorderOptionChip(
                        label = "Lend",
                        selected = activeLoanMode == FriendLoanType.LENT,
                        accent = Color(0xFFD97706),
                        onClick = { onLoanModeChange(FriendLoanType.LENT) }
                    )
                    ColorfulBorderOptionChip(
                        label = "Borrow",
                        selected = activeLoanMode == FriendLoanType.BORROWED,
                        accent = Color(0xFF0D9488),
                        onClick = { onLoanModeChange(FriendLoanType.BORROWED) }
                    )
                }
            }

            if (isLoanMode) {
                PremiumCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val enabled = !form.isPaidDirectlyForMe
                                    setDirectBorrowPaid(enabled)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = form.isPaidDirectlyForMe,
                                onCheckedChange = ::setDirectBorrowPaid
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (activeLoanMode == FriendLoanType.BORROWED) {
                                        "Do not add to bank / cash"
                                    } else {
                                        "Do not deduct from bank / cash"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    if (activeLoanMode == FriendLoanType.BORROWED) {
                                        "Record only (e.g. they paid directly for you). No bank or cash balance is added."
                                    } else {
                                        "People-to-people / external lent. No bank or cash balance is deducted."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (form.isPaidDirectlyForMe) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = form.sendLoanSmsNow && form.phoneNumber.isNotBlank(),
                                    onCheckedChange = { enabled ->
                                        if (enabled && ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.SEND_SMS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            requestDirectBorrowPermissions(
                                                requestSms = true,
                                                requestNotifications = false
                                            )
                                        }
                                        onSendLoanSmsNowChange(enabled)
                                    },
                                    enabled = form.phoneNumber.isNotBlank()
                                )
                                Text(
                                    if (form.phoneNumber.isBlank()) {
                                        "Add a phone number to send an SMS confirmation"
                                    } else {
                                        "Send an SMS confirmation when saved"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Previous Transaction Suggestions (regular add mode only)
            if (!isLoanMode && form.existingId == null && recentSuggestions.isNotEmpty()) {
                val catMap = remember(categories) { categories.associateBy { it.categoryId } }
                val suggestionsForType = remember(recentSuggestions, form.type) {
                    recentSuggestions
                        .filter { it.transactionType == form.type }
                        .distinctBy {
                            "${it.description.trim().lowercase()}|${it.categoryId.orEmpty()}|${it.accountId}|${it.amountMinorUnits}"
                        }
                        .take(8)
                }
                if (suggestionsForType.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Quick Fill from Previous ${form.type.label}s (tap to reuse & edit)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestionsForType.forEach { tx ->
                                val cat = tx.categoryId?.let { catMap[it] }
                                val chipAccent = cat?.let { Color(it.color) } ?: accent
                                val labelTitle = tx.description.trim().ifBlank { cat?.name ?: form.type.label }
                                val amtLabel = MoneyFormatter.format(tx.amountMinorUnits, currency, maskBalance = false)
                                Surface(
                                    onClick = { onApplySuggestion(tx) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = chipAccent.copy(alpha = 0.11f),
                                    border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (cat != null) {
                                            Icon(
                                                imageVector = AppIcons.byKey(cat.icon),
                                                contentDescription = null,
                                                tint = chipAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = "$labelTitle · $amtLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
                                        text = if (form.calculatedPreview != null) "CALCULATOR LIVE" else modeLabel.uppercase(),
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
                            if (availableBalanceMessage != null) {
                                BalanceStatusIndicator(availableBalanceMessage, exceedsAvailableBalance)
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

            // Person & Contact Picker fields (shown in Lend / Borrow mode)
            if (isLoanMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onLoadContacts("")
                                showContactSearch = true
                            } else {
                                contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                    ) {
                        Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Search Contacts", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                            systemPhonePickerLauncher.launch(intent)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                    ) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Phone Picker", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                AppTextField(
                    value = form.personName,
                    onValueChange = onPersonNameChange,
                    label = { Text("Person / Contact Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                AppTextField(
                    value = form.phoneNumber,
                    onValueChange = {
                        onPhoneChange(it)
                        if (form.isPaidDirectlyForMe && it.isNotBlank() &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            requestDirectBorrowPermissions(requestSms = true, requestNotifications = false)
                        }
                    },
                    label = { Text("Phone Number (optional · needed for SMS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Account selector — completely hidden when loan "Do not add/deduct from bank/cash" is checked
            if (activeAccounts.isNotEmpty() && !(isLoanMode && form.isPaidDirectlyForMe)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isLoanMode && activeLoanMode == FriendLoanType.LENT -> "Paid From Account"
                                isLoanMode && activeLoanMode == FriendLoanType.BORROWED -> "Received Into Account"
                                form.type == TransactionType.TRANSFER -> "From Account"
                                else -> "Account"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        AddOptionButton("Add account", onCreateAccountShortcut)
                    }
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
                    if (availableBalanceMessage != null) {
                        BalanceStatusIndicator(availableBalanceMessage, exceedsAvailableBalance)
                    }
                }
            }

            // Destination account for transfer (responsive grid, 2 initial rows + Show More)
            if (!isLoanMode && form.type == TransactionType.TRANSFER && activeAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "To Account",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        AddOptionButton("Add account", onCreateAccountShortcut)
                    }
                    val destCandidates = activeAccounts.filter { it.accountId != form.accountId }
                    if (destCandidates.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Add a second active account to make transfers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.Warning,
                                modifier = Modifier.weight(1f)
                            )
                            AddOptionButton("Add", onCreateAccountShortcut)
                        }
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

            // Category selector (regular Income / Expense only)
            if (!isLoanMode && form.type != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        AddOptionButton("Add category", onCreateCategoryShortcut)
                    }
                    if (matchingCategories.isEmpty()) {
                        Text(
                            "No ${form.type.label.lowercase()} categories yet. Add one to continue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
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
            }

            // Interactive colorful Date Picker card
            ColorfulDateFieldCard(
                label = when (activeLoanMode) {
                    FriendLoanType.LENT -> "Lent Date"
                    FriendLoanType.BORROWED -> "Borrowed Date"
                    null -> "Transaction Date"
                },
                dateIso = form.transactionDate,
                dateFormat = dateFormat,
                accent = accent,
                onClick = { showDatePicker = true }
            )

            // Payment method (regular Income / Expense / Transfer only)
            if (!isLoanMode) {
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

                val cashTransfer = form.type == TransactionType.TRANSFER &&
                   (selectedAcc?.accountType == AccountType.CASH ||
                       selectedDestinationAcc?.accountType == AccountType.CASH)
                if (currency == CurrencyCode.INR && form.paymentMethod == PaymentMethod.CASH &&
                   (form.type != TransactionType.TRANSFER || cashTransfer)
                ) {
                   CashDenominationEntry(
                       type = form.type,
                       tenderedCounts = form.cashDenominationCounts,
                       changeCounts = form.cashChangeCounts,
                       transactionAmountMinorUnits = typedAmountMinor,
                       onCountChange = onCashDenominationCountChange,
                       onUseCalculatedAmount = onUseCashTotal
                   )
                }

                AppTextField(
                    value = form.description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Optional SIM Auto-SMS controls for Lend / Borrow mode
            if (isLoanMode) {
                val hasPhone = form.phoneNumber.isNotBlank()
                val reminderDays = form.reminderAfterDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7
                val previewSmsDate = FriendLoanSmsFormatter.computeReminderDate(form.transactionDate, reminderDays)
                PremiumCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, tint = AppColors.Teal, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text("Auto-SMS Reminder via SIM", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (hasPhone) "Sends automatically on due date" else "Add a phone number above to enable",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = form.autoSmsEnabled && hasPhone,
                                onCheckedChange = { if (hasPhone) onAutoSmsEnabledChange(it) },
                                enabled = hasPhone,
                                colors = highVisibilitySwitchColors(AppColors.Teal)
                            )
                        }
                        if (form.autoSmsEnabled && hasPhone) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(1 to AppColors.Rose, 3 to Color(0xFFEA580C), 7 to AppColors.Teal, 15 to Color(0xFF0284C7), 30 to AppColors.Indigo).forEach { (d, c) ->
                                    ColorfulBorderOptionChip(
                                        label = "${d}d",
                                        selected = reminderDays == d,
                                        accent = c,
                                        onClick = { onReminderDaysChange(d.toString()) }
                                    )
                                }
                            }
                            ColorfulDateFieldCard(
                                label = "Reminder SMS Date (in $reminderDays days)",
                                dateIso = previewSmsDate,
                                dateFormat = dateFormat,
                                accent = AppColors.Teal,
                                onClick = { showLoanSmsDatePicker = true }
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val pool = listOf("09:00", "12:00", "15:00", "18:00", "20:00", "21:30")
                                listOf(1, 2, 3, 4, 5, 6).forEach { count ->
                                    ColorfulBorderOptionChip(
                                        label = "${count}x",
                                        selected = form.autoSmsTimes.size == count,
                                        accent = accent,
                                        onClick = {
                                            val next = if (count <= form.autoSmsTimes.size) {
                                                form.autoSmsTimes.take(count)
                                            } else {
                                                val m = form.autoSmsTimes.toMutableList()
                                                for (slot in pool) {
                                                    if (m.size >= count) break
                                                    if (slot !in m) m.add(slot)
                                                }
                                                m
                                            }
                                            onAutoSmsTimesChange(next)
                                        }
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                form.autoSmsTimes.forEachIndexed { idx, slot ->
                                    val parsed = PaymentReminderWorker.parseNotifyTime(slot)
                                    ColorfulBorderOptionChip(
                                        label = PaymentReminderWorker.formatTime12h(slot),
                                        selected = true,
                                        accent = AppColors.Indigo,
                                        showCheckWhenSelected = false,
                                        leadingContent = {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        },
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, h, m ->
                                                    val updated = form.autoSmsTimes.toMutableList().apply {
                                                        set(idx, PaymentReminderWorker.formatTime24h(h, m))
                                                    }
                                                    onAutoSmsTimesChange(updated)
                                                },
                                                parsed.hour,
                                                parsed.minute,
                                                false
                                            ).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AppTextAreaField(
                value = form.notes,
                onValueChange = onNotesChange,
                label = { Text(if (isLoanMode) "Notes / Reason (optional)" else "Notes (optional)") },
                initialHeight = 88.dp,
                modifier = Modifier.fillMaxWidth()
            )

            if (!isLoanMode) {
                AppTextField(
                    value = form.tagsInput,
                    onValueChange = onTagsChange,
                    label = { Text("Tags (comma separated, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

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

            if (!isLoanMode && form.type != TransactionType.TRANSFER) {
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
                        ColorfulBorderOptionChip(
                            label = "Alert Time: ${PaymentReminderWorker.formatTime12h(form.reminderTime)} (Tap to pick)",
                            selected = true,
                            accent = AppColors.Indigo,
                            showCheckWhenSelected = false,
                            onClick = {
                                val parsed = PaymentReminderWorker.parseNotifyTime(form.reminderTime)
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        onReminderTimeChange(PaymentReminderWorker.formatTime24h(h, m))
                                    },
                                    parsed.hour,
                                    parsed.minute,
                                    false
                                ).show()
                            }
                        )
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
                    enabled = !form.isSubmitting && activeAccounts.isNotEmpty() && !exceedsAvailableBalance,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        disabledContainerColor = accent.copy(alpha = 0.16f),
                        disabledContentColor = accent
                    ),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        when {
                            form.isSubmitting -> "Saving..."
                            !isEditing -> "Save $modeLabel"
                            else -> "Update $modeLabel"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        ColorfulDatePickerDialog(
            title = when (activeLoanMode) {
                FriendLoanType.LENT -> "Select Lent Date"
                FriendLoanType.BORROWED -> "Select Borrowed Date"
                null -> "Select Transaction Date"
            },
            initialDateIso = form.transactionDate,
            dateFormat = dateFormat,
            accentGradient = headerGradient,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                onDateChange(it)
                showDatePicker = false
            }
        )
    }

    if (showLoanSmsDatePicker) {
        val currentDays = form.reminderAfterDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7
        ColorfulDatePickerDialog(
            title = "Reminder SMS Date",
            initialDateIso = FriendLoanSmsFormatter.computeReminderDate(form.transactionDate, currentDays),
            dateFormat = dateFormat,
            accentGradient = AppColors.HeaderGradient,
            onDismiss = { showLoanSmsDatePicker = false },
            onDateSelected = { pickedIso ->
                val base = DateTimeUtils.parseLocalDate(form.transactionDate)
                val target = DateTimeUtils.parseLocalDate(pickedIso)
                if (base != null && target != null) {
                    val diff = ChronoUnit.DAYS.between(base, target).toInt().coerceIn(1, 365)
                    onReminderDaysChange(diff.toString())
                }
                showLoanSmsDatePicker = false
            }
        )
    }

    if (showContactSearch) {
        ContactPickerDialog(
            contacts = form.contacts,
            isLoading = form.isLoadingContacts,
            onSearchChange = onLoadContacts,
            onSelect = { entry ->
                onLoanContactSelected(entry)
                showContactSearch = false
            },
            onDismiss = { showContactSearch = false }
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

@Composable
private fun CashDenominationEntry(
    type: TransactionType,
    tenderedCounts: Map<String, String>,
    changeCounts: Map<String, String>,
    transactionAmountMinorUnits: Long,
    onCountChange: (CashDenominationKind, Int, String, Boolean) -> Unit,
    onUseCalculatedAmount: (Long) -> Unit
) {
    var expanded by remember(type) {
        mutableStateOf(tenderedCounts.isNotEmpty() || changeCounts.isNotEmpty())
    }
    val breakdown = CashDenominationBreakdown(
        tendered = CashDenominationCalculator.fromInputMap(tenderedCounts),
        changeReturned = if (type == TransactionType.EXPENSE) {
            CashDenominationCalculator.fromInputMap(changeCounts)
        } else {
            emptyList()
        }
    )
    val tenderedTotal = CashDenominationCalculator.totalMinorUnits(breakdown.tendered)
    val changeTotal = CashDenominationCalculator.totalMinorUnits(breakdown.changeReturned)
    val calculatedTotal = CashDenominationCalculator.transactionAmountMinorUnits(type, breakdown)

    PremiumCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Cash denominations (optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        when (type) {
                            TransactionType.EXPENSE -> "Count cash paid and change received."
                            TransactionType.TRANSFER -> "Count the notes and coins being transferred."
                            TransactionType.INCOME -> "Count the cash received to calculate its total."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (expanded) "Hide" else "Count cash")
                }
            }

            if (expanded) {
                HorizontalDivider()
                if (type == TransactionType.EXPENSE) {
                    CashDenominationCountFields(
                        title = "Cash paid",
                        counts = tenderedCounts,
                        isChangeReturned = false,
                        onCountChange = onCountChange
                    )
                    CashDenominationCountFields(
                        title = "Change received",
                        counts = changeCounts,
                        isChangeReturned = true,
                        onCountChange = onCountChange
                    )
                    CashDenominationAmountLine("Cash paid", tenderedTotal)
                    CashDenominationAmountLine("Change received", changeTotal)
                } else {
                    CashDenominationCountFields(
                        title = if (type == TransactionType.TRANSFER) "Cash transferred" else "Cash received",
                        counts = tenderedCounts,
                        isChangeReturned = false,
                        onCountChange = onCountChange
                    )
                }

                if (calculatedTotal == null) {
                    Text(
                        "Change received cannot be greater than cash paid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Expense
                    )
                } else {
                    CashDenominationAmountLine(
                        when (type) {
                            TransactionType.EXPENSE -> "Net expense"
                            TransactionType.TRANSFER -> "Transfer total"
                            TransactionType.INCOME -> "Cash total"
                        },
                        calculatedTotal,
                        emphasize = true
                    )
                    if (calculatedTotal > 0L && calculatedTotal != transactionAmountMinorUnits) {
                        Text(
                            "This count differs from the transaction amount.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { onUseCalculatedAmount(calculatedTotal) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Use counted amount")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashDenominationAmountLine(
    label: String,
    amountMinorUnits: Long,
    emphasize: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            MoneyFormatter.format(amountMinorUnits, CurrencyCode.INR, maskBalance = false),
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasize) AppColors.Teal else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AddOptionButton(
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun BalanceStatusIndicator(message: String, isInsufficient: Boolean) {
    Surface(
        color = if (isInsufficient) AppColors.Expense.copy(alpha = 0.16f)
        else AppColors.Income.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isInsufficient) AppColors.Expense else AppColors.Income,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
