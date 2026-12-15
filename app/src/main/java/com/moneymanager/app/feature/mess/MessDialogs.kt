package com.moneymanager.app.feature.mess

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulDayOfMonthPickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ResponsiveExpandableGrid
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.domain.GroupImportResult
import com.moneymanager.app.core.domain.GroupMemberImportParser
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.GroupCustomField
import com.moneymanager.app.core.model.MessConfig
import com.moneymanager.app.core.model.MessDefaultTemplates
import com.moneymanager.app.core.model.MessDefaults
import com.moneymanager.app.core.model.MessMember

private val GROUP_TYPE_PRESETS = listOf(
    "School", "Mess", "Tuition", "Hostel", "Society", "Gym", "Office", "Club", "Custom"
)

@Composable
fun AddEditMessMemberDialog(
    existing: MessMember?,
    defaultAmountMinorUnits: Long,
    customFields: List<GroupCustomField> = emptyList(),
    currency: CurrencyCode,
    pickedContact: ContactEntry?,
    onConsumePickedContact: () -> Unit,
    onRequestSearchContacts: () -> Unit,
    onRequestSystemContactPicker: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phone: String,
        isFromContacts: Boolean,
        amountInput: String,
        roomNote: String,
        customFieldValues: Map<String, String>
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phoneNumber ?: "") }
    var isFromContacts by remember { mutableStateOf(existing?.isFromContacts ?: false) }
    var amountInput by remember {
        mutableStateOf(
            when {
                existing != null -> MoneyFormatter.minorToEditableString(existing.monthlyAmountMinorUnits)
                defaultAmountMinorUnits > 0L -> MoneyFormatter.minorToEditableString(defaultAmountMinorUnits)
                else -> ""
            }
        )
    }
    var roomOrNote by remember { mutableStateOf(existing?.roomOrNote ?: "") }
    var dynamicValues by remember(existing?.memberId, customFields) {
        mutableStateOf(
            customFields.associate { f -> f.key to (existing?.customFieldValues?.get(f.key) ?: "") }
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pickedContact) {
        if (pickedContact != null) {
            name = pickedContact.name
            phone = pickedContact.phoneNumber
            isFromContacts = true
            onConsumePickedContact()
        }
    }

    CompactInteractiveDialog(
        title = if (existing == null) "Add Member / Student" else "Edit ${existing.name}",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val missingReq = customFields.firstOrNull {
                        it.required && dynamicValues[it.key].orEmpty().isBlank()
                    }
                    if (missingReq != null) {
                        validationError = "Please fill required field '${missingReq.label}'."
                    } else {
                        validationError = null
                        onSave(name, phone, isFromContacts, amountInput, roomOrNote, dynamicValues)
                    }
                },
                enabled = name.isNotBlank() && phone.isNotBlank() && amountInput.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) { Text("Save Member", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRequestSearchContacts,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(34.dp)
                ) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Search Contacts", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRequestSystemContactPicker,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(34.dp)
                ) {
                    Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Phone Picker", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            AppTextField(
                value = name,
                onValueChange = { name = it; isFromContacts = false },
                label = { Text("Member / Student Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = phone,
                onValueChange = { phone = it; isFromContacts = false },
                label = { Text("Phone Number (for SIM SMS) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Monthly Total Amount (${currency.symbol}) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (customFields.isNotEmpty()) {
                Text(
                    "Group Custom Fields",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.Indigo
                )
                customFields.forEach { field ->
                    val labelSuffix = if (field.required) " *" else ""
                    AppTextField(
                        value = dynamicValues[field.key].orEmpty(),
                        onValueChange = { newVal ->
                            dynamicValues = dynamicValues.toMutableMap().apply { put(field.key, newVal) }
                            validationError = null
                        },
                        label = { Text("${field.label}$labelSuffix (${field.key})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            AppTextField(
                value = roomOrNote,
                onValueChange = { roomOrNote = it },
                label = { Text("Note / Details (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Expense,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun MessSettingsDialog(
    config: MessConfig,
    activeAccounts: List<Account>,
    currency: CurrencyCode,
    isCreateMode: Boolean = false,
    existingGroupNames: List<String> = emptyList(),
    initialCustomFields: List<GroupCustomField> = emptyList(),
    onDeleteGroup: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var messName by remember { mutableStateOf(if (isCreateMode) "" else config.messName) }
    var groupType by remember { mutableStateOf(config.groupType.ifBlank { "School" }) }
    var customFields by remember {
        mutableStateOf(
            if (isCreateMode && initialCustomFields.isEmpty()) MessDefaults.presetFieldsForType(groupType)
            else initialCustomFields
        )
    }
    var fieldsManuallyEdited by remember { mutableStateOf(!isCreateMode && initialCustomFields.isNotEmpty()) }
    var newFieldLabel by remember { mutableStateOf("") }
    var newFieldKey by remember { mutableStateOf("") }
    var keyManuallyEdited by remember { mutableStateOf(false) }
    var newFieldRequired by remember { mutableStateOf(false) }
    var fieldError by remember { mutableStateOf<String?>(null) }

    var defaultAmt by remember {
        mutableStateOf(
            if (!isCreateMode && config.defaultMonthlyAmountMinorUnits > 0L) MoneyFormatter.minorToEditableString(config.defaultMonthlyAmountMinorUnits) else ""
        )
    }
    var receiveAccountId by remember { mutableStateOf(if (isCreateMode) null else config.receiveAccountId) }
    var startDay by remember { mutableIntStateOf(config.reminderStartDay.coerceIn(1, 28)) }
    var dueDay by remember { mutableIntStateOf(config.dueDayOfMonth.coerceIn(1, 28)) }
    var repeatDays by remember { mutableIntStateOf(config.repeatIntervalDays) }
    var autoSms by remember { mutableStateOf(if (isCreateMode) false else config.autoSmsEnabled) }
    var reminderTemplate by remember { mutableStateOf(config.reminderMessageTemplate.ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE }) }
    var paidTemplate by remember { mutableStateOf(config.paidMessageTemplate.ifBlank { MessDefaultTemplates.PAID_TEMPLATE }) }
    var showStartDayPicker by remember { mutableStateOf(false) }
    var showDueDayPicker by remember { mutableStateOf(false) }

    val normalizedName = MessDefaults.normalizeGroupName(messName)
    val isDuplicateName = normalizedName.isNotEmpty() && existingGroupNames.any {
        MessDefaults.normalizeGroupName(it) == normalizedName
    }
    val canSubmit = messName.trim().isNotEmpty() && !isDuplicateName

    CompactInteractiveDialog(
        title = if (isCreateMode) "Create New Group" else "Group Settings & Fields",
        onDismiss = onDismiss,
        headerGradientColors = if (isCreateMode) listOf(AppColors.DeepNavy, AppColors.Indigo) else AppColors.HeaderGradient,
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        messName.trim(),
                        groupType,
                        defaultAmt,
                        receiveAccountId,
                        startDay,
                        dueDay,
                        repeatDays,
                        autoSms,
                        reminderTemplate,
                        paidTemplate,
                        customFields
                    )
                },
                enabled = canSubmit,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isCreateMode) AppColors.Income else AppColors.Teal)
            ) { Text(if (isCreateMode) "Create Group" else "Save Settings", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Group Type", style = MaterialTheme.typography.labelMedium)
            ResponsiveExpandableGrid(
                items = GROUP_TYPE_PRESETS,
                minItemWidth = 88.dp,
                initialRows = 2,
                minColumns = 2,
                maxColumns = 3,
                horizontalSpacing = 6.dp,
                verticalSpacing = 4.dp,
                accentColor = AppColors.Teal
            ) { preset ->
                FilterChip(
                    selected = groupType.equals(preset, ignoreCase = true),
                    onClick = {
                        groupType = preset
                        if (isCreateMode && !fieldsManuallyEdited) {
                            customFields = MessDefaults.presetFieldsForType(preset)
                        }
                    },
                    label = { Text(preset, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppColors.Teal,
                        selectedLabelColor = Color.White
                    )
                )
            }
            AppTextField(
                value = messName,
                onValueChange = { messName = it },
                label = { Text("Group Name * (e.g. Class 6 / Boys Mess)") },
                singleLine = true,
                isError = isDuplicateName,
                modifier = Modifier.fillMaxWidth()
            )
            if (isDuplicateName) {
                Text(
                    "A group named '${messName.trim()}' already exists. Duplicate groups are not allowed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Expense,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Dynamic Custom Fields Builder (Key + Label -> auto Excel demo format!)
            Surface(
                color = AppColors.Indigo.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Dynamic Fields (Key & Label)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.Indigo
                            )
                            Text(
                                "Auto-creates Member form fields & Demo Excel columns",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (MessDefaults.presetFieldsForType(groupType).isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    customFields = MessDefaults.presetFieldsForType(groupType)
                                    fieldsManuallyEdited = false
                                    fieldError = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("Load Preset", style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    if (customFields.isEmpty()) {
                        Text(
                            "No extra fields yet. Add fields below (e.g. Class, Roll No, Room No, Flat No).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customFields.forEachIndexed { idx, field ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = field.label + if (field.required) " *" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "key: ${field.key}" + if (field.required) " · Required" else " · Optional",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            customFields = customFields.toMutableList().apply { removeAt(idx) }
                                            fieldsManuallyEdited = true
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Remove field",
                                            tint = AppColors.Expense,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppTextField(
                            value = newFieldLabel,
                            onValueChange = { lbl ->
                                newFieldLabel = lbl
                                if (!keyManuallyEdited) {
                                    newFieldKey = MessDefaults.generateFieldKey(lbl, customFields.map { it.key }.toSet())
                                }
                                fieldError = null
                            },
                            label = { Text("Field Label") },
                            placeholder = { Text("e.g. Roll No") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        AppTextField(
                            value = newFieldKey,
                            onValueChange = {
                                keyManuallyEdited = true
                                newFieldKey = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }
                                fieldError = null
                            },
                            label = { Text("Field Key") },
                            placeholder = { Text("roll_no") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { newFieldRequired = !newFieldRequired }
                                .padding(end = 6.dp)
                        ) {
                            Checkbox(checked = newFieldRequired, onCheckedChange = { newFieldRequired = it })
                            Text("Required", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = {
                                val cleanLabel = newFieldLabel.trim()
                                val existingKeys = customFields.map { it.key }.toSet()
                                val cleanKey = MessDefaults.sanitizeFieldKey(newFieldKey)
                                    .ifBlank { MessDefaults.generateFieldKey(cleanLabel, existingKeys) }
                                when {
                                    cleanLabel.isEmpty() -> fieldError = "Enter a field label."
                                    cleanKey in existingKeys -> fieldError = "Field key '$cleanKey' already exists."
                                    cleanKey in setOf("name", "phone", "amount", "note") -> {
                                        fieldError = "'$cleanKey' is reserved for a standard column."
                                    }
                                    else -> {
                                        customFields = customFields + GroupCustomField(
                                            key = cleanKey,
                                            label = cleanLabel,
                                            required = newFieldRequired
                                        )
                                        fieldsManuallyEdited = true
                                        newFieldLabel = ""
                                        newFieldKey = ""
                                        keyManuallyEdited = false
                                        newFieldRequired = false
                                        fieldError = null
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Field", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (fieldError != null) {
                        Text(fieldError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                    }

                    val excelCols = remember(customFields) {
                        (listOf("Name", "Phone", "Amount") + customFields.map { it.label } + listOf("Note"))
                            .joinToString(" | ")
                    }
                    Text(
                        "Excel Demo Columns: $excelCols",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Teal,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            AppTextField(
                value = defaultAmt,
                onValueChange = { defaultAmt = it },
                label = { Text("Default Member / Student Amount (${currency.symbol}, optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (activeAccounts.isNotEmpty()) {
                Text("Default Collection Bank / Cash (Optional)", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = receiveAccountId == null,
                        onClick = { receiveAccountId = null },
                        label = { Text("None") }
                    )
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = receiveAccountId == acc.accountId,
                            onClick = { receiveAccountId = acc.accountId },
                            leadingIcon = {
                                BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, acc.accountIcon, size = 18.dp)
                            },
                            label = { Text(acc.accountName, maxLines = 1) }
                        )
                    }
                }
            }

            // Monthly reminder day & due day (calendar day grid pickers — zero typing!)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { showStartDayPicker = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = AppColors.Teal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Start SMS Day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Day $startDay", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(
                    onClick = { showDueDayPicker = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = AppColors.Expense, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Pay Within Day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Day $dueDay", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Send Reminder SMS", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Sends via SIM to all unpaid members automatically",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoSms,
                            onCheckedChange = { autoSms = it },
                            colors = highVisibilitySwitchColors(AppColors.Teal)
                        )
                    }
                    Text("Repeat Reminder Frequency", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "One-time", 1 to "Every Day", 2 to "Every 2d", 3 to "Every 3d", 5 to "Every 5d", 7 to "Every 7d").forEach { (days, label) ->
                            FilterChip(
                                selected = repeatDays == days,
                                onClick = { repeatDays = days },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppColors.Teal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            val dynamicPlaceholderHint = if (customFields.isNotEmpty()) {
                ", " + customFields.joinToString(", ") { "{${it.key}}" }
            } else ""
            Text(
                "Placeholders: {name}, {mess}, {amount}, {month}, {dueDate}$dynamicPlaceholderHint",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Indigo
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Default Reminder SMS", style = MaterialTheme.typography.labelMedium)
                TextButton(
                    onClick = { reminderTemplate = MessDefaultTemplates.REMINDER_TEMPLATE },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) { Text("Reset Default", style = MaterialTheme.typography.labelSmall) }
            }
            AppTextField(
                value = reminderTemplate,
                onValueChange = { reminderTemplate = it },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Default Paid / Thank-You SMS", style = MaterialTheme.typography.labelMedium)
                TextButton(
                    onClick = { paidTemplate = MessDefaultTemplates.PAID_TEMPLATE },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) { Text("Reset Default", style = MaterialTheme.typography.labelSmall) }
            }
            AppTextField(
                value = paidTemplate,
                onValueChange = { paidTemplate = it },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            if (!isCreateMode && onDeleteGroup != null) {
                OutlinedButton(
                    onClick = onDeleteGroup,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth().height(34.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = AppColors.Expense, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete This Group", style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                }
            }
        }
    }

    if (showStartDayPicker) {
        ColorfulDayOfMonthPickerDialog(
            title = "Start Reminder SMS Day",
            initialDay = startDay,
            onDismiss = { showStartDayPicker = false },
            onDaySelected = { startDay = it; showStartDayPicker = false }
        )
    }
    if (showDueDayPicker) {
        ColorfulDayOfMonthPickerDialog(
            title = "Payment Due Day",
            initialDay = dueDay,
            onDismiss = { showDueDayPicker = false },
            onDaySelected = { dueDay = it; showDueDayPicker = false }
        )
    }
}

@Composable
fun ConfirmMarkPaidDialog(
    row: MessMemberRow,
    config: MessConfig,
    monthKey: String,
    activeAccounts: List<Account>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onConfirm: (accountId: String?, sendPaidSms: Boolean, message: String) -> Unit
) {
    val amt = row.payment.expectedAmountMinorUnits.takeIf { it > 0L } ?: row.member.monthlyAmountMinorUnits
    var selectedAccountId by remember { mutableStateOf(config.receiveAccountId ?: activeAccounts.firstOrNull()?.accountId) }
    var sendSms by remember { mutableStateOf(true) }
    var smsText by remember {
        mutableStateOf(
            MessMessageFormatter.renderMemberMessage(
                template = config.paidMessageTemplate.ifBlank { MessDefaultTemplates.PAID_TEMPLATE },
                memberName = row.member.name,
                messName = config.messName,
                amountMinorUnits = amt,
                monthKey = monthKey,
                dueDayOfMonth = config.dueDayOfMonth,
                currency = currency,
                dateFormat = dateFormat,
                customFieldValues = row.member.customFieldValues
            )
        )
    }

    CompactInteractiveDialog(
        title = "Confirm Payment · ${row.member.name}",
        onDismiss = onDismiss,
        headerGradientColors = listOf(Color(0xFF0A5C38), AppColors.Income),
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedAccountId, sendSms, smsText) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
            ) {
                Text(if (sendSms) "Mark Paid & Send SMS" else "Mark Paid", style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Mark ${row.member.name} as PAID for ${MessMessageFormatter.formatMonthLabel(monthKey)} (${MoneyFormatter.format(amt, currency, maskBalance = false)})?",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (activeAccounts.isNotEmpty()) {
                Text("Received In (Record Tag)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.accountId,
                            onClick = { selectedAccountId = acc.accountId },
                            leadingIcon = {
                                BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, acc.accountIcon, size = 18.dp)
                            },
                            label = { Text(acc.accountName, maxLines = 1) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { sendSms = !sendSms }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = sendSms, onCheckedChange = { sendSms = it })
                Text("Send Thank-You SMS now via SIM (${row.member.phoneNumber})", style = MaterialTheme.typography.bodySmall)
            }
            if (sendSms) {
                AppTextField(
                    value = smsText,
                    onValueChange = { smsText = it },
                    label = { Text("Editable Paid Thank-You SMS") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun BulkSmsConfirmDialog(
    unpaidRows: List<MessMemberRow>,
    config: MessConfig,
    customFields: List<GroupCustomField> = emptyList(),
    monthKey: String,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onConfirmSend: (template: String) -> Unit
) {
    var template by remember {
        mutableStateOf(config.reminderMessageTemplate.ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE })
    }
    val sample = unpaidRows.firstOrNull()
    val samplePreview = sample?.let {
        MessMessageFormatter.renderMemberMessage(
            template = template,
            memberName = it.member.name,
            messName = config.messName,
            amountMinorUnits = it.payment.expectedAmountMinorUnits.takeIf { a -> a > 0L } ?: it.member.monthlyAmountMinorUnits,
            monthKey = monthKey,
            dueDayOfMonth = config.dueDayOfMonth,
            currency = currency,
            dateFormat = dateFormat,
            customFieldValues = it.member.customFieldValues
        )
    }.orEmpty()

    CompactInteractiveDialog(
        title = "Send SMS to ${unpaidRows.size} Unpaid Member(s)",
        onDismiss = onDismiss,
        headerGradientColors = AppColors.HeaderGradient,
        confirmButton = {
            Button(
                onClick = { onConfirmSend(template) },
                enabled = unpaidRows.isNotEmpty() && template.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) {
                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Send Now (${unpaidRows.size})", style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Each unpaid member receives a personalized SMS with their own name & payable amount directly via your SIM.",
                style = MaterialTheme.typography.bodySmall
            )
            AppTextField(
                value = template,
                onValueChange = { template = it },
                label = { Text("Editable SMS Template") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            val dynamicPlaceholderHint = if (customFields.isNotEmpty()) {
                ", " + customFields.joinToString(", ") { "{${it.key}}" }
            } else ""
            Text(
                "Placeholders: {name}, {mess}, {amount}, {month}, {dueDate}$dynamicPlaceholderHint",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Indigo
            )
            if (samplePreview.isNotBlank()) {
                Surface(
                    color = AppColors.Teal.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Preview (${sample?.member?.name}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.Teal)
                        Text(samplePreview, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun SingleMemberSmsDialog(
    row: MessMemberRow,
    config: MessConfig,
    monthKey: String,
    isPaidThankYou: Boolean,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onDismiss: () -> Unit,
    onSend: (message: String) -> Unit
) {
    val amt = row.payment.expectedAmountMinorUnits.takeIf { it > 0L } ?: row.member.monthlyAmountMinorUnits
    var message by remember {
        mutableStateOf(
            MessMessageFormatter.renderMemberMessage(
                template = if (isPaidThankYou) {
                    config.paidMessageTemplate.ifBlank { MessDefaultTemplates.PAID_TEMPLATE }
                } else {
                    config.reminderMessageTemplate.ifBlank { MessDefaultTemplates.REMINDER_TEMPLATE }
                },
                memberName = row.member.name,
                messName = config.messName,
                amountMinorUnits = amt,
                monthKey = monthKey,
                dueDayOfMonth = config.dueDayOfMonth,
                currency = currency,
                dateFormat = dateFormat,
                customFieldValues = row.member.customFieldValues
            )
        )
    }

    CompactInteractiveDialog(
        title = if (isPaidThankYou) "Paid Thank-You SMS · ${row.member.name}" else "Reminder SMS · ${row.member.name}",
        onDismiss = onDismiss,
        headerGradientColors = if (isPaidThankYou) listOf(Color(0xFF0A5C38), AppColors.Income) else AppColors.HeaderGradient,
        confirmButton = {
            Button(
                onClick = { onSend(message) },
                enabled = message.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isPaidThankYou) AppColors.Income else AppColors.Teal)
            ) { Text("Send SMS Now", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("To: ${row.member.phoneNumber}", style = MaterialTheme.typography.labelLarge, color = AppColors.Teal)
            AppTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Editable SMS Message") },
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun GroupImportMembersDialog(
    groupName: String,
    groupType: String,
    customFields: List<GroupCustomField> = emptyList(),
    currency: CurrencyCode,
    isImporting: Boolean,
    preview: GroupImportResult?,
    onDownloadDemoXlsx: () -> Unit,
    onDownloadDemoCsv: () -> Unit,
    onPickUploadFile: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val sampleRows = remember(groupType, customFields) {
        GroupMemberImportParser.demoRowsForGroup(groupType, customFields)
    }

    CompactInteractiveDialog(
        title = "Import Excel / CSV · $groupName",
        onDismiss = onDismiss,
        headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Teal),
        confirmButton = {
            if (preview != null && preview.validMembers.isNotEmpty()) {
                Button(
                    onClick = onConfirmImport,
                    enabled = !isImporting,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
                ) {
                    Text(
                        if (isImporting) "Importing..." else "Import All (${preview.validMembers.size})",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                Button(
                    onClick = onPickUploadFile,
                    enabled = !isImporting,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) {
                    Text(if (isImporting) "Reading..." else "Upload File", style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Add multiple students / members at once using Excel (.xlsx) or CSV (.csv). Supports English, বাংলা & हिन्दी names.",
                style = MaterialTheme.typography.bodySmall
            )

            // Demo Excel Format Preview Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Dynamic Excel Format for '$groupName' (${sampleRows.firstOrNull()?.size ?: 4} columns):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Indigo
                    )
                    if (customFields.isNotEmpty()) {
                        Text(
                            "Field Keys: " + customFields.joinToString(", ") {
                                "${it.label} (${it.key}${if (it.required) "*" else ""})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    sampleRows.take(4).forEachIndexed { idx, row ->
                        val isHdr = idx == 0
                        Text(
                            text = row.joinToString(" | "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isHdr) FontWeight.Bold else FontWeight.Normal,
                            color = if (isHdr) AppColors.Teal else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Demo template download buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDownloadDemoXlsx,
                    enabled = !isImporting,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(34.dp)
                ) {
                    Text("Demo Excel (.xlsx)", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onDownloadDemoCsv,
                    enabled = !isImporting,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(34.dp)
                ) {
                    Text("Demo CSV (.csv)", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            if (preview != null) {
                Surface(
                    color = AppColors.Income.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Ready to Import: ${preview.validMembers.size}   ·   Duplicates Skipped: ${preview.duplicateCount}   ·   Errors: ${preview.errors.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (preview.validMembers.isNotEmpty()) AppColors.Income else AppColors.Expense
                        )
                        preview.validMembers.take(8).forEach { m ->
                            val dynText = if (m.customFieldValues.isNotEmpty()) {
                                " · " + m.customFieldValues.entries.joinToString(", ") { (k, v) ->
                                    val lbl = customFields.find { it.key == k }?.label ?: k
                                    "$lbl: $v"
                                }
                            } else ""
                            val noteText = m.note?.let { " · $it" }.orEmpty()
                            Text(
                                "• ${m.name} (${m.phoneNumber}) — ${MoneyFormatter.format(m.amountMinorUnits, currency)}$dynText$noteText",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (preview.validMembers.size > 8) {
                            Text(
                                "...and ${preview.validMembers.size - 8} more member(s).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preview.errors.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            preview.errors.take(5).forEach { err ->
                                Text(
                                    "Row ${err.rowNumber}: ${err.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.Expense
                                )
                            }
                            if (preview.errors.size > 5) {
                                Text(
                                    "...and ${preview.errors.size - 5} more error(s).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.Expense
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onPickUploadFile,
                    enabled = !isImporting,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth().height(34.dp)
                ) {
                    Text("Choose Different File", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
