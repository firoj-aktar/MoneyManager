package com.moneymanager.app.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.moneymanager.app.core.model.AccountType

object AppIcons {
    fun byKey(key: String?): ImageVector = when (key) {
        "account_balance" -> Icons.Rounded.AccountBalance
        "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
        "payments" -> Icons.Rounded.Payments
        "credit_card" -> Icons.Rounded.CreditCard
        "currency_rupee" -> Icons.Rounded.CurrencyRupee
        "savings" -> Icons.Rounded.Savings
        "restaurant" -> Icons.Rounded.Restaurant
        "shopping_cart" -> Icons.Rounded.ShoppingCart
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "directions_car" -> Icons.Rounded.DirectionsCar
        "directions_bike" -> Icons.AutoMirrored.Rounded.DirectionsBike
        "local_gas_station" -> Icons.Rounded.LocalGasStation
        "home" -> Icons.Rounded.Home
        "bolt" -> Icons.Rounded.Bolt
        "water_drop" -> Icons.Rounded.WaterDrop
        "wifi" -> Icons.Rounded.Wifi
        "smartphone" -> Icons.Rounded.Smartphone
        "phone_android" -> Icons.Rounded.PhoneAndroid
        "medical_services" -> Icons.Rounded.MedicalServices
        "school" -> Icons.Rounded.School
        "movie" -> Icons.Rounded.Movie
        "flight" -> Icons.Rounded.Flight
        "receipt_long" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "security" -> Icons.Rounded.Security
        "spa" -> Icons.Rounded.Spa
        "groups" -> Icons.Rounded.Groups
        "work" -> Icons.Rounded.Work
        "business_center" -> Icons.Rounded.BusinessCenter
        "laptop" -> Icons.Rounded.Laptop
        "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
        "percent" -> Icons.Rounded.Percent
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "favorite" -> Icons.Rounded.Favorite
        "transfer" -> Icons.Rounded.SwapHoriz
        else -> Icons.Rounded.Category
    }

    fun defaultIconForAccountType(type: AccountType): String = when (type) {
        AccountType.CASH -> "payments"
        AccountType.BANK -> "account_balance"
        AccountType.SALARY -> "work"
        AccountType.SAVINGS -> "savings"
        AccountType.CURRENT -> "account_balance"
        AccountType.BUSINESS -> "business_center"
        AccountType.JOINT -> "groups"
        AccountType.FIXED_DEPOSIT -> "trending_up"
        AccountType.RECURRING_DEPOSIT -> "savings"
        AccountType.NRE_NRO -> "account_balance"
        AccountType.CREDIT_CARD -> "credit_card"
        AccountType.WALLET -> "account_balance_wallet"
        AccountType.OTHER -> "credit_card"
    }
}
