package com.moneymanager.app.feature.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD(AppRoutes.DASHBOARD, "Dashboard", Icons.Rounded.Dashboard),
    TRANSACTIONS(AppRoutes.TRANSACTIONS, "Transactions", Icons.AutoMirrored.Rounded.ReceiptLong),
    BUDGETS(AppRoutes.BUDGETS, "Budgets", Icons.Rounded.PieChart),
    REPORTS(AppRoutes.REPORTS, "Reports", Icons.Rounded.Analytics),
    SETTINGS(AppRoutes.SETTINGS, "Settings", Icons.Rounded.Settings)
}

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val TRANSACTIONS_BY_ACCOUNT = "transactions?accountId={accountId}"
    const val ADD_TRANSACTION = "add_transaction?type={type}&txId={txId}&accountId={accountId}&loanId={loanId}"
    const val BUDGETS = "budgets"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val ACCOUNTS = "accounts"
    const val FRIENDS = "friends"
    const val MESS = "mess"
    const val CATEGORIES = "categories"
    const val GOALS = "goals"
    const val RECURRING = "recurring"
    const val REMINDERS = "reminders"
    const val BACKUP = "backup"
    const val PIN_SETUP = "pin_setup"
    const val SEARCH = "search"
    const val HELP = "help"

    fun addTransactionRoute(
        type: String = "EXPENSE",
        txId: String = "",
        accountId: String = "",
        loanId: String = ""
    ): String = "add_transaction?type=$type&txId=$txId&accountId=$accountId&loanId=$loanId"

    fun transactionsForAccountRoute(accountId: String): String =
        "transactions?accountId=$accountId"
}
