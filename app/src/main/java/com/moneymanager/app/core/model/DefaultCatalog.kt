package com.moneymanager.app.core.model

import com.moneymanager.app.core.common.DateTimeUtils

/**
 * Default structural categories only (no fake accounts or demo transactions).
 */
object DefaultCatalog {

    val accountColors: List<Long> = listOf(
        0xFF142B4A, // Deep Navy
        0xFF16A6A1, // Teal
        0xFF3F7FE8, // Savings Blue
        0xFF16A36A, // Emerald
        0xFF7B5EA7, // Slate Purple
        0xFFE9A23B, // Amber
        0xFFE05252, // Coral Red
        0xFF475569  // Cool Slate
    )

    val categoryColors: List<Long> = listOf(
        0xFFEF4444, // Vivid Red
        0xFFE11D48, // Crimson Rose
        0xFFF43F5E, // Coral Pink
        0xFFEC4899, // Hot Pink
        0xFFD946EF, // Fuchsia Magenta
        0xFFA855F7, // Bright Purple
        0xFF9333EA, // Royal Violet
        0xFF7C3AED, // Deep Violet
        0xFF6366F1, // Vibrant Indigo
        0xFF4F46E5, // Electric Indigo
        0xFF2563EB, // Cobalt Blue
        0xFF1D4ED8, // Sapphire Blue
        0xFF3B82F6, // Bright Blue
        0xFF0284C7, // Ocean Blue
        0xFF0EA5E9, // Sky Blue
        0xFF0891B2, // Deep Cyan
        0xFF06B6D4, // Turquoise Cyan
        0xFF14B8A6, // Bright Teal
        0xFF10B981, // Mint Emerald
        0xFF059669, // Rich Emerald
        0xFF16A34A, // Fresh Green
        0xFF65A30D, // Lime Leaf
        0xFFEAB308, // Sunny Gold
        0xFFF59E0B, // Warm Amber
        0xFFF97316, // Bright Orange
        0xFFEA580C, // Sunset Orange
        0xFFB45309, // Bronze Amber
        0xFF475569  // Cool Slate
    )

    val defaultCategoryColorMap: Map<String, Long> = mapOf(
        // Income (7 distinct colors)
        "inc_salary" to 0xFF059669,
        "inc_business" to 0xFF1D4ED8,
        "inc_freelance" to 0xFF0891B2,
        "inc_investment" to 0xFF4F46E5,
        "inc_interest" to 0xFF0EA5E9,
        "inc_gift" to 0xFF9333EA,
        "inc_other" to 0xFF475569,
        // Expense (19 distinct colors)
        "exp_food" to 0xFFEF4444,
        "exp_groceries" to 0xFF16A34A,
        "exp_shopping" to 0xFFEC4899,
        "exp_transport" to 0xFF2563EB,
        "exp_fuel" to 0xFFEA580C,
        "exp_rent" to 0xFF7C3AED,
        "exp_electricity" to 0xFFEAB308,
        "exp_water" to 0xFF06B6D4,
        "exp_internet" to 0xFF14B8A6,
        "exp_mobile" to 0xFFA855F7,
        "exp_healthcare" to 0xFFE11D48,
        "exp_education" to 0xFF3B82F6,
        "exp_entertainment" to 0xFFD946EF,
        "exp_travel" to 0xFF0284C7,
        "exp_emi" to 0xFFB45309,
        "exp_insurance" to 0xFF6366F1,
        "exp_personal_care" to 0xFFF43F5E,
        "exp_family" to 0xFFF97316,
        "exp_other" to 0xFF64748B
    )

    val accountIcons: List<String> = listOf(
        "account_balance",
        "payments",
        "savings",
        "account_balance_wallet",
        "credit_card",
        "currency_rupee"
    )

    val categoryIcons: List<String> = listOf(
        "restaurant", "shopping_cart", "shopping_bag", "directions_car",
        "local_gas_station", "home", "bolt", "water_drop", "wifi",
        "smartphone", "medical_services", "school", "movie", "flight",
        "receipt_long", "security", "spa", "groups", "category",
        "work", "business_center", "laptop", "trending_up", "percent",
        "card_giftcard", "account_balance", "savings", "directions_bike",
        "phone_android", "favorite"
    )

    fun defaultCategories(nowIso: String = DateTimeUtils.nowUtcIso()): List<Category> {
        val income = listOf(
            Triple("inc_salary", "Salary", "work" to 0xFF059669),
            Triple("inc_business", "Business", "business_center" to 0xFF1D4ED8),
            Triple("inc_freelance", "Freelance", "laptop" to 0xFF0891B2),
            Triple("inc_investment", "Investment", "trending_up" to 0xFF4F46E5),
            Triple("inc_interest", "Interest", "percent" to 0xFF0EA5E9),
            Triple("inc_gift", "Gift", "card_giftcard" to 0xFF9333EA),
            Triple("inc_other", "Other Income", "category" to 0xFF475569)
        ).map { (id, name, iconColor) ->
            Category(
                categoryId = id,
                name = name,
                type = TransactionType.INCOME,
                icon = iconColor.first,
                color = iconColor.second,
                isDefault = true,
                createdAt = nowIso,
                updatedAt = nowIso
            )
        }

        val expenses = listOf(
            Triple("exp_food", "Food", "restaurant" to 0xFFEF4444),
            Triple("exp_groceries", "Groceries", "shopping_cart" to 0xFF16A34A),
            Triple("exp_shopping", "Shopping", "shopping_bag" to 0xFFEC4899),
            Triple("exp_transport", "Transport", "directions_car" to 0xFF2563EB),
            Triple("exp_fuel", "Fuel", "local_gas_station" to 0xFFEA580C),
            Triple("exp_rent", "Rent", "home" to 0xFF7C3AED),
            Triple("exp_electricity", "Electricity", "bolt" to 0xFFEAB308),
            Triple("exp_water", "Water", "water_drop" to 0xFF06B6D4),
            Triple("exp_internet", "Internet", "wifi" to 0xFF14B8A6),
            Triple("exp_mobile", "Mobile Recharge", "smartphone" to 0xFFA855F7),
            Triple("exp_healthcare", "Healthcare", "medical_services" to 0xFFE11D48),
            Triple("exp_education", "Education", "school" to 0xFF3B82F6),
            Triple("exp_entertainment", "Entertainment", "movie" to 0xFFD946EF),
            Triple("exp_travel", "Travel", "flight" to 0xFF0284C7),
            Triple("exp_emi", "EMI", "receipt_long" to 0xFFB45309),
            Triple("exp_insurance", "Insurance", "security" to 0xFF6366F1),
            Triple("exp_personal_care", "Personal Care", "spa" to 0xFFF43F5E),
            Triple("exp_family", "Family", "groups" to 0xFFF97316),
            Triple("exp_other", "Other Expenses", "category" to 0xFF64748B)
        ).map { (id, name, iconColor) ->
            Category(
                categoryId = id,
                name = name,
                type = TransactionType.EXPENSE,
                icon = iconColor.first,
                color = iconColor.second,
                isDefault = true,
                createdAt = nowIso,
                updatedAt = nowIso
            )
        }

        return income + expenses
    }
}
