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
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

/**
 * RFC-4180 compliant CSV parser and serializer for spreadsheets containing
 * plant species and cultivar rows.
 */
object PlantCsvCodec {
    private const val UTF8_BOM = '\uFEFF'
    private val SLUG_SEPARATOR_REGEX = Regex("[^a-z0-9]+")

    val HEADERS: List<String> get() = PlantCsvColumns.HEADERS

    fun starterTemplateCsv(): String = PlantCsvSerializer.starterTemplateCsv()

    fun serialize(entries: List<PlantPackEntry>): String = PlantCsvSerializer.serialize(entries)

    fun parse(
        csvText: String,
        existingPlantLookup: (String) -> Plant? = { null },
    ): ParsedPlantPackResult {
        val issues = mutableListOf<ValidationIssue>()
        val cleaned = csvText.trimStart(UTF8_BOM)
        val records = parseCsvRecords(cleaned, issues)
        if (records.isEmpty()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "csv", "CSV file is empty.")
            return ParsedPlantPackResult(PLANT_PACK_VERSION, null, issues)
        }
        val headerCols = records.first().map(PlantCsvColumns::normalizeKey)
        if ("canonical_name" !in headerCols) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row 1", "CSV header is missing required column 'canonical_name'.")
            return ParsedPlantPackResult(PLANT_PACK_VERSION, null, issues)
        }
        val colIndex = headerCols.withIndex().associate { (i, h) -> h to i }
        val entries = decodeCsvRows(records.drop(1), colIndex, existingPlantLookup, issues)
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
        existingPlantLookup: (String) -> Plant?,
        issues: MutableList<ValidationIssue>,
    ): List<PlantPackEntry> {
        val entriesByKey = linkedMapOf<String, MutablePlantEntry>()
        val cultivarRows = mutableListOf<Pair<Int, Map<String, String>>>()

        rows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            if (row.all { it.isBlank() }) return@forEachIndexed
            val rowMap = mapRow(row, colIndex)
            val rowType = PlantCsvColumns.normalizeKey(rowMap["row_type"].orEmpty()).ifBlank { "plant" }
            when (rowType) {
                "plant" -> {
                    val entry = parsePlantRow(rowNum, rowMap, issues)
                    if (entry != null) {
                        val key = entry.plant.id.ifBlank { entry.plant.canonicalName.lowercase() }
                        if (entriesByKey.containsKey(key)) {
                            issues +=
                                ValidationIssue(
                                    IssueSeverity.ERROR,
                                    "row $rowNum.canonical_name",
                                    "Duplicate plant entry '${entry.plant.canonicalName}' (key '$key').",
                                )
                        } else {
                            entriesByKey[key] = entry
                        }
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
        attachCultivarRows(cultivarRows, entriesByKey, existingPlantLookup, issues)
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
        if (!row["disease_resistance_notes"].isNullOrBlank()) {
            issues +=
                ValidationIssue(
                    IssueSeverity.WARNING,
                    "row $rowNum.disease_resistance_notes",
                    "'disease_resistance_notes' applies to cultivar rows only and will be ignored on plant '$name'.",
                )
        }
        val slugId = slugify(name, "row_$rowNum")
        val id = row["id"]?.trim()?.takeIf { it.isNotEmpty() } ?: "plant_csv_$slugId"
        val plant = buildPlantFromCsv(rowNum, id, name, row, issues)
        val aliases = collectAliases(id, row)
        return MutablePlantEntry(
            plant = plant,
            aliases = aliases.toMutableList(),
            multiValues = PlantCsvColumns.collectMultiValues(rowNum, id, row, issues),
            numericFacts = PlantCsvColumns.collectNumericFacts(rowNum, id, row, issues),
            temporalFacts = PlantCsvColumns.collectTemporalFacts(rowNum, id, row, issues),
            notes = PlantCsvColumns.collectNotes(id, row),
        )
    }

    private fun collectAliases(
        plantId: String,
        row: Map<String, String>,
    ): List<PlantAlias> {
        val list = mutableListOf<PlantAlias>()
        val groups = listOf("aliases" to null, "aliases_en" to "en", "aliases_af" to "af")
        groups.forEach { (col, lang) ->
            PlantCsvColumns.parseTokenList(row[col]).forEach { token ->
                list += PlantAlias(id = "", plantId = plantId, alias = token, aliasType = PlantAliasType.COMMON_NAME, language = lang)
            }
        }
        return list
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
            scientificName = nonBlank(row["scientific_name"]),
            genus = nonBlank(row["genus"]),
            species = nonBlank(row["species"]),
            family = nonBlank(row["family"]),
            lifecycle = PlantCsvColumns.parseVocab(rowNum, row, "lifecycle", PlantLifecycle.entries, issues),
            description = nonBlank(row["description"]),
            status = RecordStatus.ACTIVE,
            createdAt = 0L,
            updatedAt = 0L,
            growthRate = PlantCsvColumns.parseVocab(rowNum, row, "growth_rate", GrowthRate.entries, issues),
            supportRequirement = PlantCsvColumns.parseVocab(rowNum, row, "support_requirement", SupportRequirement.entries, issues),
            lightRequirement = PlantCsvColumns.parseVocab(rowNum, row, "light_requirement", LightRequirement.entries, issues),
            shadeTolerance = PlantCsvColumns.parseVocab(rowNum, row, "shade_tolerance", ShadeTolerance.entries, issues),
            temperatureClass = PlantCsvColumns.parseVocab(rowNum, row, "temperature_class", TemperatureClass.entries, issues),
            frostSensitivity = PlantCsvColumns.parseVocab(rowNum, row, "frost_sensitivity", FrostSensitivity.entries, issues),
            heatTolerance = PlantCsvColumns.parseVocab(rowNum, row, "heat_tolerance", HeatTolerance.entries, issues),
            droughtTolerance = PlantCsvColumns.parseVocab(rowNum, row, "drought_tolerance", DroughtTolerance.entries, issues),
            salinityTolerance = PlantCsvColumns.parseVocab(rowNum, row, "salinity_tolerance", SalinityTolerance.entries, issues),
            waterloggingTolerance =
                PlantCsvColumns.parseVocab(rowNum, row, "waterlogging_tolerance", WaterloggingTolerance.entries, issues),
            maturity = PlantCsvColumns.parseVocab(rowNum, row, "maturity", MaturityClassification.entries, issues),
            maintenanceDemand = PlantCsvColumns.parseVocab(rowNum, row, "maintenance_demand", MaintenanceDemand.entries, issues),
            pollinationRequirement =
                PlantCsvColumns.parseVocab(rowNum, row, "pollination_requirement", PollinationRequirement.entries, issues),
            containerSuitable = PlantCsvColumns.parseBoolean(rowNum, row, "container_suitable", issues),
            fertilityRequirement = PlantCsvColumns.parseVocab(rowNum, row, "fertility_requirement", FertilityRequirement.entries, issues),
            toxicity = PlantCsvColumns.parseVocab(rowNum, row, "toxicity", Toxicity.entries, issues),
            dataOrigin = DataOrigin.USER_IMPORTED,
            iconKey = nonBlank(row["icon_key"]),
        )

    private fun attachCultivarRows(
        cultivarRows: List<Pair<Int, Map<String, String>>>,
        entriesByKey: MutableMap<String, MutablePlantEntry>,
        existingPlantLookup: (String) -> Plant?,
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
            val parentEntry = resolveParentEntry(parentRef, entriesByKey, existingPlantLookup)
            if (parentEntry == null) {
                issues +=
                    ValidationIssue(
                        IssueSeverity.ERROR,
                        "row $rowNum.parent_plant",
                        "Parent plant '$parentRef' was not found earlier in CSV or in the existing catalog.",
                    )
                return@forEach
            }
            val slug = slugify(name, "row_$rowNum")
            val cultivarId = nonBlank(row["id"]) ?: "cultivar_csv_${parentEntry.plant.id}_$slug"
            parentEntry.cultivars +=
                Cultivar(
                    id = cultivarId,
                    plantId = parentEntry.plant.id,
                    name = name,
                    description = nonBlank(row["description"]),
                    notes = nonBlank(row["notes"]),
                    status = RecordStatus.ACTIVE,
                    createdAt = 0L,
                    updatedAt = 0L,
                    dataOrigin = DataOrigin.USER_IMPORTED,
                    iconKey = nonBlank(row["icon_key"]),
                )
            val override = parseCsvCultivarOverride(rowNum, cultivarId, row, issues)
            if (override.hasAnyOverride()) {
                parentEntry.cultivarOverrides += override
            }
        }
    }

    private fun resolveParentEntry(
        parentRef: String,
        entriesByKey: MutableMap<String, MutablePlantEntry>,
        existingPlantLookup: (String) -> Plant?,
    ): MutablePlantEntry? {
        entriesByKey[parentRef]?.let { return it }
        entriesByKey.values
            .firstOrNull {
                it.plant.canonicalName.equals(parentRef, ignoreCase = true) ||
                    it.plant.scientificName.equals(parentRef, ignoreCase = true)
            }?.let { return it }
        val dbPlant = existingPlantLookup(parentRef) ?: return null
        return entriesByKey.getOrPut(dbPlant.id) { MutablePlantEntry(plant = dbPlant) }
    }

    private fun parseCsvCultivarOverride(
        rowNum: Int,
        cultivarId: String,
        row: Map<String, String>,
        issues: MutableList<ValidationIssue>,
    ): CultivarTraitOverride {
        val dtmMin = PlantCsvColumns.parseInt(rowNum, row, "days_to_maturity_min", issues)
        val dtmMax = PlantCsvColumns.parseInt(rowNum, row, "days_to_maturity_max", issues)
        val dtmTypical = PlantCsvColumns.parseInt(rowNum, row, "days_to_maturity_typical", issues)
        if (dtmMin != null && dtmMax != null && dtmMin > dtmMax) {
            issues += ValidationIssue(IssueSeverity.ERROR, "row $rowNum.days_to_maturity_min", "Minimum days cannot exceed maximum.")
        }
        return CultivarTraitOverride(
            cultivarId = cultivarId,
            daysToMaturityMin = dtmMin,
            daysToMaturityMax = dtmMax,
            daysToMaturityTypical = dtmTypical,
            spacingCm = PlantCsvColumns.parseDouble(rowNum, row, "spacing_cm", issues),
            matureHeightCm = PlantCsvColumns.parseDouble(rowNum, row, "mature_height_cm", issues),
            matureWidthCm = PlantCsvColumns.parseDouble(rowNum, row, "mature_width_cm", issues),
            frostSensitivity = PlantCsvColumns.parseVocab(rowNum, row, "frost_sensitivity", FrostSensitivity.entries, issues),
            lightRequirement = PlantCsvColumns.parseVocab(rowNum, row, "light_requirement", LightRequirement.entries, issues),
            growthHabit =
                PlantCsvColumns.parseTokenList(row["growth_habits"]).firstOrNull()?.let {
                    PlantCsvColumns.validateToken(rowNum, "growth_habits", it, GrowthHabit.entries, issues)
                },
            containerSuitable = PlantCsvColumns.parseBoolean(rowNum, row, "container_suitable", issues),
            diseaseResistanceNotes = nonBlank(row["disease_resistance_notes"]),
            dataOrigin = DataOrigin.USER_IMPORTED,
        )
    }

    private fun mapRow(
        row: List<String>,
        colIndex: Map<String, Int>,
    ): Map<String, String> = colIndex.mapValues { (_, i) -> row.getOrNull(i).orEmpty() }

    private fun nonBlank(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun slugify(
        raw: String,
        fallback: String,
    ): String =
        raw
            .lowercase()
            .replace(SLUG_SEPARATOR_REGEX, "_")
            .trim('_')
            .ifBlank { fallback }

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
