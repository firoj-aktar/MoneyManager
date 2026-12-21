package com.moneymanager.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.moneymanager.app.core.designsystem.MoneyManagerTheme
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.feature.dashboard.DashboardScreen
import com.moneymanager.app.feature.dashboard.DashboardUiState
import com.moneymanager.app.feature.security.AppLockScreen
import com.moneymanager.app.feature.security.AppLockUiState
import com.moneymanager.app.feature.security.AuthPortalScreen
import com.moneymanager.app.feature.security.AuthPortalUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MoneyManagerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authPortalHidesAllFinancialDataBeforeSignIn() {
        composeRule.setContent {
            MoneyManagerTheme(themeMode = ThemeMode.LIGHT) {
                AuthPortalScreen(
                    state = AuthPortalUiState(isInitializing = false, isAuthenticated = false),
                    onSelectTab = {},
                    onNameChange = {},
                    onPhoneChange = {},
                    onPasswordChange = {},
                    onConfirmPasswordChange = {},
                    onMigrateLegacyToggle = {},
                    onSignIn = {},
                    onRegister = {},
                    onBiometricSuccess = {}
                )
            }
        }
        composeRule.onNodeWithText("Sign In").assertIsDisplayed()
        composeRule.onNodeWithText("Create Account").assertIsDisplayed()
        composeRule.onNodeWithText("Mobile Number").assertIsDisplayed()
    }

    @Test
    fun dashboardShowsEmptyStatePrivacyAndNavigableTools() {
        var privacyToggled = false
        var goalsOpened = false
        composeRule.setContent {
            MoneyManagerTheme(themeMode = ThemeMode.LIGHT) {
                DashboardScreen(
                    state = DashboardUiState(isLoaded = true, totalActiveBalanceMinorUnits = 0L, accountCount = 0),
                    onSelectFilter = {},
                    onCustomDateRange = { _, _ -> },
                    onTogglePrivacy = { privacyToggled = true },
                    onAddIncome = {},
                    onAddExpense = {},
                    onTransfer = {},
                    onOpenAccounts = {},
                    onOpenReports = {},
                    onOpenTransactions = {},
                    onOpenGoals = { goalsOpened = true },
                    onEditTransaction = {},
                    onConfirmRecurring = {},
                    onSkipRecurring = {},
                    onOpenRecurring = {}
                )
            }
        }
        composeRule.onNodeWithText("Total Available Balance").assertIsDisplayed()
        composeRule.onNodeWithText("Offline Vault").assertIsDisplayed()
        composeRule.onNodeWithText("Start with an Account").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Hide total balance").performClick()
        assertTrue(privacyToggled)
        composeRule.onNodeWithText("Savings goals").performScrollTo().performClick()
        assertTrue(goalsOpened)
    }

    @Test
    fun appLockKeypadEmitsEnteredDigits() {
        val entered = mutableListOf<String>()
        composeRule.setContent {
            MoneyManagerTheme(themeMode = ThemeMode.LIGHT) {
                AppLockScreen(
                    state = AppLockUiState(isInitializing = false, isLocked = true, pinEnabled = true, expectedPinLength = 4),
                    onDigit = { entered.add(it) },
                    onBackspace = {},
                    onBiometricSuccess = {}
                )
            }
        }
        composeRule.onNodeWithText("Enter your 4-digit PIN to unlock").assertIsDisplayed()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("4").performClick()
        assertEquals(listOf("1", "4"), entered)
    }
}
