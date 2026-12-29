package com.mytuin.gardenplanner.ui.plants

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.usecases.plant.NumericRangeDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantProblemLinkDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantRelationshipDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantSourceDraft
import com.mytuin.gardenplanner.domain.usecases.plant.TemporalWindowDraft
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity

internal sealed interface DraftBuildResult {
    data class Valid(
        val draft: PlantDraft,
    ) : DraftBuildResult

    data class Invalid(
        val errorMessage: String,
        val localizedError: PlantEditorErrorSpec? = null,
    ) : DraftBuildResult
}

internal object PlantEditorDraftMapper {
    private const val MIN_PH = 0.0
    private const val MAX_PH = 14.0
    private const val MIN_TEMP_C = -60.0
    private const val MAX_TEMP_C = 80.0
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12
    private val UI_NUMERIC_FACT_KINDS =
        setOf(
            PlantNumericFactKind.SPACING,
            PlantNumericFactKind.MATURE_HEIGHT,
            PlantNumericFactKind.DAYS_TO_MATURITY,
            PlantNumericFactKind.PREFERRED_PH,
            PlantNumericFactKind.MINIMUM_TEMPERATURE,
            PlantNumericFactKind.MAXIMUM_TEMPERATURE,
        )
    private val UI_TEMPORAL_FACT_KINDS =
        setOf(
            PlantTemporalFactKind.SOWING_PERIOD,
            PlantTemporalFactKind.HARVEST_PERIOD,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
        )
    private val UI_NOTE_KINDS =
        setOf(
            PlantNoteKind.SAFETY_NOTES,
            PlantNoteKind.OTHER_MAINTENANCE,
            PlantNoteKind.CULINARY_USES,
        )

    private data class ValidationIssueSpec(
        val message: String,
        val localized: PlantEditorErrorSpec,
    )

    fun buildDraft(state: PlantEditorUiState): DraftBuildResult {
        val errors = mutableListOf<ValidationIssueSpec>()
        val metrics = parseEditorMetrics(state, errors)
        if (errors.isNotEmpty()) {
            val first = errors.first()
            return DraftBuildResult.Invalid(first.message, first.localized)
        }
        return DraftBuildResult.Valid(assembleDraft(state, metrics))
    }

    private fun assembleDraft(
        state: PlantEditorUiState,
        metrics: ParsedEditorMetrics,
    ): PlantDraft {
        val origMinTemp = state.preservedNumericFacts[PlantNumericFactKind.MINIMUM_TEMPERATURE]
        val origMaxTemp = state.preservedNumericFacts[PlantNumericFactKind.MAXIMUM_TEMPERATURE]
        val minTempUnchanged = state.temperatureMinC.trim() == state.initialTempMinText
        val maxTempUnchanged = state.temperatureMaxC.trim() == state.initialTempMaxText
        return PlantDraft(
            plantId = state.plantId,
            builtInSaveMode = state.builtInSaveMode,
            canonicalName = state.canonicalName,
            scientificName = state.scientificName,
            genus = state.genus,
            species = state.species,
            family = state.family,
            lifecycle = state.lifecycle,
            description = state.description,
            iconKey = state.iconKey,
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
            maturity = state.maturity,
            maintenanceDemand = state.maintenanceDemand,
            pollinationRequirement = state.pollinationRequirement,
            fertilityRequirement = state.fertilityRequirement,
            shadeTolerance = state.shadeTolerance,
            heatTolerance = state.heatTolerance,
            droughtTolerance = state.droughtTolerance,
            salinityTolerance = state.salinityTolerance,
            waterloggingTolerance = state.waterloggingTolerance,
            waterRequirement = state.waterRequirement,
            toxicity = state.toxicity,
            toxicParts =
                if (state.toxicity == null || state.toxicity == Toxicity.NON_TOXIC) {
                    emptyList()
                } else {
                    state.selectedToxicParts.toList()
                },
            growthHabits = state.selectedHabits.toList(),
            roles = state.selectedRoles.toList(),
            foodProductionCategories = state.selectedFoodCategories.toList(),
            propagationMethods = state.selectedPropagationMethods.toList(),
            preservationMethods = state.selectedPreservationMethods.toList(),
            rotationGroupId = state.selectedRotationGroupId,
            spacingCm = metrics.spacingRange,
            matureHeightCm = metrics.heightRange,
            daysToMaturity = metrics.dtmRange,
            preferredPh = metrics.phRange,
            temperatureRangeC = metrics.tempRange,
            sowingWindow = metrics.sowWindow,
            harvestWindow = metrics.harvestWindow,
            transplantingWindow = metrics.transplantWindow,
            notes = buildNotesMap(state),
            relationships = mapRelationshipsDraft(state.relationships),
            problemLinks = state.problemLinks.map { it.toDraft() },
            sourceAttributions = state.sourceAttributions.map { it.toDraft() },
            activeGardenId = state.activeGardenId,
            minTemperatureTypical = if (minTempUnchanged) origMinTemp?.typicalValue else null,
            maxTemperatureTypical = if (maxTempUnchanged) origMaxTemp?.typicalValue else null,
            minTemperatureNotes = origMinTemp?.notes,
            maxTemperatureNotes = origMaxTemp?.notes,
            preservedMultiValueNotes = buildMultiValueNotesMap(state.preservedMultiValues),
            preservedMultiValues = buildPreservedMultiValues(state),
            preservedNumericFacts = state.preservedNumericFacts.values.filter { it.factKind !in UI_NUMERIC_FACT_KINDS },
            preservedTemporalFacts = state.preservedTemporalFacts.values.filter { it.factKind !in UI_TEMPORAL_FACT_KINDS },
            inlineCultivars =
                when {
                    state.isBuiltInCopy && state.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY -> null
                    state.isBuiltInCopy && state.builtInSaveMode == BuiltInSaveMode.CLONE_AS_CUSTOM ->
                        state.cultivars.map { it.draft.copy(cultivarId = null) }
                    else -> state.cultivars.filter { it.isDirty }.map { it.draft }
                },
            removedCultivarIds =
                if (state.isBuiltInCopy &&
                    (
                        state.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY ||
                            state.builtInSaveMode == BuiltInSaveMode.CLONE_AS_CUSTOM
                    )
                ) {
                    emptyList()
                } else {
                    state.removedCultivarIds.toList()
                },
        )
    }

    private fun mapRelationshipsDraft(items: List<EditableRelationshipItem>): List<PlantRelationshipDraft> =
        items.map {
            PlantRelationshipDraft(
                relatedPlantId = it.relatedPlantId,
                relationshipType = it.relationshipType,
                reason = it.reason,
                sourceId = it.sourceId,
            )
        }

    private fun buildNotesMap(state: PlantEditorUiState): Map<PlantNoteKind, String> {
        val map = linkedMapOf<PlantNoteKind, String>()
        state.preservedNotes.forEach { (kind, note) ->
            if (kind !in UI_NOTE_KINDS) {
                map[kind] = note.text
            }
        }
        map[PlantNoteKind.SAFETY_NOTES] = state.safetyNotes
        map[PlantNoteKind.OTHER_MAINTENANCE] = state.careNotes
        map[PlantNoteKind.CULINARY_USES] = state.culinaryNotes
        return map
    }

    private fun buildMultiValueNotesMap(values: List<PlantMultiValue>): Map<Pair<PlantMultiValueKind, String>, String> {
        val map = linkedMapOf<Pair<PlantMultiValueKind, String>, String>()
        values.forEach { mv ->
            val note = mv.notes ?: return@forEach
            val key =
                when (mv) {
                    is PlantMultiValue.Role -> PlantMultiValueKind.PLANT_ROLE to mv.role.id
                    is PlantMultiValue.FoodProduction -> PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY to mv.category.id
                    is PlantMultiValue.Habit -> PlantMultiValueKind.GROWTH_HABIT to mv.habit.id
                    is PlantMultiValue.Propagation -> PlantMultiValueKind.PROPAGATION_METHOD to mv.method.id
                    is PlantMultiValue.Preservation -> PlantMultiValueKind.PRESERVATION_METHOD to mv.method.id
                    is PlantMultiValue.Toxic -> PlantMultiValueKind.TOXIC_PART to mv.part.id
                    is PlantMultiValue.WaterRequirementLevel -> PlantMultiValueKind.WATER_REQUIREMENT to mv.requirement.id
                    is PlantMultiValue.Rotation -> PlantMultiValueKind.ROTATION_GROUP to mv.rotationGroupId
                    else -> null
                }
            if (key != null) map[key] = note
        }
        return map
    }

    private fun buildPreservedMultiValues(state: PlantEditorUiState): List<PlantMultiValue> =
        state.preservedMultiValues.filter { mv ->
            when (mv) {
                is PlantMultiValue.WaterRequirementLevel ->
                    mv.requirement != state.initialPrimaryWaterRequirement && mv.requirement != state.waterRequirement
                is PlantMultiValue.Rotation ->
                    mv.rotationGroupId != state.initialPrimaryRotationGroupId && mv.rotationGroupId != state.selectedRotationGroupId
                is PlantMultiValue.Root,
                is PlantMultiValue.Growing,
                is PlantMultiValue.Stock,
                is PlantMultiValue.PreferredSoil,
                is PlantMultiValue.SoilDrainagePreference,
                is PlantMultiValue.Support,
                -> true
                else -> false
            }
        }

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
        val spacingRange: NumericRangeDraft?,
        val heightRange: NumericRangeDraft?,
        val dtmRange: NumericRangeDraft?,
        val phRange: NumericRangeDraft?,
        val tempRange: NumericRangeDraft?,
        val sowWindow: TemporalWindowDraft?,
        val transplantWindow: TemporalWindowDraft?,
        val harvestWindow: TemporalWindowDraft?,
    )

    private fun parseEditorMetrics(
        state: PlantEditorUiState,
        errors: MutableList<ValidationIssueSpec>,
    ): ParsedEditorMetrics {
        val spacing = collectPositiveDouble(state.spacingCm, "Spacing (cm)", R.string.plant_editor_spacing_label, errors)
        val height = collectPositiveDouble(state.matureHeightCm, "Mature height (cm)", R.string.plant_editor_height_label, errors)
        val dtmMin = collectPositiveInt(state.daysToMaturityMin, "Min days to maturity", R.string.plant_editor_dtm_min_label, errors)
        val dtmMax = collectPositiveInt(state.daysToMaturityMax, "Max days to maturity", R.string.plant_editor_dtm_max_label, errors)
        val phMin =
            collectDoubleInRange(
                state.preferredPhMin,
                "Preferred pH min",
                R.string.plant_editor_ph_min_label,
                MIN_PH,
                MAX_PH,
                errors,
            )
        val phMax =
            collectDoubleInRange(
                state.preferredPhMax,
                "Preferred pH max",
                R.string.plant_editor_ph_max_label,
                MIN_PH,
                MAX_PH,
                errors,
            )
        val tempRange = parseTemperatureAndValidateOrders(state, dtmMin, dtmMax, phMin, phMax, errors)
        val (sowWindow, transplantWindow, harvestWindow) = parseEditorWindows(state, errors)
        return buildParsedMetrics(
            state,
            spacing,
            height,
            dtmMin,
            dtmMax,
            phMin,
            phMax,
            tempRange,
            sowWindow,
            transplantWindow,
            harvestWindow,
        )
    }

    private fun parseTemperatureAndValidateOrders(
        state: PlantEditorUiState,
        dtmMin: Int?,
        dtmMax: Int?,
        phMin: Double?,
        phMax: Double?,
        errors: MutableList<ValidationIssueSpec>,
    ): NumericRangeDraft? {
        val tempMin =
            collectDoubleInRange(
                state.temperatureMinC,
                "Min temperature (°C)",
                R.string.plant_editor_temp_min_label,
                MIN_TEMP_C,
                MAX_TEMP_C,
                errors,
            )
        val tempMax =
            collectDoubleInRange(
                state.temperatureMaxC,
                "Max temperature (°C)",
                R.string.plant_editor_temp_max_label,
                MIN_TEMP_C,
                MAX_TEMP_C,
                errors,
            )
        validateMinMaxOrder(
            dtmMin,
            dtmMax,
            "Min days to maturity cannot exceed max days to maturity.",
            R.string.plant_editor_error_dtm_order,
            errors,
        )
        validateMinMaxOrder(
            phMin,
            phMax,
            "Preferred pH min cannot exceed preferred pH max.",
            R.string.plant_editor_error_ph_order,
            errors,
        )
        validateMinMaxOrder(
            tempMin,
            tempMax,
            "Min temperature cannot exceed max temperature.",
            R.string.plant_editor_error_temp_order,
            errors,
        )
        return doubleRangeOrNull(tempMin, tempMax)
    }

    @Suppress("LongParameterList")
    private fun buildParsedMetrics(
        state: PlantEditorUiState,
        spacing: Double?,
        height: Double?,
        dtmMin: Int?,
        dtmMax: Int?,
        phMin: Double?,
        phMax: Double?,
        tempRange: NumericRangeDraft?,
        sowWindow: TemporalWindowDraft?,
        transplantWindow: TemporalWindowDraft?,
        harvestWindow: TemporalWindowDraft?,
    ): ParsedEditorMetrics =
        ParsedEditorMetrics(
            spacingRange =
                buildScalarRange(
                    parsedValue = spacing,
                    rawText = state.spacingCm,
                    initialText = state.initialSpacingText,
                    original = state.preservedNumericFacts[PlantNumericFactKind.SPACING],
                ),
            heightRange =
                buildScalarRange(
                    parsedValue = height,
                    rawText = state.matureHeightCm,
                    initialText = state.initialMatureHeightText,
                    original = state.preservedNumericFacts[PlantNumericFactKind.MATURE_HEIGHT],
                ),
            dtmRange =
                buildBoundRange(
                    minVal = dtmMin?.toDouble(),
                    maxVal = dtmMax?.toDouble(),
                    unchanged =
                        state.daysToMaturityMin.trim() == state.initialDtmMinText &&
                            state.daysToMaturityMax.trim() == state.initialDtmMaxText,
                    original = state.preservedNumericFacts[PlantNumericFactKind.DAYS_TO_MATURITY],
                ),
            phRange =
                buildBoundRange(
                    minVal = phMin,
                    maxVal = phMax,
                    unchanged =
                        state.preferredPhMin.trim() == state.initialPhMinText &&
                            state.preferredPhMax.trim() == state.initialPhMaxText,
                    original = state.preservedNumericFacts[PlantNumericFactKind.PREFERRED_PH],
                ),
            tempRange = tempRange,
            sowWindow = sowWindow,
            transplantWindow = transplantWindow,
            harvestWindow = harvestWindow,
        )

    private fun parseEditorWindows(
        state: PlantEditorUiState,
        errors: MutableList<ValidationIssueSpec>,
    ): Triple<TemporalWindowDraft?, TemporalWindowDraft?, TemporalWindowDraft?> =
        Triple(
            parseSowWindow(state, errors),
            parseTransplantWindow(state, errors),
            parseHarvestWindow(state, errors),
        )

    private fun parseSowWindow(
        state: PlantEditorUiState,
        errors: MutableList<ValidationIssueSpec>,
    ): TemporalWindowDraft? {
        val sowStart =
            collectIntInRange(
                state.sowingStartMonth,
                "Sow start month",
                R.string.plant_editor_sow_start_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        val sowEnd =
            collectIntInRange(
                state.sowingEndMonth,
                "Sow end month",
                R.string.plant_editor_sow_end_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        if (
            (sowStart == null) != (sowEnd == null) &&
            state.sowingStartMonth.isNotBlank() != state.sowingEndMonth.isNotBlank()
        ) {
            errors +=
                ValidationIssueSpec(
                    message = "Enter both sow start and end months.",
                    localized = PlantEditorErrorSpec(R.string.plant_editor_error_sow_window_incomplete),
                )
        }
        return buildWindow(
            start = sowStart,
            end = sowEnd,
            unchanged =
                state.sowingStartMonth.trim() == state.initialSowStartText &&
                    state.sowingEndMonth.trim() == state.initialSowEndText,
            original = state.preservedTemporalFacts[PlantTemporalFactKind.SOWING_PERIOD],
        )
    }

    private fun parseHarvestWindow(
        state: PlantEditorUiState,
        errors: MutableList<ValidationIssueSpec>,
    ): TemporalWindowDraft? {
        val harvStart =
            collectIntInRange(
                state.harvestStartMonth,
                "Harvest start month",
                R.string.plant_editor_harvest_start_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        val harvEnd =
            collectIntInRange(
                state.harvestEndMonth,
                "Harvest end month",
                R.string.plant_editor_harvest_end_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        if (
            (harvStart == null) != (harvEnd == null) &&
            errors.none { it.localized.resId == R.string.plant_editor_error_sow_window_incomplete } &&
            state.harvestStartMonth.isNotBlank() != state.harvestEndMonth.isNotBlank()
        ) {
            errors +=
                ValidationIssueSpec(
                    message = "Enter both harvest start and end months.",
                    localized = PlantEditorErrorSpec(R.string.plant_editor_error_harvest_window_incomplete),
                )
        }
        return buildWindow(
            start = harvStart,
            end = harvEnd,
            unchanged =
                state.harvestStartMonth.trim() == state.initialHarvestStartText &&
                    state.harvestEndMonth.trim() == state.initialHarvestEndText,
            original = state.preservedTemporalFacts[PlantTemporalFactKind.HARVEST_PERIOD],
        )
    }

    private fun parseTransplantWindow(
        state: PlantEditorUiState,
        errors: MutableList<ValidationIssueSpec>,
    ): TemporalWindowDraft? {
        val start =
            collectIntInRange(
                state.transplantStartMonth,
                "Transplant start month",
                R.string.plant_editor_transplant_start_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        val end =
            collectIntInRange(
                state.transplantEndMonth,
                "Transplant end month",
                R.string.plant_editor_transplant_end_label,
                MIN_MONTH,
                MAX_MONTH,
                errors,
            )
        if (
            (start == null) != (end == null) &&
            state.transplantStartMonth.isNotBlank() != state.transplantEndMonth.isNotBlank()
        ) {
            errors +=
                ValidationIssueSpec(
                    message = "Enter both transplant start and end months.",
                    localized = PlantEditorErrorSpec(R.string.plant_editor_error_transplant_window_incomplete),
                )
        }
        return buildWindow(
            start = start,
            end = end,
            unchanged =
                state.transplantStartMonth.trim() == state.initialTransplantStartText &&
                    state.transplantEndMonth.trim() == state.initialTransplantEndText,
            original = state.preservedTemporalFacts[PlantTemporalFactKind.TRANSPLANTING_PERIOD],
        )
    }

    private fun buildScalarRange(
        parsedValue: Double?,
        rawText: String,
        initialText: String,
        original: PlantNumericFact?,
    ): NumericRangeDraft? {
        if (parsedValue == null) return null
        if (rawText.trim() == initialText && original != null) {
            return NumericRangeDraft(
                minValue = original.minValue,
                maxValue = original.maxValue,
                typicalValue = original.typicalValue,
                notes = original.notes,
            )
        }
        val keepBounds =
            original != null &&
                (original.minValue != null || original.maxValue != null) &&
                parsedValue >= (original.minValue ?: Double.NEGATIVE_INFINITY) &&
                parsedValue <= (original.maxValue ?: Double.POSITIVE_INFINITY)
        return NumericRangeDraft(
            minValue = if (keepBounds) original?.minValue else null,
            maxValue = if (keepBounds) original?.maxValue else null,
            typicalValue = parsedValue,
            notes = original?.notes,
        )
    }

    private fun buildBoundRange(
        minVal: Double?,
        maxVal: Double?,
        unchanged: Boolean,
        original: PlantNumericFact?,
    ): NumericRangeDraft? {
        if (minVal == null && maxVal == null) return null
        val origTypical = original?.typicalValue
        val typicalInBounds =
            origTypical != null &&
                origTypical >= (minVal ?: Double.NEGATIVE_INFINITY) &&
                origTypical <= (maxVal ?: Double.POSITIVE_INFINITY)
        return NumericRangeDraft(
            minValue = minVal,
            maxValue = maxVal,
            typicalValue = if (unchanged || typicalInBounds) origTypical else null,
            notes = original?.notes,
        )
    }

    private fun buildWindow(
        start: Int?,
        end: Int?,
        unchanged: Boolean,
        original: PlantTemporalFact?,
    ): TemporalWindowDraft? {
        if (start == null && end == null) return null
        return TemporalWindowDraft(
            startMonth = start,
            endMonth = end,
            startDay = if (unchanged) original?.startDay else null,
            endDay = if (unchanged) original?.endDay else null,
            season = original?.season,
            hemisphere = original?.hemisphere,
            geographicScope = original?.geographicScope,
            notes = original?.notes,
        )
    }

    private fun <T : Comparable<T>> validateMinMaxOrder(
        min: T?,
        max: T?,
        message: String,
        @StringRes errorResId: Int,
        errors: MutableList<ValidationIssueSpec>,
    ) {
        if (min != null && max != null && min > max) {
            errors += ValidationIssueSpec(message, PlantEditorErrorSpec(errorResId))
        }
    }

    private fun doubleRangeOrNull(
        min: Double?,
        max: Double?,
    ): NumericRangeDraft? = if (min != null || max != null) NumericRangeDraft(minValue = min, maxValue = max) else null

    private fun collectPositiveDouble(
        raw: String,
        label: String,
        @StringRes labelResId: Int,
        errors: MutableList<ValidationIssueSpec>,
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseFiniteDouble(trimmed)
        return when {
            parsed == null -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be a valid number.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_invalid_number, labelResId),
                    )
                null
            }
            parsed <= 0.0 -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be greater than zero.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_greater_than_zero, labelResId),
                    )
                null
            }
            else -> parsed
        }
    }

    private fun collectDoubleInRange(
        raw: String,
        label: String,
        @StringRes labelResId: Int,
        min: Double,
        max: Double,
        errors: MutableList<ValidationIssueSpec>,
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseFiniteDouble(trimmed)
        return when {
            parsed == null -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be a valid number.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_invalid_number, labelResId),
                    )
                null
            }
            parsed !in min..max -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be between $min and $max.",
                        PlantEditorErrorSpec(
                            resId = R.string.plant_editor_error_between_numbers,
                            labelResId = labelResId,
                            rawArgs = listOf(formatRangeBound(min), formatRangeBound(max)),
                        ),
                    )
                null
            }
            else -> parsed
        }
    }

    private fun collectPositiveInt(
        raw: String,
        label: String,
        @StringRes labelResId: Int,
        errors: MutableList<ValidationIssueSpec>,
    ): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseInt(trimmed)
        return when {
            parsed == null -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be a whole number.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_whole_number, labelResId),
                    )
                null
            }
            parsed <= 0 -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be greater than zero.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_greater_than_zero, labelResId),
                    )
                null
            }
            else -> parsed
        }
    }

    private fun collectIntInRange(
        raw: String,
        label: String,
        @StringRes labelResId: Int,
        min: Int,
        max: Int,
        errors: MutableList<ValidationIssueSpec>,
    ): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = NumberInputParser.parseInt(trimmed)
        return when {
            parsed == null -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be a whole number.",
                        PlantEditorErrorSpec(R.string.plant_editor_error_whole_number, labelResId),
                    )
                null
            }
            parsed !in min..max -> {
                errors +=
                    ValidationIssueSpec(
                        "$label must be between $min and $max.",
                        PlantEditorErrorSpec(
                            resId = R.string.plant_editor_error_between_numbers,
                            labelResId = labelResId,
                            rawArgs = listOf(min.toString(), max.toString()),
                        ),
                    )
                null
            }
            else -> parsed
        }
    }

    private fun formatRangeBound(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
