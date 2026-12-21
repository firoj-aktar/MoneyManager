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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.model.BudgetAlertLevel
import com.moneymanager.app.core.model.CashDenominationKind
import com.moneymanager.app.core.model.PaymentMethod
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
    val isDark = containerColor.luminance() < 0.5f
    val shape = RoundedCornerShape(16.dp)
    val border = BorderStroke(
        width = 1.dp,
        color = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
        else AppColors.LightOutline
    )
    val elevation = CardDefaults.cardElevation(
        defaultElevation = if (isDark) 0.dp else 1.dp,
        pressedElevation = if (isDark) 1.dp else 2.dp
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
    backgroundColor: Color = tint.copy(alpha = 0.14f)
) {
    val badgeShape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .background(backgroundColor)
            .border(1.dp, tint.copy(alpha = 0.22f), badgeShape),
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
    headerGradientColors: List<Color> = AppColors.HeaderGradient,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val bodyMaxHeight = (maxHeight - 168.dp).coerceAtLeast(80.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 14.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(headerGradientColors))
                            .padding(top = 8.dp, bottom = 12.dp, start = 18.dp, end = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (leadingContent != null) {
                                leadingContent()
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = bodyMaxHeight)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        content()
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dismissButton != null) {
                            dismissButton()
                            Spacer(Modifier.width(8.dp))
                        }
                        confirmButton()
                    }
                }
            }
        }
    }
}

/**
 * High-visibility, tactile radio indicator visible in both Light and Dark themes.
 * Uses a thick outer ring and solid center dot. When [onSelectedSurface] is true
 * (inside a solid colored pill), renders in crisp high-contrast white.
 */
@Composable
fun HighVisibilityRadioDot(
    selected: Boolean,
    accent: Color = AppColors.Teal,
    onSelectedSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringColor = when {
        selected && onSelectedSurface -> Color.White
        selected -> accent
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    }
    val fillBg = when {
        selected && onSelectedSurface -> Color.White.copy(alpha = 0.20f)
        selected -> accent.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surface
    }
    val dotColor = if (selected && onSelectedSurface) Color.White else accent
    Box(
        modifier = modifier
            .size(21.dp)
            .clip(CircleShape)
            .background(fillBg)
            .border(width = if (selected) 2.2.dp else 1.8.dp, color = ringColor, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

/**
 * Interactive radio chip card with high-contrast dot and opaque solid gradient when selected
 * (zero translucent shadow bleed artifacts).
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
    val shape = RoundedCornerShape(13.dp)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val unselectedBg = lerp(MaterialTheme.colorScheme.surface, accent, if (isDark) 0.12f else 0.06f)
    val unselectedBorder = lerp(MaterialTheme.colorScheme.outline, accent, if (isDark) 0.55f else 0.42f)
    val darkerAccent = Color(
        red = (accent.red * 0.72f).coerceIn(0f, 1f),
        green = (accent.green * 0.72f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.88f).coerceIn(0f, 1f)
    )
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) accent else unselectedBg,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.1.dp,
            color = if (selected) (if (isDark) Color.White.copy(alpha = 0.78f) else darkerAccent) else unselectedBorder
        ),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (selected) {
                        Modifier.background(Brush.horizontalGradient(listOf(accent, darkerAccent)))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HighVisibilityRadioDot(
                selected = selected,
                accent = accent,
                onSelectedSurface = selected
            )
            if (leadingContent != null) {
                Spacer(Modifier.width(7.dp))
                leadingContent()
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dynamic content-width bordered option chip for multi-color selection groups.
 * Border hugs the exact icon/logo + label width (e.g., "Cash" stays compact while "Debit Card" is wider).
 * Selected chips pop with a rich gradient fill, luminous border, elevation, and check indicator.
 */
@Composable
fun ColorfulBorderOptionChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    showCheckWhenSelected: Boolean = true
) {
    val shape = RoundedCornerShape(13.dp)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val unselectedBg = lerp(MaterialTheme.colorScheme.surface, accent, if (isDark) 0.14f else 0.08f)
    val unselectedBorder = if (isDark) accent.copy(alpha = 0.58f) else accent.copy(alpha = 0.45f)
    val selectedBorder = if (isDark) Color.White.copy(alpha = 0.80f) else accent
    val darkerAccent = Color(
        red = (accent.red * 0.72f).coerceIn(0f, 1f),
        green = (accent.green * 0.72f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.88f).coerceIn(0f, 1f)
    )
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) accent else unselectedBg,
        border = BorderStroke(if (selected) 2.dp else 1.2.dp, if (selected) selectedBorder else unselectedBorder),
        shadowElevation = if (selected) 6.dp else 0.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (selected) {
                        Modifier.background(Brush.horizontalGradient(listOf(accent, darkerAccent)))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else if (isDark) Color(0xFFF1F5F9) else accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (selected && showCheckWhenSelected) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

fun paymentMethodAccentColor(method: PaymentMethod): Color = when (method) {
    PaymentMethod.CASH -> Color(0xFF16A36A)
    PaymentMethod.UPI -> Color(0xFF4F46E5)
    PaymentMethod.DEBIT_CARD -> Color(0xFF0284C7)
    PaymentMethod.CREDIT_CARD -> Color(0xFF7C3AED)
    PaymentMethod.BANK_TRANSFER -> Color(0xFF0F766E)
    PaymentMethod.OTHER -> Color(0xFFD97706)
}

fun paymentMethodIcon(method: PaymentMethod): ImageVector = when (method) {
    PaymentMethod.CASH -> Icons.Rounded.Payments
    PaymentMethod.UPI -> Icons.Rounded.QrCode2
    PaymentMethod.DEBIT_CARD -> Icons.Rounded.CreditCard
    PaymentMethod.CREDIT_CARD -> Icons.Rounded.CreditScore
    PaymentMethod.BANK_TRANSFER -> Icons.Rounded.AccountBalance
    PaymentMethod.OTHER -> Icons.Rounded.MoreHoriz
}

fun groupTypeAccentColor(preset: String): Color = when (preset.trim().lowercase()) {
    "school" -> Color(0xFF2563EB)
    "mess" -> Color(0xFFEA580C)
    "tuition" -> Color(0xFF7C3AED)
    "hostel" -> Color(0xFF0D9488)
    "society" -> Color(0xFF16A36A)
    "gym" -> Color(0xFFE11D48)
    "office" -> Color(0xFF0284C7)
    "club" -> Color(0xFFD97706)
    else -> Color(0xFF4F46E5)
}

/**
 * Dynamic-width wrapping chip layout using FlowRow.
 * Each item strictly hugs its own icon + label width instead of stretching to equal columns,
 * and shows a "Show More (+N)" / "Show Less" toggle when [items.size] exceeds [initialVisibleCount].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> DynamicWrapExpandableChips(
    items: List<T>,
    initialVisibleCount: Int = items.size,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    accentColor: Color = AppColors.Teal,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit
) {
    if (items.isEmpty()) return
    var expanded by remember(items.size, initialVisibleCount) { mutableStateOf(false) }
    val limit = initialVisibleCount.coerceAtLeast(1)
    val visibleItems = if (expanded || items.size <= limit) items else items.take(limit)
    val hiddenCount = (items.size - limit).coerceAtLeast(0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing)
        ) {
            visibleItems.forEach { item ->
                itemContent(item)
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
            listOf(Color(0xFF7F1D1D), AppColors.Expense)
        } else {
            AppColors.HeaderGradient
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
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
                modifier = Modifier.heightIn(min = 36.dp)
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
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.26f)),
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BudgetProgressBar(
    utilizationPercent: BigDecimal,
    alertLevel: BudgetAlertLevel,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp
) {
    val fraction = (utilizationPercent.toFloat() / 100f).coerceIn(0f, 1f)
    val barColors = when (alertLevel) {
        BudgetAlertLevel.NORMAL -> listOf(AppColors.Teal, AppColors.TealLight)
        BudgetAlertLevel.WARNING_75 -> listOf(Color(0xFFD97706), AppColors.Warning)
        BudgetAlertLevel.ALERT_90 -> listOf(Color(0xFFEA580C), Color(0xFFFB923C))
        BudgetAlertLevel.EXCEEDED -> listOf(Color(0xFFDC2626), Color(0xFFF87171))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(height)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(barColors))
            )
        }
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
                val gap = if (slices.size > 1) 5.5f else 0f
                for (slice in slices) {
                    if (slice.value <= 0L) continue
                    val sweep = (slice.value.toFloat() / total.toFloat()) * 360f
                    val drawSweep = (sweep - gap).coerceAtLeast(1.5f)
                    drawArc(
                        color = slice.color,
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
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
 * Reusable vibrant gradient hero card with rounded corners, soft shadow, and subtle rim highlight.
 */
@Composable
fun GradientHeroCard(
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        shadowElevation = 8.dp,
        color = Color.Transparent,
        border = BorderStroke(1.dp, AppColors.TealLight.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(contentPadding)
        ) {
            content()
        }
    }
}

/**
 * Compact multi-color bordered stat metric tile for summaries and reports.
 */
@Composable
fun StatMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (isDark) accent.copy(alpha = 0.14f) else Color.White,
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.42f else 0.24f)),
        shadowElevation = if (isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (isDark) accent.copy(alpha = 0.95f) else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Premium tactile fintech calculator keypad for exact monetary amount entry.
 * Features a framed tray, elevated digit keys, individually color-coded operator pills
 * (÷ Violet, × Indigo, − Sky Blue, + Teal), coral Clear, amber Backspace, and gradient Equals.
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
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val keyHeight = 49.dp
    val gap = 8.dp
    val keyShape = RoundedCornerShape(15.dp)

    val trayBg = if (isDark) Color(0xFF0A101B) else Color(0xFFEFF3F8)
    val trayBorder = if (isDark) Color(0xFF1F2D42) else Color(0xFFD6E0EC)

    val numBg = if (isDark) Color(0xFF162032) else Color(0xFFFFFFFF)
    val numBorder = if (isDark) Color(0xFF283750) else Color(0xFFD8E1EC)
    val numText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0B1220)

    val clearAccent = Color(0xFFE5484D)
    val divAccent = Color(0xFF7C3AED)
    val mulAccent = Color(0xFF4F46E5)
    val subAccent = Color(0xFF0284C7)
    val addAccent = Color(0xFF0D9488)
    val backAccent = Color(0xFFD97706)

    @Composable
    fun KeyTile(
        label: String,
        bg: Color,
        fg: Color,
        border: Color,
        height: Dp = keyHeight,
        fontSize: androidx.compose.ui.unit.TextUnit = 21.sp,
        fontWeight: FontWeight = FontWeight.Bold,
        elevation: Dp = if (isDark) 1.dp else 2.dp,
        isBackspace: Boolean = false,
        onClick: () -> Unit,
        tileModifier: Modifier = Modifier
    ) {
        Surface(
            onClick = onClick,
            modifier = tileModifier.height(height),
            color = bg,
            shape = keyShape,
            border = BorderStroke(1.1.dp, border),
            shadowElevation = elevation
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isBackspace) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Delete",
                        tint = fg,
                        modifier = Modifier.size(21.dp)
                    )
                } else {
                    Text(
                        text = label,
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        color = fg,
                        style = MaterialTheme.typography.titleLarge.tabular()
                    )
                }
            }
        }
    }

    @Composable
    fun AccentKeyTile(
        label: String,
        accent: Color,
        isBackspace: Boolean = false,
        fontSize: androidx.compose.ui.unit.TextUnit = 23.sp,
        onClick: () -> Unit,
        tileModifier: Modifier = Modifier
    ) {
        // Use opaque lerp instead of translucent alpha so Surface elevation never shows inner shadow artifacts
        val solidBg = lerp(numBg, accent, if (isDark) 0.24f else 0.13f)
        val solidBorder = lerp(numBorder, accent, if (isDark) 0.62f else 0.42f)
        KeyTile(
            label = label,
            bg = solidBg,
            fg = if (isDark) lerp(accent, Color.White, 0.25f) else accent,
            border = solidBorder,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            elevation = if (isDark) 1.dp else 1.5.dp,
            isBackspace = isBackspace,
            onClick = onClick,
            tileModifier = tileModifier
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = trayBg,
        border = BorderStroke(1.dp, trayBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Row 1: C  ÷  ×  ⌫
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                AccentKeyTile("C", clearAccent, fontSize = 18.sp, onClick = onClear, tileModifier = Modifier.weight(1f))
                AccentKeyTile("÷", divAccent, onClick = { onOperator("÷") }, tileModifier = Modifier.weight(1f))
                AccentKeyTile("×", mulAccent, onClick = { onOperator("×") }, tileModifier = Modifier.weight(1f))
                AccentKeyTile("", backAccent, isBackspace = true, onClick = onBackspace, tileModifier = Modifier.weight(1f))
            }
            // Row 2: 7  8  9  −
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                KeyTile("7", numBg, numText, numBorder, onClick = { onDigit("7") }, tileModifier = Modifier.weight(1f))
                KeyTile("8", numBg, numText, numBorder, onClick = { onDigit("8") }, tileModifier = Modifier.weight(1f))
                KeyTile("9", numBg, numText, numBorder, onClick = { onDigit("9") }, tileModifier = Modifier.weight(1f))
                AccentKeyTile("−", subAccent, onClick = { onOperator("−") }, tileModifier = Modifier.weight(1f))
            }
            // Row 3: 4  5  6  +
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                KeyTile("4", numBg, numText, numBorder, onClick = { onDigit("4") }, tileModifier = Modifier.weight(1f))
                KeyTile("5", numBg, numText, numBorder, onClick = { onDigit("5") }, tileModifier = Modifier.weight(1f))
                KeyTile("6", numBg, numText, numBorder, onClick = { onDigit("6") }, tileModifier = Modifier.weight(1f))
                AccentKeyTile("+", addAccent, onClick = { onOperator("+") }, tileModifier = Modifier.weight(1f))
            }
            // Rows 4-5: (1 2 3 / 00 0 .) + tall gradient (=)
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
                        KeyTile("1", numBg, numText, numBorder, onClick = { onDigit("1") }, tileModifier = Modifier.weight(1f))
                        KeyTile("2", numBg, numText, numBorder, onClick = { onDigit("2") }, tileModifier = Modifier.weight(1f))
                        KeyTile("3", numBg, numText, numBorder, onClick = { onDigit("3") }, tileModifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        KeyTile("0", numBg, numText, numBorder, onClick = { onDigit("0") }, tileModifier = Modifier.weight(2f))
                        KeyTile(".", numBg, numText, numBorder, fontSize = 26.sp, onClick = onDecimal, tileModifier = Modifier.weight(1f))
                    }
                }
                val eqShape = RoundedCornerShape(16.dp)
                val eqGradient = Brush.verticalGradient(
                    listOf(
                        accentColor,
                        Color(
                            red = (accentColor.red * 0.72f).coerceIn(0f, 1f),
                            green = (accentColor.green * 0.72f).coerceIn(0f, 1f),
                            blue = (accentColor.blue * 0.85f).coerceIn(0f, 1f)
                        )
                    )
                )
                Surface(
                    onClick = onEquals,
                    shape = eqShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.25f)),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(keyHeight * 2 + gap)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(keyHeight * 2 + gap)
                            .background(eqGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "=",
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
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

private val IndianNoteDenominations = listOf(500, 200, 100, 50, 20, 10)
private val IndianCoinDenominations = listOf(20, 10, 5, 2, 1)

@Composable
fun CashDenominationCountFields(
    title: String,
    counts: Map<String, String>,
    isChangeReturned: Boolean,
    onCountChange: (CashDenominationKind, Int, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        DenominationGroupGrid(
            groupLabel = "Notes",
            kind = CashDenominationKind.NOTE,
            denominations = IndianNoteDenominations,
            counts = counts,
            isChangeReturned = isChangeReturned,
            onCountChange = onCountChange
        )
        DenominationGroupGrid(
            groupLabel = "Coins",
            kind = CashDenominationKind.COIN,
            denominations = IndianCoinDenominations,
            counts = counts,
            isChangeReturned = isChangeReturned,
            onCountChange = onCountChange
        )
    }
}

@Composable
private fun DenominationGroupGrid(
    groupLabel: String,
    kind: CashDenominationKind,
    denominations: List<Int>,
    counts: Map<String, String>,
    isChangeReturned: Boolean,
    onCountChange: (CashDenominationKind, Int, String, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = groupLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        denominations.chunked(3).forEach { rowDenoms ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowDenoms.forEach { denom ->
                    val key = CashDenominationCalculator.inputKey(kind, denom)
                    AppTextField(
                        value = counts[key].orEmpty(),
                        onValueChange = { raw ->
                            onCountChange(kind, denom, raw.filter(Char::isDigit).take(5), isChangeReturned)
                        },
                        label = { Text("₹$denom") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowDenoms.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
