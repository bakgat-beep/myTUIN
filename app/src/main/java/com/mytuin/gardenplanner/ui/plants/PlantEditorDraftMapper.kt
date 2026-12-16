package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.usecases.plant.NumericRangeDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantProblemLinkDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantRelationshipDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantSourceDraft
import com.mytuin.gardenplanner.domain.usecases.plant.TemporalWindowDraft
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind

internal sealed interface DraftBuildResult {
    data class Valid(
        val draft: PlantDraft,
    ) : DraftBuildResult

    data class Invalid(
        val errorMessage: String,
    ) : DraftBuildResult
}

internal object PlantEditorDraftMapper {
    private const val MIN_PH = 0.0
    private const val MAX_PH = 14.0
    private const val MIN_TEMP_C = -60.0
    private const val MAX_TEMP_C = 80.0
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12

    fun buildDraft(state: PlantEditorUiState): DraftBuildResult {
        val errors = mutableListOf<String>()
        val metrics = parseEditorMetrics(state, errors)
        if (errors.isNotEmpty()) {
            return DraftBuildResult.Invalid(errors.first())
        }
        return DraftBuildResult.Valid(assembleDraft(state, metrics))
    }

    private fun assembleDraft(
        state: PlantEditorUiState,
        metrics: ParsedEditorMetrics,
    ): PlantDraft =
        PlantDraft(
            plantId = state.plantId,
            builtInSaveMode = state.builtInSaveMode,
            canonicalName = state.canonicalName,
            scientificName = state.scientificName,
            family = state.family,
            lifecycle = state.lifecycle,
            description = state.description,
            aliases =
                state.aliasesText
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() },
            lightRequirement = state.lightRequirement,
            temperatureClass = state.temperatureClass,
            frostSensitivity = state.frostSensitivity,
            containerSuitable = state.containerSuitable,
            growthRate = state.growthRate,
            supportRequirement = state.supportRequirement,
            waterRequirement = state.waterRequirement,
            toxicity = state.toxicity,
            toxicParts = state.selectedToxicParts.toList(),
            growthHabits = state.selectedHabits.toList(),
            roles = state.preservedRoles,
            foodProductionCategories = state.preservedFoodProductionCategories,
            propagationMethods = state.selectedPropagationMethods.toList(),
            preservationMethods = state.selectedPreservationMethods.toList(),
            rotationGroupId = state.selectedRotationGroupId,
            spacingCm = metrics.spacing?.let { NumericRangeDraft(typicalValue = it) },
            matureHeightCm = metrics.height?.let { NumericRangeDraft(typicalValue = it) },
            daysToMaturity = metrics.dtmRange,
            preferredPh = metrics.phRange,
            temperatureRangeC = metrics.tempRange,
            sowingWindow = metrics.sowWindow,
            harvestWindow = metrics.harvestWindow,
            transplantingWindow = state.preservedTransplantingWindow,
            notes = buildNotesMap(state),
            relationships =
                state.relationships.map {
                    PlantRelationshipDraft(
                        relatedPlantId = it.relatedPlantId,
                        relationshipType = it.relationshipType,
                        reason = it.reason,
                        sourceId = it.sourceId,
                    )
                },
            problemLinks = state.problemLinks.map { it.toDraft() },
            sourceAttributions = state.sourceAttributions.map { it.toDraft() },
            activeGardenId = state.activeGardenId,
        )

    private fun buildNotesMap(state: PlantEditorUiState): Map<PlantNoteKind, String> =
        linkedMapOf(
            PlantNoteKind.SAFETY_NOTES to state.safetyNotes,
            PlantNoteKind.OTHER_MAINTENANCE to state.careNotes,
            PlantNoteKind.CULINARY_USES to state.culinaryNotes,
        )

    private fun EditableProblemItem.toDraft(): PlantProblemLinkDraft =
        PlantProblemLinkDraft(
            existingProblemId = existingProblemId,
            title = title,
            category = category,
            relationshipType = relationshipType,
            severity = severity,
            preventionNotes = preventionNotes,
            sourceId = sourceId,
        )

    private fun EditableSourceItem.toDraft(): PlantSourceDraft =
        PlantSourceDraft(
            existingSourceId = existingSourceId,
            title = title,
            authorOrOrganisation = authorOrOrganisation,
            sourceType = sourceType,
            sourceRelationship = sourceRelationship,
            url = url,
            status = status,
            geographicScope = geographicScope,
            notes = notes,
        )

    private class ParsedEditorMetrics(
        val spacing: Double?,
        val height: Double?,
        val dtmRange: NumericRangeDraft?,
        val phRange: NumericRangeDraft?,
        val tempRange: NumericRangeDraft?,
        val sowWindow: TemporalWindowDraft?,
        val harvestWindow: TemporalWindowDraft?,
    )

    private fun parseEditorMetrics(
        state: PlantEditorUiState,
        errors: MutableList<String>,
    ): ParsedEditorMetrics {
        val spacing = collectPositiveDouble(state.spacingCm, "Spacing (cm)", errors)
        val height = collectPositiveDouble(state.matureHeightCm, "Mature height (cm)", errors)
        val dtmMin = collectPositiveInt(state.daysToMaturityMin, "Min days to maturity", errors)
        val dtmMax = collectPositiveInt(state.daysToMaturityMax, "Max days to maturity", errors)
        val phMin = collectDoubleInRange(state.preferredPhMin, "Preferred pH min", MIN_PH, MAX_PH, errors)
        val phMax = collectDoubleInRange(state.preferredPhMax, "Preferred pH max", MIN_PH, MAX_PH, errors)
        val tempMin = collectDoubleInRange(state.temperatureMinC, "Min temperature (°C)", MIN_TEMP_C, MAX_TEMP_C, errors)
        val tempMax = collectDoubleInRange(state.temperatureMaxC, "Max temperature (°C)", MIN_TEMP_C, MAX_TEMP_C, errors)
        val sowStart = collectIntInRange(state.sowingStartMonth, "Sow start month", MIN_MONTH, MAX_MONTH, errors)
        val sowEnd = collectIntInRange(state.sowingEndMonth, "Sow end month", MIN_MONTH, MAX_MONTH, errors)
        val harvStart = collectIntInRange(state.harvestStartMonth, "Harvest start month", MIN_MONTH, MAX_MONTH, errors)
        val harvEnd = collectIntInRange(state.harvestEndMonth, "Harvest end month", MIN_MONTH, MAX_MONTH, errors)
        validateMinMaxOrder(dtmMin, dtmMax, "Min days to maturity cannot exceed max days to maturity.", errors)
        validateMinMaxOrder(phMin, phMax, "Preferred pH min cannot exceed preferred pH max.", errors)
        validateMinMaxOrder(tempMin, tempMax, "Min temperature cannot exceed max temperature.", errors)
        return ParsedEditorMetrics(
            spacing = spacing,
            height = height,
            dtmRange = intRangeOrNull(dtmMin, dtmMax),
            phRange = doubleRangeOrNull(phMin, phMax),
            tempRange = doubleRangeOrNull(tempMin, tempMax),
            sowWindow = windowOrNull(sowStart, sowEnd),
            harvestWindow = windowOrNull(harvStart, harvEnd),
        )
    }

    private fun <T : Comparable<T>> validateMinMaxOrder(
        min: T?,
        max: T?,
        message: String,
        errors: MutableList<String>,
    ) {
        if (min != null && max != null && min > max) {
            errors += message
        }
    }

    private fun intRangeOrNull(
        min: Int?,
        max: Int?,
    ): NumericRangeDraft? = if (min != null || max != null) NumericRangeDraft(min?.toDouble(), max?.toDouble()) else null

    private fun doubleRangeOrNull(
        min: Double?,
        max: Double?,
    ): NumericRangeDraft? = if (min != null || max != null) NumericRangeDraft(minValue = min, maxValue = max) else null

    private fun windowOrNull(
        start: Int?,
        end: Int?,
    ): TemporalWindowDraft? = if (start != null || end != null) TemporalWindowDraft(start, end) else null

    private fun collectPositiveDouble(
        raw: String,
        label: String,
        errors: MutableList<String>,
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseFiniteDouble(trimmed)
        return when {
            parsed == null -> {
                errors += "$label must be a valid number."
                null
            }
            parsed <= 0.0 -> {
                errors += "$label must be greater than zero."
                null
            }
            else -> parsed
        }
    }

    private fun collectDoubleInRange(
        raw: String,
        label: String,
        min: Double,
        max: Double,
        errors: MutableList<String>,
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseFiniteDouble(trimmed)
        return when {
            parsed == null -> {
                errors += "$label must be a valid number."
                null
            }
            parsed !in min..max -> {
                errors += "$label must be between $min and $max."
                null
            }
            else -> parsed
        }
    }

    private fun collectPositiveInt(
        raw: String,
        label: String,
        errors: MutableList<String>,
    ): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseInt(trimmed)
        return when {
            parsed == null -> {
                errors += "$label must be a whole number."
                null
            }
            parsed <= 0 -> {
                errors += "$label must be greater than zero."
                null
            }
            else -> parsed
        }
    }

    private fun collectIntInRange(
        raw: String,
        label: String,
        min: Int,
        max: Int,
        errors: MutableList<String>,
    ): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseInt(trimmed)
        return when {
            parsed == null -> {
                errors += "$label must be a whole number."
                null
            }
            parsed !in min..max -> {
                errors += "$label must be between $min and $max."
                null
            }
            else -> parsed
        }
    }
}
