package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private val SLIDER_SURFACE_ELEVATION = 2.dp

/**
 * Time scrub slider for the history screen (Step 9i + year milestone quick-jumps).
 */
@Suppress("LongParameterList")
@Composable
fun HistorySlider(
    currentTime: Long,
    minTime: Long,
    maxTime: Long,
    onTimeChange: (Long) -> Unit,
    onJumpToNow: () -> Unit,
    modifier: Modifier = Modifier,
    yearMilestones: List<Pair<Int, Long>> = emptyList(),
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val range = (maxTime - minTime).coerceAtLeast(1L)
    val fraction = ((currentTime - minTime).toDouble() / range.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val label = HistoryDateFormat.format(currentTime, minTime, maxTime, zone = zoneId)
    val currentYear = Instant.ofEpochMilli(currentTime).atZone(zoneId).year

    Surface(
        modifier = modifier,
        tonalElevation = SLIDER_SURFACE_ELEVATION,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                    onClick = onJumpToNow,
                    enabled = currentTime < maxTime,
                    modifier = Modifier.testTag("history_jump_now_button"),
                ) {
                    Text(stringResource(R.string.history_slider_jump_to_now))
                }
            }
            if (yearMilestones.size > 1) {
                YearMilestonesRow(
                    yearMilestones = yearMilestones,
                    currentYear = currentYear,
                    onSelectTime = onTimeChange,
                )
            }
            Slider(
                value = fraction,
                onValueChange = { f ->
                    val t = minTime + (f.toDouble() * range).toLong()
                    onTimeChange(t)
                },
                valueRange = 0f..1f,
            )
        }
    }
}

@Composable
private fun YearMilestonesRow(
    yearMilestones: List<Pair<Int, Long>>,
    currentYear: Int,
    onSelectTime: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        yearMilestones.forEach { (year, timestamp) ->
            FilterChip(
                selected = year == currentYear,
                onClick = { onSelectTime(timestamp) },
                label = { Text(year.toString()) },
                modifier = Modifier.testTag("history_year_$year"),
            )
        }
    }
}
