package com.moneymanager.app.feature.reminders

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.PaymentReminder
import java.time.LocalDate
import java.time.LocalTime

private val DEFAULT_SLOT_TEMPLATES = listOf("09:00", "12:00", "15:00", "18:00", "20:00", "21:30")

@Composable
fun RemindersScreen(
    state: RemindersUiState,
    onSetFilter: (ReminderFilter) -> Unit,
    onSaveReminder: (existingId: String?, title: String, amountInput: String, dueDate: String, notifyTimes: List<String>, note: String) -> Unit,
    onToggleDone: (PaymentReminder, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editing = null
                    showEditor = true
                },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                "${state.pendingCount} pending · ${state.overdueCount} overdue · Pick any future date & clock times",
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
                                "Allow notifications so your phone alerts you on scheduled dates & clock times.",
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
                        ColorfulBorderOptionChip(
                            label = f.label,
                            selected = state.filter == f,
                            accent = AppColors.Indigo,
                            onClick = { onSetFilter(f) }
                        )
                    }
                }
            }

            if (state.filtered.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = "No Reminders Here",
                            subtitle = "Schedule a future date and 1–6 custom clock times to get reminded offline.",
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
            onSave = { title, amt, due, times, note ->
                if (!LocalNotificationHelper.hasNotificationPermission(context) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                showEditor = false
                onSaveReminder(editing?.reminderId, title, amt, due, times, note)
            }
        )
    }

    deleteTarget?.let { rem ->
        ConfirmDialog(
            title = "Delete '${rem.title}'?",
            message = "This cancels all scheduled offline notification alerts for this reminder.",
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
    val slots = PaymentReminderWorker.effectiveNotifyTimes(reminder)
    val timeSummary = slots.joinToString(", ") { PaymentReminderWorker.formatTime12h(it) }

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
                        text = "On ${DateTimeUtils.formatDate(reminder.dueDate, dateFormat)} · ${slots.size}x ($timeSummary)",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditReminderDialog(
    existing: PaymentReminder?,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onSave: (title: String, amountInput: String, dueDate: String, notifyTimes: List<String>, note: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember {
        mutableStateOf(existing?.amountMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
    }
    var dueDate by remember {
        val initialDue = existing?.dueDate?.let { DateTimeUtils.parseLocalDate(it) }
        val safeDue = if (initialDue != null && !initialDue.isBefore(LocalDate.now())) initialDue
        else LocalDate.now().plusDays(1)
        mutableStateOf(safeDue.toString())
    }
    var notifyTimes by remember {
        mutableStateOf(
            if (existing != null) PaymentReminderWorker.effectiveNotifyTimes(existing)
            else listOf("09:00")
        )
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val futureValidationError = remember(dueDate, notifyTimes) {
        PaymentReminderWorker.validateFutureDateTime(dueDate, notifyTimes)
    }

    CompactInteractiveDialog(
        title = if (existing == null) "Set Payment Reminder" else "Edit Reminder",
        onDismiss = onDismiss,
        headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Indigo),
        confirmButton = {
            Button(
                onClick = { onSave(title, amount, dueDate, notifyTimes, note) },
                enabled = title.isNotBlank() && futureValidationError == null,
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
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                label = "Future Reminder Date",
                dateIso = dueDate,
                dateFormat = dateFormat,
                accent = AppColors.Indigo,
                onClick = { showDatePicker = true }
            )

            Text(
                "Alerts per day (1–6 exact clock times)",
                style = MaterialTheme.typography.labelMedium
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..6).forEach { count ->
                    ColorfulBorderOptionChip(
                        label = "${count}x",
                        selected = notifyTimes.size == count,
                        accent = AppColors.Indigo,
                        onClick = {
                            val current = notifyTimes.toMutableList()
                            while (current.size < count) {
                                val nextDefault = DEFAULT_SLOT_TEMPLATES.firstOrNull { it !in current }
                                    ?: PaymentReminderWorker.formatTime24h(
                                        (LocalTime.now().hour + current.size + 1) % 24,
                                        0
                                    )
                                current.add(nextDefault)
                            }
                            notifyTimes = current.take(count)
                        }
                    )
                }
            }

            Text(
                "Tap any slot to pick exact hour & minute from clock",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                notifyTimes.forEachIndexed { idx, slot ->
                    ColorfulBorderOptionChip(
                        label = "#${idx + 1} · ${PaymentReminderWorker.formatTime12h(slot)}",
                        selected = true,
                        accent = listOf(
                            Color(0xFF0284C7),
                            Color(0xFF0D9488),
                            Color(0xFF7C3AED),
                            Color(0xFFD97706),
                            Color(0xFFEA580C),
                            Color(0xFF4F46E5)
                        )[idx % 6],
                        leadingContent = {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White
                            )
                        },
                        showCheckWhenSelected = false,
                        onClick = {
                            val parsed = PaymentReminderWorker.parseNotifyTime(slot)
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    val picked = PaymentReminderWorker.formatTime24h(h, m)
                                    notifyTimes = notifyTimes.toMutableList().also { list ->
                                        list[idx] = picked
                                    }
                                },
                                parsed.hour,
                                parsed.minute,
                                false
                            ).show()
                        }
                    )
                }
            }

            if (futureValidationError != null) {
                Text(
                    text = futureValidationError,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.Expense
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
