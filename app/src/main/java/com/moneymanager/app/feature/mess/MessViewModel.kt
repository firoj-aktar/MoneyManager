package com.moneymanager.app.feature.mess

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.device.ContactsReader
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.domain.GroupImportResult
import com.moneymanager.app.core.domain.GroupMemberImportParser
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.domain.MessMonthSummary
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.CollectionGroup
import com.moneymanager.app.core.model.GroupCustomField
import com.moneymanager.app.core.model.MessConfig
import com.moneymanager.app.core.model.MessDefaults
import com.moneymanager.app.core.model.MessMember
import com.moneymanager.app.core.model.MessPaymentRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

enum class MessMemberFilter(val label: String) {
    ALL("All"),
    UNPAID("Unpaid"),
    PAID("Paid"),
    DEACTIVATED("Off")
}

data class MessMemberRow(
    val member: MessMember,
    val payment: MessPaymentRecord
)

data class MessUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val groups: List<CollectionGroup> = emptyList(),
    val selectedGroup: CollectionGroup = CollectionGroup(groupId = MessDefaults.DEFAULT_GROUP_ID),
    val groupMemberCounts: Map<String, Int> = emptyMap(),
    val config: MessConfig = MessConfig(),
    val customFields: List<GroupCustomField> = emptyList(),
    val rows: List<MessMemberRow> = emptyList(),
    val allActiveUnpaidRows: List<MessMemberRow> = emptyList(),
    val summary: MessMonthSummary = MessMonthSummary(YearMonth.now().toString(), 0, 0, 0, 0L, 0L, 0L),
    val activeAccounts: List<Account> = emptyList(),
    val accountsById: Map<String, Account> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val isHidden: Boolean = false,
    val filter: MessMemberFilter = MessMemberFilter.ALL,
    val searchQuery: String = "",
    val contacts: List<ContactEntry> = emptyList(),
    val isLoadingContacts: Boolean = false,
    val sendingMemberId: String? = null,
    val bulkProgressText: String? = null,
    val importPreview: GroupImportResult? = null,
    val isImporting: Boolean = false,
    val feedbackMessage: String? = null
)

private data class MessLocalState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedGroupId: String? = null,
    val filter: MessMemberFilter = MessMemberFilter.ALL,
    val searchQuery: String = "",
    val contacts: List<ContactEntry> = emptyList(),
    val isLoadingContacts: Boolean = false,
    val sendingMemberId: String? = null,
    val bulkProgressText: String? = null,
    val importPreview: GroupImportResult? = null,
    val isImporting: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class MessViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val localState = MutableStateFlow(MessLocalState())

    val uiState: StateFlow<MessUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        localState
    ) { snapshot, vis, local ->
        val monthKey = local.selectedMonth.toString()
        val messData = snapshot.messData
        val groups = messData.resolvedGroups()
        val activeGroup = messData.groupById(local.selectedGroupId)
        val groupMembers = messData.members.filter { it.groupId == activeGroup.groupId }
        val groupPayments = messData.payments.filter { it.groupId == activeGroup.groupId }
        val memberCounts = groups.associate { g ->
            g.groupId to messData.members.count { it.groupId == g.groupId && it.isActive }
        }

        val allRows = groupMembers.map { m ->
            MessMemberRow(
                member = m,
                payment = MessMessageFormatter.paymentForMember(groupPayments, m, monthKey)
            )
        }.sortedWith(
            compareBy<MessMemberRow> { !it.member.isActive }
                .thenBy { it.payment.isPaid }
                .thenBy { it.member.name.lowercase() }
        )

        val q = local.searchQuery.trim().lowercase()
        val filtered = allRows.filter { row ->
            val matchesFilter = when (local.filter) {
                MessMemberFilter.ALL -> row.member.isActive
                MessMemberFilter.UNPAID -> row.member.isActive && !row.payment.isPaid
                MessMemberFilter.PAID -> row.member.isActive && row.payment.isPaid
                MessMemberFilter.DEACTIVATED -> !row.member.isActive
            }
            val matchesCustomValues = row.member.customFieldValues.values.any { it.lowercase().contains(q) }
            val matchesSearch = q.isEmpty() ||
                row.member.name.lowercase().contains(q) ||
                row.member.phoneNumber.lowercase().contains(q) ||
                row.member.roomOrNote.orEmpty().lowercase().contains(q) ||
                matchesCustomValues
            matchesFilter && matchesSearch
        }

        MessUiState(
            selectedMonth = local.selectedMonth,
            groups = groups,
            selectedGroup = activeGroup,
            groupMemberCounts = memberCounts,
            config = activeGroup.config,
            customFields = activeGroup.customFields,
            rows = filtered,
            allActiveUnpaidRows = allRows.filter { it.member.isActive && !it.payment.isPaid },
            summary = MessMessageFormatter.computeMonthSummaryForGroup(messData, activeGroup.groupId, monthKey),
            activeAccounts = snapshot.accounts.filter { it.isActive },
            accountsById = snapshot.accounts.associateBy { it.accountId },
            settings = snapshot.settings,
            isHidden = vis.messHidden,
            filter = local.filter,
            searchQuery = local.searchQuery,
            contacts = local.contacts,
            isLoadingContacts = local.isLoadingContacts,
            sendingMemberId = local.sendingMemberId,
            bulkProgressText = local.bulkProgressText,
            importPreview = local.importPreview,
            isImporting = local.isImporting,
            feedbackMessage = local.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MessUiState()
    )

    private fun currentGroup(): CollectionGroup =
        financeRepository.snapshot.value.messData.groupById(localState.value.selectedGroupId)

    fun selectGroup(groupId: String) {
        localState.value = localState.value.copy(
            selectedGroupId = groupId,
            searchQuery = "",
            filter = MessMemberFilter.ALL,
            importPreview = null
        )
    }

    fun previousMonth() {
        localState.value = localState.value.copy(selectedMonth = localState.value.selectedMonth.minusMonths(1))
    }

    fun nextMonth() {
        localState.value = localState.value.copy(selectedMonth = localState.value.selectedMonth.plusMonths(1))
    }

    fun setFilter(filter: MessMemberFilter) {
        localState.value = localState.value.copy(filter = filter)
    }

    fun setSearchQuery(q: String) {
        localState.value = localState.value.copy(searchQuery = q)
    }

    fun toggleVisibility() = financeRepository.toggleMessVisibility()

    fun loadContacts(query: String = "") {
        viewModelScope.launch {
            localState.value = localState.value.copy(isLoadingContacts = true)
            val list = ContactsReader.searchContacts(appContext, query)
            localState.value = localState.value.copy(contacts = list, isLoadingContacts = false)
        }
    }

    fun createGroup(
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
    ) {
        val defaultMinor = if (defaultAmountInput.isBlank()) 0L
        else MoneyFormatter.parseToMinorUnits(defaultAmountInput) ?: 0L
        viewModelScope.launch {
            financeRepository.createCollectionGroup(
                groupName = groupName,
                groupType = groupType,
                defaultMonthlyAmountMinorUnits = defaultMinor,
                receiveAccountId = receiveAccountId,
                reminderStartDay = reminderStartDay,
                dueDayOfMonth = dueDayOfMonth,
                repeatIntervalDays = repeatIntervalDays,
                autoSmsEnabled = autoSmsEnabled,
                reminderMessageTemplate = reminderTemplate,
                paidMessageTemplate = paidTemplate,
                customFields = customFields
            ).onSuccess { newGroup ->
                localState.value = localState.value.copy(
                    selectedGroupId = newGroup.groupId,
                    searchQuery = "",
                    filter = MessMemberFilter.ALL,
                    importPreview = null,
                    feedbackMessage = "Group '${newGroup.config.messName}' created with ${newGroup.customFields.size} custom field(s)!"
                )
            }.onFailure {
                postFeedback(it.message ?: "Could not create group.")
            }
        }
    }

    fun deleteSelectedGroup(groupId: String) {
        viewModelScope.launch {
            financeRepository.deleteCollectionGroup(groupId)
                .onSuccess {
                    val remaining = financeRepository.snapshot.value.messData.resolvedGroups().firstOrNull()?.groupId
                    localState.value = localState.value.copy(
                        selectedGroupId = remaining,
                        importPreview = null,
                        feedbackMessage = "Group deleted."
                    )
                }
                .onFailure {
                    postFeedback(it.message ?: "Could not delete group.")
                }
        }
    }

    fun saveConfig(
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
    ) {
        val defaultMinor = if (defaultAmountInput.isBlank()) 0L
        else MoneyFormatter.parseToMinorUnits(defaultAmountInput) ?: 0L
        val targetGroupId = currentGroup().groupId
        viewModelScope.launch {
            financeRepository.updateMessConfig(
                messName = messName,
                groupType = groupType,
                defaultMonthlyAmountMinorUnits = defaultMinor,
                receiveAccountId = receiveAccountId,
                reminderStartDay = reminderStartDay,
                dueDayOfMonth = dueDayOfMonth,
                repeatIntervalDays = repeatIntervalDays,
                autoSmsEnabled = autoSmsEnabled,
                reminderMessageTemplate = reminderTemplate,
                paidMessageTemplate = paidTemplate,
                groupId = targetGroupId,
                customFields = customFields
            ).onSuccess {
                postFeedback("Group settings, fields & SMS templates saved.")
            }.onFailure {
                postFeedback(it.message ?: "Could not save group settings.")
            }
        }
    }

    fun saveMember(
        existingId: String?,
        name: String,
        phone: String,
        isFromContacts: Boolean,
        amountInput: String,
        roomOrNote: String,
        customFieldValues: Map<String, String>
    ) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            postFeedback("Enter a valid monthly amount greater than zero.")
            return
        }
        val group = currentGroup()
        viewModelScope.launch {
            financeRepository.saveMessMember(
                existingId = existingId,
                name = name,
                rawPhoneNumber = phone,
                isFromContacts = isFromContacts,
                monthlyAmountMinorUnits = minor,
                roomOrNote = roomOrNote,
                groupId = group.groupId,
                customFieldValues = customFieldValues
            ).onSuccess {
                postFeedback(if (existingId == null) "${it.name} added to ${group.config.messName}." else "${it.name} updated.")
            }.onFailure {
                postFeedback(it.message ?: "Could not save member.")
            }
        }
    }

    fun setMemberActive(memberId: String, active: Boolean) {
        viewModelScope.launch {
            financeRepository.setMessMemberActive(memberId, active)
                .onSuccess { postFeedback(if (active) "Member activated." else "Member deactivated (history preserved).") }
                .onFailure { postFeedback(it.message ?: "Failed to update member.") }
        }
    }

    fun deleteMember(memberId: String) {
        viewModelScope.launch {
            financeRepository.deleteMessMember(memberId)
                .onSuccess { postFeedback("Member deleted.") }
                .onFailure { postFeedback(it.message ?: "Failed to delete member.") }
        }
    }

    fun markPaid(
        memberId: String,
        paid: Boolean,
        accountId: String?,
        sendPaidSms: Boolean,
        customPaidMessage: String?
    ) {
        val monthKey = localState.value.selectedMonth.toString()
        viewModelScope.launch {
            financeRepository.setMessMemberPaid(
                memberId = memberId,
                monthKey = monthKey,
                paid = paid,
                accountId = accountId,
                sendPaidSms = sendPaidSms,
                customPaidMessage = customPaidMessage
            ).onSuccess { smsRes ->
                val suffix = when {
                    !paid -> " marked as unpaid."
                    smsRes is SmsSendResult.Sent -> " marked PAID & Thank-You SMS sent!"
                    smsRes is SmsSendResult.PermissionDenied -> " marked PAID (grant SMS permission to send SMS)."
                    smsRes is SmsSendResult.Failed -> " marked PAID (SMS failed: ${smsRes.reason})."
                    else -> " marked PAID."
                }
                postFeedback("Member$suffix")
            }.onFailure {
                postFeedback(it.message ?: "Could not update payment status.")
            }
        }
    }

    fun sendIndividualSms(member: MessMember, isPaidThankYou: Boolean, customMessage: String) {
        val monthKey = localState.value.selectedMonth.toString()
        viewModelScope.launch {
            localState.value = localState.value.copy(sendingMemberId = member.memberId)
            val res = financeRepository.sendMessSmsToMember(
                memberId = member.memberId,
                monthKey = monthKey,
                isPaidThankYou = isPaidThankYou,
                customMessageOverride = customMessage
            )
            localState.value = localState.value.copy(sendingMemberId = null)
            res.onSuccess { r ->
                when (r) {
                    is SmsSendResult.Sent -> postFeedback("SMS sent to ${member.name} via SIM.")
                    SmsSendResult.PermissionDenied -> postFeedback("Grant SMS permission to send via SIM.")
                    is SmsSendResult.Failed -> postFeedback("SMS failed: ${r.reason}")
                }
            }.onFailure {
                postFeedback(it.message ?: "Failed to send SMS.")
            }
        }
    }

    fun sendBulkReminderToAllUnpaid(templateOverride: String) {
        val monthKey = localState.value.selectedMonth.toString()
        val groupId = currentGroup().groupId
        viewModelScope.launch {
            localState.value = localState.value.copy(bulkProgressText = "Preparing SMS broadcast...")
            val res = financeRepository.sendMessReminderToAllUnpaid(
                monthKey = monthKey,
                templateOverride = templateOverride,
                groupId = groupId
            ) { sent, failed, total ->
                localState.value = localState.value.copy(
                    bulkProgressText = "Sending ${sent + failed} / $total (Sent: $sent)"
                )
            }
            localState.value = localState.value.copy(bulkProgressText = null)
            res.onSuccess { (sent, failed, total) ->
                if (total == 0) {
                    postFeedback("No unpaid members with valid phone numbers in this group.")
                } else {
                    postFeedback("Bulk SMS complete: $sent sent, $failed failed (of $total).")
                }
            }.onFailure {
                postFeedback(it.message ?: "Bulk SMS broadcast failed.")
            }
        }
    }

    fun parseImportFile(fileName: String, bytes: ByteArray) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isImporting = true)
            val group = currentGroup()
            val existingPhones = financeRepository.snapshot.value.messData.members
                .filter { it.groupId == group.groupId }
                .map { it.phoneNumber }
                .toSet()
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    GroupMemberImportParser.parseAutoForGroup(
                        fileName = fileName,
                        bytes = bytes,
                        existingPhones = existingPhones,
                        customFields = group.customFields
                    )
                }
            }
            result.onSuccess { parsed ->
                localState.value = localState.value.copy(
                    isImporting = false,
                    importPreview = parsed
                )
            }.onFailure { err ->
                localState.value = localState.value.copy(
                    isImporting = false,
                    feedbackMessage = err.message ?: "Could not read Excel / CSV file."
                )
            }
        }
    }

    fun confirmBulkImport() {
        val preview = localState.value.importPreview ?: return
        if (preview.validMembers.isEmpty()) {
            dismissImportPreview()
            return
        }
        val group = currentGroup()
        viewModelScope.launch {
            localState.value = localState.value.copy(isImporting = true)
            financeRepository.bulkImportMessMembers(preview.validMembers, groupId = group.groupId)
                .onSuccess { (added, skipped) ->
                    localState.value = localState.value.copy(
                        isImporting = false,
                        importPreview = null,
                        feedbackMessage = if (skipped > 0) {
                            "Imported $added into ${group.config.messName} ($skipped duplicate(s) skipped)."
                        } else {
                            "Imported $added member(s) into ${group.config.messName}!"
                        }
                    )
                }
                .onFailure { err ->
                    localState.value = localState.value.copy(
                        isImporting = false,
                        feedbackMessage = err.message ?: "Import failed."
                    )
                }
        }
    }

    fun dismissImportPreview() {
        localState.value = localState.value.copy(importPreview = null, isImporting = false)
    }

    fun postFeedback(message: String) {
        localState.value = localState.value.copy(feedbackMessage = message)
    }

    fun consumeFeedback() {
        localState.value = localState.value.copy(feedbackMessage = null)
    }
}
