package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValidator
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement

/**
 * RFC-4180 compliant CSV parser and serializer for spreadsheets containing
 * plant species and cultivar rows.
 */
@Suppress("TooManyFunctions")
object PlantCsvCodec {
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12
    private const val UTF8_BOM = '\uFEFF'

    val HEADERS: List<String> =
        listOf(
            "row_type",
            "id",
            "parent_plant",
            "canonical_name",
            "scientific_name",
            "family",
            "lifecycle",
            "description",
            "aliases",
            "light_requirement",
            "temperature_class",
            "frost_sensitivity",
            "container_suitable",
            "toxicity",
            "toxic_parts",
            "growth_habits",
            "water_requirement",
            "rotation_group",
            "spacing_cm",
            "mature_height_cm",
            "days_to_maturity_min",
            "days_to_maturity_max",
            "sowing_start_month",
            "sowing_end_month",
            "harvest_start_month",
            "harvest_end_month",
            "disease_resistance_notes",
            "notes",
        )

    fun starterTemplateCsv(): String = PlantCsvSerializer.starterTemplateCsv()

    fun serialize(entries: List<PlantPackEntry>): String = PlantCsvSerializer.serialize(entries)

    fun parse(csvText: String): ParsedPlantPackResult {
        val issues = mutableListOf<ValidationIssue>()
        val cleaned = csvText.trimStart(UTF8_BOM)
        val records = parseCsvRecords(cleaned, issues)
        if (records.isEmpty()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "csv", "CSV file is empty.")
            return ParsedPlantPackResult(PLANT_PACK_VERSION, null, issues)
        }
        val headerCols = records.first().map { normalizeKey(it) }
        if ("canonical_name" !in headerCols) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row 1", "CSV header is missing required column 'canonical_name'.")
            return ParsedPlantPackResult(PLANT_PACK_VERSION, null, issues)
        }
        val colIndex = headerCols.withIndex().associate { (i, h) -> h to i }
        val entries = decodeCsvRows(records.drop(1), colIndex, issues)
        val pack =
            if (issues.any { it.severity == IssueSeverity.ERROR }) {
                null
            } else {
                PlantPack(
                    metadata = PlantPackMetadata(packName = "CSV Spreadsheet Import", origin = DataOrigin.USER_IMPORTED),
                    entries = entries,
                )
            }
        return ParsedPlantPackResult(PLANT_PACK_VERSION, pack, issues)
    }

    private fun decodeCsvRows(
        rows: List<List<String>>,
        colIndex: Map<String, Int>,
        issues: MutableList<ValidationIssue>,
    ): List<PlantPackEntry> {
        val entriesByKey = linkedMapOf<String, MutablePlantEntry>()
        val cultivarRows = mutableListOf<Pair<Int, Map<String, String>>>()

        rows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            if (row.all { it.isBlank() }) return@forEachIndexed
            val rowMap = mapRow(row, colIndex)
            val rowType = normalizeKey(rowMap["row_type"].orEmpty()).ifBlank { "plant" }
            when (rowType) {
                "plant" -> {
                    val entry = parsePlantRow(rowNum, rowMap, issues)
                    if (entry != null) {
                        val key = entry.plant.id.ifBlank { entry.plant.canonicalName.lowercase() }
                        entriesByKey[key] = entry
                    }
                }
                "cultivar" -> cultivarRows += (rowNum to rowMap)
                else ->
                    issues +=
                        ValidationIssue(
                            IssueSeverity.ERROR,
                            "row $rowNum.row_type",
                            "Invalid row_type '$rowType'. Expected 'plant' or 'cultivar'.",
                        )
            }
        }
        attachCultivarRows(cultivarRows, entriesByKey, issues)
        return entriesByKey.values.map { it.toImmutable() }
    }

    private fun parsePlantRow(
        rowNum: Int,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutablePlantEntry? {
        val name = row["canonical_name"]?.trim().orEmpty()
        if (name.isEmpty()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.canonical_name", "Plant name ('canonical_name') is required.")
            return null
        }
        val slugId =
            name
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "row_$rowNum" }
        val id = row["id"]?.trim()?.takeIf { it.isNotEmpty() } ?: "plant_csv_$slugId"
        val plant = buildPlantFromCsv(rowNum, id, name, row, issues)
        val multiValues = collectCsvMultiValues(rowNum, id, row, issues)
        val numericFacts = collectCsvNumericFacts(rowNum, id, row, issues)
        val temporalFacts = collectCsvTemporalFacts(rowNum, id, row, issues)
        val aliases =
            row["aliases"]
                .orEmpty()
                .split('|', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { PlantAlias(id = "", plantId = id, alias = it, aliasType = PlantAliasType.COMMON_NAME, language = null) }
        val notes =
            row["notes"]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { listOf(PlantNote(plantId = id, noteKind = PlantNoteKind.OTHER_MAINTENANCE, text = it)) }
                .orEmpty()
        return MutablePlantEntry(
            plant,
            aliases.toMutableList(),
            multiValues = multiValues,
            numericFacts = numericFacts,
            temporalFacts = temporalFacts,
            notes = notes.toMutableList(),
        )
    }

    private fun buildPlantFromCsv(
        rowNum: Int,
        id: String,
        name: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): Plant =
        Plant(
            id = id,
            canonicalName = name,
            scientificName = row["scientific_name"]?.trim()?.takeIf { it.isNotEmpty() },
            genus = null,
            species = null,
            family = row["family"]?.trim()?.takeIf { it.isNotEmpty() },
            lifecycle = parseCsvVocab(rowNum, row, "lifecycle", PlantLifecycle.entries, issues),
            description = row["description"]?.trim()?.takeIf { it.isNotEmpty() },
            status = RecordStatus.ACTIVE,
            createdAt = 0L,
            updatedAt = 0L,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = parseCsvVocab(rowNum, row, "light_requirement", LightRequirement.entries, issues),
            shadeTolerance = null,
            temperatureClass = parseCsvVocab(rowNum, row, "temperature_class", TemperatureClass.entries, issues),
            frostSensitivity = parseCsvVocab(rowNum, row, "frost_sensitivity", FrostSensitivity.entries, issues),
            heatTolerance = null,
            droughtTolerance = null,
            salinityTolerance = null,
            waterloggingTolerance = null,
            maturity = null,
            maintenanceDemand = null,
            pollinationRequirement = null,
            containerSuitable = parseCsvBoolean(rowNum, row, "container_suitable", issues),
            fertilityRequirement = null,
            toxicity = parseCsvVocab(rowNum, row, "toxicity", Toxicity.entries, issues),
            dataOrigin = DataOrigin.USER_IMPORTED,
        )

    private fun collectCsvMultiValues(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantMultiValue> {
        val result = mutableListOf<PlantMultiValue>()
        parseCsvTokenList(row["toxic_parts"]).forEach { token ->
            validateToken(rowNum, "toxic_parts", token, ToxicPart.entries, issues)?.let {
                result += PlantMultiValue.Toxic(plantId, it, null)
            }
        }
        parseCsvTokenList(row["growth_habits"]).forEach { token ->
            validateToken(rowNum, "growth_habits", token, GrowthHabit.entries, issues)?.let {
                result += PlantMultiValue.Habit(plantId, it, null)
            }
        }
        row["water_requirement"]?.trim()?.takeIf { it.isNotEmpty() }?.let { token ->
            validateToken(rowNum, "water_requirement", token, WaterRequirement.entries, issues)?.let {
                result += PlantMultiValue.WaterRequirementLevel(plantId, it, null)
            }
        }
        row["rotation_group"]?.trim()?.takeIf { it.isNotEmpty() }?.let { groupId ->
            result += PlantMultiValue.Rotation(plantId, normalizeKey(groupId), null)
        }
        return result
    }

    private fun collectCsvNumericFacts(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantNumericFact> {
        val facts = mutableListOf<PlantNumericFact>()
        parseCsvDouble(rowNum, row, "spacing_cm", issues)?.let { spacing ->
            facts += PlantNumericFact(plantId, PlantNumericFactKind.SPACING, null, null, spacing, QuantityUnit.CENTIMETRE, null)
        }
        parseCsvDouble(rowNum, row, "mature_height_cm", issues)?.let { height ->
            facts += PlantNumericFact(plantId, PlantNumericFactKind.MATURE_HEIGHT, null, null, height, QuantityUnit.CENTIMETRE, null)
        }
        val dtmMin = parseCsvInt(rowNum, row, "days_to_maturity_min", issues)
        val dtmMax = parseCsvInt(rowNum, row, "days_to_maturity_max", issues)
        if (dtmMin != null && dtmMax != null && dtmMin > dtmMax) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.days_to_maturity_min", "Minimum days cannot exceed maximum.")
        } else if (dtmMin != null || dtmMax != null) {
            facts +=
                PlantNumericFact(
                    plantId,
                    PlantNumericFactKind.DAYS_TO_MATURITY,
                    dtmMin?.toDouble(),
                    dtmMax?.toDouble(),
                    null,
                    QuantityUnit.DAY,
                    null,
                )
        }
        return facts
    }

    private fun collectCsvTemporalFacts(
        rowNum: Int,
        plantId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): MutableList<PlantTemporalFact> {
        val facts = mutableListOf<PlantTemporalFact>()
        parseCsvMonthWindow(rowNum, row, "sowing_start_month", "sowing_end_month", issues)?.let { (s, e) ->
            facts += PlantTemporalFact(plantId, PlantTemporalFactKind.SOWING_PERIOD, s, null, e, null, null, null, null, null)
        }
        parseCsvMonthWindow(rowNum, row, "harvest_start_month", "harvest_end_month", issues)?.let { (s, e) ->
            facts += PlantTemporalFact(plantId, PlantTemporalFactKind.HARVEST_PERIOD, s, null, e, null, null, null, null, null)
        }
        return facts
    }

    private fun attachCultivarRows(
        cultivarRows: List<Pair<Int, Map<String, String>>>,
        entriesByKey: MutableMap<String, MutablePlantEntry>,
        issues: MutableList<ValidationIssue>,
    ) {
        cultivarRows.forEach { (rowNum, row) ->
            val parentRef = row["parent_plant"]?.trim().orEmpty()
            val name = row["canonical_name"]?.trim().orEmpty()
            if (name.isEmpty()) {
                issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.canonical_name", "Cultivar name is required.")
                return@forEach
            }
            if (parentRef.isEmpty()) {
                issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.parent_plant", "Cultivar row requires 'parent_plant'.")
                return@forEach
            }
            val parentEntry =
                entriesByKey[parentRef]
                    ?: entriesByKey.values.firstOrNull { it.plant.canonicalName.equals(parentRef, ignoreCase = true) }
            if (parentEntry == null) {
                issues +=
                    ValidationIssue(
                        IssueSeverity.ERROR,
                        "row $rowNum.parent_plant",
                        "Parent plant '$parentRef' was not found earlier in CSV.",
                    )
                return@forEach
            }
            val slug =
                name
                    .lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "row_$rowNum" }
            val cultivarId = row["id"]?.trim()?.takeIf { it.isNotEmpty() } ?: "cultivar_csv_${parentEntry.plant.id}_$slug"
            parentEntry.cultivars +=
                Cultivar(
                    id = cultivarId,
                    plantId = parentEntry.plant.id,
                    name = name,
                    description = row["description"]?.trim()?.takeIf { it.isNotEmpty() },
                    notes = row["notes"]?.trim()?.takeIf { it.isNotEmpty() },
                    status = RecordStatus.ACTIVE,
                    createdAt = 0L,
                    updatedAt = 0L,
                    dataOrigin = DataOrigin.USER_IMPORTED,
                )
            val override = parseCsvCultivarOverride(rowNum, cultivarId, row, issues)
            if (override.hasAnyOverride()) {
                parentEntry.cultivarOverrides += override
            }
        }
    }

    private fun parseCsvCultivarOverride(
        rowNum: Int,
        cultivarId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): CultivarTraitOverride {
        val dtmMin = parseCsvInt(rowNum, row, "days_to_maturity_min", issues)
        val dtmMax = parseCsvInt(rowNum, row, "days_to_maturity_max", issues)
        if (dtmMin != null && dtmMax != null && dtmMin > dtmMax) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.days_to_maturity_min", "Minimum days cannot exceed maximum.")
        }
        return CultivarTraitOverride(
            cultivarId = cultivarId,
            daysToMaturityMin = dtmMin,
            daysToMaturityMax = dtmMax,
            spacingCm = parseCsvDouble(rowNum, row, "spacing_cm", issues),
            matureHeightCm = parseCsvDouble(rowNum, row, "mature_height_cm", issues),
            frostSensitivity = parseCsvVocab(rowNum, row, "frost_sensitivity", FrostSensitivity.entries, issues),
            lightRequirement = parseCsvVocab(rowNum, row, "light_requirement", LightRequirement.entries, issues),
            growthHabit =
                parseCsvTokenList(row["growth_habits"]).firstOrNull()?.let {
                    validateToken(rowNum, "growth_habits", it, GrowthHabit.entries, issues)
                },
            containerSuitable = parseCsvBoolean(rowNum, row, "container_suitable", issues),
            diseaseResistanceNotes = row["disease_resistance_notes"]?.trim()?.takeIf { it.isNotEmpty() },
            dataOrigin = DataOrigin.USER_IMPORTED,
        )
    }

    private fun mapRow(
        row: List<String>,
        colIndex: Map<String, Int>,
    ): Map<String, String> = colIndex.mapValues { (_, i) -> row.getOrNull(i).orEmpty() }

    private fun normalizeKey(raw: String): String =
        raw
            .trim()
            .lowercase()
            .replace('-', '_')
            .replace(Regex("\\s+"), "_")

    private fun parseCsvTokenList(raw: String?): List<String> =
        raw
            .orEmpty()
            .split('|', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private fun <T> parseCsvVocab(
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

    private fun <T> validateToken(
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

    private fun parseCsvBoolean(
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

    private fun parseCsvDouble(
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

    private fun parseCsvInt(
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

    private fun parseCsvMonthWindow(
        rowNum: Int,
        row: Map<String, String>,
        startCol: String,
        endCol: String,
        issues: MutableList<ValidationIssue>,
    ): Pair<Int?, Int?>? {
        val start = parseCsvInt(rowNum, row, startCol, issues)
        val end = parseCsvInt(rowNum, row, endCol, issues)
        if (start != null && start !in MIN_MONTH..MAX_MONTH) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$startCol", "Month $start must be in 1..12.")
        }
        if (end != null && end !in MIN_MONTH..MAX_MONTH) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.$endCol", "Month $end must be in 1..12.")
        }
        return if (start != null || end != null) start to end else null
    }

    private fun parseCsvRecords(
        text: String,
        issues: MutableList<ValidationIssue>,
    ): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                val (nextIndex, stillInQuotes) = consumeQuotedChar(text, i, ch, field)
                i = nextIndex
                inQuotes = stillInQuotes
            } else {
                inQuotes = consumePlainChar(ch, field, currentRow, records)
            }
            i++
        }
        if (inQuotes) {
            issues += ValidationIssue(IssueSeverity.ERROR, "csv", "Unterminated quoted string in CSV.")
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += field.toString()
            records += currentRow.toList()
        }
        return records
    }

    private fun consumeQuotedChar(
        text: String,
        index: Int,
        ch: Char,
        field: StringBuilder,
    ): Pair<Int, Boolean> =
        if (ch == '"' && index + 1 < text.length && text[index + 1] == '"') {
            field.append('"')
            (index + 1) to true
        } else if (ch == '"') {
            index to false
        } else {
            field.append(ch)
            index to true
        }

    private fun consumePlainChar(
        ch: Char,
        field: StringBuilder,
        currentRow: MutableList<String>,
        records: MutableList<List<String>>,
    ): Boolean {
        when (ch) {
            '"' -> return true
            ',' -> {
                currentRow += field.toString()
                field.setLength(0)
            }
            '\r' -> Unit
            '\n' -> {
                currentRow += field.toString()
                field.setLength(0)
                records += currentRow.toList()
                currentRow.clear()
            }
            else -> field.append(ch)
        }
        return false
    }

    private class MutablePlantEntry(
        val plant: Plant,
        val aliases: MutableList<PlantAlias> = mutableListOf(),
        val cultivars: MutableList<Cultivar> = mutableListOf(),
        val cultivarOverrides: MutableList<CultivarTraitOverride> = mutableListOf(),
        val multiValues: MutableList<PlantMultiValue> = mutableListOf(),
        val numericFacts: MutableList<PlantNumericFact> = mutableListOf(),
        val temporalFacts: MutableList<PlantTemporalFact> = mutableListOf(),
        val notes: MutableList<PlantNote> = mutableListOf(),
    ) {
        fun toImmutable(): PlantPackEntry =
            PlantPackEntry(
                plant = plant,
                aliases = aliases,
                cultivars = cultivars,
                cultivarOverrides = cultivarOverrides,
                multiValues = multiValues,
                numericFacts = numericFacts,
                temporalFacts = temporalFacts,
                notes = notes,
            )
    }
}
