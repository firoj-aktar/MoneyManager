package com.moneymanager.app.feature.friends

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextAreaField
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppSearchField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.DynamicWrapExpandableChips
import com.moneymanager.app.core.designsystem.InteractiveRadioOption
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanType
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditFriendLoanDialog(
    existing: FriendLoan?,
    activeAccounts: List<Account>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    pickedContact: ContactEntry?,
    onConsumePickedContact: () -> Unit,
    hasSmsPermission: Boolean,
    onRequestSearchContacts: () -> Unit,
    onRequestSystemContactPicker: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (FriendLoanFormInput) -> Unit,
    existingLoans: List<FriendLoan> = emptyList(),
    prefillLoanType: FriendLoanType? = null,
    prefillFriendName: String = "",
    prefillPhoneNumber: String = "",
    prefillIsFromContacts: Boolean = false
) {
    var loanType by remember { mutableStateOf(existing?.loanType ?: prefillLoanType ?: FriendLoanType.LENT) }
    var friendName by remember { mutableStateOf(existing?.friendName ?: prefillFriendName) }
    var phoneNumber by remember { mutableStateOf(existing?.phoneNumber ?: prefillPhoneNumber) }
    var isFromContacts by remember { mutableStateOf(existing?.isFromContacts ?: prefillIsFromContacts) }
    var amountInput by remember {
        mutableStateOf(existing?.amountMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
    }
    var recordOnly by remember { mutableStateOf(existing?.isPaidDirectlyForBorrower == true) }
    var accountId by remember {
        mutableStateOf(
            when {
                existing?.isPaidDirectlyForBorrower == true -> ""
                existing != null -> existing.accountId
                else -> activeAccounts.firstOrNull()?.accountId.orEmpty()
            }
        )
    }
    var loanDate by remember { mutableStateOf(existing?.loanDate ?: DateTimeUtils.todayIso()) }
    var dueDate by remember { mutableStateOf(existing?.dueDate ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var autoSmsEnabled by remember { mutableStateOf(existing?.autoSmsEnabled ?: false) }
    var reminderDaysInput by remember { mutableStateOf((existing?.reminderAfterDays ?: 7).toString()) }
    var autoSmsTimes by remember {
        mutableStateOf(
            existing?.autoSmsTimes?.takeIf { it.isNotEmpty() }?.take(6) ?: listOf("09:00")
        )
    }
    var customSms by remember { mutableStateOf(existing?.customSmsMessage ?: "") }
    var sendSmsNow by remember { mutableStateOf(false) }
    var setPhoneNotification by remember { mutableStateOf(existing?.loanType == FriendLoanType.BORROWED || existing == null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showReminderDatePicker by remember { mutableStateOf(false) }
    var showSendNowConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(pickedContact) {
        if (pickedContact != null) {
            friendName = pickedContact.name
            phoneNumber = pickedContact.phoneNumber
            isFromContacts = true
            onConsumePickedContact()
        }
    }

    val matchedActiveLoan = remember(existing, existingLoans, loanType, phoneNumber) {
        if (existing != null) null
        else FriendLoanSmsFormatter.findMatchingActiveLoan(existingLoans, loanType, phoneNumber)
    }

    val reminderDays = reminderDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7
    val previewReminderDate = FriendLoanSmsFormatter.computeReminderDate(loanDate, reminderDays)
    val previewAmountMinor = MoneyFormatter.parseToMinorUnits(amountInput) ?: existing?.amountMinorUnits ?: 0L
    val defaultPreviewMessage = remember(
        matchedActiveLoan,
        loanType,
        friendName,
        previewAmountMinor,
        loanDate,
        previewReminderDate,
        currency,
        dateFormat,
        recordOnly,
        notes
    ) {
        if (matchedActiveLoan != null && previewAmountMinor > 0L) {
            val prevTotal = matchedActiveLoan.amountMinorUnits
            val nowIso = DateTimeUtils.nowUtcIso()
            val previewEntry = com.moneymanager.app.core.model.FriendLoanEntry(
                entryId = "preview",
                amountMinorUnits = previewAmountMinor,
                accountId = if (recordOnly) "" else accountId,
                entryDate = loanDate,
                note = notes.trim().takeIf { it.isNotEmpty() },
                excludedFromBank = recordOnly,
                createdAt = nowIso
            )
            val previewLoan = matchedActiveLoan.copy(
                friendName = friendName.trim().ifBlank { matchedActiveLoan.friendName },
                amountMinorUnits = prevTotal + previewAmountMinor,
                reminderDate = previewReminderDate,
                entries = FriendLoanSmsFormatter.effectiveEntries(matchedActiveLoan) + previewEntry
            )
            FriendLoanSmsFormatter.buildAdditionUpdateMessage(
                loan = previewLoan,
                previousTotalMinorUnits = prevTotal,
                addedAmountMinorUnits = previewAmountMinor,
                addedDateIso = loanDate,
                addedNote = notes.trim().takeIf { it.isNotEmpty() },
                currency = currency,
                dateFormat = dateFormat
            )
        } else {
            FriendLoanSmsFormatter.buildDefaultMessage(
                loanType = loanType,
                friendName = friendName,
                remainingMinorUnits = previewAmountMinor,
                loanDateIso = loanDate,
                reminderDateIso = previewReminderDate,
                currency = currency,
                dateFormat = dateFormat,
                isPaidDirectlyForBorrower = recordOnly,
                reasonNote = notes.trim().takeIf { it.isNotEmpty() }
            )
        }
    }
    val hasPhone = phoneNumber.isNotBlank()
    val effectiveAccountId = if (recordOnly) "" else accountId
    val selectedAcc = if (recordOnly) null else activeAccounts.find { it.accountId == accountId }
    val lentAvailMinor: Long? = if (
        loanType == FriendLoanType.LENT &&
        !recordOnly &&
        selectedAcc != null &&
        selectedAcc.accountType != com.moneymanager.app.core.model.AccountType.CREDIT_CARD
    ) {
        val creditBack = if (existing != null && existing.loanType == FriendLoanType.LENT && !existing.isPaidDirectlyForBorrower && existing.accountId == selectedAcc.accountId) {
            existing.amountMinorUnits
        } else 0L
        selectedAcc.currentBalanceMinorUnits + creditBack
    } else null
    val parsedLoanMinor = MoneyFormatter.parseToMinorUnits(amountInput) ?: 0L
    val exceedsLentBalance = lentAvailMinor != null && parsedLoanMinor > lentAvailMinor
    val canSave = friendName.isNotBlank() &&
        parsedLoanMinor > 0L &&
        (effectiveAccountId.isNotBlank() || recordOnly) &&
        !exceedsLentBalance

    val headerGradient = if (loanType == FriendLoanType.LENT) {
        listOf(Color(0xFF991B1B), AppColors.Expense)
    } else {
        listOf(Color(0xFF0F5132), AppColors.Income)
    }

    CompactInteractiveDialog(
        title = if (existing == null) "Add Lend / Borrow" else "Edit Lend / Borrow",
        onDismiss = onDismiss,
        headerGradientColors = headerGradient,
        confirmButton = {
            Button(
                onClick = {
                    if (sendSmsNow && hasPhone) {
                        showSendNowConfirm = true
                    } else {
                        onSave(
                            FriendLoanFormInput(
                                existingId = existing?.loanId,
                                loanType = loanType,
                                friendName = friendName,
                                phoneNumber = phoneNumber,
                                isFromContacts = isFromContacts,
                                amountInput = amountInput,
                                accountId = effectiveAccountId,
                                loanDate = loanDate,
                                dueDate = dueDate,
                                notes = notes,
                                autoSmsEnabled = autoSmsEnabled && hasPhone,
                                reminderAfterDaysInput = reminderDays.toString(),
                                autoSmsTimes = autoSmsTimes,
                                customSmsMessage = customSms,
                                sendSmsNow = false,
                                setPhoneNotification = setPhoneNotification,
                                isPaidDirectlyForBorrower = recordOnly
                            )
                        )
                    }
                },
                enabled = canSave,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (loanType == FriendLoanType.LENT) AppColors.Expense else AppColors.Income
                )
            ) {
                val saveLabel = when {
                    matchedActiveLoan != null && sendSmsNow && hasPhone -> "Add & Send SMS"
                    matchedActiveLoan != null -> "Add to Existing"
                    sendSmsNow && hasPhone -> "Save & Send SMS"
                    else -> "Save"
                }
                Text(saveLabel, style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // First-line dynamic-width high-visibility Radio buttons: Lent vs Borrowed
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FriendLoanType.entries.forEach { t ->
                    val selected = loanType == t
                    val accent = if (t == FriendLoanType.LENT) AppColors.Expense else AppColors.Income
                    InteractiveRadioOption(
                        label = t.shortLabel,
                        selected = selected,
                        accent = accent,
                        onClick = { loanType = t }
                    )
                }
            }

            // Contacts chooser row + Manual entry hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRequestSearchContacts,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                ) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Search Contacts", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRequestSystemContactPicker,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                ) {
                    Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Phone Picker", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            AppTextField(
                value = friendName,
                onValueChange = {
                    friendName = it
                    isFromContacts = false
                },
                label = { Text("Person / Contact Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    isFromContacts = false
                },
                label = { Text("Phone Number (optional · needed for SMS & auto-merge)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (matchedActiveLoan != null) {
                val existingRem = FriendLoanSmsFormatter.remainingAmountMinorUnits(matchedActiveLoan)
                val addPreview = parsedLoanMinor.coerceAtLeast(0L)
                Surface(
                    color = AppColors.Teal.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AppColors.Teal.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            "Existing active record matched: ${matchedActiveLoan.friendName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Teal
                        )
                        Text(
                            if (addPreview > 0L) {
                                "Previous pending: ${MoneyFormatter.format(existingRem, currency, maskBalance = false)} + New: ${MoneyFormatter.format(addPreview, currency, maskBalance = false)} = ${MoneyFormatter.format(existingRem + addPreview, currency, maskBalance = false)}. Full history will be kept."
                            } else {
                                "Previous pending: ${MoneyFormatter.format(existingRem, currency, maskBalance = false)}. New amount will automatically add to this record with full history."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val lentAvailLabel = if (lentAvailMinor != null && selectedAcc != null) {
                MoneyFormatter.format(lentAvailMinor.coerceAtLeast(0L), currency, maskBalance = false)
            } else null
            AppTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Amount (${currency.symbol}) *") },
                isError = exceedsLentBalance,
                supportingText = if (lentAvailLabel != null && selectedAcc != null) {
                    {
                        Text(
                            if (exceedsLentBalance) "Insufficient balance in ${selectedAcc.accountName}! Available: $lentAvailLabel"
                            else "Available in ${selectedAcc.accountName}: $lentAvailLabel"
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            ColorfulDateFieldCard(
                label = if (loanType == FriendLoanType.LENT) "Lent Date" else "Borrowed Date",
                dateIso = loanDate,
                dateFormat = dateFormat,
                accent = if (loanType == FriendLoanType.LENT) AppColors.Expense else AppColors.Income,
                onClick = { showDatePicker = true }
            )
            ColorfulDateFieldCard(
                label = if (loanType == FriendLoanType.LENT) "Expected Return Date (optional)" else "Repay Due Date (optional)",
                dateIso = dueDate.ifBlank { loanDate },
                dateFormat = dateFormat,
                accent = AppColors.Teal,
                onClick = { showDueDatePicker = true }
            )

            // Exclude from bank/cash checkbox (for BOTH Borrow and Lent)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (recordOnly) AppColors.Teal.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val next = !recordOnly
                        recordOnly = next
                        accountId = if (next) "" else activeAccounts.firstOrNull()?.accountId.orEmpty()
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = recordOnly,
                        onCheckedChange = { checked ->
                            recordOnly = checked
                            accountId = if (checked) "" else activeAccounts.firstOrNull()?.accountId.orEmpty()
                        },
                        colors = CheckboxDefaults.colors(checkedColor = AppColors.Teal)
                    )
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(
                            if (loanType == FriendLoanType.BORROWED) {
                                "Do not add to bank / cash"
                            } else {
                                "Do not deduct from bank / cash"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (loanType == FriendLoanType.BORROWED) {
                                "Record only (e.g. friend paid directly). No bank or cash balance is increased."
                            } else {
                                "People-to-people / external lent. No bank or cash balance is deducted."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Active Bank / Cash account selector — completely HIDDEN when checkbox is enabled
            if (!recordOnly) {
                Text(
                    if (loanType == FriendLoanType.LENT) "Paid From Bank / Cash Account" else "Received Into Bank / Cash Account",
                    style = MaterialTheme.typography.labelMedium
                )
                if (activeAccounts.isEmpty()) {
                    Text(
                        "Please add an active bank or cash account first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Expense
                    )
                } else {
                    DynamicWrapExpandableChips(
                        items = activeAccounts,
                        initialVisibleCount = activeAccounts.size,
                        horizontalSpacing = 7.dp,
                        verticalSpacing = 7.dp,
                        accentColor = AppColors.Teal
                    ) { acc ->
                        ColorfulBorderOptionChip(
                            label = acc.accountName,
                            selected = acc.accountId == accountId,
                            accent = Color(acc.accountColor),
                            onClick = { accountId = acc.accountId },
                            leadingContent = {
                                BankLogoBadge(
                                    bankCode = acc.bankCode,
                                    accountName = acc.accountName,
                                    accountType = acc.accountType,
                                    fallbackColor = acc.accountColor,
                                    cashIconKey = acc.accountIcon,
                                    size = 18.dp
                                )
                            }
                        )
                    }
                }
            }

            AppTextAreaField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Reason (optional)") },
                initialHeight = 84.dp,
                modifier = Modifier.fillMaxWidth()
            )

            // SIM SMS Reminder configuration card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, tint = AppColors.Teal, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("Auto SMS Reminder via SIM", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Sends automatically after chosen days",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = autoSmsEnabled && hasPhone,
                            onCheckedChange = { if (hasPhone) autoSmsEnabled = it },
                            enabled = hasPhone,
                            colors = highVisibilitySwitchColors(AppColors.Teal)
                        )
                    }

                    if (!hasPhone) {
                        Text(
                            "Add a phone number above (or later via Edit) to enable SIM SMS.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (autoSmsEnabled && hasPhone) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                1 to AppColors.Rose,
                                3 to Color(0xFFEA580C),
                                7 to AppColors.Teal,
                                15 to Color(0xFF0284C7),
                                30 to AppColors.Indigo
                            ).forEach { (d, chipColor) ->
                                ColorfulBorderOptionChip(
                                    label = "${d}d",
                                    selected = reminderDaysInput == d.toString(),
                                    accent = chipColor,
                                    onClick = { reminderDaysInput = d.toString() }
                                )
                            }
                        }
                        ColorfulDateFieldCard(
                            label = "Reminder SMS Date (in $reminderDays days)",
                            dateIso = previewReminderDate,
                            dateFormat = dateFormat,
                            accent = AppColors.Teal,
                            onClick = { showReminderDatePicker = true }
                        )
                        Text(
                            "Times per day on reminder date",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val defaultSlotPool = listOf("09:00", "12:00", "15:00", "18:00", "20:00", "21:30")
                            listOf(1, 2, 3, 4, 5, 6).forEach { count ->
                                val countAccent = when (count) {
                                    1 -> AppColors.Teal
                                    2 -> Color(0xFF0284C7)
                                    3 -> AppColors.Indigo
                                    4 -> Color(0xFF7C3AED)
                                    5 -> Color(0xFFD97706)
                                    else -> AppColors.Rose
                                }
                                ColorfulBorderOptionChip(
                                    label = "${count}x",
                                    selected = autoSmsTimes.size == count,
                                    accent = countAccent,
                                    onClick = {
                                        autoSmsTimes = if (count <= autoSmsTimes.size) {
                                            autoSmsTimes.take(count)
                                        } else {
                                            val next = autoSmsTimes.toMutableList()
                                            for (candidate in defaultSlotPool) {
                                                if (next.size >= count) break
                                                if (candidate !in next) next.add(candidate)
                                            }
                                            next.sorted()
                                        }
                                    }
                                )
                            }
                        }
                        Text(
                            "Exact SMS time slots (tap any time to change)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            autoSmsTimes.forEachIndexed { idx, slot ->
                                val parts = slot.split(":")
                                val hh = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
                                val mm = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                val amPm = if (hh < 12) "AM" else "PM"
                                val h12 = when {
                                    hh == 0 -> 12
                                    hh > 12 -> hh - 12
                                    else -> hh
                                }
                                val displayLabel = "$h12:${mm.toString().padStart(2, '0')} $amPm"
                                ColorfulBorderOptionChip(
                                    label = displayLabel,
                                    selected = true,
                                    accent = AppColors.Indigo,
                                    showCheckWhenSelected = false,
                                    leadingContent = {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, pickedHour, pickedMinute ->
                                                val formatted = "${pickedHour.toString().padStart(2, '0')}:${pickedMinute.toString().padStart(2, '0')}"
                                                autoSmsTimes = autoSmsTimes.toMutableList().apply {
                                                    set(idx, formatted)
                                                }.distinct().sorted().ifEmpty { listOf(formatted) }
                                            },
                                            hh,
                                            mm,
                                            false
                                        ).show()
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SMS Message (Editable)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = { customSms = defaultPreviewMessage },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 26.dp)
                        ) {
                            Text("Fill / Edit Default", style = MaterialTheme.typography.labelSmall, color = AppColors.Teal)
                        }
                    }
                    AppTextAreaField(
                        value = customSms,
                        onValueChange = { customSms = it },
                        label = { Text("Leave blank to auto-send default template") },
                        placeholder = { Text(defaultPreviewMessage, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                        initialHeight = 112.dp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (existing == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = hasPhone) { sendSmsNow = !sendSmsNow }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = sendSmsNow && hasPhone,
                                onCheckedChange = { if (hasPhone) sendSmsNow = it },
                                enabled = hasPhone,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AppColors.Teal,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            )
                            Text(
                                "Send SMS right now via SIM on save",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasPhone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { setPhoneNotification = !setPhoneNotification }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = setPhoneNotification,
                            onCheckedChange = { setPhoneNotification = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = AppColors.Indigo,
                                uncheckedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        )
                        Text(
                            "Also notify my phone on reminder date",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (!hasSmsPermission && hasPhone && (autoSmsEnabled || sendSmsNow)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "SMS permission required for SIM send.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.Warning,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRequestSmsPermission,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 28.dp)
                            ) {
                                Text("Allow SMS", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        ColorfulDatePickerDialog(
            title = if (loanType == FriendLoanType.LENT) "Lent Date" else "Borrowed Date",
            initialDateIso = loanDate,
            dateFormat = dateFormat,
            accentGradient = headerGradient,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                loanDate = it
                showDatePicker = false
            }
        )
    }

    if (showDueDatePicker) {
        ColorfulDatePickerDialog(
            title = if (loanType == FriendLoanType.LENT) "Expected Return Date" else "Repay Due Date",
            initialDateIso = dueDate.ifBlank { loanDate },
            dateFormat = dateFormat,
            accentGradient = listOf(Color(0xFF0F766E), AppColors.Teal),
            onDismiss = { showDueDatePicker = false },
            onDateSelected = {
                dueDate = it
                showDueDatePicker = false
            }
        )
    }

    if (showReminderDatePicker) {
        ColorfulDatePickerDialog(
            title = "Reminder SMS Date",
            initialDateIso = previewReminderDate,
            dateFormat = dateFormat,
            accentGradient = AppColors.HeaderGradient,
            onDismiss = { showReminderDatePicker = false },
            onDateSelected = { pickedIso ->
                val base = DateTimeUtils.parseLocalDate(loanDate)
                val target = DateTimeUtils.parseLocalDate(pickedIso)
                if (base != null && target != null) {
                    val diff = ChronoUnit.DAYS.between(base, target).toInt().coerceIn(1, 365)
                    reminderDaysInput = diff.toString()
                }
                showReminderDatePicker = false
            }
        )
    }

    if (showSendNowConfirm) {
        val previewMsg = customSms.trim().ifBlank { defaultPreviewMessage }
        CompactInteractiveDialog(
            title = "Confirm SMS Before Sending",
            onDismiss = { showSendNowConfirm = false },
            headerGradientColors = AppColors.HeaderGradient,
            confirmButton = {
                Button(
                    onClick = {
                        showSendNowConfirm = false
                        onSave(
                            FriendLoanFormInput(
                                existingId = existing?.loanId,
                                loanType = loanType,
                                friendName = friendName,
                                phoneNumber = phoneNumber,
                                isFromContacts = isFromContacts,
                                amountInput = amountInput,
                                accountId = effectiveAccountId,
                                loanDate = loanDate,
                                dueDate = dueDate,
                                notes = notes,
                                autoSmsEnabled = autoSmsEnabled && hasPhone,
                                reminderAfterDaysInput = reminderDays.toString(),
                                autoSmsTimes = autoSmsTimes,
                                customSmsMessage = previewMsg,
                                sendSmsNow = true,
                                setPhoneNotification = setPhoneNotification,
                                isPaidDirectlyForBorrower = recordOnly
                            )
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
                ) { Text("Save & Send SMS", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSendNowConfirm = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "To: ${friendName.trim()} ($phoneNumber)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.Teal.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewMsg,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ContactPickerDialog(
    contacts: List<ContactEntry>,
    isLoading: Boolean,
    onSearchChange: (String) -> Unit,
    onSelect: (ContactEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    CompactInteractiveDialog(
        title = "Select Contact",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Unified compact search field with right-side search icon
            AppSearchField(
                value = query,
                onValueChange = {
                    query = it
                    onSearchChange(it)
                },
                placeholderText = "Search person name or number..."
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppColors.Teal, modifier = Modifier.size(28.dp))
                }
            } else if (contacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No matching contacts found. You can also type name & number manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(contacts, key = { "${it.id}_${it.phoneNumber}" }) { entry ->
                        val initial = entry.name.trim().firstOrNull()?.uppercase() ?: "?"
                        Surface(
                            onClick = { onSelect(entry) },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(AppColors.Teal.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(initial, fontWeight = FontWeight.Bold, color = AppColors.Teal)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (entry.label.isNotBlank()) "${entry.phoneNumber} · ${entry.label}" else entry.phoneNumber,
                                        style = MaterialTheme.typography.labelSmall,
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
}

/**
 * Renders bold Compose styling inside in-app SMS previews for amounts, dates,
 * status labels, and message headers while keeping sent carrier GSM SMS clean plain text.
 */
fun buildHighlightedSmsAnnotated(message: String, accentColor: Color = AppColors.Teal): AnnotatedString =
    buildAnnotatedString {
        append(message)
        val headerRegex = Regex(
            "^(PAYMENT REMINDER \\(LENT\\)|REPAYMENT NOTE \\(BORROWED\\)|ADDITIONAL AMOUNT LENT|ADDITIONAL AMOUNT BORROWED|ACCOUNT SETTLED \\(LENT\\)|ACCOUNT SETTLED \\(BORROWED\\)|PARTIAL PAYMENT RECEIVED|PARTIAL REPAYMENT SENT)",
            RegexOption.MULTILINE
        )
        headerRegex.findAll(message).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = accentColor), m.range.first, m.range.last + 1)
        }
        val keyRegex = Regex(
            "(Previous Amount:|Added Again:|New Total Lent:|New Total Borrowed:|Total Lent:|Total Borrowed:|Total Received:|Total Repaid:|Total Amount:|Already Paid:|Already Repaid:|Already Received:|Previous Balance:|Deducted Now:|Pending Balance:|Pending to Repay:|Remaining Pending:|Due Date:|Reason:|Full History:|Payments recorded:|\\bSETTLED\\b|\\bLENT\\b|\\bBORROWED\\b|\\bPENDING\\b|\\bPAID\\b)"
        )
        keyRegex.findAll(message).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        val amountRegex = Regex("(₹|Rs\\.?|\\$|€|£)[\\d,]+(?:\\.\\d{1,2})?")
        amountRegex.findAll(message).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accentColor), m.range.first, m.range.last + 1)
        }
        val dateRegex = Regex("\\b\\d{1,2}\\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\s+\\d{4}\\b")
        dateRegex.findAll(message).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        val footerStart = message.indexOf(FriendLoanSmsFormatter.AUTO_FOOTER)
        if (footerStart >= 0) {
            addStyle(
                SpanStyle(fontWeight = FontWeight.SemiBold, color = Color(0xFF64748B)),
                footerStart,
                footerStart + FriendLoanSmsFormatter.AUTO_FOOTER.length
            )
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendLoanPaymentDialog(
    loan: FriendLoan,
    activeAccounts: List<Account>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onConfirm: (amountInput: String, accountId: String, date: String, note: String) -> Unit
) {
    val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
    var amountInput by remember { mutableStateOf(MoneyFormatter.minorToEditableString(remaining)) }
    var selectedPct by remember { mutableStateOf<Int?>(100) }
    var accountId by remember {
        mutableStateOf(
            activeAccounts.find { it.accountId == loan.accountId }?.accountId
                ?: activeAccounts.firstOrNull()?.accountId.orEmpty()
        )
    }
    var payDate by remember { mutableStateOf(DateTimeUtils.todayIso()) }
    var note by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedPayMinor = MoneyFormatter.parseToMinorUnits(amountInput)?.coerceAtLeast(0L) ?: 0L
    val clampedPayMinor = parsedPayMinor.coerceAtMost(remaining)
    val remainingAfter = (remaining - clampedPayMinor).coerceAtLeast(0L)
    val willSettle = parsedPayMinor >= remaining && remaining > 0L
    val payAcc = activeAccounts.find { it.accountId == accountId }
    val payAvailMinor: Long? = if (
        loan.loanType == FriendLoanType.BORROWED &&
        payAcc != null &&
        payAcc.accountType != com.moneymanager.app.core.model.AccountType.CREDIT_CARD
    ) payAcc.currentBalanceMinorUnits else null
    val exceedsPayBalance = payAvailMinor != null && parsedPayMinor > payAvailMinor

    val title = if (loan.loanType == FriendLoanType.LENT) {
        "Receive from ${loan.friendName}"
    } else {
        "Repay ${loan.friendName}"
    }

    CompactInteractiveDialog(
        title = title,
        onDismiss = onDismiss,
        headerGradientColors = if (loan.loanType == FriendLoanType.LENT) {
            listOf(Color(0xFF0A5C38), AppColors.Income)
        } else {
            listOf(AppColors.DeepNavy, AppColors.Teal)
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amountInput, accountId, payDate, note) },
                enabled = parsedPayMinor > 0L && parsedPayMinor <= remaining && accountId.isNotBlank() && !exceedsPayBalance,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (willSettle) AppColors.Income else AppColors.Teal)
            ) {
                Text(
                    if (willSettle) "Settle Full Amount" else "Record Partial Payment",
                    style = MaterialTheme.typography.labelMedium
                )
            }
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
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppColors.Teal.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, AppColors.Teal.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paying Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyFormatter.format(clampedPayMinor, currency, maskBalance = false),
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Income
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining Later", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (willSettle) "${MoneyFormatter.format(0L, currency, maskBalance = false)} (SETTLED)"
                            else MoneyFormatter.format(remainingAfter, currency, maskBalance = false),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = if (willSettle) AppColors.Income else AppColors.Warning
                        )
                    }
                }
            }

            Text("Quick Percentage (or type exact amount below)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple(25, "25%", Color(0xFF0284C7)),
                    Triple(50, "50%", Color(0xFFD97706)),
                    Triple(75, "75%", Color(0xFF7C3AED)),
                    Triple(100, "100% (Full)", AppColors.Income)
                ).forEach { (pct, label, chipColor) ->
                    ColorfulBorderOptionChip(
                        label = label,
                        selected = selectedPct == pct,
                        accent = chipColor,
                        onClick = {
                            selectedPct = pct
                            val partMinor = if (pct == 100) remaining
                            else ((remaining * pct.toLong()) / 100L).coerceIn(1L, remaining)
                            amountInput = MoneyFormatter.minorToEditableString(partMinor)
                        }
                    )
                }
            }

            AppTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    selectedPct = null
                },
                label = { Text("Payment Amount (${currency.symbol}, max ${MoneyFormatter.format(remaining, currency, maskBalance = false)})") },
                isError = parsedPayMinor > remaining,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (parsedPayMinor > remaining) {
                Text(
                    "Amount cannot exceed remaining balance.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Expense
                )
            }
            if (exceedsPayBalance && payAcc != null) {
                Text(
                    "Insufficient balance in ${payAcc.accountName}! Available: ${MoneyFormatter.format(payAvailMinor.coerceAtLeast(0L), currency, maskBalance = false)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Expense
                )
            }

            Text("Bank / Cash Account", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeAccounts.forEach { acc ->
                    ColorfulBorderOptionChip(
                        label = acc.accountName,
                        selected = acc.accountId == accountId,
                        accent = Color(acc.accountColor),
                        leadingContent = {
                            BankLogoBadge(
                                bankCode = acc.bankCode,
                                accountName = acc.accountName,
                                accountType = acc.accountType,
                                fallbackColor = acc.accountColor,
                                cashIconKey = acc.accountIcon,
                                size = 18.dp
                            )
                        },
                        onClick = { accountId = acc.accountId }
                    )
                }
            }
            ColorfulDateFieldCard(
                label = "Payment Date",
                dateIso = payDate,
                dateFormat = dateFormat,
                accent = AppColors.Teal,
                onClick = { showDatePicker = true }
            )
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
            title = "Payment Date",
            initialDateIso = payDate,
            dateFormat = dateFormat,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                payDate = it
                showDatePicker = false
            }
        )
    }
}
