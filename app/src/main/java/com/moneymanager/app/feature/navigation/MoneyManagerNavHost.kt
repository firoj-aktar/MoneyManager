package com.moneymanager.app.feature.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.LocalAppStrings
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.feature.accounts.AccountsScreen
import com.moneymanager.app.feature.accounts.AccountsViewModel
import com.moneymanager.app.feature.backup.BackupScreen
import com.moneymanager.app.feature.backup.BackupViewModel
import com.moneymanager.app.feature.backup.EnableAutoBackupPasswordDialog
import com.moneymanager.app.feature.budgets.BudgetsScreen
import com.moneymanager.app.feature.budgets.BudgetsViewModel
import com.moneymanager.app.feature.categories.CategoriesScreen
import com.moneymanager.app.feature.categories.CategoriesViewModel
import com.moneymanager.app.feature.dashboard.DashboardScreen
import com.moneymanager.app.feature.dashboard.DashboardViewModel
import com.moneymanager.app.feature.friends.FriendsScreen
import com.moneymanager.app.feature.friends.FriendsViewModel
import com.moneymanager.app.feature.goals.GoalsScreen
import com.moneymanager.app.feature.goals.GoalsViewModel
import com.moneymanager.app.feature.mess.MessScreen
import com.moneymanager.app.feature.mess.MessViewModel
import com.moneymanager.app.feature.recurring.RecurringScreen
import com.moneymanager.app.feature.recurring.RecurringViewModel
import com.moneymanager.app.feature.reminders.RemindersScreen
import com.moneymanager.app.feature.reminders.RemindersViewModel
import com.moneymanager.app.feature.reports.ReportsScreen
import com.moneymanager.app.feature.reports.ReportsViewModel
import com.moneymanager.app.feature.settings.SettingsScreen
import com.moneymanager.app.feature.settings.SettingsViewModel
import com.moneymanager.app.feature.transactions.AddEditTransactionScreen
import com.moneymanager.app.feature.transactions.TransactionsScreen
import com.moneymanager.app.feature.transactions.TransactionsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyManagerNavHost() {
    val navController = rememberNavController()
    val shellViewModel: AppShellViewModel = hiltViewModel()
    val shellState by shellViewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    var showDrawerLogoutConfirm by remember { mutableStateOf(false) }

    val isTopLevel = currentRoute in setOf(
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

    val topBarTitle = when (currentRoute) {
        AppRoutes.DASHBOARD -> strings.appName
        AppRoutes.TRANSACTIONS, AppRoutes.TRANSACTIONS_BY_ACCOUNT -> strings.navTransactions
        AppRoutes.ADD_TRANSACTION -> strings.titleAddEditTx
        AppRoutes.BUDGETS -> strings.titleBudgets
        AppRoutes.REPORTS -> strings.titleReports
        AppRoutes.SETTINGS -> strings.navSettings
        AppRoutes.ACCOUNTS -> strings.titleAccounts
        AppRoutes.FRIENDS -> strings.titleLentBorrow
        AppRoutes.MESS -> strings.titleGroupCollections
        AppRoutes.CATEGORIES -> strings.titleCategories
        AppRoutes.GOALS -> strings.titleGoals
        AppRoutes.RECURRING -> strings.titleRecurring
        AppRoutes.REMINDERS -> strings.titleReminders
        AppRoutes.BACKUP -> strings.titleBackup
        else -> strings.appName
    }

    fun navigateTopLevel(route: String) {
        scope.launch { drawerState.close() }
        if (currentRoute == route) return
        val startId = navController.graph.findStartDestination().id
        val goingHome = route == AppRoutes.DASHBOARD
        if (goingHome && currentRoute !in setOf(
                AppRoutes.TRANSACTIONS,
                AppRoutes.TRANSACTIONS_BY_ACCOUNT,
                AppRoutes.BUDGETS,
                AppRoutes.REPORTS,
                AppRoutes.SETTINGS
            )
        ) {
            if (!navController.popBackStack(AppRoutes.DASHBOARD, inclusive = false)) {
                navController.navigate(AppRoutes.DASHBOARD) {
                    popUpTo(startId) { inclusive = false }
                    launchSingleTop = true
                }
            }
            return
        }
        navController.navigate(route) {
            popUpTo(startId) {
                inclusive = false
                saveState = true
            }
            launchSingleTop = true
            restoreState = !goingHome
        }
    }

    fun navigateDetail(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            AppDrawerContent(
                shellState = shellState,
                currentRoute = currentRoute,
                onNavigateTopLevel = ::navigateTopLevel,
                onNavigateDetail = ::navigateDetail,
                onCycleTheme = { shellViewModel.cycleThemeMode() },
                onLockVault = {
                    scope.launch { drawerState.close() }
                    shellViewModel.lockVault()
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    showDrawerLogoutConfirm = true
                }
            )
        }
    ) {
        Scaffold(
            topBar = {
                // Fixed global gradient header with shadow visible across EVERY screen in the app.
                Surface(
                    shadowElevation = 8.dp,
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(AppColors.HeaderGradient))
                    ) {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = "Open menu"
                                    )
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = topBarTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    shellState.activeUser?.let { user ->
                                        Text(
                                            text = "Hi, ${user.displayName} · ${user.maskedPhone}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFCDE7EC),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { shellViewModel.cycleThemeMode() },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = when (shellState.settings.themeMode) {
                                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                        },
                                        contentDescription = "Switch theme mode"
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                IconButton(
                                    onClick = { shellViewModel.lockVault() },
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Lock vault"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = Color.White,
                                navigationIconContentColor = Color.White,
                                actionIconContentColor = Color.White
                            )
                        )
                    }
                }
            },
            bottomBar = {
                if (isTopLevel) {
                    Surface(
                        shadowElevation = 12.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            BottomNavDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest == BottomNavDestination.TRANSACTIONS && currentRoute == AppRoutes.TRANSACTIONS_BY_ACCOUNT)
                                val accent = when (dest) {
                                    BottomNavDestination.DASHBOARD -> AppColors.Teal
                                    BottomNavDestination.TRANSACTIONS -> AppColors.Indigo
                                    BottomNavDestination.BUDGETS -> AppColors.Amber
                                    BottomNavDestination.REPORTS -> AppColors.Savings
                                    BottomNavDestination.SETTINGS -> AppColors.Emerald
                                }
                                val navLabel = when (dest) {
                                    BottomNavDestination.DASHBOARD -> strings.navDashboard
                                    BottomNavDestination.TRANSACTIONS -> strings.navTransactions
                                    BottomNavDestination.BUDGETS -> strings.navBudgets
                                    BottomNavDestination.REPORTS -> strings.navReports
                                    BottomNavDestination.SETTINGS -> strings.navSettings
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = navLabel) },
                                    label = {
                                        Text(
                                            navLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = accent,
                                        selectedTextColor = accent,
                                        indicatorColor = accent.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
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
                            onToggleBanksSubtotalVisibility = vm::toggleBanksSubtotalVisibility,
                            onToggleCashSubtotalVisibility = vm::toggleCashSubtotalVisibility,
                            onToggleIncomeVisibility = vm::toggleIncomeSummaryVisibility,
                            onToggleExpenseVisibility = vm::toggleExpenseSummaryVisibility,
                            onToggleSavingsVisibility = vm::toggleSavingsSummaryVisibility,
                            onToggleTransactionVisibility = vm::toggleTransactionVisibility,
                            onToggleLoanVisibility = vm::toggleLoanVisibility,
                            onToggleMessVisibility = vm::toggleMessVisibility,
                            onSetAllTransactionsVisibility = vm::setAllTransactionsVisibility,
                            onToggleAccountVisibility = vm::toggleAccountVisibility,
                            onSaveBankOrCash = vm::saveBankOrCashAccount,
                            onManualAddAmount = vm::addManualAmount,
                            onQuickTransfer = vm::quickTransfer,
                            onDeleteAccount = vm::deleteAccount,
                            onResetAddedMoney = vm::resetAddedMoney,
                            linkedRecordCount = vm::linkedRecordCount,
                            onAddIncome = { navController.navigate(AppRoutes.addTransactionRoute("INCOME")) },
                            onAddExpense = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) },
                            onTransfer = { navController.navigate(AppRoutes.addTransactionRoute("TRANSFER")) },
                            onOpenAccounts = { navController.navigate(AppRoutes.ACCOUNTS) },
                            onOpenFriends = { navController.navigate(AppRoutes.FRIENDS) },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenReports = { navigateTopLevel(AppRoutes.REPORTS) },
                            onOpenTransactions = { navigateTopLevel(AppRoutes.TRANSACTIONS) },
                            onEditTransaction = { tx ->
                                navController.navigate(AppRoutes.addTransactionRoute(tx.transactionType.name, tx.transactionId))
                            },
                            onConfirmRecurring = vm::confirmPendingRecurring,
                            onSkipRecurring = vm::skipPendingRecurring,
                            onOpenRecurring = { navController.navigate(AppRoutes.RECURRING) },
                            onOpenReminders = { navController.navigate(AppRoutes.REMINDERS) },
                            onLockVault = vm::lockVault,
                            onCycleTheme = vm::cycleThemeMode,
                            onConsumeFeedback = vm::consumeFeedback,
                            onEnsureLoaded = vm::ensureLoaded,
                            onRetryLoad = vm::retryLoad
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
                            onAddTransaction = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) },
                            onToggleTransactionVisibility = vm::toggleTransactionVisibility,
                            onSetAllTransactionsVisibility = vm::setAllTransactionsVisibility,
                            onUnifiedFilter = vm::updateUnifiedFilter,
                            onToggleLoanVisibility = vm::toggleLoanAmountVisibility,
                            onToggleMessVisibility = vm::toggleMessVisibility,
                            onOpenFriends = { navController.navigate(AppRoutes.FRIENDS) },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) }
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
                            onAddTransaction = { navController.navigate(AppRoutes.addTransactionRoute("EXPENSE")) },
                            onToggleTransactionVisibility = vm::toggleTransactionVisibility,
                            onSetAllTransactionsVisibility = vm::setAllTransactionsVisibility,
                            onUnifiedFilter = vm::updateUnifiedFilter,
                            onToggleLoanVisibility = vm::toggleLoanAmountVisibility,
                            onToggleMessVisibility = vm::toggleMessVisibility,
                            onOpenFriends = { navController.navigate(AppRoutes.FRIENDS) },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) }
                        )
                    }

                    dialog(
                        route = AppRoutes.ADD_TRANSACTION,
                        arguments = listOf(
                            navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
                            navArgument("txId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("accountId") { type = NavType.StringType; defaultValue = "" }
                        ),
                        dialogProperties = DialogProperties(usePlatformDefaultWidth = false)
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
                            onOperator = vm::onFormOperator,
                            onEquals = vm::onFormEquals,
                            onCategoryChange = vm::onFormCategoryChange,
                            onAccountChange = vm::onFormAccountChange,
                            onDestAccountChange = vm::onFormDestAccountChange,
                            onDateChange = vm::onFormDateChange,
                            onDescriptionChange = vm::onFormDescriptionChange,
                            onNotesChange = vm::onFormNotesChange,
                            onTagsChange = vm::onFormTagsChange,
                            onPaymentMethodChange = vm::onFormPaymentMethodChange,
                            onRefundToggle = vm::onFormRefundToggle,
                            onAmountHiddenToggle = vm::onFormAmountHiddenToggle,
                            onSetReminderChange = vm::onFormSetReminderChange,
                            onReminderDateChange = vm::onFormReminderDateChange,
                            onReminderTimeChange = vm::onFormReminderTimeChange,
                            onReminderNoteChange = vm::onFormReminderNoteChange,
                            onSave = { vm.submitForm { navController.popBackStack() } },
                            onClose = { navController.popBackStack() },
                            onCreateAccountShortcut = { navController.navigate(AppRoutes.ACCOUNTS) }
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
                            onToggleVisibility = vm::toggleVisibility,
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
                            },
                            onToggleVisibility = vm::toggleVisibility
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        val vm: SettingsViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(
                            state = state,
                            onOpenAccounts = { navController.navigate(AppRoutes.ACCOUNTS) },
                            onOpenFriends = { navController.navigate(AppRoutes.FRIENDS) },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenCategories = { navController.navigate(AppRoutes.CATEGORIES) },
                            onOpenGoals = { navController.navigate(AppRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(AppRoutes.RECURRING) },
                            onOpenBackup = { navController.navigate(AppRoutes.BACKUP) },
                            onSetTheme = vm::setTheme,
                            onSetLanguage = vm::setLanguage,
                            onSetCurrency = vm::setCurrency,
                            onSetDateFormat = vm::setDateFormat,
                            onSetAutoLock = vm::setAutoLock,
                            onSetBiometric = vm::setBiometric,
                            onSetHideBalanceOnLaunch = vm::setHideBalanceOnLaunch,
                            onSetHideBanksByDefault = vm::setHideBanksByDefault,
                            onSetHideIncomeByDefault = vm::setHideIncomeByDefault,
                            onSetHideExpenseByDefault = vm::setHideExpenseByDefault,
                            onSetHideSavingsByDefault = vm::setHideSavingsByDefault,
                            onSetHideExpenseHistoryByDefault = vm::setHideExpenseHistoryByDefault,
                            onSetHideIncomeHistoryByDefault = vm::setHideIncomeHistoryByDefault,
                            onSetHideTransferHistoryByDefault = vm::setHideTransferHistoryByDefault,
                            onSetHideBudgetsByDefault = vm::setHideBudgetsByDefault,
                            onSetHideReportsByDefault = vm::setHideReportsByDefault,
                            onSetHideGoalsByDefault = vm::setHideGoalsByDefault,
                            onSetHideRecurringByDefault = vm::setHideRecurringByDefault,
                            onSetHideFriendsByDefault = vm::setHideFriendsByDefault,
                            onSetHideMessByDefault = vm::setHideMessByDefault,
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
                            onDeleteAccount = vm::deleteAccount,
                            onResetAddedMoney = vm::resetAddedMoney,
                            linkedRecordCount = vm::linkedRecordCount,
                            onViewAccountTransactions = { accId ->
                                navController.navigate(AppRoutes.transactionsForAccountRoute(accId))
                            },
                            onConsumeFeedback = vm::consumeFeedback
                        )
                    }

                    composable(AppRoutes.FRIENDS) {
                        val vm: FriendsViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        FriendsScreen(
                            state = state,
                            onSetFilter = vm::setFilter,
                            onSearchChange = vm::setSearchQuery,
                            onTogglePrivacy = vm::togglePrivacyMask,
                            onToggleLentVisibility = vm::toggleLentVisibility,
                            onToggleBorrowedVisibility = vm::toggleBorrowedVisibility,
                            onToggleLoanVisibility = vm::toggleLoanVisibility,
                            onLoadContacts = vm::loadContacts,
                            onSaveLoan = vm::saveLoan,
                            onAddPayment = vm::addPayment,
                            onDeleteLoan = vm::deleteLoan,
                            onSendSmsNow = vm::sendSmsNow,
                            onPostFeedback = vm::postFeedback,
                            onConsumeFeedback = vm::consumeFeedback,
                            onDismissSmsFallback = vm::dismissSmsFallback
                        )
                    }

                    composable(AppRoutes.MESS) {
                        val vm: MessViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        MessScreen(
                            state = state,
                            onSelectGroup = vm::selectGroup,
                            onCreateGroup = vm::createGroup,
                            onDeleteGroup = vm::deleteSelectedGroup,
                            onPreviousMonth = vm::previousMonth,
                            onNextMonth = vm::nextMonth,
                            onSetFilter = vm::setFilter,
                            onSearchChange = vm::setSearchQuery,
                            onToggleVisibility = vm::toggleVisibility,
                            onLoadContacts = vm::loadContacts,
                            onSaveConfig = vm::saveConfig,
                            onSaveMember = vm::saveMember,
                            onSetMemberActive = vm::setMemberActive,
                            onDeleteMember = vm::deleteMember,
                            onMarkPaid = vm::markPaid,
                            onSendIndividualSms = vm::sendIndividualSms,
                            onSendBulkReminder = vm::sendBulkReminderToAllUnpaid,
                            onParseImportFile = vm::parseImportFile,
                            onConfirmBulkImport = vm::confirmBulkImport,
                            onDismissImportPreview = vm::dismissImportPreview,
                            onPostFeedback = vm::postFeedback,
                            onConsumeFeedback = vm::consumeFeedback
                        )
                    }

                    composable(AppRoutes.CATEGORIES) {
                        val vm: CategoriesViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        CategoriesScreen(
                            state = state,
                            onSaveCategory = vm::saveCategory,
                            onDeleteCategory = vm::deleteCategory,
                            onConsumeFeedback = vm::consumeFeedback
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
                            onToggleVisibility = vm::toggleVisibility,
                            onConsumeFeedback = vm::consumeFeedback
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
                            onToggleVisibility = vm::toggleVisibility,
                            onConsumeFeedback = vm::consumeFeedback
                        )
                    }

                    composable(AppRoutes.REMINDERS) {
                        val vm: RemindersViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        RemindersScreen(
                            state = state,
                            onSetFilter = vm::setFilter,
                            onSaveReminder = vm::saveReminder,
                            onToggleDone = vm::toggleDone,
                            onDeleteReminder = vm::deleteReminder,
                            onTestNotify = vm::testNotification,
                            onPostFeedback = vm::postFeedback,
                            onConsumeFeedback = vm::consumeFeedback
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
                            onEnableAutoBackupFolder = vm::enableAutoBackupFolder,
                            onEnableDownloadsAutoBackup = vm::enableDownloadsAutoBackup,
                            onRunAutoBackupNow = vm::runAutoBackupNow,
                            onDisableAutoBackup = vm::disableAutoBackup,
                            onScanDownloadsForBackups = vm::scanDownloadsForBackups,
                            onScanFolderForBackups = vm::scanFolderForBackups,
                            onReadScannedBackup = vm::readScannedBackup,
                            onDismissScannedFiles = vm::dismissScannedFiles
                        )
                    }
                }
            }
        }
    }

    if (shellState.showRestorePrompt) {
        ConfirmDialog(
            title = "Restore Previous Backup?",
            message = "No accounts or transactions exist yet. Do you want to check your Downloads/MoneyManagerBackups folder (or another folder) for an encrypted .mmbak backup to restore your previous data?",
            confirmText = "Yes, Check Folder",
            onConfirm = {
                shellViewModel.dismissRestorePrompt()
                navController.navigate(AppRoutes.BACKUP) {
                    launchSingleTop = true
                }
            },
            onDismiss = { shellViewModel.dismissRestorePrompt() }
        )
    }

    if (shellState.showAutoBackupSetupPrompt) {
        EnableAutoBackupPasswordDialog(
            title = "Turn On Automatic Backup?",
            description = "Protect your accounts & transactions! Set a password (min 8 chars) to automatically save an encrypted .mmbak backup to Downloads/MoneyManagerBackups on every action — no folder picker needed.",
            onDismiss = { shellViewModel.dismissAutoBackupSetupPrompt() },
            onConfirm = { pwd, confirm ->
                shellViewModel.enableDownloadsAutoBackup(pwd, confirm)
            }
        )
    }

    if (showDrawerLogoutConfirm) {
        ConfirmDialog(
            title = "Sign Out?",
            message = "Signing out ends your long-term login, hides all records, and clears queued auto-SMS schedules for privacy.",
            confirmText = "Sign Out",
            isDestructive = true,
            onConfirm = {
                showDrawerLogoutConfirm = false
                shellViewModel.logout()
            },
            onDismiss = { showDrawerLogoutConfirm = false }
        )
    }
}

@Composable
private fun AppDrawerContent(
    shellState: AppShellUiState,
    currentRoute: String?,
    onNavigateTopLevel: (String) -> Unit,
    onNavigateDetail: (String) -> Unit,
    onCycleTheme: () -> Unit,
    onLockVault: () -> Unit,
    onLogout: () -> Unit
) {
    val user = shellState.activeUser
    val initials = user?.displayName
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.filter { it.isNotEmpty() }
        ?.take(2)
        ?.joinToString("") { it.first().uppercase() }
        ?.ifBlank { "MM" } ?: "MM"
    val dateFormat = shellState.settings.dateFormat
    val strings = LocalAppStrings.current

    ModalDrawerSheet(
        modifier = Modifier
            .fillMaxWidth(0.68f)
            .widthIn(min = 224.dp, max = 268.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            // Gradient User Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AppColors.DeepNavy, Color(0xFF1D4068), Color(0xFF136F78))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AppColors.Teal.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = user?.displayName ?: "Money Manager",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = user?.maskedPhone ?: "Offline Account",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E1EE),
                                maxLines = 1
                            )
                        }
                    }

                    // Vault & Account Details
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Accounts: ${shellState.activeAccountCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Tx: ${shellState.totalTransactions}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                            user?.let {
                                Text(
                                    "Last login: ${DateTimeUtils.formatDateTime(it.lastLoginAt, dateFormat)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD8E8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Security status chips
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrawerTag(icon = Icons.Rounded.Shield, label = "AES-256")
                        if (user?.quickPinEnabled == true) {
                            DrawerTag(icon = Icons.Rounded.Lock, label = "PIN ON")
                        }
                        if (user?.biometricEnabled == true) {
                            DrawerTag(icon = Icons.Rounded.Shield, label = "Bio ON")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            DrawerSectionLabel(strings.sectionMain)
            DrawerNavItem(strings.navDashboard, Icons.Rounded.Dashboard, AppColors.Teal, currentRoute == AppRoutes.DASHBOARD) {
                onNavigateTopLevel(AppRoutes.DASHBOARD)
            }
            DrawerNavItem(
                strings.navTransactions,
                Icons.AutoMirrored.Rounded.ReceiptLong,
                AppColors.Indigo,
                currentRoute == AppRoutes.TRANSACTIONS || currentRoute == AppRoutes.TRANSACTIONS_BY_ACCOUNT
            ) {
                onNavigateTopLevel(AppRoutes.TRANSACTIONS)
            }
            DrawerNavItem(strings.navBudgets, Icons.Rounded.PieChart, AppColors.Warning, currentRoute == AppRoutes.BUDGETS) {
                onNavigateTopLevel(AppRoutes.BUDGETS)
            }
            DrawerNavItem(strings.titleReports, Icons.Rounded.Analytics, AppColors.Savings, currentRoute == AppRoutes.REPORTS) {
                onNavigateTopLevel(AppRoutes.REPORTS)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

            DrawerSectionLabel(strings.sectionManageMoney)
            DrawerNavItem(strings.titleAccounts, Icons.Rounded.AccountBalance, AppColors.Income, currentRoute == AppRoutes.ACCOUNTS) {
                onNavigateDetail(AppRoutes.ACCOUNTS)
            }
            DrawerNavItem(strings.titleLentBorrow, Icons.Rounded.Groups, AppColors.Warning, currentRoute == AppRoutes.FRIENDS) {
                onNavigateDetail(AppRoutes.FRIENDS)
            }
            DrawerNavItem(strings.titleGroupCollections, Icons.Rounded.Restaurant, AppColors.Rose, currentRoute == AppRoutes.MESS) {
                onNavigateDetail(AppRoutes.MESS)
            }
            DrawerNavItem(strings.titleCategories, Icons.Rounded.Category, Color(0xFF8B5CF6), currentRoute == AppRoutes.CATEGORIES) {
                onNavigateDetail(AppRoutes.CATEGORIES)
            }
            DrawerNavItem(strings.titleGoals, Icons.Rounded.Savings, AppColors.Savings, currentRoute == AppRoutes.GOALS) {
                onNavigateDetail(AppRoutes.GOALS)
            }
            DrawerNavItem(strings.titleRecurring, Icons.Rounded.EventRepeat, Color(0xFFF97316), currentRoute == AppRoutes.RECURRING) {
                onNavigateDetail(AppRoutes.RECURRING)
            }
            DrawerNavItem(strings.titleReminders, Icons.Rounded.NotificationsActive, AppColors.Indigo, currentRoute == AppRoutes.REMINDERS) {
                onNavigateDetail(AppRoutes.REMINDERS)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

            DrawerSectionLabel(strings.sectionSecuritySystem)
            DrawerNavItem(strings.titleBackup, Icons.Rounded.Backup, AppColors.Teal, currentRoute == AppRoutes.BACKUP) {
                onNavigateDetail(AppRoutes.BACKUP)
            }
            DrawerNavItem(strings.navSettings, Icons.Rounded.Settings, AppColors.Savings, currentRoute == AppRoutes.SETTINGS) {
                onNavigateTopLevel(AppRoutes.SETTINGS)
            }

            Spacer(Modifier.height(10.dp))

            // Interactive bottom quick-action card for Theme, Lock & Sign Out
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    DrawerNavItem(
                        "${strings.actionTheme}: ${shellState.settings.themeMode.label}",
                        when (shellState.settings.themeMode) {
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        },
                        AppColors.Teal,
                        false,
                        onClick = onCycleTheme
                    )
                    DrawerNavItem(strings.actionLockVault, Icons.Rounded.Lock, AppColors.DeepNavy, false, onClick = onLockVault)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Expense.copy(alpha = 0.12f))
                            .clickable { onLogout() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Expense.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = AppColors.Expense,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.actionSignOut,
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.Expense,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
    )
}

@Composable
private fun DrawerNavItem(
    label: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val itemShape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = itemShape,
        shadowElevation = if (selected) 3.dp else 0.dp,
        border = if (selected) BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (selected) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.24f),
                                accent.copy(alpha = 0.10f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(colors = listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .padding(start = if (selected) 4.dp else 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
                Spacer(Modifier.width(7.dp))
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (selected) accent else accent.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun DrawerTag(icon: ImageVector, label: String) {
    Surface(
        color = Color.White.copy(alpha = 0.18f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = AppColors.TealLight, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}
