package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneymanager.app.core.model.BudgetAlertLevel
import com.moneymanager.app.core.model.TransactionType
import java.math.BigDecimal

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    val elevation = CardDefaults.cardElevation(
        defaultElevation = 4.dp,
        pressedElevation = 6.dp
    )
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = elevation,
            border = border
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = elevation,
            border = border
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    backgroundColor: Color = tint.copy(alpha = 0.16f)
) {
    val badgeShape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        backgroundColor,
                        tint.copy(alpha = (backgroundColor.alpha * 1.4f).coerceAtMost(1f))
                    )
                )
            )
            .border(0.8.dp, tint.copy(alpha = 0.25f), badgeShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ErrorStateView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    retryLabel: String? = "Retry",
    onRetry: (() -> Unit)? = null
) {
    PremiumCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.errorContainer
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (retryLabel != null && onRetry != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(10.dp)) {
                    Text(retryLabel)
                }
            }
        }
    }
}

@Composable
fun LoadingView(modifier: Modifier = Modifier, label: String = "Decrypting local records...") {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = AppColors.Teal)
        Spacer(Modifier.height(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Sleek modal popup with compact header & footer heights and an interactive
 * Deep Navy → Teal tinted header strip that works in both Light and Dark themes.
 */
@Composable
fun CompactInteractiveDialog(
    title: String,
    onDismiss: () -> Unit,
    leadingContent: (@Composable () -> Unit)? = null,
    headerGradientColors: List<Color> = listOf(AppColors.DeepNavy, Color(0xFF165B6B)),
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Compact interactive gradient header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(headerGradientColors))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingContent != null) {
                        leadingContent()
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Tinted interactive body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    content()
                }

                // Compact footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                        Spacer(Modifier.width(6.dp))
                    }
                    confirmButton()
                }
            }
        }
    }
}

/**
 * High-visibility, tactile radio indicator visible in both Light and Dark themes.
 * Uses a thick 2.5.dp outer ring and solid glowing center dot.
 */
@Composable
fun HighVisibilityRadioDot(
    selected: Boolean,
    accent: Color = AppColors.Teal,
    modifier: Modifier = Modifier
) {
    val ringColor = if (selected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val fillBg = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(fillBg)
            .border(width = if (selected) 2.5.dp else 2.dp, color = ringColor, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

/**
 * Interactive radio chip card with high-contrast dot, tinted fill, and colored border when selected.
 */
@Composable
fun InteractiveRadioOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = AppColors.Teal,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (selected) accent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
    val borderColor = if (selected) accent else MaterialTheme.colorScheme.outline
    Surface(
        onClick = onClick,
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HighVisibilityRadioDot(selected = selected, accent = accent)
            if (leadingContent != null) {
                Spacer(Modifier.width(8.dp))
                leadingContent()
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    CompactInteractiveDialog(
        title = title,
        onDismiss = onDismiss,
        headerGradientColors = if (isDestructive) {
            listOf(Color(0xFF991B1B), AppColors.Expense)
        } else {
            listOf(AppColors.DeepNavy, Color(0xFF165B6B))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) AppColors.Expense else AppColors.Teal
                )
            ) {
                Text(confirmText, style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text(dismissText, style = MaterialTheme.typography.labelMedium)
            }
        }
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BudgetProgressBar(
    utilizationPercent: BigDecimal,
    alertLevel: BudgetAlertLevel,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val fraction = (utilizationPercent.toFloat() / 100f).coerceIn(0f, 1f)
    val barColor = when (alertLevel) {
        BudgetAlertLevel.NORMAL -> AppColors.Teal
        BudgetAlertLevel.WARNING_75 -> AppColors.Warning
        BudgetAlertLevel.ALERT_90 -> Color(0xFFF97316)
        BudgetAlertLevel.EXCEEDED -> AppColors.Expense
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(barColor)
        )
    }
}

fun transactionTypeColor(type: TransactionType): Color = when (type) {
    TransactionType.INCOME -> AppColors.Income
    TransactionType.EXPENSE -> AppColors.Expense
    TransactionType.TRANSFER -> AppColors.Transfer
}

data class DonutSlice(
    val label: String,
    val value: Long,
    val color: Color,
    val percentageLabel: String
)

@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 156.dp,
    strokeWidth: Dp = 22.dp
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(diameter)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            if (slices.isEmpty() || slices.all { it.value <= 0L }) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            } else {
                var startAngle = -90f
                val gap = if (slices.size > 1) 2.5f else 0f
                for (slice in slices) {
                    if (slice.value <= 0L) continue
                    val sweep = (slice.value.toFloat() / total.toFloat()) * 360f
                    val drawSweep = (sweep - gap).coerceAtLeast(1f)
                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = centerValue,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Clean, interactive calculator-style numeric keypad for exact monetary amount entry.
 * Supports +, −, ×, ÷, =, 00, C, backspace, and decimal entry.
 */
@Composable
fun NumericAmountKeypad(
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onOperator: (String) -> Unit = {},
    onEquals: () -> Unit = {},
    accentColor: Color = AppColors.Teal,
    modifier: Modifier = Modifier
) {
    val keyHeight = 46.dp
    val gap = 7.dp
    val opBg = AppColors.Indigo.copy(alpha = 0.14f)
    val opText = AppColors.Indigo
    val numBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val numText = MaterialTheme.colorScheme.onSurface

    @Composable
    fun KeyTile(
        label: String,
        bg: Color,
        fg: Color,
        height: androidx.compose.ui.unit.Dp = keyHeight,
        fontSize: androidx.compose.ui.unit.TextUnit = 19.sp,
        isBackspace: Boolean = false,
        onClick: () -> Unit,
        tileModifier: Modifier = Modifier
    ) {
        Surface(
            modifier = tileModifier
                .height(height)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onClick() },
            color = bg,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 1.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isBackspace) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Delete",
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = label,
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Row 1: C  ÷  ×  ⌫
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            KeyTile("C", AppColors.Expense.copy(alpha = 0.14f), AppColors.Expense, fontSize = 18.sp, onClick = onClear, tileModifier = Modifier.weight(1f))
            KeyTile("÷", opBg, opText, fontSize = 22.sp, onClick = { onOperator("÷") }, tileModifier = Modifier.weight(1f))
            KeyTile("×", opBg, opText, fontSize = 22.sp, onClick = { onOperator("×") }, tileModifier = Modifier.weight(1f))
            KeyTile("", AppColors.Warning.copy(alpha = 0.16f), AppColors.Warning, isBackspace = true, onClick = onBackspace, tileModifier = Modifier.weight(1f))
        }
        // Row 2: 7  8  9  −
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            KeyTile("7", numBg, numText, onClick = { onDigit("7") }, tileModifier = Modifier.weight(1f))
            KeyTile("8", numBg, numText, onClick = { onDigit("8") }, tileModifier = Modifier.weight(1f))
            KeyTile("9", numBg, numText, onClick = { onDigit("9") }, tileModifier = Modifier.weight(1f))
            KeyTile("−", opBg, opText, fontSize = 22.sp, onClick = { onOperator("−") }, tileModifier = Modifier.weight(1f))
        }
        // Row 3: 4  5  6  +
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            KeyTile("4", numBg, numText, onClick = { onDigit("4") }, tileModifier = Modifier.weight(1f))
            KeyTile("5", numBg, numText, onClick = { onDigit("5") }, tileModifier = Modifier.weight(1f))
            KeyTile("6", numBg, numText, onClick = { onDigit("6") }, tileModifier = Modifier.weight(1f))
            KeyTile("+", opBg, opText, fontSize = 22.sp, onClick = { onOperator("+") }, tileModifier = Modifier.weight(1f))
        }
        // Rows 4-5: (1 2 3 / 00 0 .) + tall (=)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(3f),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    KeyTile("1", numBg, numText, onClick = { onDigit("1") }, tileModifier = Modifier.weight(1f))
                    KeyTile("2", numBg, numText, onClick = { onDigit("2") }, tileModifier = Modifier.weight(1f))
                    KeyTile("3", numBg, numText, onClick = { onDigit("3") }, tileModifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    KeyTile("00", numBg, numText, fontSize = 17.sp, onClick = { onDigit("00") }, tileModifier = Modifier.weight(1f))
                    KeyTile("0", numBg, numText, onClick = { onDigit("0") }, tileModifier = Modifier.weight(1f))
                    KeyTile(".", numBg, numText, fontSize = 22.sp, onClick = onDecimal, tileModifier = Modifier.weight(1f))
                }
            }
            KeyTile(
                label = "=",
                bg = accentColor,
                fg = Color.White,
                height = keyHeight * 2 + gap,
                fontSize = 26.sp,
                onClick = onEquals,
                tileModifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * High-contrast Switch colors so unchecked toggles remain unmistakably visible
 * in BOTH Light and Dark themes.
 */
@Composable
fun highVisibilitySwitchColors(
    checkedTrackColor: Color = AppColors.Teal
): SwitchColors {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = checkedTrackColor,
        checkedBorderColor = checkedTrackColor,
        uncheckedThumbColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155),
        uncheckedTrackColor = if (isDark) Color(0xFF475569).copy(alpha = 0.7f) else Color(0xFFCBD5E1),
        uncheckedBorderColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    )
}

/**
 * Responsive row-column selector grid that automatically calculates column count
 * from the available phone width, initially shows [initialRows] rows, and expands
 * smoothly to reveal remaining items on tapping "Show More".
 */
@Composable
fun <T> ResponsiveExpandableGrid(
    items: List<T>,
    minItemWidth: Dp,
    initialRows: Int = 2,
    minColumns: Int = 2,
    maxColumns: Int = 5,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    accentColor: Color = AppColors.Teal,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit
) {
    if (items.isEmpty()) return
    var expanded by remember(items.size, initialRows) { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cols = ((maxWidth.value + horizontalSpacing.value) / (minItemWidth.value + horizontalSpacing.value))
            .toInt()
            .coerceIn(minColumns, maxColumns)
        val initialLimit = (cols * initialRows).coerceAtLeast(cols)
        val visibleItems = if (expanded || items.size <= initialLimit) items else items.take(initialLimit)
        val hiddenCount = (items.size - initialLimit).coerceAtLeast(0)
        val rows = visibleItems.chunked(cols)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(horizontalSpacing)
                ) {
                    rowItems.forEach { item ->
                        Box(modifier = Modifier.weight(1f)) {
                            itemContent(item)
                        }
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            if (hiddenCount > 0) {
                Surface(
                    onClick = { expanded = !expanded },
                    color = accentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (expanded) "Show Less" else "Show More (+$hiddenCount)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
