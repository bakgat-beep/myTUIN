package com.mytuin.gardenplanner.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.theme.Spacing

@Composable
private fun AddActionFabButton(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
        modifier = Modifier.testTag("add_action_fab"),
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.add_action_content_description),
        )
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddActionFab(
    initialSpaceId: String?,
    initialPlantInstanceId: String?,
    onNavigateToCreatePlant: () -> Unit,
    onNavigateToCreateGrowingSpace: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSources: () -> Unit,
    onNavigateToPreferences: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onOpenSoilDialog: () -> Unit,
    onQuickLogSaved: (QuickLogSavedResult, () -> Unit) -> Unit,
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var activeQuickLogKey by rememberSaveable { mutableStateOf<String?>(null) }
    val activeQuickLogMode = activeQuickLogKey?.let(::decodeQuickLogMode)

    AddActionFabButton(onClick = { showSheet = true })

    if (showSheet) {
        AddActionSheetModal(
            onDismiss = { showSheet = false },
            onSelectQuickLog = { mode ->
                showSheet = false
                activeQuickLogKey = encodeQuickLogMode(mode)
            },
            onNavigateToCreateGrowingSpace = {
                showSheet = false
                onNavigateToCreateGrowingSpace()
            },
            onNavigateToCreatePlant = {
                showSheet = false
                onNavigateToCreatePlant()
            },
            onOpenSoilDialog = {
                showSheet = false
                onOpenSoilDialog()
            },
            onNavigateToPlanner = {
                showSheet = false
                onNavigateToPlanner()
            },
            onNavigateToExperiments = {
                showSheet = false
                onNavigateToExperiments()
            },
            onNavigateToSources = {
                showSheet = false
                onNavigateToSources()
            },
            onNavigateToPreferences = {
                showSheet = false
                onNavigateToPreferences()
            },
            onNavigateToBackup = {
                showSheet = false
                onNavigateToBackup()
            },
        )
    }

    activeQuickLogMode?.let { mode ->
        QuickLogDialog(
            mode = mode,
            onDismiss = { activeQuickLogKey = null },
            initialSpaceId = initialSpaceId,
            initialPlantInstanceId = initialPlantInstanceId,
            onSavedResult = onQuickLogSaved,
        )
    }
}

private fun encodeQuickLogMode(mode: QuickLogMode): String =
    when (mode) {
        QuickLogMode.Water -> "water"
        QuickLogMode.Harvest -> "harvest"
        QuickLogMode.HarvestLoss -> "harvest_loss"
        QuickLogMode.Observe -> "observe"
        is QuickLogMode.GeneralActivity -> "activity:${mode.activityType.name}"
    }

private fun decodeQuickLogMode(key: String): QuickLogMode? =
    when {
        key == "water" -> QuickLogMode.Water
        key == "harvest" -> QuickLogMode.Harvest
        key == "harvest_loss" -> QuickLogMode.HarvestLoss
        key == "observe" -> QuickLogMode.Observe
        key.startsWith("activity:") -> {
            val typeName = key.removePrefix("activity:")
            ActivityType.entries.firstOrNull { it.name == typeName }?.let(QuickLogMode::GeneralActivity)
        }
        else -> null
    }

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddActionSheetModal(
    onDismiss: () -> Unit,
    onSelectQuickLog: (QuickLogMode) -> Unit,
    onNavigateToCreateGrowingSpace: () -> Unit,
    onNavigateToCreatePlant: () -> Unit,
    onOpenSoilDialog: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSources: () -> Unit,
    onNavigateToPreferences: () -> Unit,
    onNavigateToBackup: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        AddActionSheet(
            onSelectGrowingSpace = onNavigateToCreateGrowingSpace,
            onSelectPlant = onNavigateToCreatePlant,
            onSelectQuickLog = onSelectQuickLog,
            onOpenSoilDialog = onOpenSoilDialog,
            onSelectNewPlan = onNavigateToPlanner,
            onSelectExperiments = onNavigateToExperiments,
            onSelectSources = onNavigateToSources,
            onSelectPreferences = onNavigateToPreferences,
            onSelectBackup = onNavigateToBackup,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun AddActionSheet(
    onSelectGrowingSpace: () -> Unit,
    onSelectPlant: () -> Unit,
    onSelectQuickLog: (QuickLogMode) -> Unit,
    onOpenSoilDialog: () -> Unit,
    onSelectNewPlan: () -> Unit,
    onSelectExperiments: () -> Unit,
    onSelectSources: () -> Unit,
    onSelectPreferences: () -> Unit,
    onSelectBackup: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = stringResource(R.string.add_sheet_title),
            style = MaterialTheme.typography.titleLarge,
        )
        BuildSection(
            onSelectGrowingSpace = onSelectGrowingSpace,
            onSelectPlant = onSelectPlant,
        )
        QuickLogSection(onSelectQuickLog = onSelectQuickLog)
        ToolsSection(
            onOpenSoilDialog = onOpenSoilDialog,
            onSelectNewPlan = onSelectNewPlan,
            onSelectExperiments = onSelectExperiments,
            onSelectSources = onSelectSources,
            onSelectPreferences = onSelectPreferences,
            onSelectBackup = onSelectBackup,
        )
    }
}

@Composable
private fun BuildSection(
    onSelectGrowingSpace: () -> Unit,
    onSelectPlant: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SheetSectionLabel(R.string.add_section_build)
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            FilledTonalButton(
                onClick = onSelectGrowingSpace,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("add_option_growing_space"),
            ) {
                Icon(Icons.Filled.Yard, contentDescription = null, modifier = Modifier.size(Spacing.l))
                Spacer(Modifier.size(Spacing.xs))
                Text(stringResource(R.string.add_option_growing_space))
            }
            FilledTonalButton(
                onClick = onSelectPlant,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("add_option_plant"),
            ) {
                Icon(Icons.Filled.Eco, contentDescription = null, modifier = Modifier.size(Spacing.l))
                Spacer(Modifier.size(Spacing.xs))
                Text(stringResource(R.string.add_option_plant))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLogSection(onSelectQuickLog: (QuickLogMode) -> Unit) {
    val entries =
        listOf(
            Triple(R.string.add_option_water, Icons.Filled.WaterDrop, QuickLogMode.Water),
            Triple(R.string.add_option_harvest, Icons.Filled.Grass, QuickLogMode.Harvest),
            Triple(R.string.add_option_observe, Icons.Filled.Visibility, QuickLogMode.Observe),
            Triple(R.string.add_option_feed, Icons.Filled.Science, QuickLogMode.GeneralActivity(ActivityType.FEEDING)),
            Triple(R.string.add_option_prune, Icons.Filled.ContentCut, QuickLogMode.GeneralActivity(ActivityType.PRUNING)),
            Triple(
                R.string.add_option_intervention,
                Icons.Filled.Build,
                QuickLogMode.GeneralActivity(ActivityType.INTERVENTION),
            ),
            Triple(R.string.add_option_harvest_loss, Icons.Filled.Warning, QuickLogMode.HarvestLoss),
        )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SheetSectionLabel(R.string.add_section_log)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            entries.forEach { (labelRes, icon, mode) ->
                AssistChip(
                    onClick = { onSelectQuickLog(mode) },
                    label = { Text(stringResource(labelRes)) },
                    leadingIcon = {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(Spacing.l))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsSection(
    onOpenSoilDialog: () -> Unit,
    onSelectNewPlan: () -> Unit,
    onSelectExperiments: () -> Unit,
    onSelectSources: () -> Unit,
    onSelectPreferences: () -> Unit,
    onSelectBackup: () -> Unit,
) {
    val tools =
        listOf(
            Triple(R.string.add_option_soil, Icons.Filled.Layers, onOpenSoilDialog),
            Triple(R.string.add_option_new_plan, Icons.Filled.EditCalendar, onSelectNewPlan),
            Triple(R.string.experiments_screen_title, Icons.Filled.Science, onSelectExperiments),
            Triple(R.string.sources_screen_title, Icons.AutoMirrored.Filled.MenuBook, onSelectSources),
            Triple(R.string.settings_screen_title, Icons.Filled.Settings, onSelectPreferences),
            Triple(R.string.garden_detail_backup_action, Icons.Filled.ImportExport, onSelectBackup),
        )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SheetSectionLabel(R.string.add_section_tools)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            tools.forEach { (labelRes, icon, action) ->
                OutlinedButton(onClick = action) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(Spacing.l))
                    Spacer(Modifier.size(Spacing.xs))
                    Text(stringResource(labelRes))
                }
            }
        }
    }
}

@Composable
private fun SheetSectionLabel(labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
