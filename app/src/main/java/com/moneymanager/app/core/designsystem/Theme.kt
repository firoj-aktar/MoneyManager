package com.moneymanager.app.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.moneymanager.app.core.model.AppLanguage
import com.moneymanager.app.core.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = AppColors.DeepNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F4),
    onPrimaryContainer = AppColors.DeepNavyDark,
    secondary = AppColors.Teal,
    onSecondary = Color.White,
    secondaryContainer = AppColors.TealContainer,
    onSecondaryContainer = Color(0xFF0A4D4B),
    tertiary = AppColors.Savings,
    onTertiary = Color.White,
    tertiaryContainer = AppColors.SavingsSoft,
    onTertiaryContainer = Color(0xFF1A438A),
    background = AppColors.LightBackground,
    onBackground = AppColors.LightTextPrimary,
    surface = AppColors.LightSurface,
    onSurface = AppColors.LightTextPrimary,
    surfaceVariant = AppColors.LightSurfaceVariant,
    onSurfaceVariant = AppColors.LightTextSecondary,
    outline = AppColors.LightOutline,
    error = AppColors.Expense,
    onError = Color.White,
    errorContainer = AppColors.ExpenseSoft,
    onErrorContainer = Color(0xFF8C2424)
)

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.TealLight,
    onPrimary = AppColors.DeepNavyDark,
    primaryContainer = AppColors.DeepNavyLight,
    onPrimaryContainer = Color.White,
    secondary = AppColors.Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF103F3D),
    onSecondaryContainer = Color(0xFF9DF2EE),
    tertiary = AppColors.Savings,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF18315A),
    onTertiaryContainer = Color(0xFFBFD7FF),
    background = AppColors.DarkBackground,
    onBackground = AppColors.DarkTextPrimary,
    surface = AppColors.DarkSurface,
    onSurface = AppColors.DarkTextPrimary,
    surfaceVariant = AppColors.DarkSurfaceVariant,
    onSurfaceVariant = AppColors.DarkTextSecondary,
    outline = AppColors.DarkOutline,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3E0A0A),
    errorContainer = Color(0xFF4F1A1A),
    onErrorContainer = Color(0xFFFFD6D6)
)

@Composable
fun MoneyManagerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = if (darkTheme) Color(0xFF0B1C33).toArgb() else Color(0xFF0E2949).toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(language)) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MoneyTypography,
            content = content
        )
    }
}
