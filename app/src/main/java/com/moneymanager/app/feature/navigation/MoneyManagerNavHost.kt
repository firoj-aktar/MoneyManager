package com.moneymanager.app.feature.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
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
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.LocalAppStrings
import com.moneymanager.app.core.device.UserProfileAvatar
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.feature.help.HelpGuideScreen
import com.moneymanager.app.feature.search.GlobalSearchScreen
import com.moneymanager.app.feature.search.GlobalSearchViewModel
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
    var showHeaderProfileDialog by remember { mutableStateOf(false) }
    val headerAvatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) shellViewModel.updateProfilePhoto(uri)
    }

    val showBottomBar = true

    val showFab = false // Center PhonePe purple circle handles Add Transaction across top-level tabs!

    val topBarTitle = when (currentRoute) {
        AppRoutes.DASHBOARD -> strings.appName
        AppRoutes.TRANSACTIONS, AppRoutes.TRANSACTIONS_BY_ACCOUNT -> "History"
        AppRoutes.ADD_TRANSACTION -> strings.titleAddEditTx
        AppRoutes.BUDGETS -> strings.titleBudgets
        AppRoutes.REPORTS -> strings.titleReports
        AppRoutes.SETTINGS -> strings.navSettings
        AppRoutes.ACCOUNTS -> "Check Balance"
        AppRoutes.FRIENDS -> strings.titleLentBorrow
        AppRoutes.MESS -> strings.titleGroupCollections
        AppRoutes.CATEGORIES -> strings.titleCategories
        AppRoutes.GOALS -> strings.titleGoals
        AppRoutes.RECURRING -> strings.titleRecurring
        AppRoutes.REMINDERS -> "Alerts & Reminders"
        AppRoutes.BACKUP -> strings.titleBackup
        AppRoutes.SEARCH -> "Global Search"
        AppRoutes.HELP -> "App Guide & Help"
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
        val isHome = currentRoute == AppRoutes.DASHBOARD
        val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isHome && !isDarkSurface
        }
        val headerInitials = shellState.activeUser?.displayName
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }
            ?.take(2)
            ?.joinToString("") { it.first().uppercase() }
            ?.ifBlank { "MM" } ?: "MM"

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                // PhonePe-style header:
                // - On Home: Royal Deep Purple seamless top bar with User Avatar + tiny corner menu badge (Screenshot 1!)
                // - On History / Check Balance / other screens: Pure crisp Surface header with bold dark title (Screenshots 2 & 3!)
                Surface(
                    shadowElevation = if (isHome) 0.dp else 2.dp,
                    color = if (isHome) Color(0xFF5A0A7A) else MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TopAppBar(
                            navigationIcon = {
                                if (isHome) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 12.dp)
                                            .size(40.dp)
                                            .clickable { scope.launch { drawerState.open() } }
                                    ) {
                                        UserProfileAvatar(
                                            displayName = shellState.activeUser?.displayName.orEmpty().ifBlank { headerInitials },
                                            photoBase64 = shellState.settings.profilePhotoBase64,
                                            size = 38.dp,
                                            backgroundColor = Color.White,
                                            contentColor = AppColors.Teal,
                                            borderColor = AppColors.TealLight
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .border(1.dp, AppColors.Teal, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Menu,
                                                contentDescription = "Open menu",
                                                tint = AppColors.Teal,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                } else {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.padding(start = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = "Open menu",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            },
                            title = {
                                Text(
                                    text = if (isHome) {
                                        shellState.activeUser?.displayName?.ifBlank { strings.appName } ?: strings.appName
                                    } else topBarTitle,
                                    style = if (isHome) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isHome) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = if (isHome) 8.dp else 0.dp)
                                )
                            },
                            actions = {
                                val iconTint = if (isHome) Color.White else MaterialTheme.colorScheme.onSurface
                                // Right-side header: strictly "?" Help Guide + Logged-in User Profile Avatar
                                IconButton(
                                    onClick = { navigateDetail(AppRoutes.HELP) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isHome) Color.White.copy(alpha = 0.18f)
                                                else Color(0xFF2563EB).copy(alpha = 0.12f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                            contentDescription = "Help & App Guide",
                                            tint = if (isHome) Color.White else Color(0xFF2563EB),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(start = 2.dp, end = 12.dp)
                                ) {
                                    UserProfileAvatar(
                                        displayName = shellState.activeUser?.displayName.orEmpty().ifBlank { headerInitials },
                                        photoBase64 = shellState.settings.profilePhotoBase64,
                                        size = 34.dp,
                                        backgroundColor = if (isHome) Color.White else AppColors.Teal.copy(alpha = 0.14f),
                                        contentColor = AppColors.Teal,
                                        borderColor = if (isHome) AppColors.TealLight else AppColors.Teal,
                                        onClick = { showHeaderProfileDialog = true }
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            )
                        )
                        if (!isHome) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                        }
                    }
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    // Iconic PhonePe Docked White Bottom Bar — ALWAYS visible on every screen!
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PhonePeBottomNavItem(
                                    label = "Home",
                                    icon = Icons.Rounded.Home,
                                    activeAccent = Color(0xFF6D28D9),
                                    selected = currentRoute == AppRoutes.DASHBOARD,
                                    badgeCount = 0,
                                    onClick = { navigateTopLevel(AppRoutes.DASHBOARD) },
                                    modifier = Modifier.weight(1f)
                                )
                                PhonePeBottomNavItem(
                                    label = "Search",
                                    icon = Icons.Rounded.Search,
                                    activeAccent = Color(0xFF2563EB),
                                    selected = currentRoute == AppRoutes.SEARCH,
                                    badgeCount = 0,
                                    onClick = { navigateTopLevel(AppRoutes.SEARCH) },
                                    modifier = Modifier.weight(1f)
                                )
                                // Center Big Iconic Purple Circle Button (+ Add Transaction / Lend / Borrow)
                                Box(
                                    modifier = Modifier.weight(1.1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        onClick = { navController.navigate(AppRoutes.addTransactionRoute(type = "EXPENSE")) },
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        shadowElevation = 6.dp,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .background(Brush.linearGradient(AppColors.EmeraldGradient)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add transaction",
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }
                                PhonePeBottomNavItem(
                                    label = "Alerts",
                                    icon = Icons.Rounded.Notifications,
                                    activeAccent = Color(0xFFEA580C),
                                    selected = currentRoute == AppRoutes.REMINDERS,
                                    badgeCount = shellState.pendingReminderCount,
                                    onClick = { navigateTopLevel(AppRoutes.REMINDERS) },
                                    modifier = Modifier.weight(1f)
                                )
                                PhonePeBottomNavItem(
                                    label = "History",
                                    icon = Icons.Rounded.History,
                                    activeAccent = Color(0xFF0D9488),
                                    selected = currentRoute == AppRoutes.TRANSACTIONS || currentRoute == AppRoutes.TRANSACTIONS_BY_ACCOUNT,
                                    badgeCount = 0,
                                    onClick = { navigateTopLevel(AppRoutes.TRANSACTIONS) },
                                    modifier = Modifier.weight(1f)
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
                        shape = CircleShape,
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
                            onEditLoan = { loanId ->
                                navController.navigate(AppRoutes.addTransactionRoute(type = "LENT", loanId = loanId))
                            },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenGoals = { navController.navigate(AppRoutes.GOALS) },
                            onOpenCategories = { navController.navigate(AppRoutes.CATEGORIES) },
                            onOpenBackup = { navController.navigate(AppRoutes.BACKUP) },
                            onOpenSettings = { navigateTopLevel(AppRoutes.SETTINGS) },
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
                            onEditLoan = { loanId ->
                                navController.navigate(AppRoutes.addTransactionRoute(type = "LENT", loanId = loanId))
                            },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenReports = { navigateTopLevel(AppRoutes.REPORTS) }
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
                            onEditLoan = { loanId ->
                                navController.navigate(AppRoutes.addTransactionRoute(type = "LENT", loanId = loanId))
                            },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenReports = { navigateTopLevel(AppRoutes.REPORTS) }
                        )
                    }

                    dialog(
                        route = AppRoutes.ADD_TRANSACTION,
                        arguments = listOf(
                            navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
                            navArgument("txId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("accountId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("loanId") { type = NavType.StringType; defaultValue = "" }
                        ),
                        dialogProperties = DialogProperties(usePlatformDefaultWidth = false)
                    ) { entry ->
                        val vm: TransactionsViewModel = hiltViewModel()
                        val uiState by vm.uiState.collectAsStateWithLifecycle()
                        val formState by vm.formState.collectAsStateWithLifecycle()
                        val typeArg = entry.arguments?.getString("type")
                        val txIdArg = entry.arguments?.getString("txId")
                        val accArg = entry.arguments?.getString("accountId")
                        val loanIdArg = entry.arguments?.getString("loanId")

                        LaunchedEffect(typeArg, txIdArg, accArg, loanIdArg, uiState.accounts.size) {
                            vm.prepareForm(typeArg, txIdArg, accArg, loanIdArg)
                        }

                        AddEditTransactionScreen(
                            form = formState,
                            accounts = uiState.accounts,
                            categories = uiState.categories,
                            recentSuggestions = uiState.allTransactions,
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
                            onLoanModeChange = vm::onFormLoanModeChange,
                            onPersonNameChange = vm::onFormPersonNameChange,
                            onPhoneChange = vm::onFormPhoneChange,
                            onPickContact = vm::onFormPickContact,
                            onLoadContacts = vm::loadContacts,
                            onAutoSmsEnabledChange = vm::onFormAutoSmsEnabledChange,
                            onReminderDaysChange = vm::onFormReminderDaysChange,
                            onAutoSmsTimesChange = vm::onFormAutoSmsTimesChange,
                            onApplySuggestion = vm::applySuggestion,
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

                    composable(AppRoutes.SEARCH) {
                        val vm: GlobalSearchViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        GlobalSearchScreen(
                            state = state,
                            onQueryChange = vm::updateQuery,
                            onScopeChange = vm::selectScope,
                            onOpenAccount = { accId ->
                                if (accId.isBlank()) navController.navigate(AppRoutes.ACCOUNTS)
                                else navController.navigate(AppRoutes.transactionsForAccountRoute(accId))
                            },
                            onEditTransaction = { type, txId ->
                                navController.navigate(AppRoutes.addTransactionRoute(type = type, txId = txId))
                            },
                            onEditLoan = { loanId ->
                                if (loanId.isBlank()) navController.navigate(AppRoutes.FRIENDS)
                                else navController.navigate(AppRoutes.addTransactionRoute(type = "LENT", loanId = loanId))
                            },
                            onOpenMess = { navController.navigate(AppRoutes.MESS) },
                            onOpenCategories = { navController.navigate(AppRoutes.CATEGORIES) },
                            onOpenBudgets = { navigateTopLevel(AppRoutes.BUDGETS) },
                            onOpenGoals = { navController.navigate(AppRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(AppRoutes.RECURRING) },
                            onOpenReminders = { navigateTopLevel(AppRoutes.REMINDERS) },
                            onOpenReports = { navigateTopLevel(AppRoutes.REPORTS) },
                            onOpenHelp = { navigateDetail(AppRoutes.HELP) }
                        )
                    }

                    composable(AppRoutes.HELP) {
                        HelpGuideScreen(
                            onOpenGlobalSearch = { navigateTopLevel(AppRoutes.SEARCH) }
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
                            onOpenHelp = { navigateDetail(AppRoutes.HELP) },
                            onUpdateProfilePhoto = vm::updateProfilePhoto,
                            onRemoveProfilePhoto = vm::removeProfilePhoto,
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
                            onUpdateProfile = vm::updateProfile,
                            onSetDailyExpenseReminder = vm::setDailyExpenseReminder,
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
                            onDismissSmsFallback = vm::dismissSmsFallback,
                            onDismissPostPaymentSmsPrompt = vm::dismissPostPaymentSmsPrompt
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
            title = "Upload Backup File?",
            message = "No existing backup file was found in Phone Storage/MoneyManagerBackUps. Would you like to manually choose a .mmbak backup file or folder to restore?",
            confirmText = "Choose File / Folder",
            dismissText = "Not Now",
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
            description = "Protect your accounts & transactions! Set a password (min 8 chars) to keep a single encrypted MoneyManager_Backup.mmbak file inside Phone Storage/MoneyManagerBackUps.",
            onDismiss = { shellViewModel.dismissAutoBackupSetupPrompt() },
            onConfirm = { pwd, confirm ->
                shellViewModel.enableDownloadsAutoBackup(pwd, confirm)
            }
        )
    }

    if (showHeaderProfileDialog) {
        val user = shellState.activeUser
        var name by remember(user?.displayName) { mutableStateOf(user?.displayName.orEmpty()) }
        var phone by remember { mutableStateOf("") }
        var curPwd by remember { mutableStateOf("") }
        var profileErr by remember { mutableStateOf<String?>(null) }
        var profileSaved by remember { mutableStateOf(false) }

        CompactInteractiveDialog(
            title = "My Profile",
            onDismiss = { showHeaderProfileDialog = false },
            headerGradientColors = AppColors.HeroCardGradient,
            confirmButton = {
                Button(
                    onClick = {
                        profileErr = null
                        shellViewModel.updateProfile(name, phone, curPwd) { res ->
                            res.onSuccess {
                                profileSaved = true
                                showHeaderProfileDialog = false
                            }.onFailure { err ->
                                profileErr = err.message ?: "Could not update profile."
                            }
                        }
                    },
                    enabled = name.isNotBlank() && phone.filter(Char::isDigit).length in 10..15 && curPwd.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Save Profile", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showHeaderProfileDialog = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Close", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserProfileAvatar(
                        displayName = name.ifBlank { user?.displayName.orEmpty() },
                        photoBase64 = shellState.settings.profilePhotoBase64,
                        size = 58.dp,
                        backgroundColor = AppColors.Teal.copy(alpha = 0.14f),
                        contentColor = AppColors.Teal,
                        borderColor = AppColors.Teal,
                        onClick = { headerAvatarPicker.launch("image/*") }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            user?.displayName.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            user?.maskedPhone.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = { headerAvatarPicker.launch("image/*") },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 26.dp)
                            ) {
                                Text(
                                    if (shellState.settings.profilePhotoBase64 != null) "Change Photo" else "Upload Photo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppColors.Teal
                                )
                            }
                            if (shellState.settings.profilePhotoBase64 != null) {
                                TextButton(
                                    onClick = { shellViewModel.removeProfilePhoto() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 26.dp)
                                ) {
                                    Text("Remove", style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Text(
                    "To update name or phone number, enter your mobile number and current password.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }.take(20) },
                    label = { Text("New / Confirm Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = curPwd,
                    onValueChange = { curPwd = it },
                    label = { Text("Current Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!profileErr.isNullOrBlank()) {
                    Text(profileErr.orEmpty(), style = MaterialTheme.typography.labelSmall, color = AppColors.Expense)
                }
                if (profileSaved) {
                    Text("Profile updated!", style = MaterialTheme.typography.labelSmall, color = AppColors.Income)
                }
            }
        }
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
            // Obsidian -> Emerald User Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = AppColors.HeroCardGradient
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserProfileAvatar(
                            displayName = user?.displayName ?: "Money Manager",
                            photoBase64 = shellState.settings.profilePhotoBase64,
                            size = 44.dp,
                            backgroundColor = Color.White,
                            contentColor = AppColors.Teal,
                            borderColor = AppColors.TealLight
                        )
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
                            ThemeMode.SYSTEM -> Icons.Rounded.Contrast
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
private fun PhonePeBottomNavItem(
    label: String,
    icon: ImageVector,
    activeAccent: Color,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val inactiveColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val pillBg = if (selected) {
        lerp(MaterialTheme.colorScheme.surface, activeAccent, if (isDark) 0.24f else 0.13f)
    } else Color.Transparent
    val itemColor = if (selected) (if (isDark) lerp(activeAccent, Color.White, 0.28f) else activeAccent) else inactiveColor
    Column(
        modifier = modifier
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(pillBg)
            .clickable { onClick() }
            .padding(top = 5.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = itemColor,
                modifier = Modifier.size(22.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 6.dp, y = (-3).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(AppColors.Emerald),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = itemColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(itemColor)
            )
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
    val itemShape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = itemShape,
        shadowElevation = if (selected) 5.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (selected) {
                        Brush.horizontalGradient(
                            colors = listOf(AppColors.Teal, AppColors.Indigo)
                        )
                    } else {
                        Brush.horizontalGradient(colors = listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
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
