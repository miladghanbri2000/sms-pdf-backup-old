package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormatter

@Composable
fun JalaliDateRangeDialog(
    initialStart: JalaliDate?,
    initialEnd: JalaliDate?,
    onDismiss: () -> Unit,
    onConfirmRange: (JalaliDate, JalaliDate) -> Unit
) {
    val today = remember { JalaliCalendar.fromMillis(System.currentTimeMillis()) }
    var startDate by remember { mutableStateOf(initialStart ?: today) }
    var endDate by remember { mutableStateOf(initialEnd ?: today) }
    var selectingStart by remember { mutableStateOf(true) }

    var displayYear by remember { mutableIntStateOf((initialStart ?: today).year) }
    var displayMonth by remember { mutableIntStateOf((initialStart ?: today).month) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "انتخاب بازه تاریخ شمسی",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Start & End Date Toggle Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateBoundPill(
                        label = "از تاریخ",
                        dateText = startDate.formatNumeric(),
                        selected = selectingStart,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_date_pill"),
                        onClick = {
                            selectingStart = true
                            displayYear = startDate.year
                            displayMonth = startDate.month
                        }
                    )
                    DateBoundPill(
                        label = "تا تاریخ",
                        dateText = endDate.formatNumeric(),
                        selected = !selectingStart,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("end_date_pill"),
                        onClick = {
                            selectingStart = false
                            displayYear = endDate.year
                            displayMonth = endDate.month
                        }
                    )
                }

                // Month & Year Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (displayMonth == 1) {
                                displayMonth = 12
                                displayYear--
                            } else {
                                displayMonth--
                            }
                        },
                        modifier = Modifier.testTag("prev_jalali_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "ماه قبل"
                        )
                    }

                    Text(
                        text = "${JalaliCalendar.MONTH_NAMES[displayMonth - 1]} ${PersianFormatter.formatNumber(displayYear)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = {
                            if (displayMonth == 12) {
                                displayMonth = 1
                                displayYear++
                            } else {
                                displayMonth++
                            }
                        },
                        modifier = Modifier.testTag("next_jalali_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "ماه بعد"
                        )
                    }
                }

                // Weekday Header
                Row(modifier = Modifier.fillMaxWidth()) {
                    JalaliCalendar.WEEKDAY_SHORT_NAMES.forEach { dayName ->
                        Text(
                            text = dayName,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Calendar Grid
                val firstDayOffset = remember(displayYear, displayMonth) {
                    JalaliCalendar.firstDayOfWeekInMonth(displayYear, displayMonth)
                }
                val daysInMonth = remember(displayYear, displayMonth) {
                    JalaliCalendar.daysInMonth(displayYear, displayMonth)
                }
                val totalCells = firstDayOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                val minRange = minOf(startDate, endDate)
                val maxRange = maxOf(startDate, endDate)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellDate = JalaliDate(displayYear, displayMonth, dayNum)
                                    val isEdge = cellDate == startDate || cellDate == endDate
                                    val inRange = cellDate >= minRange && cellDate <= maxRange
                                    val isToday = cellDate == today

                                    val bgColor = when {
                                        isEdge -> MaterialTheme.colorScheme.primary
                                        inRange -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else -> Color.Transparent
                                    }
                                    val textColor = when {
                                        isEdge -> MaterialTheme.colorScheme.onPrimary
                                        inRange -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(bgColor)
                                            .clickable {
                                                if (selectingStart) {
                                                    startDate = cellDate
                                                    if (startDate > endDate) endDate = cellDate
                                                    selectingStart = false
                                                } else {
                                                    if (cellDate < startDate) {
                                                        endDate = startDate
                                                        startDate = cellDate
                                                    } else {
                                                        endDate = cellDate
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = PersianFormatter.formatNumber(dayNum),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isEdge || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = textColor
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            startDate = today
                            endDate = today
                            displayYear = today.year
                            displayMonth = today.month
                        }
                    ) {
                        Text("امروز")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("cancel_date_range_button")
                        ) {
                            Text("انصراف")
                        }
                        Button(
                            onClick = { onConfirmRange(minRange, maxRange) },
                            modifier = Modifier.testTag("confirm_date_range_button")
                        ) {
                            Text("اعمال بازه")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SingleJalaliDateDialog(
    initialDate: JalaliDate,
    onDismiss: () -> Unit,
    onConfirmDate: (JalaliDate) -> Unit
) {
    var selected by remember { mutableStateOf(initialDate) }
    var displayYear by remember { mutableIntStateOf(initialDate.year) }
    var displayMonth by remember { mutableIntStateOf(initialDate.month) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "انتخاب تاریخ شمسی",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        if (displayMonth == 1) {
                            displayMonth = 12
                            displayYear--
                        } else displayMonth--
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "ماه قبل")
                    }
                    Text(
                        text = "${JalaliCalendar.MONTH_NAMES[displayMonth - 1]} ${PersianFormatter.formatNumber(displayYear)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = {
                        if (displayMonth == 12) {
                            displayMonth = 1
                            displayYear++
                        } else displayMonth++
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "ماه بعد")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    JalaliCalendar.WEEKDAY_SHORT_NAMES.forEach { dayName ->
                        Text(
                            text = dayName,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val firstDayOffset = JalaliCalendar.firstDayOfWeekInMonth(displayYear, displayMonth)
                val daysInMonth = JalaliCalendar.daysInMonth(displayYear, displayMonth)
                val rows = (firstDayOffset + daysInMonth + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellDate = JalaliDate(displayYear, displayMonth, dayNum)
                                    val isSelected = cellDate == selected
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            )
                                            .clickable { selected = cellDate },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = PersianFormatter.formatNumber(dayNum),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { onConfirmDate(selected) }) { Text("تایید") }
                }
            }
        }
    }
}

@Composable
private fun DateBoundPill(
    label: String,
    dateText: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
