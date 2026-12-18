package com.moneymanager.app.feature.goals

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.GradientHeroCard
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.model.SavingsGoal

@Composable
fun GoalsScreen(
    state: GoalsUiState,
    onSaveGoal: (existingId: String?, name: String, target: String, initialSaved: String, targetDate: String, description: String, icon: String, color: Long) -> Unit,
    onContribute: (goalId: String, amount: String, isWithdraw: Boolean, note: String) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit,
    onToggleVisibility: () -> Unit = {},
    onConsumeFeedback: () -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributeTarget by remember { mutableStateOf<Pair<SavingsGoal, Boolean>?>(null) }
    var deletingGoalId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val currency = state.settings.currency
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingGoal = null; showEditor = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add savings goal")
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
            item {
                GradientHeroCard(
                    gradientColors = AppColors.HeroCardGradient
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Total Allocated to Goals",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFCBD8E8)
                            )
                            IconButton(onClick = onToggleVisibility) {
                                Icon(
                                    imageVector = if (state.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle goals visibility",
                                    tint = Color.White
                                )
                            }
                        }
                        Text(
                            MoneyFormatter.format(state.totalSavedMinorUnits, currency, maskBalance = state.isHidden),
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = Color.White
                        )
                        Text(
                            "Goal tracking is kept separate from account balances and is never double-counted as income or expense.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9CB4CE)
                        )
                    }
                }
            }

            if (state.goals.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No Savings Goals Yet",
                        subtitle = "Track targets like an Emergency Fund, New Phone, Vacation, or Education.",
                        actionLabel = "Create Goal",
                        onAction = { editingGoal = null; showEditor = true }
                    )
                }
            } else {
                items(state.goals, key = { it.goal.goalId }) { gp ->
                    val goal = gp.goal
                    val fraction = (gp.completionPercent.toFloat() / 100f).coerceIn(0f, 1f)
                    val accent = Color(goal.color)
                    PremiumCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBadge(icon = AppIcons.byKey(goal.icon), tint = accent)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(goal.goalName, style = MaterialTheme.typography.titleMedium)
                                        if (gp.isCompleted) {
                                            Spacer(Modifier.width(6.dp))
                                            StatusPill("Completed", AppColors.Income)
                                        }
                                    }
                                    if (!goal.targetDate.isNullOrBlank()) {
                                        Text(
                                            "Target: ${DateTimeUtils.formatDate(goal.targetDate, state.settings.dateFormat)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingGoal = goal; showEditor = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit goal")
                                }
                                IconButton(onClick = { deletingGoalId = goal.goalId }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete goal", tint = AppColors.Expense)
                                }
                            }
                            if (!goal.description.isNullOrBlank()) {
                                Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (gp.isCompleted) AppColors.Income else accent)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${MoneyFormatter.format(goal.savedAmountMinorUnits, currency, maskBalance = state.isHidden)} / ${MoneyFormatter.format(goal.targetAmountMinorUnits, currency, maskBalance = state.isHidden)}",
                                    style = MaterialTheme.typography.bodySmall.tabular()
                                )
                                Text(
                                    "${gp.completionPercent.toPlainString()}%",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = if (gp.isCompleted) AppColors.Income else accent
                                )
                            }
                            Text(
                                if (gp.isCompleted) "Goal reached!" else "Remaining: ${MoneyFormatter.format(gp.remainingMinorUnits, currency, maskBalance = state.isHidden)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { contributeTarget = goal to false },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                                OutlinedButton(
                                    onClick = { contributeTarget = goal to true },
                                    enabled = goal.savedAmountMinorUnits > 0L,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Withdraw")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editingGoal?.goalName ?: "") }
        var target by remember {
            mutableStateOf(editingGoal?.targetAmountMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
        }
        var initial by remember { mutableStateOf("") }
        var targetDate by remember { mutableStateOf(editingGoal?.targetDate ?: "") }
        var description by remember { mutableStateOf(editingGoal?.description ?: "") }
        CompactInteractiveDialog(
            title = if (editingGoal == null) "New Savings Goal" else "Edit Savings Goal",
            onDismiss = { showEditor = false },
            headerGradientColors = listOf(AppColors.DeepNavy, AppColors.Savings),
            confirmButton = {
                Button(
                    onClick = {
                        onSaveGoal(
                            editingGoal?.goalId, name, target, initial, targetDate, description,
                            editingGoal?.icon ?: "savings",
                            editingGoal?.color ?: 0xFF3F7FE8
                        )
                        showEditor = false
                    },
                    enabled = name.isNotBlank() && target.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Savings)
                ) { Text("Save", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditor = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppTextField(value = name, onValueChange = { name = it }, label = { Text("Goal Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                AppTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Target Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (editingGoal == null) {
                    AppTextField(
                        value = initial,
                        onValueChange = { initial = it },
                        label = { Text("Initial Saved (${currency.symbol}, optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                var showTargetDatePicker by remember { mutableStateOf(false) }
                ColorfulDateFieldCard(
                    label = "Target Date (Optional)",
                    dateIso = targetDate.ifBlank { null },
                    dateFormat = state.settings.dateFormat,
                    placeholder = "Tap to pick target date",
                    accent = AppColors.Savings,
                    onClear = { targetDate = "" },
                    onClick = { showTargetDatePicker = true }
                )
                if (showTargetDatePicker) {
                    ColorfulDatePickerDialog(
                        title = "Goal Target Date",
                        initialDateIso = targetDate.ifBlank { null },
                        dateFormat = state.settings.dateFormat,
                        allowClear = true,
                        accentGradient = listOf(AppColors.DeepNavy, AppColors.Savings),
                        onDismiss = { showTargetDatePicker = false },
                        onDateSelected = {
                            targetDate = it
                            showTargetDatePicker = false
                        },
                        onClear = { targetDate = "" }
                    )
                }
                AppTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    contributeTarget?.let { (goal, isWithdraw) ->
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        CompactInteractiveDialog(
            title = if (isWithdraw) "Withdraw from ${goal.goalName}" else "Contribute to ${goal.goalName}",
            onDismiss = { contributeTarget = null },
            headerGradientColors = if (isWithdraw) {
                listOf(Color(0xFF991B1B), AppColors.Expense)
            } else {
                listOf(AppColors.DeepNavy, AppColors.Savings)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onContribute(goal.goalId, amount, isWithdraw, note)
                        contributeTarget = null
                    },
                    enabled = amount.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWithdraw) AppColors.Expense else AppColors.Savings
                    )
                ) { Text(if (isWithdraw) "Remove" else "Add", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { contributeTarget = null },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
    }

    deletingGoalId?.let { id ->
        ConfirmDialog(
            title = "Delete Savings Goal?",
            message = "This only removes the goal tracker; account balances remain unchanged.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                deletingGoalId = null
                onDeleteGoal(id)
            },
            onDismiss = { deletingGoalId = null }
        )
    }
}
