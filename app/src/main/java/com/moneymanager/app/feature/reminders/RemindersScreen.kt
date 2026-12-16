package com.moneymanager.app.feature.reminders

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.DynamicWrapExpandableChips
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.PaymentReminder
import java.time.LocalDate

private val REMINDER_TIME_SLOTS = listOf(
    "07:00" to "7:00 AM",
    "09:00" to "9:00 AM",
    "12:00" to "12:00 PM",
    "15:00" to "3:00 PM",
    "18:00" to "6:00 PM",
    "20:00" to "8:00 PM"
)

@Composable
fun RemindersScreen(
    state: RemindersUiState,
    onSetFilter: (ReminderFilter) -> Unit,
    onSaveReminder: (existingId: String?, title: String, amountInput: String, dueDate: String, notifyTime: String, note: String) -> Unit,
    onToggleDone: (PaymentReminder, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onTestNotify: (PaymentReminder) -> Unit,
    onPostFeedback: (String) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var hasNotifPerm by remember { mutableStateOf(LocalNotificationHelper.hasNotificationPermission(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PaymentReminder?>(null) }
    var deleteTarget by remember { mutableStateOf<PaymentReminder?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        onPostFeedback(if (granted) "Notification permission enabled!" else "Notification permission denied.")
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editing = null
                    showEditor = true
                },
                containerColor = AppColors.Indigo,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add reminder")
            }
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
            item {
                PremiumCard(containerColor = AppColors.DeepNavy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("My Payment Reminders", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "${state.pendingCount} pending Â· ${state.overdueCount} overdue Â· 100% offline alerts",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD8E8)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = AppColors.TealLight,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PremiumCard(
                        containerColor = AppColors.Warning.copy(alpha = 0.14f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AppColors.Warning)
                            Text(
                                "Allow notifications so your phone alerts you on loan, bill & due dates.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 32.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning)
                            ) { Text("Allow", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReminderFilter.entries.forEach { f ->
                        FilterChip(
                            selected = state.filter == f,
                            onClick = { onSetFilter(f) },
                            label = { Text(f.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Indigo,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (state.filtered.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = "No Reminders Here",
                            subtitle = "Set a notification reminder to pay someone, pay a loan / EMI, or pay a bill till a chosen date.",
                            actionLabel = "Add Reminder",
                            onAction = { editing = null; showEditor = true }
                        )
                    }
                }
            } else {
                items(state.filtered, key = { it.reminderId }) { rem ->
                    ReminderRowCard(
                        reminder = rem,
                        currency = currency,
                        dateFormat = dateFormat,
                        onToggleDone = { onToggleDone(rem, it) },
                        onNotifyNow = {
                            if (!LocalNotificationHelper.hasNotificationPermission(context) &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTestNotify(rem)
                            }
                        },
                        onEdit = { editing = rem; showEditor = true },
                        onDelete = { deleteTarget = rem }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        AddEditReminderDialog(
            existing = editing,
            currency = currency,
            dateFormat = dateFormat,
            onDismiss = { showEditor = false },
            onSave = { title, amt, due, time, note ->
                if (!LocalNotificationHelper.hasNotificationPermission(context) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                showEditor = false
                onSaveReminder(editing?.reminderId, title, amt, due, time, note)
            }
        )
    }

    deleteTarget?.let { rem ->
        ConfirmDialog(
            title = "Delete '${rem.title}'?",
            message = "This cancels the scheduled offline notification alert.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                onDeleteReminder(rem.reminderId)
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ReminderRowCard(
    reminder: PaymentReminder,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onToggleDone: (Boolean) -> Unit,
    onNotifyNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val today = LocalDate.now()
    val due = DateTimeUtils.parseLocalDate(reminder.dueDate)
    val isOverdue = !reminder.isDone && due != null && due.isBefore(today)
    val isToday = !reminder.isDone && due == today
    val statusColor = when {
        reminder.isDone -> AppColors.Income
        isOverdue -> AppColors.Expense
        isToday -> AppColors.Warning
        else -> AppColors.Indigo
    }
    val timeLabel = REMINDER_TIME_SLOTS.find { it.first == reminder.notifyTime }?.second ?: reminder.notifyTime

    PremiumCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = reminder.isDone,
                    onCheckedChange = onToggleDone,
                    colors = CheckboxDefaults.colors(
                        checkedColor = AppColors.Income,
                        uncheckedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (reminder.isDone) TextDecoration.LineThrough else null
                    )
                    Text(
                        text = "Till ${DateTimeUtils.formatDate(reminder.dueDate, dateFormat)} Â· $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                reminder.amountMinorUnits?.takeIf { it > 0L }?.let { amt ->
                    Text(
                        MoneyFormatter.format(amt, currency, maskBalance = false),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = statusColor
                    )
                }
            }
            if (!reminder.note.isNullOrBlank()) {
                Text(
                    reminder.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = when {
                        reminder.isDone -> "Done"
                        isOverdue -> "Overdue"
                        isToday -> "Due Today"
                        else -> reminder.linkedType.replace('_', ' ')
                    },
                    color = statusColor
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onNotifyNow,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 30.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Alert Now", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit reminder", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder", tint = AppColors.Expense, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEditReminderDialog(
    existing: PaymentReminder?,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onSave: (title: String, amountInput: String, dueDate: String, notifyTime: String, note: String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember {
        mutableStateOf(existing?.amountMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
    }
    var dueDate by remember { mutableStateOf(existing?.dueDate ?: LocalDate.now().plusDays(1).toString()) }
    var notifyTime by remember { mutableStateOf(existing?.notifyTime ?: "09:00") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    CompactInteractiveDialog(
        title = if (existing == null) "Set Payment Reminder" else "Edit Reminder",
        onDismiss = onDismiss,
        headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Indigo),
        confirmButton = {
            Button(
                onClick = { onSave(title, amount, dueDate, notifyTime, note) },
                enabled = title.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo)
            ) { Text("Save Reminder", style = MaterialTheme.typography.labelMedium) }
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
            AppTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Remind me to pay... (e.g. Loan / Bill / Person)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (${currency.symbol}, optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            ColorfulDateFieldCard(
                label = "Remind Till / On Date",
                dateIso = dueDate,
                dateFormat = dateFormat,
                accent = AppColors.Indigo,
                onClick = { showDatePicker = true }
            )
            Text("Alert Time", style = MaterialTheme.typography.labelMedium)
            DynamicWrapExpandableChips(
                items = REMINDER_TIME_SLOTS,
                initialVisibleCount = REMINDER_TIME_SLOTS.size,
                horizontalSpacing = 7.dp,
                verticalSpacing = 7.dp,
                accentColor = AppColors.Indigo
            ) { (value, label) ->
                val slotColor = when (value) {
                    "07:00" -> Color(0xFFEA580C)
                    "09:00" -> Color(0xFF0284C7)
                    "12:00" -> Color(0xFFD97706)
                    "15:00" -> Color(0xFF0D9488)
                    "18:00" -> Color(0xFF7C3AED)
                    else -> Color(0xFF4F46E5)
                }
                ColorfulBorderOptionChip(
                    label = label,
                    selected = notifyTime == value,
                    accent = slotColor,
                    onClick = { notifyTime = value }
                )
            }
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        ColorfulDatePickerDialog(
            title = "Reminder Due Date",
            initialDateIso = dueDate,
            dateFormat = dateFormat,
            accentGradient = listOf(AppColors.DeepNavy, AppColors.Indigo),
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                dueDate = it
                showDatePicker = false
            }
        )
    }
}
