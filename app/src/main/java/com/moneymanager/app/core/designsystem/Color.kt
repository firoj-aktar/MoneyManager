package com.moneymanager.app.core.designsystem

import androidx.compose.ui.graphics.Color

object AppColors {
    // Primary Brand Colors — Vibrant Deep Navy → Royal Blue → Teal
    val DeepNavy = Color(0xFF102A4C)
    val DeepNavyLight = Color(0xFF1E4976)
    val DeepNavyDark = Color(0xFF091B33)
    val Teal = Color(0xFF0FA9A3)
    val TealLight = Color(0xFF2DD4CF)
    val TealContainer = Color(0xFFDCF7F5)
    val Indigo = Color(0xFF4F46E5)
    val IndigoSoft = Color(0xFFEEF2FF)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFF43F5E)
    val HeaderGradient = listOf(Color(0xFF0E2949), Color(0xFF164A6E), Color(0xFF0F8C8F))
    val DarkHeaderGradient = listOf(Color(0xFF0B1C33), Color(0xFF123554), Color(0xFF0D646B))

    // Light Theme Surfaces (soft sky-tinted canvas so shadowed white cards pop!)
    val LightBackground = Color(0xFFEEF2F8)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFE7EDF6)
    val LightOutline = Color(0xFFD2DCEB)
    val LightTextPrimary = Color(0xFF0F172A)
    val LightTextSecondary = Color(0xFF4E5D78)

    // Dark Theme Surfaces (deep slate-navy with crisp readable text)
    val DarkBackground = Color(0xFF091220)
    val DarkSurface = Color(0xFF122136)
    val DarkSurfaceVariant = Color(0xFF1B2E4B)
    val DarkOutline = Color(0xFF2B4263)
    val DarkTextPrimary = Color(0xFFF1F5F9)
    val DarkTextSecondary = Color(0xFF9FB2CC)

    // Semantic Financial Colors
    val Income = Color(0xFF10A865)
    val IncomeSoft = Color(0xFFE2F8EE)
    val Expense = Color(0xFFE5484D)
    val ExpenseSoft = Color(0xFFFDE8E9)
    val Savings = Color(0xFF3B82F6)
    val SavingsSoft = Color(0xFFE8F1FE)
    val Warning = Color(0xFFF59E0B)
    val WarningSoft = Color(0xFFFEF4DC)
    val Transfer = Color(0xFF6366F1)
}
