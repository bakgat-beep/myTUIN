package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun FlexibleRecurrenceExtras(
    recurrence: PlanRecurrence?,
    intervalDays: Int,
    daysOfWeekMask: Int,
    anchorDate: LocalDate,
    onIntervalDaysChange: (Int) -> Unit,
    onDaysOfWeekMaskChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (recurrence == null) return
    val preview =
        remember(recurrence, intervalDays, daysOfWeekMask, anchorDate) {
            val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
            recurrence
                .upcomingDates(
                    from = anchorDate,
                    count = 3,
                    intervalDays = intervalDays,
                    daysOfWeekMask = daysOfWeekMask,
                ).joinToString(" · ") { it.format(fmt) }
        }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (recurrence == PlanRecurrence.EVERY_N_DAYS) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(
                    text = stringResource(R.string.plan_recurrence_every_n_label, intervalDays),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onIntervalDaysChange((intervalDays - 1).coerceAtLeast(1)) },
                    modifier = Modifier.testTag("recurrence_interval_minus"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = stringResource(R.string.stepper_decrease_cd),
                    )
                }
                IconButton(
                    onClick = { onIntervalDaysChange((intervalDays + 1).coerceAtMost(PlanRecurrence.MAX_INTERVAL_DAYS)) },
                    modifier = Modifier.testTag("recurrence_interval_plus"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.stepper_increase_cd),
                    )
                }
            }
        }
        if (recurrence == PlanRecurrence.SPECIFIC_WEEKDAYS) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                DayOfWeek.entries.forEach { day ->
                    val selected = PlanRecurrence.isDaySelected(daysOfWeekMask, day)
                    FilterChip(
                        selected = selected,
                        onClick = { onDaysOfWeekMaskChange(PlanRecurrence.toggleDay(daysOfWeekMask, day)) },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        modifier = Modifier.testTag("recurrence_day_${day.name.lowercase(Locale.ROOT)}"),
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.plan_recurrence_next_preview, preview),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
