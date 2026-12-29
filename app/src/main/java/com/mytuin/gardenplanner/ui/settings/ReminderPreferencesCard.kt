package com.mytuin.gardenplanner.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val DIALOG_MAX_WIDTH = 420.dp
private val DIALOG_MAX_HEIGHT = 520.dp
private val BUTTON_SPINNER_SIZE = 18.dp
private val BUTTON_SPINNER_STROKE = 2.dp
private const val HOURS_IN_DAY = 24

@Suppress("LongParameterList")
@Composable
fun ReminderPreferencesCard(
    uiState: GardenPreferencesUiState,
    onToggleReminders: (Boolean) -> Unit,
    onSelectFrequency: (ReminderFrequency) -> Unit,
    onSetQuietHours: (Boolean, Int, Int) -> Unit,
    onToggleCategory: (InboxItemType) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onCheckRemindersNow: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectTimeSlot: (ReminderTimeSlot) -> Unit = {},
) {
    var showQuietHoursDialog by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth().testTag("pref_reminders_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            ReminderMasterRow(
                enabled = uiState.remindersEnabled,
                onToggle = onToggleReminders,
            )
            if (uiState.remindersEnabled && !uiState.hasNotificationPermission) {
                PermissionBlockedBanner(onOpenSettings = onOpenNotificationSettings)
            }
            if (uiState.remindersEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReminderCadenceSection(
                    selected = uiState.reminderFrequency,
                    onSelectFrequency = onSelectFrequency,
                )
                ReminderTimeSlotSection(
                    selected = uiState.reminderTimeSlot,
                    onSelectTimeSlot = onSelectTimeSlot,
                )
                QuietHoursSection(
                    enabled = uiState.quietHoursEnabled,
                    startHour = uiState.quietHoursStartHour,
                    endHour = uiState.quietHoursEndHour,
                    onToggleQuietHours = { enabled ->
                        onSetQuietHours(enabled, uiState.quietHoursStartHour, uiState.quietHoursEndHour)
                    },
                    onOpenEdit = { showQuietHoursDialog = true },
                )
                ReminderCategoriesSection(
                    disabledCategories = uiState.disabledReminderCategories,
                    onToggleCategory = onToggleCategory,
                )
                CheckRemindersButton(
                    isChecking = uiState.isCheckingReminders,
                    onClick = onCheckRemindersNow,
                )
            }
        }
    }

    if (showQuietHoursDialog) {
        QuietHoursDialog(
            initialStartHour = uiState.quietHoursStartHour,
            initialEndHour = uiState.quietHoursEndHour,
            onDismiss = { showQuietHoursDialog = false },
            onSave = { start, end ->
                showQuietHoursDialog = false
                onSetQuietHours(true, start, end)
            },
        )
    }
}

@Composable
private fun CheckRemindersButton(
    isChecking: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isChecking,
        modifier = Modifier.fillMaxWidth().testTag("pref_check_reminders_now_button"),
    ) {
        if (isChecking) {
            CircularProgressIndicator(
                modifier = Modifier.size(BUTTON_SPINNER_SIZE),
                strokeWidth = BUTTON_SPINNER_STROKE,
            )
        } else {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
        }
        Spacer(Modifier.width(Spacing.s))
        Text(stringResource(R.string.preferences_reminders_check_now))
    }
}

@Composable
private fun ReminderMasterRow(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.preferences_reminders_header), style = MaterialTheme.typography.labelLarge)
            Text(text = stringResource(R.string.preferences_reminders_title), style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.preferences_reminders_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag("pref_reminders_switch"),
        )
    }
}

@Composable
private fun PermissionBlockedBanner(onOpenSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("pref_reminders_permission_banner"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = stringResource(R.string.preferences_reminders_permission_blocked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.End).testTag("pref_open_notification_settings"),
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null)
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(R.string.preferences_reminders_open_settings))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCadenceSection(
    selected: ReminderFrequency,
    onSelectFrequency: (ReminderFrequency) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.preferences_reminders_frequency_label),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ReminderFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = selected == freq,
                    onClick = { onSelectFrequency(freq) },
                    label = { Text(stringResource(reminderFrequencyLabelRes(freq))) },
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("pref_reminder_freq_${freq.id}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderTimeSlotSection(
    selected: ReminderTimeSlot,
    onSelectTimeSlot: (ReminderTimeSlot) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.pref_reminder_time_slot_label),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ReminderTimeSlot.entries.forEach { slot ->
                val labelRes =
                    when (slot) {
                        ReminderTimeSlot.ANY_TIME -> R.string.pref_reminder_slot_any
                        ReminderTimeSlot.MORNING -> R.string.pref_reminder_slot_morning
                        ReminderTimeSlot.EVENING -> R.string.pref_reminder_slot_evening
                    }
                FilterChip(
                    selected = selected == slot,
                    onClick = { onSelectTimeSlot(slot) },
                    label = { Text(stringResource(labelRes)) },
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("pref_reminder_slot_${slot.id}"),
                )
            }
        }
    }
}

@Composable
private fun QuietHoursSection(
    enabled: Boolean,
    startHour: Int,
    endHour: Int,
    onToggleQuietHours: (Boolean) -> Unit,
    onOpenEdit: () -> Unit,
) {
    val hourFormatter = rememberHourFormatter()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.preferences_reminders_quiet_hours_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text =
                    if (enabled) {
                        stringResource(
                            R.string.preferences_reminders_quiet_hours_format,
                            formatHour(startHour, hourFormatter),
                            formatHour(endHour, hourFormatter),
                        )
                    } else {
                        stringResource(R.string.preferences_reminders_quiet_hours_off)
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (enabled) {
            TextButton(
                onClick = onOpenEdit,
                modifier = Modifier.testTag("pref_edit_quiet_hours_button"),
            ) {
                Text(stringResource(R.string.preferences_reminders_quiet_hours_edit))
            }
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggleQuietHours,
            modifier = Modifier.testTag("pref_quiet_hours_switch"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCategoriesSection(
    disabledCategories: Set<String>,
    onToggleCategory: (InboxItemType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.preferences_reminders_categories_label),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            InboxItemType.entries.forEach { type ->
                FilterChip(
                    selected = type.id !in disabledCategories,
                    onClick = { onToggleCategory(type) },
                    label = { Text(stringResource(inboxItemTypeLabelRes(type))) },
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("pref_reminder_category_${type.id}"),
                )
            }
        }
    }
}

@Composable
private fun QuietHoursDialog(
    initialStartHour: Int,
    initialEndHour: Int,
    onDismiss: () -> Unit,
    onSave: (startHour: Int, endHour: Int) -> Unit,
) {
    var startHour by rememberSaveable(initialStartHour) { mutableIntStateOf(initialStartHour) }
    var endHour by rememberSaveable(initialEndHour) { mutableIntStateOf(initialEndHour) }
    val hours = remember { (0 until HOURS_IN_DAY).toList() }
    val hourFormatter = rememberHourFormatter()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.padding(Spacing.m).widthIn(max = DIALOG_MAX_WIDTH).heightIn(max = DIALOG_MAX_HEIGHT),
        ) {
            Column(
                modifier = Modifier.padding(Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Text(
                    text = stringResource(R.string.preferences_reminders_quiet_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    QuietHourChipGrid(
                        labelRes = R.string.preferences_reminders_quiet_start_label,
                        selectedHour = startHour,
                        testTagPrefix = "quiet_start_hour_",
                        hours = hours,
                        hourFormatter = hourFormatter,
                        onSelectHour = { startHour = it },
                    )
                    QuietHourChipGrid(
                        labelRes = R.string.preferences_reminders_quiet_end_label,
                        selectedHour = endHour,
                        testTagPrefix = "quiet_end_hour_",
                        hours = hours,
                        hourFormatter = hourFormatter,
                        onSelectHour = { endHour = it },
                    )
                }
                if (startHour == endHour) {
                    Text(
                        text = stringResource(R.string.preferences_reminders_quiet_same_hour_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.testTag("quiet_hours_same_hour_warning"),
                    )
                }
                QuietHoursDialogActions(
                    onDismiss = onDismiss,
                    onSave = { onSave(startHour, endHour) },
                )
            }
        }
    }
}

@Composable
private fun QuietHoursDialogActions(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.form_action_cancel))
        }
        TextButton(
            onClick = onSave,
            modifier = Modifier.testTag("quiet_hours_save_button"),
        ) {
            Text(stringResource(R.string.form_action_save))
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuietHourChipGrid(
    labelRes: Int,
    selectedHour: Int,
    testTagPrefix: String,
    hours: List<Int>,
    hourFormatter: DateTimeFormatter,
    onSelectHour: (Int) -> Unit,
) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.titleSmall,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        hours.forEach { hour ->
            FilterChip(
                selected = selectedHour == hour,
                onClick = { onSelectHour(hour) },
                label = { Text(formatHour(hour, hourFormatter)) },
                modifier =
                    Modifier
                        .sizeIn(minHeight = TouchTarget.minimum)
                        .testTag("$testTagPrefix$hour"),
            )
        }
    }
}

@Composable
private fun rememberHourFormatter(): DateTimeFormatter {
    val context = LocalContext.current
    val locale = DateFormatters.currentLocale()
    val is24Hour = DateFormat.is24HourFormat(context)
    return remember(locale, is24Hour) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        DateTimeFormatter.ofPattern(pattern, locale)
    }
}

private fun formatHour(
    hour: Int,
    formatter: DateTimeFormatter,
): String = LocalTime.of(hour.coerceIn(0, HOURS_IN_DAY - 1), 0).format(formatter)
