package com.moneymanager.app.feature.friends

import android.Manifest
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppSearchField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.device.AndroidSmsSender
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.device.ContactsReader
import com.moneymanager.app.core.domain.FriendLoanLedgerKind
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanStatus
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.SmsDeliveryStatus
import kotlinx.coroutines.launch

@Composable
fun FriendsScreen(
    state: FriendsUiState,
    onSetFilter: (FriendLoanFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLentVisibility: () -> Unit = {},
    onToggleBorrowedVisibility: () -> Unit = {},
    onToggleLoanVisibility: (String) -> Unit = {},
    onLoadContacts: (String) -> Unit,
    onSaveLoan: (FriendLoanFormInput) -> Unit,
    onAddPayment: (loanId: String, amountInput: String, accountId: String, date: String, note: String) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onSendSmsNow: (FriendLoan, String?) -> Unit,
    onPostFeedback: (String) -> Unit,
    onConsumeFeedback: () -> Unit,
    onDismissSmsFallback: () -> Unit,
    onDismissPostPaymentSmsPrompt: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditor by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<FriendLoan?>(null) }
    var prefillType by remember { mutableStateOf<FriendLoanType?>(null) }
    var prefillName by remember { mutableStateOf("") }
    var prefillPhone by remember { mutableStateOf("") }
    var prefillFromContacts by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<FriendLoan?>(null) }
    var deleteTarget by remember { mutableStateOf<FriendLoan?>(null) }
    var showContactSearch by remember { mutableStateOf(false) }
    var pickedContact by remember { mutableStateOf<ContactEntry?>(null) }
    var pendingSmsLoan by remember { mutableStateOf<FriendLoan?>(null) }
    var smsConfirmTarget by remember { mutableStateOf<FriendLoan?>(null) }
    var smsConfirmMessage by remember { mutableStateOf("") }
    var hasSmsPermission by remember { mutableStateOf(AndroidSmsSender.hasSendSmsPermission(context)) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        val pending = pendingSmsLoan
        pendingSmsLoan = null
        if (granted) {
            if (pending != null) {
                smsConfirmMessage = FriendLoanSmsFormatter.resolveSmsMessage(pending, state.settings.currency, state.settings.dateFormat)
                smsConfirmTarget = pending
            } else {
                onPostFeedback("SIM SMS permission granted.")
            }
        } else {
            onPostFeedback("SMS permission denied. You can still send via your SMS app.")
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onLoadContacts("")
            showContactSearch = true
        } else {
            onPostFeedback("Contacts permission denied. Use Phone Picker or type manually.")
        }
    }

    val systemPhonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val entry = ContactsReader.readContactFromPhoneUri(context, uri)
            if (entry != null) {
                pickedContact = entry
            } else {
                onPostFeedback("Could not read phone number from selected contact.")
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingLoan = null
                    prefillType = null
                    prefillName = ""
                    prefillPhone = ""
                    prefillFromContacts = false
                    showEditor = true
                },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add lent or borrow entry")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Hero Card
            item {
                PremiumCard(containerColor = AppColors.DeepNavy) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Lent & Borrow · Net Position",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFCBD8E8)
                            )
                            IconButton(onClick = onTogglePrivacy, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (state.balanceMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle visibility",
                                    tint = Color.White
                                )
                            }
                        }
                        val net = state.summary.netPositionMinorUnits
                        Text(
                            text = MoneyFormatter.format(net, currency, maskBalance = state.balanceMasked),
                            style = MaterialTheme.typography.headlineMedium.tabular(),
                            color = if (net >= 0L) AppColors.TealLight else Color(0xFFFCA5A5)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("To Receive (Lent)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                        IconButton(onClick = onToggleLentVisibility, modifier = Modifier.size(22.dp)) {
                                            Icon(
                                                imageVector = if (state.lentMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle lent total",
                                                tint = Color(0xFFCBD8E8),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        MoneyFormatter.format(state.summary.toReceiveMinorUnits, currency, maskBalance = state.lentMasked),
                                        style = MaterialTheme.typography.titleSmall.tabular(),
                                        color = Color(0xFF86EFAC),
                                        maxLines = 1
                                    )
                                    Text("${state.summary.activeLentCount} active", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("To Pay (Borrowed)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                        IconButton(onClick = onToggleBorrowedVisibility, modifier = Modifier.size(22.dp)) {
                                            Icon(
                                                imageVector = if (state.borrowedMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle borrowed total",
                                                tint = Color(0xFFCBD8E8),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        MoneyFormatter.format(state.summary.toPayMinorUnits, currency, maskBalance = state.borrowedMasked),
                                        style = MaterialTheme.typography.titleSmall.tabular(),
                                        color = Color(0xFFFCA5A5),
                                        maxLines = 1
                                    )
                                    Text("${state.summary.activeBorrowedCount} active", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                }
                            }
                        }
                        if (state.summary.overdueCount > 0) {
                            StatusPill(
                                label = "${state.summary.overdueCount} overdue reminder(s)",
                                color = AppColors.Warning
                            )
                        }
                    }
                }
            }

            // SMS Permission banner when not granted yet
            if (!hasSmsPermission) {
                item {
                    PremiumCard(
                        containerColor = AppColors.Warning.copy(alpha = 0.12f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, tint = AppColors.Warning, modifier = Modifier.size(20.dp))
                            Text(
                                "Allow SIM SMS permission to send automatic reminders & instant SMS directly.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 32.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning)
                            ) {
                                Text("Allow", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Compact Search box (search icon on right side) + Filter chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSearchField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholderText = "Search person name, number or note..."
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FriendLoanFilter.entries.forEach { f ->
                            val fColor = when (f) {
                                FriendLoanFilter.ALL -> AppColors.Indigo
                                FriendLoanFilter.LENT -> AppColors.Expense
                                FriendLoanFilter.BORROWED -> AppColors.Income
                                FriendLoanFilter.SETTLED -> AppColors.Teal
                            }
                            ColorfulBorderOptionChip(
                                label = f.label,
                                selected = state.filter == f,
                                accent = fColor,
                                onClick = { onSetFilter(f) }
                            )
                        }
                    }
                }
            }

            if (state.filteredLoans.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = if (state.loans.isEmpty()) "No Lent or Borrow Records" else "No Matching Records",
                            subtitle = "Track money lent to or borrowed from any person (friend, family, colleague, shop...), link a bank/cash account, pick from Contacts or type manually, and send automatic or manual SIM SMS reminders.",
                            actionLabel = "Add Lend / Borrow",
                            onAction = {
                                editingLoan = null
                                prefillType = null
                                prefillName = ""
                                prefillPhone = ""
                                prefillFromContacts = false
                                showEditor = true
                            }
                        )
                    }
                }
            } else {
                items(state.filteredLoans, key = { it.loanId }) { loan ->
                    FriendLoanCard(
                        loan = loan,
                        account = state.accountsById[loan.accountId],
                        accountsById = state.accountsById,
                        currency = currency,
                        dateFormat = dateFormat,
                        isMasked = loan.isAmountHidden,
                        isSendingSms = state.sendingLoanId == loan.loanId,
                        onToggleMask = { onToggleLoanVisibility(loan.loanId) },
                        onAddMore = {
                            editingLoan = null
                            prefillType = loan.loanType
                            prefillName = loan.friendName
                            prefillPhone = loan.phoneNumber
                            prefillFromContacts = loan.isFromContacts
                            showEditor = true
                        },
                        onSendSms = {
                            if (FriendLoanSmsFormatter.isValidPhoneNumber(loan.phoneNumber)) {
                                smsConfirmMessage = FriendLoanSmsFormatter.resolveSmsMessage(loan, currency, dateFormat)
                                smsConfirmTarget = loan
                            } else {
                                onPostFeedback("Add a valid phone number first to send SMS.")
                            }
                        },
                        onRepay = { paymentTarget = loan },
                        onEdit = {
                            editingLoan = loan
                            prefillType = null
                            prefillName = ""
                            prefillPhone = ""
                            prefillFromContacts = false
                            showEditor = true
                        },
                        onDelete = { deleteTarget = loan }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        AddEditFriendLoanDialog(
            existing = editingLoan,
            activeAccounts = state.activeAccounts,
            currency = currency,
            dateFormat = dateFormat,
            pickedContact = pickedContact,
            onConsumePickedContact = { pickedContact = null },
            hasSmsPermission = hasSmsPermission,
            onRequestSearchContacts = {
                if (ContactsReader.hasReadContactsPermission(context)) {
                    onLoadContacts("")
                    showContactSearch = true
                } else {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            },
            onRequestSystemContactPicker = {
                val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                runCatching { systemPhonePickerLauncher.launch(intent) }
                    .onFailure { onPostFeedback("No contacts app available on device.") }
            },
            onRequestSmsPermission = {
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            },
            onDismiss = {
                showEditor = false
                pickedContact = null
            },
            onSave = { input ->
                showEditor = false
                onSaveLoan(input)
            },
            existingLoans = state.loans,
            prefillLoanType = prefillType,
            prefillFriendName = prefillName,
            prefillPhoneNumber = prefillPhone,
            prefillIsFromContacts = prefillFromContacts
        )
    }

    if (showContactSearch) {
        ContactPickerDialog(
            contacts = state.contacts,
            isLoading = state.isLoadingContacts,
            onSearchChange = onLoadContacts,
            onSelect = { entry ->
                pickedContact = entry
                showContactSearch = false
            },
            onDismiss = { showContactSearch = false }
        )
    }

    paymentTarget?.let { loan ->
        FriendLoanPaymentDialog(
            loan = loan,
            activeAccounts = state.activeAccounts,
            currency = currency,
            dateFormat = dateFormat,
            onDismiss = { paymentTarget = null },
            onConfirm = { amount, accId, date, note ->
                paymentTarget = null
                onAddPayment(loan.loanId, amount, accId, date, note)
            }
        )
    }

    deleteTarget?.let { loan ->
        val rem = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
        val isPending = !loan.isSettled && rem > 0L
        if (isPending) {
            CompactInteractiveDialog(
                title = "Cannot Delete Pending Entry",
                onDismiss = { deleteTarget = null },
                headerGradientColors = listOf(Color(0xFF92400E), AppColors.Warning),
                confirmButton = {
                    Button(
                        onClick = {
                            deleteTarget = null
                            paymentTarget = loan
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) {
                        Text("Settle / Pay", style = MaterialTheme.typography.labelMedium)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { deleteTarget = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Text(
                    "Pending amount of ${MoneyFormatter.format(rem, currency)} for '${loan.friendName}' cannot be deleted. Please settle the full amount first.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            ConfirmDialog(
                title = "Delete '${loan.friendName}'?",
                message = "This removes the settled ${loan.loanType.shortLabel.lowercase()} record and updates linked balance records.",
                confirmText = "Delete",
                isDestructive = true,
                onConfirm = {
                    deleteTarget = null
                    onDeleteLoan(loan.loanId)
                },
                onDismiss = { deleteTarget = null }
            )
        }
    }

    LaunchedEffect(state.postPaymentSmsPrompt) {
        state.postPaymentSmsPrompt?.let { (loan, suggestedMsg) ->
            smsConfirmMessage = suggestedMsg
            smsConfirmTarget = loan
            onDismissPostPaymentSmsPrompt()
        }
    }

    smsConfirmTarget?.let { loan ->
        val previewAccent = when {
            loan.isSettled -> AppColors.Income
            loan.loanType == FriendLoanType.LENT -> AppColors.Teal
            else -> AppColors.Indigo
        }
        CompactInteractiveDialog(
            title = if (loan.isSettled) "Send Settled Confirmation SMS?" else "Confirm SMS Send",
            onDismiss = { smsConfirmTarget = null },
            headerGradientColors = if (loan.isSettled) {
                listOf(Color(0xFF0A5C38), AppColors.Income)
            } else {
                AppColors.HeaderGradient
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalMsg = smsConfirmMessage.trim()
                        smsConfirmTarget = null
                        if (AndroidSmsSender.hasSendSmsPermission(context)) {
                            onSendSmsNow(loan, finalMsg.takeIf { it.isNotEmpty() })
                        } else {
                            pendingSmsLoan = loan
                            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                        }
                    },
                    enabled = smsConfirmMessage.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
                ) { Text("Send via SIM", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { smsConfirmTarget = null },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Skip / Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "To: ${loan.friendName} (${loan.phoneNumber})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = previewAccent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Preview (highlighted key details)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = previewAccent
                        )
                        Text(
                            text = buildHighlightedSmsAnnotated(smsConfirmMessage, previewAccent),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                com.moneymanager.app.core.designsystem.AppTextAreaField(
                    value = smsConfirmMessage,
                    onValueChange = { smsConfirmMessage = it },
                    label = { Text("SMS Message (editable)") },
                    initialHeight = 128.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Standard mobile SMS sends plain text without bold formatting. The automated-message note at the bottom lets the recipient know this reminder was generated by Money Manager.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    state.smsFallbackRequest?.let { req ->
        CompactInteractiveDialog(
            title = "Open SMS App?",
            onDismiss = onDismissSmsFallback,
            confirmButton = {
                Button(
                    onClick = {
                        val intent = AndroidSmsSender.buildSmsAppFallbackIntent(req.phoneNumber, req.message)
                        runCatching { context.startActivity(intent) }
                            .onFailure { onPostFeedback("No SMS app available on this device.") }
                        onDismissSmsFallback()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Open SMS App", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissSmsFallback,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Text(
                "Direct SIM SMS permission was not granted. You can open your phone's SMS app with the message pre-filled for ${req.friendName} (${req.phoneNumber}).",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun FriendLoanCard(
    loan: FriendLoan,
    account: Account?,
    accountsById: Map<String, Account>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    isMasked: Boolean,
    isSendingSms: Boolean,
    onToggleMask: () -> Unit = {},
    onAddMore: () -> Unit = {},
    onSendSms: () -> Unit,
    onRepay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = FriendLoanSmsFormatter.statusOf(loan)
    val paid = FriendLoanSmsFormatter.paidAmountMinorUnits(loan)
    val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
    val typeColor = if (loan.loanType == FriendLoanType.LENT) AppColors.Expense else AppColors.Income
    val daysLeft = FriendLoanSmsFormatter.daysUntilReminder(loan.reminderDate)
    val ledgerEvents = remember(loan) { FriendLoanSmsFormatter.buildLedgerEvents(loan) }
    val entriesCount = remember(loan) { FriendLoanSmsFormatter.effectiveEntries(loan).size }
    val hasMixedBankState = remember(loan) {
        val entries = FriendLoanSmsFormatter.effectiveEntries(loan)
        entries.any { it.excludedFromBank } && entries.any { !it.excludedFromBank }
    }
    var showFullHistory by remember(loan.loanId) { mutableStateOf(false) }

    PremiumCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (account != null) {
                    BankLogoBadge(
                        bankCode = account.bankCode,
                        accountName = account.accountName,
                        accountType = account.accountType,
                        fallbackColor = account.accountColor,
                        cashIconKey = account.accountIcon,
                        size = 40.dp
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(typeColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = typeColor)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = loan.friendName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            label = if (status == FriendLoanStatus.SETTLED) "Settled" else loan.loanType.shortLabel,
                            color = if (status == FriendLoanStatus.SETTLED) AppColors.Teal else typeColor
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (loan.isFromContacts) {
                            Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(12.dp), tint = AppColors.Teal)
                        }
                        Text(
                            text = loan.phoneNumber.ifBlank { "No phone number" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (account != null) {
                            BankLogoBadge(
                                bankCode = account.bankCode,
                                accountName = account.accountName,
                                accountType = account.accountType,
                                fallbackColor = account.accountColor,
                                cashIconKey = account.accountIcon,
                                size = 14.dp
                            )
                        }
                        Text(
                            text = when {
                                loan.isPaidDirectlyForBorrower -> "No bank/cash affected · ${DateTimeUtils.formatDate(loan.loanDate, dateFormat)}"
                                hasMixedBankState -> "Mixed bank & direct · ${DateTimeUtils.formatDate(loan.loanDate, dateFormat)}"
                                else -> "${account?.accountName ?: "Direct"} · ${DateTimeUtils.formatDate(loan.loanDate, dateFormat)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (loan.isPaidDirectlyForBorrower) {
                        Text(
                            if (loan.loanType == FriendLoanType.BORROWED) {
                                "Not added to bank / cash (direct record)"
                            } else {
                                "Not deducted from bank / cash (people to people)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Teal
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = MoneyFormatter.format(remaining, currency, maskBalance = isMasked),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = if (status == FriendLoanStatus.SETTLED) AppColors.Teal else typeColor
                        )
                        if (paid > 0L) {
                            Text(
                                text = "of ${MoneyFormatter.format(loan.amountMinorUnits, currency, maskBalance = isMasked)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onToggleMask, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle loan amount visibility",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (!loan.notes.isNullOrBlank()) {
                Text(loan.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Always-visible History summary bar with Eye icon to inspect every single event
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFullHistory = !showFullHistory }
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = AppColors.Teal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "History · $entriesCount added · ${loan.payments.size} paid",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showFullHistory = !showFullHistory },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (showFullHistory) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showFullHistory) "Hide full history" else "Show full history",
                                tint = AppColors.Teal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showFullHistory) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ledgerEvents.forEach { ev ->
                                val isAdded = ev.kind == FriendLoanLedgerKind.ADDED
                                val evColor = if (isAdded) typeColor else AppColors.Income
                                val evSign = if (isAdded) "+" else "-"
                                val evTitle = when {
                                    isAdded && loan.loanType == FriendLoanType.LENT -> "Lent added"
                                    isAdded && loan.loanType == FriendLoanType.BORROWED -> "Borrowed added"
                                    loan.loanType == FriendLoanType.LENT -> "Received (deducted)"
                                    else -> "Repaid (deducted)"
                                }
                                val accLabel = when {
                                    ev.excludedFromBank && loan.loanType == FriendLoanType.BORROWED -> "Not added to bank"
                                    ev.excludedFromBank && loan.loanType == FriendLoanType.LENT -> "Not deducted from bank"
                                    else -> accountsById[ev.accountId]?.accountName ?: "Direct"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "$evTitle · ${DateTimeUtils.formatDate(ev.dateIso, dateFormat)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (!ev.note.isNullOrBlank()) {
                                                Text(
                                                    text = ev.note,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = accLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppColors.Teal
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "$evSign${MoneyFormatter.format(ev.amountMinorUnits, currency, maskBalance = isMasked)}",
                                                style = MaterialTheme.typography.labelMedium.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = evColor
                                            )
                                            Text(
                                                text = "Bal: ${MoneyFormatter.format(ev.runningBalanceMinorUnits, currency, maskBalance = isMasked)}",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reminder & SMS Status Pills
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loan.autoSmsEnabled && !loan.isSettled && loan.reminderDate != null) {
                    val timesLabel = loan.autoSmsTimes.joinToString(", ") { slot ->
                        val p = slot.split(":")
                        val hh = p.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
                        val mm = p.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        val h12 = if (hh == 0) 12 else if (hh > 12) hh - 12 else hh
                        val ap = if (hh < 12) "AM" else "PM"
                        "$h12:${mm.toString().padStart(2, '0')} $ap"
                    }
                    val label = when {
                        daysLeft == null -> "Auto-SMS: ${DateTimeUtils.formatDate(loan.reminderDate, dateFormat)} · $timesLabel"
                        daysLeft < 0L -> "Overdue ${-daysLeft}d · $timesLabel"
                        daysLeft == 0L -> "Due Today · $timesLabel"
                        else -> "Auto-SMS in ${daysLeft}d (${DateTimeUtils.formatDate(loan.reminderDate, dateFormat)}) · $timesLabel"
                    }
                    val color = if (daysLeft != null && daysLeft <= 0L) AppColors.Warning else AppColors.Teal
                    StatusPill(label = label, color = color)
                }
                when (loan.smsStatus) {
                    SmsDeliveryStatus.SENT -> StatusPill(
                        label = "SMS Sent${loan.lastSmsSentAt?.let { " · ${DateTimeUtils.formatDateTime(it, dateFormat)}" }.orEmpty()}",
                        color = AppColors.Income
                    )
                    SmsDeliveryStatus.FAILED -> StatusPill(label = "SMS Failed", color = AppColors.Expense)
                    SmsDeliveryStatus.PERMISSION_REQUIRED -> StatusPill(label = "Grant SMS Perm", color = AppColors.Warning)
                    else -> Unit
                }
                if (status == FriendLoanStatus.PARTIAL) {
                    StatusPill(label = "Paid ${MoneyFormatter.format(paid, currency, maskBalance = isMasked)}", color = AppColors.Savings)
                }
            }

            // Compact Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSendSms,
                    enabled = !isSendingSms && loan.phoneNumber.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) {
                    if (isSendingSms) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send SMS", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                if (status != FriendLoanStatus.SETTLED) {
                    OutlinedButton(
                        onClick = onRepay,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 34.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (loan.loanType == FriendLoanType.LENT) "Receive" else "Repay",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
                if (status != FriendLoanStatus.SETTLED) {
                    IconButton(onClick = onAddMore, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add more to ${loan.friendName}",
                            tint = typeColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(17.dp))
                }
                val isPending = !loan.isSettled && remaining > 0L
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = if (isPending) "Pending entry — settle first to delete" else "Delete",
                        tint = if (isPending) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else AppColors.Expense,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
