package com.moneymanager.app.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppSearchField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    state: GlobalSearchUiState,
    onQueryChange: (String) -> Unit,
    onScopeChange: (GlobalSearchScope) -> Unit,
    onOpenAccount: (String) -> Unit,
    onEditTransaction: (type: String, txId: String) -> Unit,
    onEditLoan: (String) -> Unit,
    onOpenMess: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenHelp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSearchField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholderText = "Search banks, transactions, people, groups..."
            )
            if (state.query.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    GlobalSearchScope.entries.forEach { scope ->
                        val accent = when (scope) {
                            GlobalSearchScope.ALL -> Color(0xFF2563EB)
                            GlobalSearchScope.BANKS -> Color(0xFF0D9488)
                            GlobalSearchScope.TRANSACTIONS -> Color(0xFF7C3AED)
                            GlobalSearchScope.LENT_BORROW -> Color(0xFFD97706)
                            GlobalSearchScope.COLLECTIONS -> Color(0xFFE11D48)
                            GlobalSearchScope.CATEGORIES -> Color(0xFF4F46E5)
                            GlobalSearchScope.OTHER -> Color(0xFF16A36A)
                        }
                        ColorfulBorderOptionChip(
                            label = scope.label,
                            selected = state.selectedScope == scope,
                            accent = accent,
                            onClick = { onScopeChange(scope) }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        if (state.query.isBlank()) {
            // Sleek quick-jump launcher including Budgets, Reports, Goals, Collections & Help
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "Quick Jump",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickJumpCard("Monthly Budgets", Icons.Rounded.PieChart, Color(0xFF7C3AED), onOpenBudgets, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Banks & Cash", Icons.Rounded.AccountBalance, Color(0xFF0D9488), { onOpenAccount("") }, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Lent & Borrow", Icons.Rounded.Groups, Color(0xFFD97706), { onEditLoan("") }, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Collections", Icons.Rounded.Restaurant, Color(0xFFE11D48), onOpenMess, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Categories", Icons.Rounded.Category, Color(0xFF4F46E5), onOpenCategories, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Savings Goals", Icons.Rounded.Savings, Color(0xFF059669), onOpenGoals, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Recurring", Icons.Rounded.EventRepeat, Color(0xFFEA580C), onOpenRecurring, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Reports", Icons.Rounded.Analytics, Color(0xFF9333EA), onOpenReports, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Alerts", Icons.Rounded.NotificationsActive, Color(0xFF0284C7), onOpenReminders, Modifier.fillMaxWidth(0.48f))
                        QuickJumpCard("Help Guide", Icons.AutoMirrored.Rounded.HelpOutline, Color(0xFF2563EB), onOpenHelp, Modifier.fillMaxWidth(0.48f))
                    }
                }
                item {
                    Surface(
                        color = Color(0xFF2563EB).copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tip: Type any bank name, person, phone number, category, income, expense, group member, budget, or feature name to search everything instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        } else if (state.results.isEmpty()) {
            EmptyStateView(
                title = "No Matches for \"${state.query.trim()}\"",
                subtitle = "Try a shorter word, bank name, category, person name, or switch filter to All."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp)
            ) {
                item {
                    Text(
                        text = "${state.results.size} result(s) found",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(state.results, key = { it.key }) { hit ->
                    GlobalSearchResultRow(
                        hit = hit,
                        onClick = {
                            when (hit) {
                                is GlobalSearchResult.AccountHit -> onOpenAccount(hit.account.accountId)
                                is GlobalSearchResult.TransactionHit -> onEditTransaction(hit.tx.transactionType.name, hit.tx.transactionId)
                                is GlobalSearchResult.LoanHit -> onEditLoan(hit.loan.loanId)
                                is GlobalSearchResult.GroupMemberHit -> onOpenMess()
                                is GlobalSearchResult.CategoryHit -> onOpenCategories()
                                is GlobalSearchResult.BudgetHit -> onOpenBudgets()
                                is GlobalSearchResult.GoalHit -> onOpenGoals()
                                is GlobalSearchResult.RecurringHit -> onOpenRecurring()
                                is GlobalSearchResult.ReminderHit -> onOpenReminders()
                                is GlobalSearchResult.HelpHit -> onOpenHelp()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickJumpCard(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlobalSearchResultRow(
    hit: GlobalSearchResult,
    onClick: () -> Unit
) {
    val badgeColor = when (hit) {
        is GlobalSearchResult.AccountHit -> Color(0xFF0D9488)
        is GlobalSearchResult.TransactionHit -> when (hit.tx.transactionType.name) {
            "INCOME" -> AppColors.Income
            "EXPENSE" -> AppColors.Expense
            else -> AppColors.Transfer
        }
        is GlobalSearchResult.LoanHit -> Color(0xFFD97706)
        is GlobalSearchResult.GroupMemberHit -> Color(0xFFE11D48)
        is GlobalSearchResult.CategoryHit -> Color(0xFF4F46E5)
        is GlobalSearchResult.BudgetHit -> Color(0xFF7C3AED)
        is GlobalSearchResult.GoalHit -> Color(0xFF059669)
        is GlobalSearchResult.RecurringHit -> Color(0xFFEA580C)
        is GlobalSearchResult.ReminderHit -> Color(0xFF0284C7)
        is GlobalSearchResult.HelpHit -> Color(0xFF2563EB)
    }
    val icon = when (hit) {
        is GlobalSearchResult.AccountHit -> Icons.Rounded.AccountBalance
        is GlobalSearchResult.TransactionHit -> Icons.AutoMirrored.Rounded.ReceiptLong
        is GlobalSearchResult.LoanHit -> Icons.Rounded.Groups
        is GlobalSearchResult.GroupMemberHit -> Icons.Rounded.Restaurant
        is GlobalSearchResult.CategoryHit -> Icons.Rounded.Category
        is GlobalSearchResult.BudgetHit -> Icons.Rounded.PieChart
        is GlobalSearchResult.GoalHit -> Icons.Rounded.Savings
        is GlobalSearchResult.RecurringHit -> Icons.Rounded.EventRepeat
        is GlobalSearchResult.ReminderHit -> Icons.Rounded.NotificationsActive
        is GlobalSearchResult.HelpHit -> Icons.AutoMirrored.Rounded.HelpOutline
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hit is GlobalSearchResult.AccountHit) {
                BankLogoBadge(
                    bankCode = hit.account.bankCode,
                    accountName = hit.account.accountName,
                    accountType = hit.account.accountType,
                    fallbackColor = hit.account.accountColor,
                    cashIconKey = hit.account.accountIcon,
                    size = 38.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = hit.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
                Text(
                    text = hit.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = hit.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (hit.amountLabel != null) {
                Text(
                    text = hit.amountLabel.orEmpty(),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 66.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    }
}
