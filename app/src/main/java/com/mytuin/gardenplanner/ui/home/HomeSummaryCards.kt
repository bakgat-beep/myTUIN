package com.mytuin.gardenplanner.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.labels.seasonLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

private const val SUMMARY_BORDER_ALPHA = 0.25f

@Composable
internal fun GardenSummaryCard(
    state: HomeUiState.Ready,
    onClick: () -> Unit,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val garden = state.garden
    val spacesText = pluralStringResource(R.plurals.home_space_count, state.activeSpacesCount, state.activeSpacesCount)
    val plantsText = pluralStringResource(R.plurals.home_plant_count, state.activePlantsCount, state.activePlantsCount)
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_open_garden_details_cd),
                    onClick = onClick,
                ).testTag("home_garden_summary_card"),
        colors = PaperCardDefaults.botanicalWashColors(),
        border = PaperCardDefaults.hairlineBorder(MaterialTheme.colorScheme.primary.copy(alpha = SUMMARY_BORDER_ALPHA)),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            GardenSummaryHeader(
                garden = garden,
                allGardens = state.allGardens,
                onSelectGarden = onSelectGarden,
                onCreateNewGarden = onCreateNewGarden,
                onOpenSettings = onOpenSettings,
            )
            if (!garden.description.isNullOrBlank()) {
                Text(
                    text = garden.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.home_summary_counts_format,
                            spacesText,
                            plantsText,
                            stringResource(seasonLabelRes(state.currentSeason)),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (garden.status != RecordStatus.ACTIVE) {
                Text(
                    text = stringResource(statusLabelRes(garden.status)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GardenSummaryHeader(
    garden: Garden,
    allGardens: List<Garden>,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = garden.name,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier =
                        Modifier
                            .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                            .testTag("home_garden_switcher_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = stringResource(R.string.home_switch_garden_cd),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                GardenSwitcherMenu(
                    expanded = menuExpanded,
                    currentGardenId = garden.id,
                    gardens = allGardens,
                    onDismiss = { menuExpanded = false },
                    onSelectGarden = { id ->
                        menuExpanded = false
                        onSelectGarden(id)
                    },
                    onCreateNewGarden = {
                        menuExpanded = false
                        onCreateNewGarden()
                    },
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier =
                    Modifier
                        .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                        .testTag("home_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_open_cd),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun GardenSwitcherMenu(
    expanded: Boolean,
    currentGardenId: String,
    gardens: List<Garden>,
    onDismiss: () -> Unit,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        gardens.forEach { item ->
            DropdownMenuItem(
                text = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon =
                    if (item.id == currentGardenId) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                onClick = { onSelectGarden(item.id) },
                modifier = Modifier.testTag("home_garden_switch_${item.id}"),
            )
        }
        if (gardens.isNotEmpty()) {
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.home_create_new_garden)) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
            onClick = onCreateNewGarden,
            modifier = Modifier.testTag("home_create_new_garden_item"),
        )
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickToolsRow(
    onNavigateToPlanner: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSources: () -> Unit,
    onNavigateToHarvestAnalytics: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        PaperQuickToolChip(R.string.home_quick_calendar, Icons.Filled.CalendarMonth, "home_calendar_shortcut", onNavigateToCalendar)
        PaperQuickToolChip(R.string.home_quick_harvest, Icons.Filled.Spa, "home_harvest_shortcut", onNavigateToHarvestAnalytics)
        PaperQuickToolChip(R.string.home_quick_journal, Icons.Filled.AutoStories, "home_journal_shortcut", onNavigateToJournal)
        PaperQuickToolChip(R.string.home_action_what_to_grow, Icons.Filled.EditCalendar, "home_planner_shortcut", onNavigateToPlanner)
        PaperQuickToolChip(R.string.soil_overview_title, Icons.Filled.Layers, "home_soil_shortcut", onNavigateToSoil)
        PaperQuickToolChip(R.string.unified_history_action_short, Icons.Filled.History, "home_history_shortcut", onNavigateToHistory)
        PaperQuickToolChip(R.string.experiments_action_short, Icons.Filled.Science, "home_experiments_shortcut", onNavigateToExperiments)
        PaperQuickToolChip(R.string.home_tool_sources, Icons.AutoMirrored.Filled.MenuBook, "home_sources_shortcut", onNavigateToSources)
    }
}

@Composable
private fun PaperQuickToolChip(
    @StringRes labelRes: Int,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(labelRes)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        colors =
            AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                labelColor = MaterialTheme.colorScheme.onSurface,
                leadingIconContentColor = MaterialTheme.colorScheme.primary,
            ),
        border =
            AssistChipDefaults.assistChipBorder(
                enabled = true,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
internal fun SetupChecklistCard(
    steps: List<SetupStepItem>,
    onStepClick: (SetupStepKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val completedCount = steps.count { it.isComplete }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_setup_checklist"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_setup_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.home_setup_progress_format, completedCount, steps.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("home_setup_hide_button"),
                ) {
                    Text(stringResource(R.string.home_setup_hide))
                }
            }
            steps.forEach { step ->
                SetupStepRow(step = step, onClick = { onStepClick(step.kind) })
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    step: SetupStepItem,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (step.isComplete) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription =
                stringResource(
                    if (step.isComplete) R.string.home_setup_step_done_cd else R.string.home_setup_step_todo_cd,
                ),
            tint = if (step.isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(setupStepTitleRes(step.kind)), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = stringResource(setupStepSubtitleRes(step.kind)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@StringRes
private fun setupStepTitleRes(kind: SetupStepKind): Int =
    when (kind) {
        SetupStepKind.LOCATION -> R.string.home_setup_step_location_title
        SetupStepKind.GROWING_SPACE -> R.string.home_setup_step_space_title
        SetupStepKind.SOIL_CONDITION -> R.string.home_setup_step_soil_title
        SetupStepKind.ADD_PLANT -> R.string.home_setup_step_plant_title
    }

@StringRes
private fun setupStepSubtitleRes(kind: SetupStepKind): Int =
    when (kind) {
        SetupStepKind.LOCATION -> R.string.home_setup_step_location_subtitle
        SetupStepKind.GROWING_SPACE -> R.string.home_setup_step_space_subtitle
        SetupStepKind.SOIL_CONDITION -> R.string.home_setup_step_soil_subtitle
        SetupStepKind.ADD_PLANT -> R.string.home_setup_step_plant_subtitle
    }

@StringRes
private fun statusLabelRes(status: RecordStatus): Int =
    when (status) {
        RecordStatus.DRAFT -> R.string.home_garden_summary_status_draft
        RecordStatus.ACTIVE -> R.string.home_garden_summary_status_active
        RecordStatus.INACTIVE -> R.string.home_garden_summary_status_inactive
        RecordStatus.DEPRECATED -> R.string.home_garden_summary_status_deprecated
        RecordStatus.ARCHIVED -> R.string.home_garden_summary_status_archived
    }
