package com.moneymanager.app.feature.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.feature.accounts.AccountsScreen
import com.moneymanager.app.feature.accounts.AccountsViewModel
import com.moneymanager.app.feature.backup.BackupScreen
import com.moneymanager.app.feature.backup.BackupViewModel
import com.moneymanager.app.feature.budgets.BudgetsScreen
import com.moneymanager.app.feature.budgets.BudgetsViewModel
import com.moneymanager.app.feature.categories.CategoriesScreen
import com.moneymanager.app.feature.categories.CategoriesViewModel
import com.moneymanager.app.feature.dashboard.DashboardScreen
import com.moneymanager.app.feature.dashboard.DashboardViewModel
import com.moneymanager.app.feature.goals.GoalsScreen
import com.moneymanager.app.feature.goals.GoalsViewModel
import com.moneymanager.app.feature.recurring.RecurringScreen
import com.moneymanager.app.feature.recurring.RecurringViewModel
import com.moneymanager.app.feature.reports.ReportsScreen
import com.moneymanager.app.feature.reports.ReportsViewModel
import com.moneymanager.app.feature.settings.SettingsScreen
import com.moneymanager.app.feature.settings.SettingsViewModel
import com.moneymanager.app.feature.transactions.AddEditTransactionScreen
import com.moneymanager.app.feature.transactions.TransactionsScreen
import com.moneymanager.app.feature.transactions.TransactionsViewModel

@Composable
fun MoneyManagerNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(
        AppRoutes.DASHBOARD,
        AppRoutes.TRANSACTIONS,
        AppRoutes.TRANSACTIONS_BY_ACCOUNT,
        AppRoutes.BUDGETS,
        AppRoutes.REPORTS,
        AppRoutes.SETTINGS
    )

    val showFab = currentRoute in setOf(
        AppRoutes.DASHBOARD,
        AppRoutes.TRANSACTIONS,
        AppRoutes.TRANSACTIONS_BY_ACCOUNT
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    BottomNavDestination.entries.forEach { dest ->
                        val selected = currentRoute == dest.route ||
                            (dest == BottomNavDestination.TRANSACTIONS && currentRoute == AppRoutes.TRANSACTIONS_BY_ACCOUNT)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AppColors.Teal,
                                selectedTextColor = AppColors.Teal,
                                indicatorColor = AppColors.Teal.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick = { navController.navigate(AppRoutes.addTransactionRoute(type = "EXPENSE")) },
                    containerColor = AppColors.Teal,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add transaction")
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = AppRoutes.DASHBOARD
            ) {
                composable(AppRoutes.DASHBOARD) {
                    val vm: DashboardViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    DashboardScreen(
                        state = state,
                        onSelectFilter = vm::selectFilter,
                        onCustomDateRange = vm::setCustomDateRange,
                        onTogglePrivacy = vm::togglePrivacyMask,
                        onToggleAccountVisibility = vm::toggleAccountVisibility,
                        onSaveBankOrCash = vm::saveBankOrCashAccount,
                        onManualAddAmount = vm::addManualAmount,
                        onQuickTransfer = vm::quickTransfer,
                        onAddIncome = { navController.navigate(AppRoutes.addTransactionRoute("INCOME")) },
                        onAddExpense = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) },
                        onTransfer = { navController.navigate(AppRoutes.addTransactionRoute("TRANSFER")) },
                        onOpenAccounts = { navController.navigate(AppRoutes.ACCOUNTS) },
                        onOpenReports = {
                            navController.navigate(AppRoutes.REPORTS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenTransactions = {
                            navController.navigate(AppRoutes.TRANSACTIONS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onEditTransaction = { tx ->
                            navController.navigate(AppRoutes.addTransactionRoute(tx.transactionType.name, tx.transactionId))
                        },
                        onConfirmRecurring = vm::confirmPendingRecurring,
                        onSkipRecurring = vm::skipPendingRecurring,
                        onOpenRecurring = { navController.navigate(AppRoutes.RECURRING) },
                        onLockVault = vm::lockVault,
                        onCycleTheme = vm::cycleThemeMode,
                        onConsumeFeedback = vm::consumeFeedback
                    )
                }

                composable(
                    route = AppRoutes.TRANSACTIONS_BY_ACCOUNT,
                    arguments = listOf(navArgument("accountId") { type = NavType.StringType; defaultValue = "" })
                ) { entry ->
                    val vm: TransactionsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    val accArg = entry.arguments?.getString("accountId").orEmpty()
                    LaunchedEffect(accArg) {
                        if (accArg.isNotBlank()) vm.updateAccountFilter(accArg)
                    }
                    TransactionsScreen(
                        state = state,
                        onSearchChange = vm::updateSearch,
                        onTypeFilter = vm::updateTypeFilter,
                        onCategoryFilter = vm::updateCategoryFilter,
                        onAccountFilter = vm::updateAccountFilter,
                        onDateRangeFilter = vm::updateDateRangeFilter,
                        onSortChange = vm::updateSort,
                        onClearFilters = vm::clearFilters,
                        onSelectTransaction = vm::selectTransaction,
                        onEditTransaction = { tx ->
                            navController.navigate(AppRoutes.addTransactionRoute(tx.transactionType.name, tx.transactionId))
                        },
                        onDeleteTransaction = vm::deleteTransaction,
                        onAddTransaction = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) }
                    )
                }

                composable(AppRoutes.TRANSACTIONS) {
                    val vm: TransactionsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    TransactionsScreen(
                        state = state,
                        onSearchChange = vm::updateSearch,
                        onTypeFilter = vm::updateTypeFilter,
                        onCategoryFilter = vm::updateCategoryFilter,
                        onAccountFilter = vm::updateAccountFilter,
                        onDateRangeFilter = vm::updateDateRangeFilter,
                        onSortChange = vm::updateSort,
                        onClearFilters = vm::clearFilters,
                        onSelectTransaction = vm::selectTransaction,
                        onEditTransaction = { tx ->
                            navController.navigate(AppRoutes.addTransactionRoute(tx.transactionType.name, tx.transactionId))
                        },
                        onDeleteTransaction = vm::deleteTransaction,
                        onAddTransaction = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) }
                    )
                }

                composable(
                    route = AppRoutes.ADD_TRANSACTION,
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
                        navArgument("txId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("accountId") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { entry ->
                    val vm: TransactionsViewModel = hiltViewModel()
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    val formState by vm.formState.collectAsStateWithLifecycle()
                    val typeArg = entry.arguments?.getString("type")
                    val txIdArg = entry.arguments?.getString("txId")
                    val accArg = entry.arguments?.getString("accountId")

                    LaunchedEffect(typeArg, txIdArg, accArg, uiState.accounts.size) {
                        vm.prepareForm(typeArg, txIdArg, accArg)
                    }

                    AddEditTransactionScreen(
                        form = formState,
                        accounts = uiState.accounts,
                        categories = uiState.categories,
                        currency = uiState.settings.currency,
                        dateFormat = uiState.settings.dateFormat,
                        onTypeChange = vm::onFormTypeChange,
                        onDigit = vm::onFormDigit,
                        onDecimal = vm::onFormDecimal,
                        onBackspace = vm::onFormBackspace,
                        onClearAmount = vm::onFormClearAmount,
                        onCategoryChange = vm::onFormCategoryChange,
                        onAccountChange = vm::onFormAccountChange,
                        onDestAccountChange = vm::onFormDestAccountChange,
                        onDateChange = vm::onFormDateChange,
                        onDescriptionChange = vm::onFormDescriptionChange,
                        onNotesChange = vm::onFormNotesChange,
                        onTagsChange = vm::onFormTagsChange,
                        onPaymentMethodChange = vm::onFormPaymentMethodChange,
                        onRefundToggle = vm::onFormRefundToggle,
                        onSave = { vm.submitForm { navController.popBackStack() } },
                        onCreateAccountShortcut = { navController.navigate(AppRoutes.ACCOUNTS) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.BUDGETS) {
                    val vm: BudgetsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    BudgetsScreen(
                        state = state,
                        onPreviousMonth = vm::previousMonth,
                        onNextMonth = vm::nextMonth,
                        onSaveBudget = vm::saveBudget,
                        onDeleteBudget = vm::deleteBudget,
                        onConsumeFeedback = vm::consumeFeedback
                    )
                }

                composable(AppRoutes.REPORTS) {
                    val vm: ReportsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    ReportsScreen(
                        state = state,
                        onSelectTab = vm::selectTab,
                        onPrevMonth = vm::prevMonth,
                        onNextMonth = vm::nextMonth,
                        onPrevYear = vm::prevYear,
                        onNextYear = vm::nextYear,
                        onCategoryTypeToggle = vm::toggleCategoryType,
                        onUpdateCustomFilter = vm::updateCustomFilter,
                        onViewAccountTransactions = { accId ->
                            navController.navigate(AppRoutes.transactionsForAccountRoute(accId))
                        }
                    )
                }

                composable(AppRoutes.SETTINGS) {
                    val vm: SettingsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    SettingsScreen(
                        state = state,
                        onOpenAccounts = { navController.navigate(AppRoutes.ACCOUNTS) },
                        onOpenCategories = { navController.navigate(AppRoutes.CATEGORIES) },
                        onOpenGoals = { navController.navigate(AppRoutes.GOALS) },
                        onOpenRecurring = { navController.navigate(AppRoutes.RECURRING) },
                        onOpenBackup = { navController.navigate(AppRoutes.BACKUP) },
                        onSetTheme = vm::setTheme,
                        onSetCurrency = vm::setCurrency,
                        onSetDateFormat = vm::setDateFormat,
                        onSetAutoLock = vm::setAutoLock,
                        onSetBiometric = vm::setBiometric,
                        onSetHideBalanceOnLaunch = vm::setHideBalanceOnLaunch,
                        onSetScreenCaptureProtection = vm::setScreenCaptureProtection,
                        onSetDefaultAccount = vm::setDefaultAccount,
                        onSetDefaultExpenseCategory = vm::setDefaultExpenseCategory,
                        onSetupOrChangePin = vm::setupOrChangePin,
                        onDisablePin = vm::disablePin,
                        onChangePassword = vm::changePassword,
                        onLogout = vm::logout,
                        onLockNow = vm::lockNow,
                        onClearAllData = vm::clearAllData,
                        onConsumeFeedback = vm::consumeFeedback
                    )
                }

                composable(AppRoutes.ACCOUNTS) {
                    val vm: AccountsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    AccountsScreen(
                        state = state,
                        onSaveAccountForm = vm::saveAccountForm,
                        onAddManualAmount = vm::addManualAmount,
                        onQuickTransfer = vm::quickTransfer,
                        onToggleTotalVisibility = vm::toggleTotalVisibility,
                        onToggleAccountVisibility = vm::toggleAccountVisibility,
                        onSetArchived = vm::setArchived,
                        onViewAccountTransactions = { accId ->
                            navController.navigate(AppRoutes.transactionsForAccountRoute(accId))
                        },
                        onConsumeFeedback = vm::consumeFeedback,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.CATEGORIES) {
                    val vm: CategoriesViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    CategoriesScreen(
                        state = state,
                        onSaveCategory = vm::saveCategory,
                        onDeleteCategory = vm::deleteCategory,
                        onConsumeFeedback = vm::consumeFeedback,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.GOALS) {
                    val vm: GoalsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    GoalsScreen(
                        state = state,
                        onSaveGoal = vm::saveGoal,
                        onContribute = vm::contribute,
                        onDeleteGoal = vm::deleteGoal,
                        onConsumeFeedback = vm::consumeFeedback,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.RECURRING) {
                    val vm: RecurringViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    RecurringScreen(
                        state = state,
                        onSaveRule = vm::saveRule,
                        onToggleActive = vm::setActive,
                        onDeleteRule = vm::deleteRule,
                        onConfirmPending = vm::confirmPending,
                        onSkipPending = vm::skipPending,
                        onCheckNow = vm::checkNow,
                        onConsumeFeedback = vm::consumeFeedback,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(AppRoutes.BACKUP) {
                    val vm: BackupViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    BackupScreen(
                        state = state,
                        onCreateBackup = vm::createBackupJson,
                        onDecryptBackup = vm::decryptAndPreviewBackup,
                        onConfirmRestore = vm::confirmRestore,
                        onDismissPreview = vm::dismissPreview,
                        onRunHealthCheck = vm::runHealthCheck,
                        onRecoverAll = vm::recoverAll,
                        onSetStatus = vm::setStatus,
                        onSetError = vm::setError,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
