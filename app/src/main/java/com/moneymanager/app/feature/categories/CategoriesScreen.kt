package com.moneymanager.app.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.InteractiveRadioOption
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.DefaultCatalog
import com.moneymanager.app.core.model.TransactionType

@Composable
fun CategoriesScreen(
    state: CategoriesUiState,
    onSaveCategory: (existingId: String?, name: String, type: TransactionType, icon: String, color: Long, monthlyBudget: String) -> Unit,
    onDeleteCategory: (categoryId: String, reassignToId: String?) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Expense, 1 = Income
    val activeType = if (selectedTab == 0) TransactionType.EXPENSE else TransactionType.INCOME
    var showEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val filtered = remember(state.categories, activeType) {
        state.categories.filter { it.type == activeType }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCategory = null; showEditor = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add category")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Expense (${state.categories.count { it.type == TransactionType.EXPENSE }})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Income (${state.categories.count { it.type == TransactionType.INCOME }})") }
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.categoryId }) { cat ->
                    val usage = state.usageCounts[cat.categoryId] ?: 0
                    PremiumCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(icon = AppIcons.byKey(cat.icon), tint = Color(cat.color))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                val budgetNote = cat.monthlyBudgetMinorUnits?.let {
                                    " · Budget ${MoneyFormatter.format(it, state.settings.currency)}"
                                } ?: ""
                                Text(
                                    "$usage transaction(s)$budgetNote",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingCategory = cat; showEditor = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                            }
                            IconButton(onClick = { deletingCategory = cat }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete category", tint = AppColors.Expense)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(64.dp)) }
            }
        }
    }

    if (showEditor) {
        CategoryEditorDialog(
            existing = editingCategory,
            defaultType = activeType,
            currencySymbol = state.settings.currency.symbol,
            onDismiss = { showEditor = false },
            onSave = { name, type, icon, color, budget ->
                onSaveCategory(editingCategory?.categoryId, name, type, icon, color, budget)
                showEditor = false
            }
        )
    }

    deletingCategory?.let { cat ->
        val usage = state.usageCounts[cat.categoryId] ?: 0
        val alternatives = state.categories.filter { it.type == cat.type && it.categoryId != cat.categoryId }
        var chosenReassignId by remember(cat.categoryId) {
            mutableStateOf(alternatives.firstOrNull()?.categoryId)
        }
        CompactInteractiveDialog(
            title = "Delete '${cat.name}'?",
            onDismiss = { deletingCategory = null },
            headerGradientColors = listOf(Color(0xFF991B1B), AppColors.Expense),
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(cat.categoryId, if (usage > 0) chosenReassignId else null)
                        deletingCategory = null
                    },
                    enabled = usage == 0 || chosenReassignId != null,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense)
                ) { Text(if (usage > 0) "Reassign & Delete" else "Delete", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { deletingCategory = null },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (usage == 0) {
                    Text("This category is not used by any transactions and will be deleted cleanly.")
                } else if (alternatives.isEmpty()) {
                    Text("This category is used by $usage transaction(s) and no other ${cat.type.label.lowercase()} category exists to reassign them to.")
                } else {
                    Text("Used by $usage transaction(s). Choose a replacement category to reassign them before deleting:")
                    Column(modifier = Modifier.height(180.dp)) {
                        LazyColumn {
                            items(alternatives, key = { it.categoryId }) { alt ->
                                InteractiveRadioOption(
                                    label = alt.name,
                                    selected = chosenReassignId == alt.categoryId,
                                    accent = Color(alt.color),
                                    onClick = { chosenReassignId = alt.categoryId },
                                    leadingContent = {
                                        IconBadge(icon = AppIcons.byKey(alt.icon), tint = Color(alt.color), size = 24.dp, iconSize = 13.dp)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    existing: Category?,
    defaultType: TransactionType,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, TransactionType, String, Long, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: defaultType) }
    var icon by remember { mutableStateOf(existing?.icon ?: "category") }
    var color by remember { mutableLongStateOf(existing?.color ?: DefaultCatalog.categoryColors.first()) }
    var budget by remember {
        mutableStateOf(existing?.monthlyBudgetMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
    }

    CompactInteractiveDialog(
        title = if (existing == null) "New Category" else "Edit Category",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(name, type, icon, color, budget) },
                enabled = name.isNotBlank(),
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
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (existing == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                        ColorfulBorderOptionChip(
                            label = t.label,
                            selected = type == t,
                            accent = transactionTypeColor(t),
                            onClick = { type = t }
                        )
                    }
                }
            }
            if (type == TransactionType.EXPENSE) {
                AppTextField(
                    value = budget,
                    onValueChange = { budget = it },
                    label = { Text("Default Monthly Budget ($currencySymbol, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text("Color", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultCatalog.categoryColors.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .then(
                                if (color == c) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { color = c }
                    )
                }
            }
            Text("Icon", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefaultCatalog.categoryIcons.forEach { key ->
                    val selected = icon == key
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) Color(color).copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { icon = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            AppIcons.byKey(key),
                            contentDescription = key,
                            tint = if (selected) Color(color) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
