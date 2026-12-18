package com.moneymanager.app.feature.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.CsvPdfExporter
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateRangePickerDialog
import com.moneymanager.app.core.designsystem.DonutChart
import com.moneymanager.app.core.designsystem.DonutSlice
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.IncomeExpenseVicoChart
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatMetricTile
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun ReportsScreen(
    state: ReportsUiState,
    onSelectTab: (ReportTab) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit,
    onCategoryTypeToggle: (TransactionType) -> Unit,
    onUpdateCustomFilter: ((CustomReportFilter) -> CustomReportFilter) -> Unit,
    onViewAccountTransactions: (String) -> Unit,
    onToggleVisibility: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCustomRangePicker by remember { mutableStateOf(false) }

    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat

    val exportTx = when (state.activeTab) {
        ReportTab.CUSTOM -> state.customTransactions
        ReportTab.YEARLY -> state.allTransactions.filter {
            DateTimeUtils.parseLocalDate(it.transactionDate)?.year == state.selectedYear
        }
        else -> state.monthlyTransactions
    }
    val exportSummary = when (state.activeTab) {
        ReportTab.CUSTOM -> state.customSummary
        ReportTab.YEARLY -> FinancialCalculator.calculatePeriodSummary(
            exportTx,
            java.time.LocalDate.of(state.selectedYear, 1, 1),
            java.time.LocalDate.of(state.selectedYear, 12, 31),
            includePreviousComparison = false
        )
        else -> state.monthlySummary
    }
    val exportPeriodLabel = when (state.activeTab) {
        ReportTab.YEARLY -> state.selectedYear.toString()
        ReportTab.CUSTOM -> "${DateTimeUtils.formatDate(state.customFilter.startDate, dateFormat)} to ${DateTimeUtils.formatDate(state.customFilter.endDate, dateFormat)}"
        else -> DateTimeUtils.formatMonthYear(state.selectedMonth, full = true)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            CsvPdfExporter.exportTransactionsCsv(
                                os, exportTx, state.categories, state.accounts, currency, dateFormat
                            )
                        } ?: error("Unable to open destination file.")
                    }
                }
                snackbarHostState.showSnackbar(
                    if (res.isSuccess) "CSV report exported (${exportTx.size} transactions)."
                    else "CSV export failed: ${res.exceptionOrNull()?.message}"
                )
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val breakdown = FinancialCalculator.calculateCategoryBreakdown(
                            exportTx, state.categories, TransactionType.EXPENSE
                        )
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            CsvPdfExporter.exportSummaryPdf(
                                context, os, "${state.activeTab.label} Report", exportPeriodLabel,
                                exportSummary, breakdown, exportTx, state.categories, state.accounts,
                                currency, dateFormat
                            )
                        } ?: error("Unable to open destination file.")
                    }
                }
                snackbarHostState.showSnackbar(
                    if (res.isSuccess) "PDF report exported."
                    else "PDF export failed: ${res.exceptionOrNull()?.message}"
                )
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Export Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { csvLauncher.launch("money_manager_report_${DateTimeUtils.todayIso()}.csv") },
                        border = BorderStroke(1.2.dp, AppColors.Income.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AppColors.Income.copy(alpha = 0.08f),
                            contentColor = AppColors.Income
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("money_manager_report_${DateTimeUtils.todayIso()}.pdf") },
                        border = BorderStroke(1.2.dp, AppColors.Expense.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AppColors.Expense.copy(alpha = 0.08f),
                            contentColor = AppColors.Expense
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                    IconButton(onClick = onToggleVisibility) {
                        Icon(
                            imageVector = if (state.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (state.isHidden) "Show report amounts" else "Hide report amounts",
                            tint = AppColors.Teal
                        )
                    }
                }
            }

            // Report Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportTab.entries.forEach { tab ->
                        val tabAccent = when (tab) {
                            ReportTab.MONTHLY -> AppColors.Teal
                            ReportTab.YEARLY -> Color(0xFF2563EB)
                            ReportTab.CATEGORY -> Color(0xFF7C3AED)
                            ReportTab.ACCOUNT -> AppColors.Income
                            ReportTab.PAYMENT -> Color(0xFFD97706)
                            ReportTab.CUSTOM -> AppColors.Rose
                        }
                        ColorfulBorderOptionChip(
                            label = tab.label,
                            selected = state.activeTab == tab,
                            accent = tabAccent,
                            onClick = { onSelectTab(tab) }
                        )
                    }
                }
            }

            when (state.activeTab) {
                ReportTab.MONTHLY -> {
                    item {
                        PeriodSwitcher(
                            label = DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
                            onPrev = onPrevMonth,
                            onNext = onNextMonth
                        )
                    }
                    item {
                        SummaryGridCard(state.monthlySummary, currency, state.isHidden)
                    }
                    item {
                        PremiumCard {
                            val expSlices = FinancialCalculator.calculateCategoryBreakdown(
                                state.monthlyTransactions, state.categories, TransactionType.EXPENSE
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Expense Mix", style = MaterialTheme.typography.titleMedium)
                                if (expSlices.isEmpty()) {
                                    Text("No expenses in this month.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        DonutChart(
                                            slices = expSlices.take(6).map {
                                                DonutSlice(it.categoryName, it.totalMinorUnits, Color(it.color), "${it.percentage.toPlainString()}%")
                                            },
                                            centerTitle = "Spent",
                                            centerValue = if (state.isHidden) "••••" else MoneyFormatter.formatCompact(state.monthlySummary.expenseMinorUnits, currency),
                                            diameter = 136.dp
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            expSlices.take(5).forEach { c ->
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(c.categoryName, style = MaterialTheme.typography.bodySmall)
                                                    Text("${c.percentage.toPlainString()}%", style = MaterialTheme.typography.labelSmall.tabular())
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ReportTab.YEARLY -> {
                    item {
                        PeriodSwitcher(
                            label = state.selectedYear.toString(),
                            onPrev = onPrevYear,
                            onNext = onNextYear
                        )
                    }
                    item {
                        PremiumCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Annual Summary (${state.yearlyReport.year})", style = MaterialTheme.typography.titleMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    LabeledMetric("Income", MoneyFormatter.format(state.yearlyReport.totalIncomeMinorUnits, currency, maskBalance = state.isHidden), AppColors.Income)
                                    LabeledMetric("Expense", MoneyFormatter.format(state.yearlyReport.totalExpenseMinorUnits, currency, maskBalance = state.isHidden), AppColors.Expense)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    LabeledMetric("Savings", MoneyFormatter.format(state.yearlyReport.totalSavingsMinorUnits, currency, showSign = true, maskBalance = state.isHidden), AppColors.Savings)
                                    LabeledMetric("Savings Rate", if (state.isHidden) "••%" else "${state.yearlyReport.savingsRatePercent.toPlainString()}%", AppColors.Teal)
                                }
                            }
                        }
                    }
                    item {
                        PremiumCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Month-wise Cash Flow", style = MaterialTheme.typography.titleMedium)
                                IncomeExpenseVicoChart(state.yearlyReport.months, currency.symbol)
                            }
                        }
                    }
                    items(state.yearlyReport.months, key = { it.month }) { m ->
                        PremiumCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(m.monthLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(44.dp))
                                Text(if (state.isHidden) "••••" else "+${MoneyFormatter.formatCompact(m.incomeMinorUnits, currency)}", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.Income)
                                Text(if (state.isHidden) "••••" else "-${MoneyFormatter.formatCompact(m.expenseMinorUnits, currency)}", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.Expense)
                                Text(
                                    if (state.isHidden) "••••" else MoneyFormatter.formatCompact(m.savingsMinorUnits, currency),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = if (m.savingsMinorUnits >= 0L) AppColors.Savings else AppColors.Expense
                                )
                            }
                        }
                    }
                }

                ReportTab.CATEGORY -> {
                    item {
                        PeriodSwitcher(
                            label = DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
                            onPrev = onPrevMonth,
                            onNext = onNextMonth
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                                ColorfulBorderOptionChip(
                                    label = t.label,
                                    selected = state.categoryTypeToggle == t,
                                    accent = transactionTypeColor(t),
                                    onClick = { onCategoryTypeToggle(t) }
                                )
                            }
                        }
                    }
                    if (state.categoryBreakdown.isEmpty()) {
                        item { EmptyStateView("No Category Data", "No ${state.categoryTypeToggle.label.lowercase()} transactions in this month.") }
                    } else {
                        items(state.categoryBreakdown, key = { it.categoryId }) { item ->
                            PremiumCard(contentPadding = PaddingValues(12.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(AppIcons.byKey(item.icon), Color(item.color), size = 38.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.categoryName, style = MaterialTheme.typography.titleSmall)
                                        Text("${item.transactionCount} txn(s) · ${item.percentage.toPlainString()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(MoneyFormatter.format(item.totalMinorUnits, currency, maskBalance = state.isHidden), style = MaterialTheme.typography.titleSmall.tabular())
                                }
                            }
                        }
                    }
                }

                ReportTab.ACCOUNT -> {
                    if (state.accountRows.isEmpty()) {
                        item { EmptyStateView("No Accounts", "Create an account to inspect balances and flows.") }
                    } else {
                        items(state.accountRows, key = { it.account.accountId }) { row ->
                            PremiumCard(onClick = { onViewAccountTransactions(row.account.accountId) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            BankLogoBadge(
                                                bankCode = row.account.bankCode,
                                                accountName = row.account.accountName,
                                                accountType = row.account.accountType,
                                                fallbackColor = row.account.accountColor,
                                                cashIconKey = row.account.accountIcon,
                                                size = 34.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(row.account.accountName, style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text(MoneyFormatter.format(row.computedBalanceMinorUnits, currency, maskBalance = state.isHidden), style = MaterialTheme.typography.titleMedium.tabular())
                                    }
                                    Text(
                                        "Income: ${MoneyFormatter.format(row.totalIncomeMinorUnits, currency, maskBalance = state.isHidden)}  ·  Expense: ${MoneyFormatter.format(row.totalExpenseMinorUnits, currency, maskBalance = state.isHidden)}",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Transfers In: ${MoneyFormatter.format(row.incomingTransferMinorUnits, currency, maskBalance = state.isHidden)}  ·  Out: ${MoneyFormatter.format(row.outgoingTransferMinorUnits, currency, maskBalance = state.isHidden)}",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                ReportTab.PAYMENT -> {
                    item {
                        PeriodSwitcher(
                            label = DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
                            onPrev = onPrevMonth,
                            onNext = onNextMonth
                        )
                    }
                    if (state.paymentRows.isEmpty()) {
                        item { EmptyStateView("No Payment Data", "No transactions recorded in this month.") }
                    } else {
                        items(state.paymentRows, key = { it.paymentMethod.name }) { row ->
                            PremiumCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(row.paymentMethod.label, style = MaterialTheme.typography.titleSmall)
                                        Text("${row.transactionCount} txn(s) · ${row.expenseSharePercent.toPlainString()}% of expenses", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Exp: ${MoneyFormatter.format(row.expenseMinorUnits, currency, maskBalance = state.isHidden)}", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.Expense)
                                        if (row.incomeMinorUnits > 0L) {
                                            Text("Inc: ${MoneyFormatter.format(row.incomeMinorUnits, currency, maskBalance = state.isHidden)}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.Income)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ReportTab.CUSTOM -> {
                    item {
                        PremiumCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showCustomRangePicker = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "${DateTimeUtils.formatDate(state.customFilter.startDate, dateFormat)}  →  ${DateTimeUtils.formatDate(state.customFilter.endDate, dateFormat)}"
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ColorfulBorderOptionChip(
                                        label = "All Types",
                                        selected = state.customFilter.type == null,
                                        accent = AppColors.Indigo,
                                        onClick = { onUpdateCustomFilter { it.copy(type = null) } }
                                    )
                                    TransactionType.entries.forEach { t ->
                                        ColorfulBorderOptionChip(
                                            label = t.label,
                                            selected = state.customFilter.type == t,
                                            accent = transactionTypeColor(t),
                                            onClick = { onUpdateCustomFilter { it.copy(type = t) } }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ColorfulBorderOptionChip(
                                        label = "All Accounts",
                                        selected = state.customFilter.accountId == null,
                                        accent = AppColors.Teal,
                                        onClick = { onUpdateCustomFilter { it.copy(accountId = null) } }
                                    )
                                    state.accounts.forEach { a ->
                                        ColorfulBorderOptionChip(
                                            label = a.accountName,
                                            selected = state.customFilter.accountId == a.accountId,
                                            accent = Color(a.accountColor),
                                            onClick = { onUpdateCustomFilter { it.copy(accountId = a.accountId) } },
                                            leadingContent = {
                                                BankLogoBadge(
                                                    bankCode = a.bankCode,
                                                    accountName = a.accountName,
                                                    accountType = a.accountType,
                                                    fallbackColor = a.accountColor,
                                                    cashIconKey = a.accountIcon,
                                                    size = 18.dp
                                                )
                                            }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ColorfulBorderOptionChip(
                                        label = "All Categories",
                                        selected = state.customFilter.categoryId == null,
                                        accent = Color(0xFF7C3AED),
                                        onClick = { onUpdateCustomFilter { it.copy(categoryId = null) } }
                                    )
                                    state.categories.forEach { cat ->
                                        ColorfulBorderOptionChip(
                                            label = cat.name,
                                            selected = state.customFilter.categoryId == cat.categoryId,
                                            accent = Color(cat.color),
                                            onClick = { onUpdateCustomFilter { it.copy(categoryId = cat.categoryId) } }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { SummaryGridCard(state.customSummary, currency, state.isHidden) }
                    item {
                        Text("${state.customTransactions.size} matching transaction(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showCustomRangePicker) {
        ColorfulDateRangePickerDialog(
            title = "Custom Report Date Range",
            initialStart = state.customFilter.startDate,
            initialEnd = state.customFilter.endDate,
            dateFormat = dateFormat,
            onDismiss = { showCustomRangePicker = false },
            onRangeSelected = { s, e ->
                onUpdateCustomFilter { it.copy(startDate = s, endDate = e) }
                showCustomRangePicker = false
            }
        )
    }
}

@Composable
private fun PeriodSwitcher(label: String, onPrev: () -> Unit, onNext: () -> Unit) {
    PremiumCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
            }
            Text(label, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
            }
        }
    }
}

@Composable
private fun SummaryGridCard(
    summary: com.moneymanager.app.core.domain.PeriodSummary,
    currency: com.moneymanager.app.core.model.CurrencyCode,
    isHidden: Boolean = false
) {
    PremiumCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile(
                    label = "Total Income",
                    value = MoneyFormatter.format(summary.incomeMinorUnits, currency, maskBalance = isHidden),
                    accent = AppColors.Income,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = "Total Expense",
                    value = MoneyFormatter.format(summary.expenseMinorUnits, currency, maskBalance = isHidden),
                    accent = AppColors.Expense,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile(
                    label = "Net Cash Flow",
                    value = MoneyFormatter.format(summary.savingsMinorUnits, currency, showSign = true, maskBalance = isHidden),
                    accent = AppColors.Savings,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = "Savings Rate",
                    value = if (isHidden) "••%" else "${summary.savingsRatePercent.toPlainString()}%",
                    accent = AppColors.Teal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LabeledMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.tabular(), color = color)
    }
}
