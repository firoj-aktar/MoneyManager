package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for compact, text-size-based input & search field styling
 * across every screen and dialog in Money Manager.
 *
 * Uses heightIn(min = ...) with compact vertical padding so fields stay small and uniform
 * while never clipping Bengali / Hindi matras or scaled accessibility fonts.
 */
object AppInputDefaults {
    val CornerShape: Shape = RoundedCornerShape(14.dp)
    val SingleLineMinHeight = 40.dp
    val MultiLineMinHeight = 68.dp
    val HorizontalPadding = 13.dp
    val VerticalPadding = 8.dp
    val BorderWidth = 1.dp
    val FocusedBorderWidth = 1.6.dp
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = AppInputDefaults.CornerShape
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val effectiveShape = AppInputDefaults.CornerShape
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isError -> AppColors.Expense
        isFocused && enabled -> AppColors.Teal
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (isFocused && enabled || isError) {
        AppInputDefaults.FocusedBorderWidth
    } else {
        AppInputDefaults.BorderWidth
    }
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
    }
    val labelColor = when {
        isError -> AppColors.Expense
        isFocused && enabled -> AppColors.Teal
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val resolvedTextStyle = textStyle.copy(color = contentColor)
    val isMultiline = !singleLine || maxLines > 1 || minLines > 1

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (label != null) {
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontWeight = FontWeight.Medium
                ),
                LocalContentColor provides labelColor
            ) {
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    label()
                }
            }
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = resolvedTextStyle,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(if (isError) AppColors.Expense else AppColors.Teal),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(
                            min = if (isMultiline) {
                                AppInputDefaults.MultiLineMinHeight
                            } else {
                                AppInputDefaults.SingleLineMinHeight
                            }
                        )
                        .clip(effectiveShape)
                        .background(bgColor, effectiveShape)
                        .border(borderWidth, borderColor, effectiveShape)
                        .padding(
                            horizontal = AppInputDefaults.HorizontalPadding,
                            vertical = AppInputDefaults.VerticalPadding
                        ),
                    verticalAlignment = if (isMultiline) Alignment.Top else Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            leadingIcon()
                        }
                        Spacer(Modifier.width(7.dp))
                    }
                    if (prefix != null) {
                        CompositionLocalProvider(
                            LocalTextStyle provides resolvedTextStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            prefix()
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = if (isMultiline) Alignment.TopStart else Alignment.CenterStart
                    ) {
                        if (value.isEmpty() && placeholder != null) {
                            CompositionLocalProvider(
                                LocalTextStyle provides resolvedTextStyle.copy(color = placeholderColor),
                                LocalContentColor provides placeholderColor
                            ) {
                                placeholder()
                            }
                        }
                        innerTextField()
                    }
                    if (suffix != null) {
                        Spacer(Modifier.width(4.dp))
                        CompositionLocalProvider(
                            LocalTextStyle provides resolvedTextStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            suffix()
                        }
                    }
                    if (trailingIcon != null) {
                        Spacer(Modifier.width(6.dp))
                        CompositionLocalProvider(
                            LocalContentColor provides if (isError) AppColors.Expense else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            trailingIcon()
                        }
                    }
                }
            }
        )

        if (supportingText != null) {
            val supportColor = if (isError) AppColors.Expense else MaterialTheme.colorScheme.onSurfaceVariant
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.labelSmall.copy(color = supportColor),
                LocalContentColor provides supportColor
            ) {
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    supportingText()
                }
            }
        }
    }
}

/**
 * User-resizable multiline Text Area for long text fields such as SMS messages,
 * templates, and notes. Includes internal vertical scrolling, character count,
 * and a tactile bottom drag bar (drag vertically or tap to adjust height smoothly).
 */
@Composable
fun AppTextAreaField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    initialHeight: Dp = 104.dp,
    minHeight: Dp = 76.dp,
    maxHeight: Dp = 360.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val density = LocalDensity.current
    var areaHeight by remember { mutableStateOf(initialHeight.coerceIn(minHeight, maxHeight)) }
    var isDragging by remember { mutableStateOf(false) }

    val effectiveShape = AppInputDefaults.CornerShape
    val bgColor = if (!enabled) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        isError -> AppColors.Expense
        (isFocused || isDragging) && enabled -> AppColors.Teal
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if ((isFocused || isDragging) && enabled || isError) {
        AppInputDefaults.FocusedBorderWidth
    } else {
        AppInputDefaults.BorderWidth
    }
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
    }
    val labelColor = when {
        isError -> AppColors.Expense
        (isFocused || isDragging) && enabled -> AppColors.Teal
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val resolvedTextStyle = textStyle.copy(color = contentColor)
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (label != null) {
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontWeight = FontWeight.Medium
                ),
                LocalContentColor provides labelColor
            ) {
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    label()
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(areaHeight)
                .clip(effectiveShape)
                .background(bgColor, effectiveShape)
                .border(borderWidth, borderColor, effectiveShape)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                readOnly = readOnly,
                textStyle = resolvedTextStyle,
                singleLine = false,
                minLines = 2,
                maxLines = Int.MAX_VALUE,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                interactionSource = interactionSource,
                cursorBrush = SolidColor(if (isError) AppColors.Expense else AppColors.Teal),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(
                                horizontal = AppInputDefaults.HorizontalPadding,
                                vertical = AppInputDefaults.VerticalPadding + 1.dp
                            ),
                        contentAlignment = Alignment.TopStart
                    ) {
                        if (value.isEmpty() && placeholder != null) {
                            CompositionLocalProvider(
                                LocalTextStyle provides resolvedTextStyle.copy(color = placeholderColor),
                                LocalContentColor provides placeholderColor
                            ) {
                                placeholder()
                            }
                        }
                        innerTextField()
                    }
                }
            )

            HorizontalDivider(
                color = if (isDragging) AppColors.Teal.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
            // Tactile bottom resize bar: drag up/down freely or tap to expand step-by-step
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(
                        if (isDragging) AppColors.Teal.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                    .clickable {
                        val next = areaHeight + 64.dp
                        areaHeight = if (next > maxHeight) initialHeight.coerceIn(minHeight, maxHeight) else next
                    }
                    .pointerInput(minHeight, maxHeight) {
                        detectVerticalDragGestures(
                            onDragStart = { isDragging = true },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaDp = with(density) { dragAmount.toDp() }
                                areaHeight = (areaHeight + deltaDp).coerceIn(minHeight, maxHeight)
                            }
                        )
                    }
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (value.isEmpty()) "Drag to resize" else "${value.length} chars",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isDragging) AppColors.Teal else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDragging) AppColors.Teal
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                )
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Drag to resize text area",
                    tint = if (isDragging) AppColors.Teal else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        if (supportingText != null) {
            val supportColor = if (isError) AppColors.Expense else MaterialTheme.colorScheme.onSurfaceVariant
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.labelSmall.copy(color = supportColor),
                LocalContentColor provides supportColor
            ) {
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    supportingText()
                }
            }
        }
    }
}

/**
 * Unified compact search box used across every screen and picker dialog.
 * Identical height, padding, corner radius, border, and text size to [AppTextField],
 * with the search icon positioned neatly on the right side.
 */
@Composable
fun AppSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholderText: String,
    modifier: Modifier = Modifier,
    accentColor: Color = AppColors.Teal
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val pillShape = RoundedCornerShape(999.dp)
    val borderColor = if (isFocused) accentColor else Color.Transparent
    val borderWidth = if (isFocused) 1.5.dp else 0.dp
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(accentColor),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(pillShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant, pillShape)
                    .border(borderWidth, borderColor, pillShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(9.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        androidx.compose.material3.Text(
                            text = placeholderText,
                            style = textStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            ),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(17.dp)
                            .clickable { onValueChange("") }
                    )
                }
            }
        }
    )
}
