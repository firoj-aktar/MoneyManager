package com.moneymanager.app.feature.mess

import android.Manifest
import android.content.Intent
import android.provider.ContactsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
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
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.groupTypeAccentColor
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.device.AndroidSmsSender
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.device.ContactsReader
import com.moneymanager.app.core.domain.GroupMemberImportParser
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.GroupCustomField
import com.moneymanager.app.core.model.MessMember
import com.moneymanager.app.core.model.SmsDeliveryStatus
import com.moneymanager.app.feature.friends.ContactPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MessScreen(
    state: MessUiState,
    onSelectGroup: (String) -> Unit = {},
    onCreateGroup: (
        groupName: String,
        groupType: String,
        defaultAmountInput: String,
        receiveAccountId: String?,
        reminderStartDay: Int,
        dueDayOfMonth: Int,
        repeatIntervalDays: Int,
        autoSmsEnabled: Boolean,
        reminderTemplate: String,
        paidTemplate: String,
        customFields: List<GroupCustomField>
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteGroup: (String) -> Unit = {},
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSetFilter: (MessMemberFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onLoadContacts: (String) -> Unit,
    onSaveConfig: (
        messName: String,
        groupType: String,
        defaultAmountInput: String,
        receiveAccountId: String?,
        reminderStartDay: Int,
        dueDayOfMonth: Int,
        repeatIntervalDays: Int,
        autoSmsEnabled: Boolean,
        reminderTemplate: String,
        paidTemplate: String,
        customFields: List<GroupCustomField>
    ) -> Unit,
    onSaveMember: (
        existingId: String?,
        name: String,
        phone: String,
        isFromContacts: Boolean,
        amountInput: String,
        roomNote: String,
        customFieldValues: Map<String, String>
    ) -> Unit,
    onSetMemberActive: (String, Boolean) -> Unit,
    onDeleteMember: (String) -> Unit,
    onMarkPaid: (memberId: String, paid: Boolean, accountId: String?, sendPaidSms: Boolean, customPaidMessage: String?) -> Unit,
    onSendIndividualSms: (MessMember, isPaidThankYou: Boolean, customMessage: String) -> Unit,
    onSendBulkReminder: (template: String) -> Unit,
    onParseImportFile: (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> },
    onConfirmBulkImport: () -> Unit = {},
    onDismissImportPreview: () -> Unit = {},
    onPostFeedback: (String) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showMemberEditor by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MessMember?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showDeleteGroupConfirm by remember { mutableStateOf(false) }
    var showContactSearch by remember { mutableStateOf(false) }
    var pickedContact by remember { mutableStateOf<ContactEntry?>(null) }
    var markPaidTarget by remember { mutableStateOf<MessMemberRow?>(null) }
    var markUnpaidTarget by remember { mutableStateOf<MessMemberRow?>(null) }
    var deleteTarget by remember { mutableStateOf<MessMember?>(null) }
    var activeToggleTarget by remember { mutableStateOf<Pair<MessMember, Boolean>?>(null) }
    var showBulkConfirm by remember { mutableStateOf(false) }
    var singleSmsTarget by remember { mutableStateOf<Pair<MessMemberRow, Boolean>?>(null) }
    var hasSmsPermission by remember { mutableStateOf(AndroidSmsSender.hasSendSmsPermission(context)) }

    val saveDemoXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val bytes = GroupMemberImportParser.buildDemoXlsxBytesForGroup(
                            groupType = state.config.groupType,
                            customFields = state.customFields
                        )
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes); it.flush() }
                            ?: error("Could not save demo Excel file.")
                    }
                }
                onPostFeedback(
                    if (res.isSuccess) "Demo Excel (.xlsx) saved! Fill it and upload back here."
                    else "Save failed: ${res.exceptionOrNull()?.message}"
                )
            }
        }
    }

    val saveDemoCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val bytes = GroupMemberImportParser.buildDemoCsvBytesForGroup(
                            groupType = state.config.groupType,
                            customFields = state.customFields
                        )
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes); it.flush() }
                            ?: error("Could not save demo CSV file.")
                    }
                }
                onPostFeedback(
                    if (res.isSuccess) "Demo CSV saved! Fill it in Excel and upload back here."
                    else "Save failed: ${res.exceptionOrNull()?.message}"
                )
            }
        }
    }

    val uploadImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = runCatching {
                    withContext(Dispatchers.IO) {
                        var fileName = "members.xlsx"
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) fileName = c.getString(0) ?: fileName
                        }
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read selected file.")
                        fileName to bytes
                    }
                }
                loaded.onSuccess { (name, bytes) ->
                    onParseImportFile(name, bytes)
                }.onFailure { err ->
                    onPostFeedback(err.message ?: "Failed to read file.")
                }
            }
        }
    }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        onPostFeedback(if (granted) "SIM SMS permission granted!" else "SMS permission denied.")
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onLoadContacts("")
            showContactSearch = true
        } else {
            onPostFeedback("Contacts permission denied. Use Phone Picker or type manually.")
        }
    }

    val phonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val entry = ContactsReader.readContactFromPhoneUri(context, uri)
            if (entry != null) pickedContact = entry
            else onPostFeedback("Could not read selected contact.")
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
    val monthKey = state.selectedMonth.toString()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingMember = null; showMemberEditor = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add member or student")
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
            // Multi-Group Switcher Strip + "+ New Group" button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.groups.forEach { grp ->
                        val isSelected = grp.groupId == state.selectedGroup.groupId
                        val cnt = state.groupMemberCounts[grp.groupId] ?: 0
                        ColorfulBorderOptionChip(
                            label = "${grp.config.messName} ($cnt)",
                            selected = isSelected,
                            accent = groupTypeAccentColor(grp.config.groupType),
                            onClick = { onSelectGroup(grp.groupId) }
                        )
                    }
                    Surface(
                        onClick = { showCreateGroupDialog = true },
                        color = AppColors.Teal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AppColors.Teal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Group", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AppColors.Teal)
                        }
                    }
                }
            }

            // Gradient Mess Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(AppColors.HeaderGradient))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            state.config.messName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            color = Color.White.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = state.config.groupType.ifBlank { "Group" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "SMS from Day ${state.config.reminderStartDay} · Due Day ${state.config.dueDayOfMonth} · ${
                                            when (state.config.repeatIntervalDays) {
                                                0 -> "One-time"
                                                1 -> "Daily"
                                                else -> "Every ${state.config.repeatIntervalDays}d"
                                            }
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFCDE7EC)
                                    )
                                }
                                IconButton(onClick = onToggleVisibility, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        if (state.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle collection amounts",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Group settings", tint = Color.White)
                                }
                            }

                            // Month switcher pill
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = onPreviousMonth, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = Color.White)
                                    }
                                    Text(
                                        DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    IconButton(onClick = onNextMonth, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = Color.White)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MessStatBox("Collected", MoneyFormatter.format(state.summary.totalCollectedMinorUnits, currency, maskBalance = state.isHidden), Color(0xFF86EFAC), Modifier.weight(1f))
                                MessStatBox("Pending", MoneyFormatter.format(state.summary.totalPendingMinorUnits, currency, maskBalance = state.isHidden), Color(0xFFFCA5A5), Modifier.weight(1f))
                                MessStatBox("Members", "${state.summary.paidCount} / ${state.summary.activeMemberCount} Paid", AppColors.TealLight, Modifier.weight(1f))
                            }

                            if (state.summary.activeMemberCount > 0) {
                                val pct = state.summary.paidCount.toFloat() / state.summary.activeMemberCount.toFloat()
                                LinearProgressIndicator(
                                    progress = { pct.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp),
                                    color = Color(0xFF86EFAC),
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }
                    }
                }
            }

            if (!hasSmsPermission) {
                item {
                    PremiumCard(containerColor = AppColors.Warning.copy(alpha = 0.14f), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, tint = AppColors.Warning)
                            Text("Allow SIM SMS permission to send bulk & auto group reminders.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Button(
                                onClick = { smsPermLauncher.launch(Manifest.permission.SEND_SMS) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 32.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning)
                            ) { Text("Allow", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }

            // Bulk SMS progress or action buttons
            item {
                if (state.bulkProgressText != null) {
                    PremiumCard(contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = AppColors.Teal, strokeWidth = 2.5.dp)
                            Text(state.bulkProgressText, style = MaterialTheme.typography.titleSmall, color = AppColors.Teal)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (!AndroidSmsSender.hasSendSmsPermission(context)) {
                                        smsPermLauncher.launch(Manifest.permission.SEND_SMS)
                                    } else {
                                        showBulkConfirm = true
                                    }
                                },
                                enabled = state.allActiveUnpaidRows.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1.4f).heightIn(min = 38.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo)
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SMS All Unpaid (${state.allActiveUnpaidRows.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showSettingsDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp)
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Templates", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.Teal)
                            Spacer(Modifier.width(6.dp))
                            Text("Import Excel / CSV (Bulk Add + Demo Format)", style = MaterialTheme.typography.labelSmall, color = AppColors.Teal, maxLines = 1)
                        }
                    }
                }
            }

            // Compact Search (right-side icon) + Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSearchField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholderText = "Search member / student, phone, class, room..."
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MessMemberFilter.entries.forEach { f ->
                            FilterChip(
                                selected = state.filter == f,
                                onClick = { onSetFilter(f) },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }
            }

            if (state.rows.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = if (state.summary.activeMemberCount == 0) "Add Students or Members" else "No Matching Members",
                            subtitle = "Works for School, Mess, Tuition, Hostel, Society, Gym, Office & Clubs. Add from Contacts or manually, track paid status with checkboxes, and send bulk or auto SIM SMS reminders.",
                            actionLabel = "Add Member / Student",
                            onAction = { editingMember = null; showMemberEditor = true }
                        )
                    }
                }
            } else {
                items(state.rows, key = { it.member.memberId }) { row ->
                    MessMemberCard(
                        row = row,
                        customFields = state.customFields,
                        paidAccount = row.payment.paidAccountId?.let { state.accountsById[it] },
                        currency = currency,
                        dateFormat = dateFormat,
                        isHidden = state.isHidden,
                        isSendingSms = state.sendingMemberId == row.member.memberId,
                        onCheckboxClick = {
                            if (row.payment.isPaid) {
                                markUnpaidTarget = row
                            } else {
                                markPaidTarget = row
                            }
                        },
                        onSendSmsClick = {
                            if (!AndroidSmsSender.hasSendSmsPermission(context)) {
                                smsPermLauncher.launch(Manifest.permission.SEND_SMS)
                            } else {
                                singleSmsTarget = row to row.payment.isPaid
                            }
                        },
                        onToggleActive = { activeToggleTarget = row.member to !row.member.isActive },
                        onEdit = { editingMember = row.member; showMemberEditor = true },
                        onDelete = { deleteTarget = row.member }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showMemberEditor) {
        AddEditMessMemberDialog(
            existing = editingMember,
            defaultAmountMinorUnits = state.config.defaultMonthlyAmountMinorUnits,
            customFields = state.customFields,
            currency = currency,
            pickedContact = pickedContact,
            onConsumePickedContact = { pickedContact = null },
            onRequestSearchContacts = {
                if (ContactsReader.hasReadContactsPermission(context)) {
                    onLoadContacts("")
                    showContactSearch = true
                } else {
                    contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            },
            onRequestSystemContactPicker = {
                val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                runCatching { phonePickerLauncher.launch(intent) }
                    .onFailure { onPostFeedback("No contacts app available.") }
            },
            onDismiss = { showMemberEditor = false; pickedContact = null },
            onSave = { name, phone, fromContacts, amt, room, customVals ->
                showMemberEditor = false
                onSaveMember(editingMember?.memberId, name, phone, fromContacts, amt, room, customVals)
            }
        )
    }

    if (showContactSearch) {
        ContactPickerDialog(
            contacts = state.contacts,
            isLoading = state.isLoadingContacts,
            onSearchChange = onLoadContacts,
            onSelect = { pickedContact = it; showContactSearch = false },
            onDismiss = { showContactSearch = false }
        )
    }

    if (showImportDialog) {
        val safeName = state.config.messName.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "group" }
        GroupImportMembersDialog(
            groupName = state.config.messName,
            groupType = state.config.groupType.ifBlank { "Group" },
            customFields = state.customFields,
            currency = currency,
            isImporting = state.isImporting,
            preview = state.importPreview,
            onDownloadDemoXlsx = { saveDemoXlsxLauncher.launch("${safeName}_members_demo.xlsx") },
            onDownloadDemoCsv = { saveDemoCsvLauncher.launch("${safeName}_members_demo.csv") },
            onPickUploadFile = {
                uploadImportLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "text/csv",
                        "text/comma-separated-values",
                        "application/octet-stream",
                        "*/*"
                    )
                )
            },
            onConfirmImport = {
                onConfirmBulkImport()
                showImportDialog = false
            },
            onDismiss = {
                onDismissImportPreview()
                showImportDialog = false
            }
        )
    }

    if (showCreateGroupDialog) {
        MessSettingsDialog(
            config = state.config,
            activeAccounts = state.activeAccounts,
            currency = currency,
            isCreateMode = true,
            existingGroupNames = state.groups.map { it.config.messName },
            initialCustomFields = emptyList(),
            onDismiss = { showCreateGroupDialog = false },
            onSave = { name, groupType, defAmt, accId, startDay, dueDay, repeat, auto, remTpl, paidTpl, fields ->
                showCreateGroupDialog = false
                onCreateGroup(name, groupType, defAmt, accId, startDay, dueDay, repeat, auto, remTpl, paidTpl, fields)
            }
        )
    }

    if (showSettingsDialog) {
        MessSettingsDialog(
            config = state.config,
            activeAccounts = state.activeAccounts,
            currency = currency,
            isCreateMode = false,
            existingGroupNames = state.groups
                .filterNot { it.groupId == state.selectedGroup.groupId }
                .map { it.config.messName },
            initialCustomFields = state.customFields,
            onDeleteGroup = if (state.groups.size > 1) {
                {
                    showSettingsDialog = false
                    showDeleteGroupConfirm = true
                }
            } else null,
            onDismiss = { showSettingsDialog = false },
            onSave = { name, groupType, defAmt, accId, startDay, dueDay, repeat, auto, remTpl, paidTpl, fields ->
                showSettingsDialog = false
                onSaveConfig(name, groupType, defAmt, accId, startDay, dueDay, repeat, auto, remTpl, paidTpl, fields)
            }
        )
    }

    if (showDeleteGroupConfirm) {
        ConfirmDialog(
            title = "Delete '${state.config.messName}'?",
            message = "This permanently deletes this group and all its members and payment history.",
            confirmText = "Delete Group",
            isDestructive = true,
            onConfirm = {
                showDeleteGroupConfirm = false
                onDeleteGroup(state.selectedGroup.groupId)
            },
            onDismiss = { showDeleteGroupConfirm = false }
        )
    }

    markPaidTarget?.let { row ->
        ConfirmMarkPaidDialog(
            row = row,
            config = state.config,
            monthKey = monthKey,
            activeAccounts = state.activeAccounts,
            currency = currency,
            dateFormat = dateFormat,
            onDismiss = { markPaidTarget = null },
            onConfirm = { accId, sendSms, msg ->
                markPaidTarget = null
                if (sendSms && !AndroidSmsSender.hasSendSmsPermission(context)) {
                    smsPermLauncher.launch(Manifest.permission.SEND_SMS)
                    onMarkPaid(row.member.memberId, true, accId, false, msg)
                } else {
                    onMarkPaid(row.member.memberId, true, accId, sendSms, msg)
                }
            }
        )
    }

    markUnpaidTarget?.let { row ->
        ConfirmDialog(
            title = "Mark ${row.member.name} Unpaid?",
            message = "This will revert ${row.member.name}'s PAID status for ${MessMessageFormatter.formatMonthLabel(monthKey)}.",
            confirmText = "Mark Unpaid",
            isDestructive = true,
            onConfirm = {
                markUnpaidTarget = null
                onMarkPaid(row.member.memberId, false, null, false, null)
            },
            onDismiss = { markUnpaidTarget = null }
        )
    }

    deleteTarget?.let { member ->
        ConfirmDialog(
            title = "Delete ${member.name}?",
            message = "This permanently removes ${member.name} and their payment history in ${state.config.messName}.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                onDeleteMember(member.memberId)
            },
            onDismiss = { deleteTarget = null }
        )
    }

    activeToggleTarget?.let { (member, activate) ->
        ConfirmDialog(
            title = if (activate) "Activate ${member.name}?" else "Deactivate ${member.name}?",
            message = if (activate) {
                "Member will be included in monthly totals and bulk reminders again."
            } else {
                "Member history is preserved, and they will be excluded from pending totals and SMS reminders."
            },
            confirmText = if (activate) "Activate" else "Deactivate",
            isDestructive = !activate,
            onConfirm = {
                activeToggleTarget = null
                onSetMemberActive(member.memberId, activate)
            },
            onDismiss = { activeToggleTarget = null }
        )
    }

    if (showBulkConfirm) {
        BulkSmsConfirmDialog(
            unpaidRows = state.allActiveUnpaidRows,
            config = state.config,
            customFields = state.customFields,
            monthKey = monthKey,
            currency = currency,
            dateFormat = dateFormat,
            onDismiss = { showBulkConfirm = false },
            onConfirmSend = { template ->
                showBulkConfirm = false
                onSendBulkReminder(template)
            }
        )
    }

    singleSmsTarget?.let { (row, isPaidThankYou) ->
        SingleMemberSmsDialog(
            row = row,
            config = state.config,
            monthKey = monthKey,
            isPaidThankYou = isPaidThankYou,
            currency = currency,
            dateFormat = dateFormat,
            onDismiss = { singleSmsTarget = null },
            onSend = { msg ->
                singleSmsTarget = null
                onSendIndividualSms(row.member, isPaidThankYou, msg)
            }
        )
    }
}

@Composable
private fun MessStatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD2ECF1), maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge.tabular(), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MessMemberCard(
    row: MessMemberRow,
    customFields: List<GroupCustomField> = emptyList(),
    paidAccount: Account?,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    isHidden: Boolean,
    isSendingSms: Boolean,
    onCheckboxClick: () -> Unit,
    onSendSmsClick: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val m = row.member
    val p = row.payment
    val amt = p.expectedAmountMinorUnits.takeIf { it > 0L } ?: m.monthlyAmountMinorUnits

    PremiumCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = p.isPaid,
                    onCheckedChange = { onCheckboxClick() },
                    enabled = m.isActive,
                    colors = CheckboxDefaults.colors(
                        checkedColor = AppColors.Income,
                        uncheckedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(m.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        StatusPill(
                            label = if (!m.isActive) "Off" else if (p.isPaid) "PAID" else "Unpaid",
                            color = if (!m.isActive) AppColors.Warning else if (p.isPaid) AppColors.Income else AppColors.Expense
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (m.isFromContacts) {
                            Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(12.dp), tint = AppColors.Teal)
                        }
                        Text(
                            if (!m.roomOrNote.isNullOrBlank()) "${m.phoneNumber} · ${m.roomOrNote}" else m.phoneNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    MoneyFormatter.format(amt, currency, maskBalance = isHidden),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = if (p.isPaid) AppColors.Income else AppColors.Expense
                )
            }

            // Dynamic custom fields pills (Label: Value)
            if (m.customFieldValues.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    m.customFieldValues.entries.forEach { (key, value) ->
                        if (value.isNotBlank()) {
                            val label = customFields.find { it.key == key }?.label ?: key
                            StatusPill("$label: $value", AppColors.Indigo)
                        }
                    }
                }
            }

            // Status / bank logo / timestamp row
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (p.isPaid && paidAccount != null) {
                    Surface(color = AppColors.Teal.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            BankLogoBadge(paidAccount.bankCode, paidAccount.accountName, paidAccount.accountType, paidAccount.accountColor, paidAccount.accountIcon, size = 14.dp)
                            Spacer(Modifier.width(4.dp))
                            Text(paidAccount.accountName, style = MaterialTheme.typography.labelSmall, color = AppColors.Teal)
                        }
                    }
                }
                if (p.isPaid && p.paidAt != null) {
                    StatusPill("Paid ${DateTimeUtils.formatDateTime(p.paidAt, dateFormat)}", AppColors.Income)
                }
                if (p.reminderSmsCount > 0) {
                    StatusPill("Reminded ${p.reminderSmsCount}x", AppColors.Indigo)
                }
                if (p.paidSmsSentAt != null) {
                    StatusPill("Thank-You SMS Sent", AppColors.Teal)
                }
                if (p.lastSmsStatus == SmsDeliveryStatus.FAILED) {
                    StatusPill("SMS Failed", AppColors.Expense)
                }
            }

            // Compact action controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onSendSmsClick,
                    enabled = m.isActive && !isSendingSms,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (p.isPaid) AppColors.Income else AppColors.Teal)
                ) {
                    if (isSendingSms) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (p.isPaid) "Send Paid SMS" else "Send Reminder", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                Switch(
                    checked = m.isActive,
                    onCheckedChange = { onToggleActive() },
                    colors = highVisibilitySwitchColors(AppColors.Income),
                    modifier = Modifier.heightIn(min = 26.dp)
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit member", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete member", tint = AppColors.Expense, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
