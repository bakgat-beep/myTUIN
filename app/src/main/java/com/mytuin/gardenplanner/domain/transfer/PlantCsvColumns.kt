package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RootBehaviour
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SupportType
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValidator
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement

/**
 * Shared CSV header layout and extended column parsers for [PlantCsvCodec]
 * and [PlantCsvSerializer]. Older 28-column CSV files remain supported
 * because columns are resolved by header name.
 */
@Suppress("TooManyFunctions")
internal object PlantCsvColumns {
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12

    val HEADERS: List<String> =
        listOf(
            "row_type",
            "id",
            "parent_plant",
            "canonical_name",
            "scientific_name",
            "genus",
            "species",
            "family",
            "lifecycle",
            "description",
            "icon_key",
            "aliases",
            "aliases_en",
            "aliases_af",
            "light_requirement",
            "shade_tolerance",
            "temperature_class",
            "frost_sensitivity",
            "heat_tolerance",
            "drought_tolerance",
            "salinity_tolerance",
            "waterlogging_tolerance",
            "growth_rate",
            "support_requirement",
            "maturity",
            "maintenance_demand",
            "pollination_requirement",
            "fertility_requirement",
            "container_suitable",
            "toxicity",
            "toxic_parts",
            "plant_roles",
            "food_production_categories",
            "growth_habits",
            "root_behaviours",
            "growing_methods",
            "propagation_methods",
            "planting_stock",
            "water_requirement",
            "preferred_soils",
            "soil_drainage",
            "rotation_group",
            "preservation_methods",
            "support_types",
            "spacing_cm",
            "spacing_min_cm",
            "spacing_max_cm",
            "row_spacing_cm",
            "mature_height_cm",
            "mature_height_min_cm",
            "mature_height_max_cm",
            "mature_width_cm",
            "seed_depth_cm",
            "preferred_ph_min",
            "preferred_ph_max",
            "days_to_maturity_min",
            "days_to_maturity_max",
            "days_to_maturity_typical",
            "hemisphere",
            "geographic_scope",
            "sowing_start_month",
            "sowing_end_month",
            "sowing_season",
            "transplanting_start_month",
            "transplanting_end_month",
            "transplanting_season",
            "harvest_start_month",
            "harvest_end_month",
            "harvest_season",
            "disease_resistance_notes",
            "culinary_uses",
            "watering_notes",
            "safety_notes",
            "regional_notes",
            "notes",
        )

    fun normalizeKey(raw: String): String =
        raw
            .trim()
            .lowercase()
            .replace('-', '_')
            .replace(Regex("\\s+"), "_")

    fun parseTokenList(raw: String?): List<String> =
        raw
            .orEmpty()
            .split('|', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun collectMultiValues(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantMultiValue> {
        val result = mutableListOf<PlantMultiValue>()
        addTokens(rowNum, row, "toxic_parts", ToxicPart.entries, issues) { result += PlantMultiValue.Toxic(plantId, it, null) }
        addTokens(rowNum, row, "plant_roles", PlantRole.entries, issues) { result += PlantMultiValue.Role(plantId, it, null) }
        addTokens(rowNum, row, "food_production_categories", FoodProductionCategory.entries, issues) {
            result += PlantMultiValue.FoodProduction(plantId, it, null)
        }
        addTokens(rowNum, row, "growth_habits", GrowthHabit.entries, issues) { result += PlantMultiValue.Habit(plantId, it, null) }
        addTokens(rowNum, row, "root_behaviours", RootBehaviour.entries, issues) { result += PlantMultiValue.Root(plantId, it, null) }
        addTokens(rowNum, row, "growing_methods", GrowingMethod.entries, issues) { result += PlantMultiValue.Growing(plantId, it, null) }
        addTokens(rowNum, row, "propagation_methods", PropagationMethod.entries, issues) {
            result += PlantMultiValue.Propagation(plantId, it, null)
        }
        addTokens(rowNum, row, "planting_stock", PlantingStockType.entries, issues) { result += PlantMultiValue.Stock(plantId, it, null) }
        parseVocab(rowNum, row, "water_requirement", WaterRequirement.entries, issues)?.let {
            result += PlantMultiValue.WaterRequirementLevel(plantId, it, null)
        }
        addTokens(rowNum, row, "preferred_soils", SoilTexture.entries, issues) {
            result += PlantMultiValue.PreferredSoil(plantId, it, null)
        }
        addTokens(rowNum, row, "soil_drainage", SoilDrainage.entries, issues) {
            result += PlantMultiValue.SoilDrainagePreference(plantId, it, null)
        }
        row["rotation_group"]?.trim()?.takeIf { it.isNotEmpty() }?.let { groupId ->
            result += PlantMultiValue.Rotation(plantId, normalizeKey(groupId), null)
        }
        addTokens(rowNum, row, "preservation_methods", PreservationMethod.entries, issues) {
            result += PlantMultiValue.Preservation(plantId, it, null)
        }
        addTokens(rowNum, row, "support_types", SupportType.entries, issues) { result += PlantMultiValue.Support(plantId, it, null) }
        return result
    }

    fun collectNumericFacts(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantNumericFact> {
        val facts = mutableListOf<PlantNumericFact>()
        addRangeFact(
            rowNum,
            plantId,
            row,
            PlantNumericFactKind.SPACING,
            QuantityUnit.CENTIMETRE,
            "spacing_min_cm",
            "spacing_max_cm",
            "spacing_cm",
            issues,
            facts,
        )
        parseDouble(rowNum, row, "row_spacing_cm", issues)?.let {
            facts += PlantNumericFact(plantId, PlantNumericFactKind.ROW_SPACING, null, null, it, QuantityUnit.CENTIMETRE, null)
        }
        addRangeFact(
            rowNum,
            plantId,
            row,
            PlantNumericFactKind.MATURE_HEIGHT,
            QuantityUnit.CENTIMETRE,
            "mature_height_min_cm",
            "mature_height_max_cm",
            "mature_height_cm",
            issues,
            facts,
        )
        parseDouble(rowNum, row, "mature_width_cm", issues)?.let {
            facts += PlantNumericFact(plantId, PlantNumericFactKind.MATURE_WIDTH, null, null, it, QuantityUnit.CENTIMETRE, null)
        }
        parseDouble(rowNum, row, "seed_depth_cm", issues)?.let {
            facts += PlantNumericFact(plantId, PlantNumericFactKind.SEED_DEPTH, null, null, it, QuantityUnit.CENTIMETRE, null)
        }
        addRangeFact(
            rowNum,
            plantId,
            row,
            PlantNumericFactKind.PREFERRED_PH,
            QuantityUnit.PH,
            "preferred_ph_min",
            "preferred_ph_max",
            null,
            issues,
            facts,
        )
        collectDaysToMaturity(rowNum, plantId, row, issues)?.let { facts += it }
        return facts
    }

    fun collectTemporalFacts(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantTemporalFact> {
        val hemisphere = parseVocab(rowNum, row, "hemisphere", Hemisphere.entries, issues)
        val scope = parseVocab(rowNum, row, "geographic_scope", GeographicScope.entries, issues)
        val facts = mutableListOf<PlantTemporalFact>()
        addWindow(
            rowNum,
            plantId,
            row,
            PlantTemporalFactKind.SOWING_PERIOD,
            "sowing_start_month",
            "sowing_end_month",
            "sowing_season",
            hemisphere,
            scope,
            issues,
            facts,
        )
        addWindow(
            rowNum,
            plantId,
            row,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
            "transplanting_start_month",
            "transplanting_end_month",
            "transplanting_season",
            hemisphere,
            scope,
            issues,
            facts,
        )
        addWindow(
            rowNum,
            plantId,
            row,
            PlantTemporalFactKind.HARVEST_PERIOD,
            "harvest_start_month",
            "harvest_end_month",
            "harvest_season",
            hemisphere,
            scope,
            issues,
            facts,
        )
        return facts
    }

    fun collectNotes(
        plantId: String,
        row: Map<String, String>,
    ): MutableList<PlantNote> {
        val notes = mutableListOf<PlantNote>()
        val mapping =
            listOf(
                "culinary_uses" to PlantNoteKind.CULINARY_USES,
                "watering_notes" to PlantNoteKind.WATERING,
                "safety_notes" to PlantNoteKind.SAFETY_NOTES,
                "regional_notes" to PlantNoteKind.REGIONAL_NOTES,
                "notes" to PlantNoteKind.OTHER_MAINTENANCE,
            )
        mapping.forEach { (col, kind) ->
            row[col]?.trim()?.takeIf { it.isNotEmpty() }?.let { notes += PlantNote(plantId = plantId, noteKind = kind, text = it) }
        }
        return notes
    }

    fun <T> parseVocab(
        rowNum: Int,
        row: Map<String, String>,
        column: String,
        entries: List<T>,
        issues: MutableList<ValidationIssue>,
    ): T? where T : Enum<T>, T : VocabularyValue {
        val raw = row[column]?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return validateToken(rowNum, column, raw, entries, issues)
    }

    fun <T> validateToken(
        rowNum: Int,
        column: String,
        raw: String,
        entries: List<T>,
        issues: MutableList<ValidationIssue>,
    ): T? where T : Enum<T>, T : VocabularyValue {
        val normalized = normalizeKey(raw)
        if (!VocabularyValidator.isValid(entries, normalized)) {
            val allowed = entries.joinToString(", ") { it.id }
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$column", "Unknown value '$raw'. Expected one of: $allowed.")
            return null
        }
        return entries.firstOrNull { it.id == normalized }
    }

    fun parseBoolean(
        rowNum: Int,
        row: Map<String, String>,
        column: String,
        issues: MutableList<ValidationIssue>,
    ): Boolean? {
        val raw = row[column]?.trim()?.lowercase().orEmpty()
        return when (raw) {
            "" -> null
            "true", "yes", "1" -> true
            "false", "no", "0" -> false
            else -> {
                issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$column", "Expected true/false, got '$raw'.")
                null
            }
        }
    }

    fun parseDouble(
        rowNum: Int,
        row: Map<String, String>,
        column: String,
        issues: MutableList<ValidationIssue>,
    ): Double? {
        val raw = row[column]?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val parsed = raw.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite() || parsed < 0.0) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$column", "Invalid non-negative number '$raw'.")
            return null
        }
        return parsed
    }

    fun parseInt(
        rowNum: Int,
        row: Map<String, String>,
        column: String,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        val raw = row[column]?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val parsed = raw.toIntOrNull()
        if (parsed == null || parsed <= 0) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$column", "Invalid positive integer '$raw'.")
            return null
        }
        return parsed
    }

    private fun <T> addTokens(
        rowNum: Int,
        row: Map<String, String>,
        column: String,
        entries: List<T>,
        issues: MutableList<ValidationIssue>,
        onValid: (T) -> Unit,
    ) where T : Enum<T>, T : VocabularyValue {
        parseTokenList(row[column]).forEach { token ->
            validateToken(rowNum, column, token, entries, issues)?.let(onValid)
        }
    }

    @Suppress("LongParameterList")
    private fun addRangeFact(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        kind: PlantNumericFactKind,
        unit: QuantityUnit,
        minCol: String,
        maxCol: String,
        typicalCol: String?,
        issues: MutableList<ValidationIssue>,
        out: MutableList<PlantNumericFact>,
    ) {
        val minVal = parseDouble(rowNum, row, minCol, issues)
        val maxVal = parseDouble(rowNum, row, maxCol, issues)
        val typicalVal = typicalCol?.let { parseDouble(rowNum, row, it, issues) }
        if (minVal != null && maxVal != null && minVal > maxVal) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$minCol", "Minimum cannot exceed maximum.")
        } else if (minVal != null || maxVal != null || typicalVal != null) {
            out += PlantNumericFact(plantId, kind, minVal, maxVal, typicalVal, unit, null)
        }
    }

    private fun collectDaysToMaturity(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): PlantNumericFact? {
        val minVal = parseInt(rowNum, row, "days_to_maturity_min", issues)
        val maxVal = parseInt(rowNum, row, "days_to_maturity_max", issues)
        val typicalVal = parseInt(rowNum, row, "days_to_maturity_typical", issues)
        if (minVal != null && maxVal != null && minVal > maxVal) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.days_to_maturity_min", "Minimum days cannot exceed maximum.")
            return null
        }
        return if (minVal != null || maxVal != null || typicalVal != null) {
            PlantNumericFact(
                plantId = plantId,
                factKind = PlantNumericFactKind.DAYS_TO_MATURITY,
                minValue = minVal?.toDouble(),
                maxValue = maxVal?.toDouble(),
                typicalValue = typicalVal?.toDouble(),
                unit = QuantityUnit.DAY,
                notes = null,
            )
        } else {
            null
        }
    }

    @Suppress("LongParameterList")
    private fun addWindow(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        kind: PlantTemporalFactKind,
        startCol: String,
        endCol: String,
        seasonCol: String,
        hemisphere: Hemisphere?,
        scope: GeographicScope?,
        issues: MutableList<ValidationIssue>,
        out: MutableList<PlantTemporalFact>,
    ) {
        val start = parseMonth(rowNum, row, startCol, issues)
        val end = parseMonth(rowNum, row, endCol, issues)
        val season = parseVocab(rowNum, row, seasonCol, Season.entries, issues)
        if (start != null || end != null || season != null) {
            out += PlantTemporalFact(plantId, kind, start, null, end, null, season, hemisphere, scope, null)
        }
    }

    private fun parseMonth(
        rowNum: Int,
        row: Map<String, String>,
        col: String,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        val m = parseInt(rowNum, row, col, issues)
        if (m != null && m !in MIN_MONTH..MAX_MONTH) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$col", "Month $m must be in 1..12.")
        }
        return m
    }
}
