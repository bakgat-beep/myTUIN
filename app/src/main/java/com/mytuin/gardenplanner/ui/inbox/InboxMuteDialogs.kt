package com.mytuin.gardenplanner.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal const val INBOX_MUTE_SEVEN_DAYS = 7
internal const val INBOX_MUTE_THIRTY_DAYS = 30

@Suppress("LongParameterList")
@Composable
internal fun InboxMuteDialogs(
    muteTargetId: String?,
    showDatePickerForId: String?,
    gardenZoneId: ZoneId,
    nowMillisProvider: () -> Long,
    onDismissMute: () -> Unit,
    onDismissDatePicker: () -> Unit,
    onPickDate: (String) -> Unit,
    onMuteWeek: (String) -> Unit,
    onMuteMonth: (String) -> Unit,
    onMuteUntilDate: (String, Long) -> Unit,
    onMutePermanent: (String) -> Unit,
) {
    muteTargetId?.let { id ->
        MuteOptionsDialog(
            onDismiss = onDismissMute,
            onMuteWeek = {
                onDismissMute()
                onMuteWeek(id)
            },
            onMuteMonth = {
                onDismissMute()
                onMuteMonth(id)
            },
            onPickDate = { onPickDate(id) },
            onMutePermanent = {
                onDismissMute()
                onMutePermanent(id)
            },
        )
    }
    showDatePickerForId?.let { id ->
        MuteDatePickerModal(
            gardenZoneId = gardenZoneId,
            nowMillisProvider = nowMillisProvider,
            onDismiss = onDismissDatePicker,
            onConfirmDate = { millis ->
                onDismissDatePicker()
                onMuteUntilDate(id, millis)
            },
        )
    }
}

@Composable
private fun MuteOptionsDialog(
    onDismiss: () -> Unit,
    onMuteWeek: () -> Unit,
    onMuteMonth: () -> Unit,
    onPickDate: () -> Unit,
    onMutePermanent: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inbox_mute_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedButton(
                    onClick = onMuteWeek,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_7d"),
                ) {
                    Text(stringResource(R.string.inbox_mute_week_action))
                }
                OutlinedButton(
                    onClick = onMuteMonth,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_30d"),
                ) {
                    Text(stringResource(R.string.inbox_mute_month_action))
                }
                OutlinedButton(
                    onClick = onPickDate,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_date"),
                ) {
                    Text(stringResource(R.string.inbox_mute_until_date_action))
                }
                TextButton(
                    onClick = onMutePermanent,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_permanent"),
                ) {
                    Text(stringResource(R.string.inbox_mute_permanent_action))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuteDatePickerModal(
    gardenZoneId: ZoneId,
    nowMillisProvider: () -> Long,
    onDismiss: () -> Unit,
    onConfirmDate: (Long) -> Unit,
) {
    val todayInGarden =
        remember(gardenZoneId) {
            Instant.ofEpochMilli(nowMillisProvider()).atZone(gardenZoneId).toLocalDate()
        }
    val todayUtcMillis =
        remember(todayInGarden) {
            todayInGarden.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
    val defaultUtcMillis =
        remember(todayInGarden) {
            todayInGarden
                .plusDays(INBOX_MUTE_SEVEN_DAYS.toLong())
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = defaultUtcMillis,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtcMillis
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = state.selectedDateMillis ?: defaultUtcMillis
                    val pickedDate = Instant.ofEpochMilli(chosen).atZone(ZoneOffset.UTC).toLocalDate()
                    val endOfDay =
                        pickedDate
                            .plusDays(1)
                            .atStartOfDay(gardenZoneId)
                            .toInstant()
                            .toEpochMilli() - 1L
                    onConfirmDate(endOfDay)
                },
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    ) {
        DatePicker(state = state)
    }
}
