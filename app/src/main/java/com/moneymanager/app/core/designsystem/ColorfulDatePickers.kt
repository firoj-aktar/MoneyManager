package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.DateFormatPreference
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val WEEKDAYS_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun relativeDateBadge(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val diff = ChronoUnit.DAYS.between(today, date)
    return when {
        diff == 0L -> "TODAY"
        diff == -1L -> "YESTERDAY"
        diff == 1L -> "TOMORROW"
        diff > 1L -> "IN ${diff}D"
        else -> "${-diff}D AGO"
    }
}

/**
 * Interactive, colorful, shadowed single-date calendar dialog with quick-select pills,
 * weekend color cues, Today ring, and a meaningful relative date badge.
 */
@Composable
fun ColorfulDatePickerDialog(
    title: String = "Pick Date",
    initialDateIso: String?,
    dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    allowClear: Boolean = false,
    accentGradient: List<Color> = AppColors.HeaderGradient,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit,
    onClear: (() -> Unit)? = null
) {
    val today = remember { LocalDate.now() }
    val initial = remember(initialDateIso) {
        initialDateIso?.let { DateTimeUtils.parseLocalDate(it) } ?: today
    }
    var selectedDate by remember { mutableStateOf(initial) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(initial)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Colorful gradient header with meaningful badge + selected date readout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(accentGradient))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = AppColors.TealLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFD2ECF1)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = relativeDateBadge(selectedDate, today),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "${selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, ${DateTimeUtils.formatDate(selectedDate, dateFormat)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick-select preset pills
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            "Today" to today,
                            "Yesterday" to today.minusDays(1),
                            "Tomorrow" to today.plusDays(1),
                            "+7d" to today.plusDays(7),
                            "+30d" to today.plusDays(30)
                        )
                        presets.forEach { (label, d) ->
                            val isSel = selectedDate == d
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedDate = d
                                    visibleMonth = YearMonth.from(d)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppColors.Teal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Month navigation pill
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous month",
                                    tint = AppColors.Teal
                                )
                            }
                            Text(
                                text = DateTimeUtils.formatMonthYear(visibleMonth, full = true),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next month",
                                    tint = AppColors.Teal
                                )
                            }
                        }
                    }

                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        WEEKDAYS_SHORT.forEachIndexed { idx, day ->
                            val isWeekend = idx >= 5
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isWeekend) AppColors.Rose else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Calendar day grid
                    MonthCalendarGrid(
                        yearMonth = visibleMonth,
                        today = today,
                        selectedStart = selectedDate,
                        selectedEnd = null,
                        isRangeMode = false,
                        onDayClick = { selectedDate = it }
                    )
                }

                // Compact interactive footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (allowClear && onClear != null) {
                        TextButton(
                            onClick = { onClear(); onDismiss() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 34.dp)
                        ) {
                            Text("Clear", color = AppColors.Expense, style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { onDateSelected(selectedDate.toString()) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                        ) {
                            Text("Select Date", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive, colorful, shadowed date-range calendar dialog with quick presets
 * (Today, Last 7d, This Month, Last Month, This Year) and shaded range highlight.
 */
@Composable
fun ColorfulDateRangePickerDialog(
    title: String = "Select Date Range",
    initialStart: LocalDate? = null,
    initialEnd: LocalDate? = null,
    dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    onDismiss: () -> Unit,
    onRangeSelected: (LocalDate, LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    var startDate by remember { mutableStateOf(initialStart ?: YearMonth.from(today).atDay(1)) }
    var endDate by remember { mutableStateOf(initialEnd ?: today) }
    var pickingEnd by remember { mutableStateOf(false) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(endDate)) }

    val rangeDays = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(0L) + 1L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(AppColors.DeepNavy, AppColors.Indigo, AppColors.Teal)))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DateRange, contentDescription = null, tint = AppColors.TealLight, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(title, style = MaterialTheme.typography.labelLarge, color = Color(0xFFDCE7FA))
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "$rangeDays day(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            "${DateTimeUtils.formatDate(startDate, dateFormat)}  â†’  ${DateTimeUtils.formatDate(endDate, dateFormat)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val lastMonth = YearMonth.from(today).minusMonths(1)
                        val presets = listOf(
                            Triple("Today", today, today),
                            Triple("Last 7d", today.minusDays(6), today),
                            Triple("This Month", YearMonth.from(today).atDay(1), today),
                            Triple("Last Month", lastMonth.atDay(1), lastMonth.atEndOfMonth()),
                            Triple("This Year", LocalDate.of(today.year, 1, 1), today)
                        )
                        presets.forEach { (label, s, e) ->
                            val isSel = startDate == s && endDate == e
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    startDate = s
                                    endDate = e
                                    pickingEnd = false
                                    visibleMonth = YearMonth.from(e)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppColors.Indigo,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Text(
                        text = if (pickingEnd) "Tap an end date on the calendar" else "Tap a start date on the calendar",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Indigo,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = AppColors.Indigo)
                            }
                            Text(
                                text = DateTimeUtils.formatMonthYear(visibleMonth, full = true),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = AppColors.Indigo)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        WEEKDAYS_SHORT.forEachIndexed { idx, day ->
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (idx >= 5) AppColors.Rose else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    MonthCalendarGrid(
                        yearMonth = visibleMonth,
                        today = today,
                        selectedStart = startDate,
                        selectedEnd = endDate,
                        isRangeMode = true,
                        onDayClick = { clicked ->
                            if (!pickingEnd) {
                                startDate = clicked
                                if (clicked.isAfter(endDate)) endDate = clicked
                                pickingEnd = true
                            } else {
                                if (clicked.isBefore(startDate)) {
                                    endDate = startDate
                                    startDate = clicked
                                } else {
                                    endDate = clicked
                                }
                                pickingEnd = false
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onRangeSelected(startDate, endDate) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Indigo)
                    ) { Text("Apply Range", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarGrid(
    yearMonth: YearMonth,
    today: LocalDate,
    selectedStart: LocalDate,
    selectedEnd: LocalDate?,
    isRangeMode: Boolean,
    onDayClick: (LocalDate) -> Unit
) {
    val firstDay = yearMonth.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1 // Monday = 1 -> 0 blanks
    val totalDays = yearMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + totalDays + 6) / 7) * 7

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (rowStart in 0 until totalCells step 7) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (col in 0 until 7) {
                    val cellIdx = rowStart + col
                    val dayNum = cellIdx - leadingBlanks + 1
                    if (dayNum < 1 || dayNum > totalDays) {
                        Spacer(modifier = Modifier.weight(1f).height(38.dp))
                    } else {
                        val date = yearMonth.atDay(dayNum)
                        val isStart = date == selectedStart
                        val isEnd = isRangeMode && selectedEnd != null && date == selectedEnd
                        val isEndpoint = isStart || isEnd
                        val inRange = isRangeMode && selectedEnd != null &&
                            date.isAfter(selectedStart) && date.isBefore(selectedEnd)
                        val isToday = date == today
                        val isWeekend = col >= 5

                        val cellBg = when {
                            inRange -> AppColors.Indigo.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(cellBg)
                                .clickable { onDayClick(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isEndpoint -> Modifier.background(
                                                Brush.linearGradient(
                                                    if (isRangeMode) listOf(AppColors.Indigo, AppColors.Teal)
                                                    else listOf(AppColors.Teal, Color(0xFF0E7490))
                                                )
                                            )
                                            isToday -> Modifier
                                                .background(AppColors.Teal.copy(alpha = 0.12f))
                                                .border(1.5.dp, AppColors.Teal, CircleShape)
                                            else -> Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isEndpoint || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isEndpoint -> Color.White
                                        isToday -> AppColors.Teal
                                        isWeekend -> AppColors.Rose
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shadowed, colorful calendar input button used in forms (transactions, goals, recurring, friends).
 */
@Composable
fun ColorfulDateFieldCard(
    label: String,
    dateIso: String?,
    dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    placeholder: String = "Select date",
    accent: Color = AppColors.Teal,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val parsed = dateIso?.let { DateTimeUtils.parseLocalDate(it) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = Icons.Rounded.CalendarMonth,
                tint = accent,
                size = 34.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = parsed?.let { DateTimeUtils.formatDate(it, dateFormat) } ?: placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (parsed != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (parsed != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (parsed != null) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = relativeDateBadge(parsed),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (parsed != null && onClear != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear date",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onClear() }
                )
            }
        }
    }
}

/**
 * Interactive colorful calendar grid picker for recurring day-of-month (1â€“28),
 * eliminating manual typing for monthly auto-deposit dates.
 */
@Composable
fun ColorfulDayOfMonthPickerDialog(
    title: String = "Select Monthly Day",
    initialDay: Int = 1,
    onDismiss: () -> Unit,
    onDaySelected: (Int) -> Unit
) {
    var selectedDay by remember { mutableStateOf(initialDay.coerceIn(1, 28)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(AppColors.HeaderGradient))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = Color(0xFFD2ECF1))
                        Text(
                            "Every month on Day $selectedDay",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 5, 10, 15, 20, 25, 28).forEach { d ->
                            FilterChip(
                                selected = selectedDay == d,
                                onClick = { selectedDay = d },
                                label = { Text("${d}th", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppColors.Teal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // 4 x 7 day-of-month calendar grid (1..28)
                    for (rowStart in 1..28 step 7) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (d in rowStart until (rowStart + 7)) {
                                val selected = d == selectedDay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) {
                                                Modifier.background(Brush.linearGradient(listOf(AppColors.Teal, AppColors.Indigo)))
                                            } else {
                                                Modifier.background(MaterialTheme.colorScheme.surface)
                                            }
                                        )
                                        .clickable { selectedDay = d },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = d.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onDaySelected(selectedDay) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) { Text("Use Day $selectedDay", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}
