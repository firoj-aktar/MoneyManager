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
        0xFF16A36A,
        0xFF16A6A1,
        0xFF3F7FE8,
        0xFF142B4A,
        0xFFE05252,
        0xFFE9A23B,
        0xFF8B5CF6,
        0xFFEC4899,
        0xFF0EA5E9,
        0xFF10B981,
        0xFFF97316,
        0xFF64748B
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
            Triple("inc_salary", "Salary", "work" to 0xFF16A36A),
            Triple("inc_business", "Business", "business_center" to 0xFF142B4A),
            Triple("inc_freelance", "Freelance", "laptop" to 0xFF16A6A1),
            Triple("inc_investment", "Investment", "trending_up" to 0xFF3F7FE8),
            Triple("inc_interest", "Interest", "percent" to 0xFF0EA5E9),
            Triple("inc_gift", "Gift", "card_giftcard" to 0xFF8B5CF6),
            Triple("inc_other", "Other Income", "category" to 0xFF64748B)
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
            Triple("exp_food", "Food", "restaurant" to 0xFFE05252),
            Triple("exp_groceries", "Groceries", "shopping_cart" to 0xFF16A36A),
            Triple("exp_shopping", "Shopping", "shopping_bag" to 0xFFEC4899),
            Triple("exp_transport", "Transport", "directions_car" to 0xFF3F7FE8),
            Triple("exp_fuel", "Fuel", "local_gas_station" to 0xFFF97316),
            Triple("exp_rent", "Rent", "home" to 0xFF142B4A),
            Triple("exp_electricity", "Electricity", "bolt" to 0xFFE9A23B),
            Triple("exp_water", "Water", "water_drop" to 0xFF0EA5E9),
            Triple("exp_internet", "Internet", "wifi" to 0xFF16A6A1),
            Triple("exp_mobile", "Mobile Recharge", "smartphone" to 0xFF8B5CF6),
            Triple("exp_healthcare", "Healthcare", "medical_services" to 0xFFE05252),
            Triple("exp_education", "Education", "school" to 0xFF3F7FE8),
            Triple("exp_entertainment", "Entertainment", "movie" to 0xFFEC4899),
            Triple("exp_travel", "Travel", "flight" to 0xFF16A6A1),
            Triple("exp_emi", "EMI", "receipt_long" to 0xFF142B4A),
            Triple("exp_insurance", "Insurance", "security" to 0xFF0EA5E9),
            Triple("exp_personal_care", "Personal Care", "spa" to 0xFF8B5CF6),
            Triple("exp_family", "Family", "groups" to 0xFFE9A23B),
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
