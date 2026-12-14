package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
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
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val info = IndianBankCatalog.byCode(bankCode)
    val primary = info?.let { Color(it.primaryColor) } ?: Color(fallbackColor)
    val accent = info?.let { Color(it.accentColor) } ?: AppColors.Teal
    val shape = RoundedCornerShape(size * 0.28f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                if (accountType == AccountType.CASH && info == null) {
                    Brush.linearGradient(listOf(AppColors.Income, Color(0xFF0D7A4E)))
                } else {
                    Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.88f)))
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when (bankCode?.lowercase()) {
            "sbi" -> {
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
            "hdfc" -> {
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
            "axis" -> {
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
            "cash" -> {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = "Cash",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f)
                )
            }
            else -> {
                if (accountType == AccountType.CASH) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = "Cash",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.54f)
                    )
                } else {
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
    }
}
