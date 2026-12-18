package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.IndianBankCatalog

/**
 * Crisp offline brand-inspired vector emblem badge for Indian banks, wallets, and cash.
 * Avoids downloading or embedding third-party raster trademarks while providing
 * immediately recognizable geometric motifs + monogram codes.
 */
@Composable
fun BankLogoBadge(
    bankCode: String?,
    accountName: String,
    accountType: AccountType,
    fallbackColor: Long = 0xFF142B4A,
    cashIconKey: String = "payments",
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val info = IndianBankCatalog.byCode(bankCode)
    val primary = if (accountType == AccountType.CASH) Color(fallbackColor) else info?.let { Color(it.primaryColor) } ?: Color(fallbackColor)
    val accent = info?.let { Color(it.accentColor) } ?: AppColors.Teal
    val shape = RoundedCornerShape(size * 0.28f)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.85f)))
                )
                .then(
                    if (accountType == AccountType.CREDIT_CARD) {
                        Modifier.border(
                            width = (size.value * 0.045f).coerceIn(1f, 2f).dp,
                            color = Color(0xFF7C3AED),
                            shape = shape
                        )
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                accountType == AccountType.CASH || bankCode?.lowercase() == "cash" -> {
                    val cashIcon = when (cashIconKey) {
                        "currency_rupee" -> Icons.Rounded.CurrencyRupee
                        "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
                        "savings" -> Icons.Rounded.Savings
                        "paid" -> Icons.Rounded.Paid
                        else -> Icons.Rounded.Payments
                    }
                    Icon(
                        imageVector = cashIcon,
                        contentDescription = "Cash",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.56f)
                    )
                }
                bankCode?.lowercase() == "sbi" -> {
                    // Iconic keyhole ring motif inspired by SBI's geometric identity
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(this.size.width / 2f, this.size.height / 2f)
                        val outer = this.size.minDimension * 0.36f
                        val inner = this.size.minDimension * 0.13f
                        drawCircle(color = Color.White, radius = outer, center = c)
                        drawCircle(color = primary, radius = inner, center = Offset(c.x, c.y - inner * 0.25f))
                        drawRect(
                            color = primary,
                            topLeft = Offset(c.x - inner * 0.38f, c.y),
                            size = Size(inner * 0.76f, outer + 2f)
                        )
                    }
                }
                bankCode?.lowercase() == "hdfc" -> {
                    // Clean architectural grid emblem
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pad = this.size.minDimension * 0.20f
                        val side = this.size.minDimension - pad * 2f
                        val gap = side * 0.14f
                        val cell = (side - gap) / 2f
                        drawRect(Color.White, Offset(pad, pad), Size(side, side))
                        drawRect(accent, Offset(pad + cell * 0.35f, pad + cell * 0.35f), Size(side - cell * 0.7f, side - cell * 0.7f))
                        drawRect(primary, Offset(pad + side * 0.31f, pad + side * 0.31f), Size(side * 0.38f, side * 0.38f))
                    }
                }
                bankCode?.lowercase() == "axis" -> {
                    // Clean angular chevron triangle motif
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = this.size.width
                        val h = this.size.height
                        val p = Path().apply {
                            moveTo(w * 0.5f, h * 0.18f)
                            lineTo(w * 0.80f, h * 0.78f)
                            lineTo(w * 0.62f, h * 0.78f)
                            lineTo(w * 0.5f, h * 0.52f)
                            lineTo(w * 0.38f, h * 0.78f)
                            lineTo(w * 0.20f, h * 0.78f)
                            close()
                        }
                        drawPath(p, color = Color.White)
                    }
                }
                else -> {
                    // Subtle accent corner bar + crisp monogram text
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            color = accent,
                            topLeft = Offset(0f, this.size.height * 0.80f),
                            size = Size(this.size.width, this.size.height * 0.20f)
                        )
                    }
                    val label = info?.monogram ?: IndianBankCatalog.fallbackMonogram(accountName)
                    val fontSp = when {
                        label.length <= 2 -> (size.value * 0.34f).sp
                        label.length == 3 -> (size.value * 0.26f).sp
                        else -> (size.value * 0.20f).sp
                    }
                    Text(
                        text = label,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = fontSp,
                        maxLines = 1
                    )
                }
            }
        }
        // Prominent corner card icon so Credit Card accounts are immediately distinguishable from the same bank's Bank account
        if (accountType == AccountType.CREDIT_CARD && size >= 18.dp) {
            val dotSize = (size * 0.42f).coerceIn(10.dp, 20.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(Color(0xFF7C3AED))
                    .border(1.2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = "Credit Card",
                    tint = Color.White,
                    modifier = Modifier.size(dotSize * 0.62f)
                )
            }
        }
    }
}

fun accountTypeAccentColor(type: AccountType): Color = when (type) {
    AccountType.CREDIT_CARD -> Color(0xFF7C3AED) // Vivid Royal Purple
    AccountType.CASH -> AppColors.Income         // Emerald
    AccountType.WALLET -> Color(0xFFEA580C)      // Vibrant Orange
    AccountType.SALARY -> Color(0xFF0284C7)      // Sky Blue
    AccountType.BUSINESS -> Color(0xFFD97706)    // Warm Amber
    AccountType.JOINT -> Color(0xFF4F46E5)       // Indigo
    AccountType.CURRENT -> Color(0xFF334155)     // Slate
    AccountType.FIXED_DEPOSIT -> Color(0xFF059669)
    AccountType.RECURRING_DEPOSIT -> Color(0xFF0891B2)
    AccountType.NRE_NRO -> Color(0xFF2563EB)
    AccountType.BANK -> Color(0xFF1D4ED8)
    AccountType.OTHER -> Color(0xFF64748B)
    AccountType.SAVINGS -> AppColors.Teal
}

/**
 * High-contrast pill distinguishing CREDIT CARD, BANK, SAVINGS, SALARY, WALLET, and CASH
 * — especially when the same bank has both a Bank account and a Credit Card.
 */
@Composable
fun AccountTypeHighlightBadge(
    accountType: AccountType,
    modifier: Modifier = Modifier
) {
    val isCard = accountType == AccountType.CREDIT_CARD
    val isCash = accountType == AccountType.CASH
    val accent = accountTypeAccentColor(accountType)
    val label = when (accountType) {
        AccountType.CREDIT_CARD -> "CREDIT CARD"
        AccountType.BANK -> "BANK"
        AccountType.SAVINGS -> "SAVINGS"
        AccountType.SALARY -> "SALARY"
        AccountType.CURRENT -> "CURRENT"
        AccountType.BUSINESS -> "BUSINESS"
        AccountType.JOINT -> "JOINT"
        AccountType.FIXED_DEPOSIT -> "FD"
        AccountType.RECURRING_DEPOSIT -> "RD"
        AccountType.NRE_NRO -> "NRE/NRO"
        AccountType.WALLET -> "WALLET"
        AccountType.CASH -> "CASH"
        AccountType.OTHER -> "ACCOUNT"
    }
    Surface(
        color = if (isCard) accent else accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isCard) {
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(3.dp))
            } else if (!isCash) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isCard) Color.White else accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Returns a distinct, rich multi-stop card gradient for each bank, wallet, credit card, or cash account
 * so every card in Check Balance and Home looks unmistakable and vibrant.
 */
fun bankCardGradient(account: Account): List<Color> {
    if (account.accountType == AccountType.CASH || account.bankCode?.equals("cash", ignoreCase = true) == true) {
        return listOf(Color(0xFF047857), Color(0xFF065F46), Color(0xFF022C22))
    }
    if (account.accountType == AccountType.CREDIT_CARD) {
        return listOf(Color(0xFF4C1D95), Color(0xFF6D28D9), Color(0xFF1E1B4B))
    }
    return when (account.bankCode?.lowercase()) {
        "axis" -> listOf(Color(0xFF97144D), Color(0xFF6E0E38), Color(0xFF3F0720))
        "sbi" -> listOf(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF0C235A))
        "hdfc" -> listOf(Color(0xFF004C8F), Color(0xFF0F2C59), Color(0xFF8C1D2C))
        "icici" -> listOf(Color(0xFFD9531E), Color(0xFF9A3412), Color(0xFF3B1510))
        "boi" -> listOf(Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFFC2410C))
        "uco" -> listOf(Color(0xFF0369A1), Color(0xFF1D4ED8), Color(0xFFB45309))
        "pnb" -> listOf(Color(0xFFA20A3A), Color(0xFF7A072B), Color(0xFF926800))
        "kotak" -> listOf(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF1E293B))
        "bob", "baroda" -> listOf(Color(0xFFEA580C), Color(0xFFC2410C), Color(0xFF431407))
        "canara" -> listOf(Color(0xFF0284C7), Color(0xFF075985), Color(0xFFCA8A04))
        "union" -> listOf(Color(0xFF0F4C81), Color(0xFF1D4ED8), Color(0xFFB91C1C))
        "indusind" -> listOf(Color(0xFF831843), Color(0xFF500724), Color(0xFF1E1B4B))
        "idfc" -> listOf(Color(0xFF9B1B30), Color(0xFF6B0F1A), Color(0xFF2D0A10))
        "yes" -> listOf(Color(0xFF1E40AF), Color(0xFF004C8F), Color(0xFFBE123C))
        "federal" -> listOf(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFFD97706))
        "slice" -> listOf(Color(0xFF7E22CE), Color(0xFF581C87), Color(0xFF3B0764))
        "paytm" -> listOf(Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFF002E6E))
        "phonepe" -> listOf(Color(0xFF6D28D9), Color(0xFF5F259F), Color(0xFF2E1065))
        "gpay" -> listOf(Color(0xFF1D4ED8), Color(0xFF0D9488), Color(0xFF065F46))
        else -> {
            val base = Color(account.accountColor)
            val darker = Color(
                red = (base.red * 0.45f).coerceIn(0f, 1f),
                green = (base.green * 0.45f).coerceIn(0f, 1f),
                blue = (base.blue * 0.55f).coerceIn(0f, 1f)
            )
            val mid = Color(
                red = (base.red * 0.72f).coerceIn(0f, 1f),
                green = (base.green * 0.72f).coerceIn(0f, 1f),
                blue = (base.blue * 0.78f).coerceIn(0f, 1f)
            )
            listOf(base, mid, darker)
        }
    }
}
