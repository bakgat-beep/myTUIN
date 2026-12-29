package com.mytuin.gardenplanner.ui.plants

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.plant.CultivarTraitResolver
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.dataOriginLabelRes
import com.mytuin.gardenplanner.ui.components.labels.droughtToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.fertilityRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.foodProductionCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.heatToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.maintenanceDemandLabelRes
import com.mytuin.gardenplanner.ui.components.labels.maturityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantRoleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.pollinationRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.salinityToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.shadeToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.waterloggingToleranceLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

@Composable
internal fun TaxonomyExtraFields(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.genus,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(genus = value) } },
            label = { Text(stringResource(R.string.plant_editor_genus_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("plant_editor_genus_input"),
        )
        OutlinedTextField(
            value = uiState.species,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(species = value) } },
            label = { Text(stringResource(R.string.plant_editor_species_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("plant_editor_species_input"),
        )
    }
}

@Composable
internal fun PlantRolesAndFoodSection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    val activeCount = uiState.selectedRoles.size + uiState.selectedFoodCategories.size
    var expanded by rememberSaveable { mutableStateOf(activeCount > 0) }
    CollapsibleEditorSectionCard(
        title = stringResource(R.string.plant_editor_section_roles_and_uses),
        summary =
            if (activeCount > 0) {
                stringResource(R.string.plant_editor_selected_count_format, activeCount)
            } else {
                stringResource(R.string.plant_editor_optional_hint)
            },
        expanded = expanded,
        onToggleExpand = { expanded = !expanded },
        testTag = "plant_editor_roles_section",
    ) {
        ExtraChipGroup(title = stringResource(R.string.plant_editor_roles_label)) {
            PlantRole.entries.filter { it != PlantRole.UNKNOWN }.forEach { role ->
                FilterChip(
                    selected = role in uiState.selectedRoles,
                    onClick = { viewModel.toggleRole(role) },
                    label = { Text(stringResource(plantRoleLabelRes(role))) },
                    modifier = Modifier.testTag("plant_editor_role_chip_${role.id}"),
                )
            }
        }
        ExtraChipGroup(title = stringResource(R.string.plant_editor_food_parts_label)) {
            FoodProductionCategory.entries.filter { it != FoodProductionCategory.UNKNOWN }.forEach { part ->
                FilterChip(
                    selected = part in uiState.selectedFoodCategories,
                    onClick = { viewModel.toggleFoodCategory(part) },
                    label = { Text(stringResource(foodProductionCategoryLabelRes(part))) },
                    modifier = Modifier.testTag("plant_editor_food_chip_${part.id}"),
                )
            }
        }
    }
}

@Composable
internal fun PlantTolerancesAndCareSection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    val selectedCount =
        listOfNotNull(
            uiState.maturity,
            uiState.maintenanceDemand,
            uiState.pollinationRequirement,
            uiState.fertilityRequirement,
            uiState.shadeTolerance,
            uiState.heatTolerance,
            uiState.droughtTolerance,
            uiState.salinityTolerance,
            uiState.waterloggingTolerance,
        ).size
    var expanded by rememberSaveable { mutableStateOf(selectedCount > 0) }
    CollapsibleEditorSectionCard(
        title = stringResource(R.string.plant_editor_section_tolerances_care),
        summary =
            if (selectedCount > 0) {
                stringResource(R.string.plant_editor_selected_count_format, selectedCount)
            } else {
                stringResource(R.string.plant_editor_optional_hint)
            },
        expanded = expanded,
        onToggleExpand = { expanded = !expanded },
        testTag = "plant_editor_tolerances_section",
    ) {
        CareAndPollinationChips(uiState = uiState, viewModel = viewModel)
        HorizontalDivider()
        ToleranceLevelChips(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun CareAndPollinationChips(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    ExtraChipGroup(title = stringResource(R.string.plant_detail_maturity_label)) {
        MaturityClassification.entries.filter { it != MaturityClassification.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.maturity == opt,
                onClick = { viewModel.toggleMaturity(opt) },
                label = { Text(stringResource(maturityLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_maintenance_label)) {
        MaintenanceDemand.entries.filter { it != MaintenanceDemand.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.maintenanceDemand == opt,
                onClick = { viewModel.toggleMaintenanceDemand(opt) },
                label = { Text(stringResource(maintenanceDemandLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_pollination_label)) {
        PollinationRequirement.entries.filter { it != PollinationRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.pollinationRequirement == opt,
                onClick = { viewModel.togglePollination(opt) },
                label = { Text(stringResource(pollinationRequirementLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_fertility_label)) {
        FertilityRequirement.entries.filter { it != FertilityRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.fertilityRequirement == opt,
                onClick = { viewModel.toggleFertility(opt) },
                label = { Text(stringResource(fertilityRequirementLabelRes(opt))) },
            )
        }
    }
}

@Composable
private fun ToleranceLevelChips(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    ExtraChipGroup(title = stringResource(R.string.plant_detail_shade_tolerance_label)) {
        ShadeTolerance.entries.filter { it != ShadeTolerance.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.shadeTolerance == opt,
                onClick = { viewModel.toggleShadeTolerance(opt) },
                label = { Text(stringResource(shadeToleranceLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_heat_tolerance_label)) {
        HeatTolerance.entries.filter { it != HeatTolerance.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.heatTolerance == opt,
                onClick = { viewModel.toggleHeatTolerance(opt) },
                label = { Text(stringResource(heatToleranceLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_drought_tolerance_label)) {
        DroughtTolerance.entries.filter { it != DroughtTolerance.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.droughtTolerance == opt,
                onClick = { viewModel.toggleDroughtTolerance(opt) },
                label = { Text(stringResource(droughtToleranceLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_salinity_tolerance_label)) {
        SalinityTolerance.entries.filter { it != SalinityTolerance.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.salinityTolerance == opt,
                onClick = { viewModel.toggleSalinityTolerance(opt) },
                label = { Text(stringResource(salinityToleranceLabelRes(opt))) },
            )
        }
    }
    ExtraChipGroup(title = stringResource(R.string.plant_detail_waterlogging_tolerance_label)) {
        WaterloggingTolerance.entries.filter { it != WaterloggingTolerance.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.waterloggingTolerance == opt,
                onClick = { viewModel.toggleWaterloggingTolerance(opt) },
                label = { Text(stringResource(waterloggingToleranceLabelRes(opt))) },
            )
        }
    }
}

@Composable
internal fun PlantInlineCultivarsSection(
    uiState: PlantEditorUiState,
    onAddClick: () -> Unit,
    onEditClick: (EditableCultivarItem) -> Unit,
    onRemoveClick: (EditableCultivarItem) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_cultivars_section"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.plant_detail_section_cultivars),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.plant_editor_cultivars_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onAddClick,
                    modifier = Modifier.testTag("plant_editor_add_cultivar_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.plant_detail_add_cultivar_action))
                }
            }
            if (uiState.cultivars.isEmpty()) {
                Text(
                    text = stringResource(R.string.plant_detail_no_cultivars),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.xs),
                )
            } else {
                uiState.cultivars.forEach { item ->
                    InlineCultivarRow(
                        item = item,
                        uiState = uiState,
                        onEdit = { onEditClick(item) },
                        onRemove = { onRemoveClick(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineCultivarRow(
    item: EditableCultivarItem,
    uiState: PlantEditorUiState,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val iconKind =
        PlantIconResolver.resolve(
            plantId = uiState.plantId,
            plantName = uiState.canonicalName.ifBlank { null },
            family = uiState.family.ifBlank { null },
            plantIconKey = uiState.iconKey,
            cultivarIconKey = item.draft.iconKey,
        )
    val summaryParts = buildCultivarSummaryParts(item.draft, uiState.unitSystem)
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_cultivar_row_${item.localId}"),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = TouchTarget.minimum)
                    .clickable(onClick = onEdit)
                    .padding(start = Spacing.s, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PlantIcon(kind = iconKind, modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.draft.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.existingCultivarId == null || item.dataOrigin != DataOrigin.BUILT_IN) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        if (item.existingCultivarId == null) {
                                            R.string.plant_editor_cultivar_new_badge
                                        } else {
                                            dataOriginLabelRes(item.dataOrigin)
                                        },
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (summaryParts.isNotEmpty()) {
                    Text(
                        text = summaryParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("plant_editor_cultivar_edit_${item.localId}"),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.cultivar_edit_action))
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("plant_editor_cultivar_delete_${item.localId}"),
            ) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cultivar_delete_action),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun buildCultivarSummaryParts(
    draft: CultivarDraft,
    unitSystem: UnitSystem,
): List<String> =
    buildList {
        when {
            draft.daysToMaturityMin != null && draft.daysToMaturityMax != null ->
                add("${draft.daysToMaturityMin}–${draft.daysToMaturityMax} d")
            draft.daysToMaturityTypical != null ->
                add("${draft.daysToMaturityTypical} d")
            draft.daysToMaturityMin != null -> add("${draft.daysToMaturityMin} d")
            draft.daysToMaturityMax != null -> add("${draft.daysToMaturityMax} d")
        }
        draft.spacingCm?.let { cm ->
            val text =
                if (unitSystem == UnitSystem.IMPERIAL) {
                    "${UnitConverter.formatNumber(UnitConverter.cmToInches(cm))} in"
                } else {
                    "${UnitConverter.formatNumber(cm)} cm"
                }
            add(text)
        }
        draft.description?.takeIf { it.isNotBlank() }?.let { add(it) }
    }

internal fun PlantEditorUiState.toPreviewPlant(): Plant =
    Plant(
        id = plantId ?: "draft_plant",
        canonicalName = canonicalName.ifBlank { "" },
        scientificName = scientificName.ifBlank { null },
        genus = genus.ifBlank { null },
        species = species.ifBlank { null },
        family = family.ifBlank { null },
        lifecycle = lifecycle,
        description = description.ifBlank { null },
        status = RecordStatus.ACTIVE,
        createdAt = 0L,
        updatedAt = 0L,
        growthRate = growthRate,
        supportRequirement = supportRequirement,
        lightRequirement = lightRequirement,
        shadeTolerance = shadeTolerance,
        temperatureClass = temperatureClass,
        frostSensitivity = frostSensitivity,
        heatTolerance = heatTolerance,
        droughtTolerance = droughtTolerance,
        salinityTolerance = salinityTolerance,
        waterloggingTolerance = waterloggingTolerance,
        maturity = maturity,
        maintenanceDemand = maintenanceDemand,
        pollinationRequirement = pollinationRequirement,
        containerSuitable = containerSuitable,
        fertilityRequirement = fertilityRequirement,
        toxicity = toxicity,
        dataOrigin = if (isBuiltInCopy) DataOrigin.BUILT_IN else DataOrigin.USER_CREATED,
        iconKey = iconKey,
    )

internal fun EditableCultivarItem.toOverride(): CultivarTraitOverride =
    CultivarTraitOverride(
        cultivarId = existingCultivarId ?: localId,
        daysToMaturityMin = draft.daysToMaturityMin,
        daysToMaturityMax = draft.daysToMaturityMax,
        daysToMaturityTypical = draft.daysToMaturityTypical,
        spacingCm = draft.spacingCm,
        matureHeightCm = draft.matureHeightCm,
        matureWidthCm = draft.matureWidthCm,
        frostSensitivity = draft.frostSensitivity,
        lightRequirement = draft.lightRequirement,
        growthHabit = draft.growthHabit,
        containerSuitable = draft.containerSuitable,
        diseaseResistanceNotes = draft.diseaseResistanceNotes,
        dataOrigin = dataOrigin,
    )

internal fun EditableCultivarItem.toResolvedTraits(previewPlant: Plant): ResolvedCultivarTraits {
    val cultivar =
        Cultivar(
            id = existingCultivarId ?: localId,
            plantId = previewPlant.id,
            name = draft.name,
            description = draft.description,
            notes = draft.notes,
            status = RecordStatus.ACTIVE,
            createdAt = 0L,
            updatedAt = 0L,
            dataOrigin = dataOrigin,
            iconKey = draft.iconKey,
        )
    return CultivarTraitResolver.resolve(
        cultivar = cultivar,
        parentPlant = previewPlant,
        override = toOverride(),
        numericFacts = emptyList(),
        multiValues = emptyList(),
    )
}

@Composable
private fun CollapsibleEditorSectionCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = TouchTarget.minimum)
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = Spacing.m, vertical = Spacing.s)
                        .testTag("${testTag}_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = Spacing.m, end = Spacing.m, bottom = Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtraChipGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            content()
        }
    }
}
