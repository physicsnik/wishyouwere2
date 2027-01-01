package com.xx.wishyouwere.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DailyArchiveCalendarDialog(
    epochDate: LocalDate,
    today: LocalDate,
    completedDates: Set<String>,
    inProgressDates: Set<String>,
    onSelectDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val effectiveEpoch = remember(epochDate, today) { if (epochDate.isAfter(today)) today else epochDate }
    val minMonth = remember(effectiveEpoch) { YearMonth.from(effectiveEpoch) }
    val maxMonth = remember(today) { YearMonth.from(today) }
    var displayedMonth by remember(today) { mutableStateOf(YearMonth.from(today)) }

    val canGoPrev = displayedMonth.isAfter(minMonth)
    val canGoNext = displayedMonth.isBefore(maxMonth)

    val monthTitle = remember(displayedMonth) {
        val m = displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        "$m ${displayedMonth.year}"
    }

    val daysInMonth = displayedMonth.lengthOfMonth()
    // Sunday = 0, Monday = 1, ..., Saturday = 6
    val firstDayOfWeekOffset = displayedMonth.atDay(1).dayOfWeek.value % 7
    val totalCells = ((firstDayOfWeekOffset + daysInMonth + 6) / 7) * 7

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_archive_calendar_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(1.2.dp, colors.outline),
            shadowElevation = 8.dp,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Archive",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Replay missed issues · Won't affect today's streak",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close archive", tint = colors.onSurface)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Month navigation bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { if (canGoPrev) displayedMonth = displayedMonth.minusMonths(1) },
                        enabled = canGoPrev,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = if (canGoPrev) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                        )
                    }
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                    IconButton(
                        onClick = { if (canGoNext) displayedMonth = displayedMonth.plusMonths(1) },
                        enabled = canGoNext,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = if (canGoNext) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Weekday headers
                val weekdays = listOf("S", "M", "T", "W", "T", "F", "S")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { wd ->
                        Text(
                            text = wd,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Calendar grid rows
                val rows = totalCells / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstDayOfWeekOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val cellDate = displayedMonth.atDay(dayNum)
                                    val iso = cellDate.toString()
                                    val isInRange = !cellDate.isBefore(effectiveEpoch) && !cellDate.isAfter(today)
                                    val isToday = cellDate == today
                                    val isDone = completedDates.contains(iso)
                                    val isStarted = !isDone && inProgressDates.contains(iso)

                                    val bg = when {
                                        !isInRange -> Color.Transparent
                                        isDone -> ForestGreen
                                        isStarted -> AmberGold.copy(alpha = 0.24f)
                                        isToday -> StampTerracotta.copy(alpha = 0.16f)
                                        else -> colors.background
                                    }
                                    val border = when {
                                        !isInRange -> null
                                        isToday -> BorderStroke(1.5.dp, StampTerracotta)
                                        isDone -> BorderStroke(1.dp, ForestGreen)
                                        isStarted -> BorderStroke(1.dp, AmberGold)
                                        else -> BorderStroke(0.8.dp, colors.outline.copy(alpha = 0.7f))
                                    }
                                    val txtColor = when {
                                        !isInRange -> colors.onSurfaceVariant.copy(alpha = 0.3f)
                                        isDone -> OnAccentLight
                                        isToday -> colors.primary
                                        else -> colors.onSurface
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .clickable(enabled = isInRange) {
                                                onSelectDate(cellDate)
                                            }
                                            .testTag("archive_day_$iso"),
                                        shape = CircleShape,
                                        color = bg,
                                        border = border,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "$dayNum",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isToday || isDone) FontWeight.Bold else FontWeight.Medium,
                                                    color = txtColor,
                                                )
                                                if (isDone) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = "Completed",
                                                        tint = OnAccentLight,
                                                        modifier = Modifier.size(10.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = ForestGreen, label = "Stamped")
                    LegendDot(color = AmberGold, label = "In Progress")
                    LegendDot(color = StampTerracotta, label = "Today")
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
