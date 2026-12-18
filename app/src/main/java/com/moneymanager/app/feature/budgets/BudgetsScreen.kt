package com.moneymanager.app.feature.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BudgetProgressBar
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.GradientHeroCard
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.model.BudgetAlertLevel
import com.moneymanager.app.core.model.Category
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight

@Composable
fun BudgetsScreen(
    state: BudgetsUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveBudget: (existingId: String?, name: String, totalLimit: String, categoryLimits: Map<String, String>) -> Unit,
    onDeleteBudget: (budgetId: String) -> Unit,
    onToggleVisibility: () -> Unit = {},
    onConsumeFeedback: () -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val currency = state.settings.currency
    val progress = state.progress

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showEditor = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(
                    if (progress == null) Icons.Rounded.Add else Icons.Rounded.Edit,
                    contentDescription = if (progress == null) "Create budget" else "Edit budget"
                )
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
            // Month switcher (+ delete budget when active)
            item {
                PremiumCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPreviousMonth) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (progress != null) {
                                IconButton(onClick = { showDeleteConfirm = true }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete budget", tint = AppColors.Expense)
                                }
                            }
                            IconButton(onClick = onNextMonth) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                    }
                }
            }

            if (progress == null) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = "No Budget for ${DateTimeUtils.formatMonthYear(state.selectedMonth)}",
                            subtitle = "Actual spending so far: ${MoneyFormatter.format(state.totalSpentThisMonthMinorUnits, currency, maskBalance = state.isHidden)}. Set a total and per-category limit to track warnings at 75%, 90%, and 100%.",
                            actionLabel = "Create Monthly Budget",
                            onAction = { showEditor = true }
                        )
                    }
                }
            } else {
                // Overall summary vibrant gradient hero card
                item {
                    val heroColors = when (progress.overallAlertLevel) {
                        BudgetAlertLevel.NORMAL -> AppColors.HeroCardGradient
                        BudgetAlertLevel.WARNING_75 -> listOf(Color(0xFF78350F), Color(0xFFB45309), Color(0xFFF59E0B))
                        BudgetAlertLevel.ALERT_90 -> listOf(Color(0xFF7C2D12), Color(0xFFC2410C), Color(0xFFF97316))
                        BudgetAlertLevel.EXCEEDED -> listOf(Color(0xFF7F1D1D), Color(0xFFB91C1C), Color(0xFFE5484D))
                    }
                    val fraction = (progress.totalUtilizationPercent.toFloat() / 100f).coerceIn(0f, 1f)
                    GradientHeroCard(gradientColors = heroColors) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    progress.budget.budgetName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onToggleVisibility) {
                                    Icon(
                                        imageVector = if (state.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle budget visibility",
                                        tint = Color.White
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = when (progress.overallAlertLevel) {
                                            BudgetAlertLevel.NORMAL -> "On Track"
                                            BudgetAlertLevel.WARNING_75 -> "75% Warning"
                                            BudgetAlertLevel.ALERT_90 -> "90% Alert"
                                            BudgetAlertLevel.EXCEEDED -> "Exceeded"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Spent", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE2E8F0))
                                    Text(
                                        MoneyFormatter.format(progress.totalSpentMinorUnits, currency, maskBalance = state.isHidden),
                                        style = MaterialTheme.typography.titleLarge.tabular(),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (progress.totalRemainingMinorUnits >= 0L) "Remaining" else "Exceeded by",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE2E8F0)
                                    )
                                    Text(
                                        MoneyFormatter.format(kotlin.math.abs(progress.totalRemainingMinorUnits), currency, maskBalance = state.isHidden),
                                        style = MaterialTheme.typography.titleLarge.tabular(),
                                        fontWeight = FontWeight.Bold,
                                        color = if (progress.totalRemainingMinorUnits >= 0L) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                                    )
                                }
                            }
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.White.copy(alpha = 0.24f))
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.White)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Limit: ${MoneyFormatter.format(progress.budget.totalLimitMinorUnits, currency, maskBalance = state.isHidden)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE2E8F0)
                                )
                                Text(
                                    "${progress.totalUtilizationPercent.toPlainString()}% used",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                "Transfers and income are excluded from expense budgets.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCDE7EC)
                            )
                        }
                    }
                }

                if (progress.categoryProgress.isNotEmpty()) {
                    item {
                        Text("Category Budgets", style = MaterialTheme.typography.titleMedium)
                    }
                    items(progress.categoryProgress, key = { it.categoryId }) { cat ->
                        PremiumCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconBadge(
                                        icon = AppIcons.byKey(cat.icon),
                                        tint = Color(cat.color),
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.categoryName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${MoneyFormatter.format(cat.spentMinorUnits, currency, maskBalance = state.isHidden)} of ${MoneyFormatter.format(cat.limitMinorUnits, currency, maskBalance = state.isHidden)}",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BudgetAlertPill(cat.alertLevel)
                                }
                                BudgetProgressBar(
                                    utilizationPercent = cat.utilizationPercent,
                                    alertLevel = cat.alertLevel
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (cat.remainingMinorUnits >= 0L) {
                                            "Remaining: ${MoneyFormatter.format(cat.remainingMinorUnits, currency, maskBalance = state.isHidden)}"
                                        } else {
                                            "Over by: ${MoneyFormatter.format(-cat.remainingMinorUnits, currency, maskBalance = state.isHidden)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = if (cat.remainingMinorUnits >= 0L) MaterialTheme.colorScheme.onSurfaceVariant else AppColors.Expense
                                    )
                                    Text(
                                        "${cat.utilizationPercent.toPlainString()}%",
                                        style = MaterialTheme.typography.labelSmall.tabular()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        BudgetEditorDialog(
            existing = progress?.budget,
            categories = state.expenseCategories,
            currencySymbol = currency.symbol,
            monthLabel = DateTimeUtils.formatMonthYear(state.selectedMonth, full = true),
            onDismiss = { showEditor = false },
            onSave = { name, total, catLimits ->
                onSaveBudget(progress?.budget?.budgetId, name, total, catLimits)
                showEditor = false
            }
        )
    }

    if (showDeleteConfirm && progress != null) {
        ConfirmDialog(
            title = "Delete Budget?",
            message = "Remove the budget for ${DateTimeUtils.formatMonthYear(state.selectedMonth, full = true)}? Transactions are not affected.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteBudget(progress.budget.budgetId)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun BudgetAlertPill(level: BudgetAlertLevel) {
    when (level) {
        BudgetAlertLevel.NORMAL -> StatusPill("On Track", AppColors.Income)
        BudgetAlertLevel.WARNING_75 -> StatusPill("75% Warning", AppColors.Warning)
        BudgetAlertLevel.ALERT_90 -> StatusPill("90% Alert", Color(0xFFF97316))
        BudgetAlertLevel.EXCEEDED -> StatusPill("Exceeded", AppColors.Expense)
    }
}

@Composable
private fun BudgetEditorDialog(
    existing: com.moneymanager.app.core.model.Budget?,
    categories: List<Category>,
    currencySymbol: String,
    monthLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Map<String, String>) -> Unit
) {
    var name by remember { mutableStateOf(existing?.budgetName ?: "$monthLabel Budget") }
    var totalLimit by remember {
        mutableStateOf(existing?.totalLimitMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
    }
    val categoryLimits = remember(existing, categories) {
        mutableStateMapOf<String, String>().apply {
            existing?.categoryBudgets?.forEach { cb ->
                put(cb.categoryId, MoneyFormatter.minorToEditableString(cb.limitMinorUnits))
            }
            if (existing == null) {
                categories.forEach { cat ->
                    cat.monthlyBudgetMinorUnits?.let {
                        put(cat.categoryId, MoneyFormatter.minorToEditableString(it))
                    }
                }
            }
        }
    }

    CompactInteractiveDialog(
        title = if (existing == null) "Create Budget" else "Edit Budget",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(name, totalLimit, categoryLimits.toMap()) },
                enabled = totalLimit.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) { Text("Save", style = MaterialTheme.typography.labelMedium) }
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
            modifier = Modifier
                .height(340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Budget Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = totalLimit,
                onValueChange = { totalLimit = it },
                label = { Text("Total Monthly Limit ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            Text("Category Limits (Optional)", style = MaterialTheme.typography.labelLarge)
            categories.forEach { cat ->
                AppTextField(
                    value = categoryLimits[cat.categoryId].orEmpty(),
                    onValueChange = { categoryLimits[cat.categoryId] = it },
                    label = { Text("${cat.name} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
