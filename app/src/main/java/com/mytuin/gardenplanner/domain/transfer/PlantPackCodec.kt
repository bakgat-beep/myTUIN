package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin

data class ParsedPlantPackResult(
    val formatVersion: Int?,
    val pack: PlantPack?,
    val issues: List<ValidationIssue>,
)

object PlantPackSerializer {
    fun serialize(pack: PlantPack): String {
        val root =
            jsonObj(
                "format" to PLANT_PACK_FORMAT.toJson(),
                "version" to PLANT_PACK_VERSION.toJson(),
                "packId" to pack.metadata.packId.toJson(),
                "packName" to pack.metadata.packName.toJson(),
                "packVersion" to pack.metadata.packVersion.toJson(),
                "origin" to
                    pack.metadata.origin.id
                        .toJson(),
                "sources" to pack.sources.toJsonArray(GardenBackupSerializer::encodeSource),
                "plants" to pack.entries.toJsonArray(::encodeEntry),
            )
        return SimpleJson.encode(root, pretty = true)
    }

    private fun encodeEntry(entry: PlantPackEntry): JsonValue =
        jsonObj(
            "plant" to PlantJsonEncoder.encodePlant(entry.plant),
            "aliases" to entry.aliases.toJsonArray(PlantJsonEncoder::encodeAlias),
            "cultivars" to entry.cultivars.toJsonArray(PlantJsonEncoder::encodeCultivar),
            "cultivarOverrides" to entry.cultivarOverrides.toJsonArray(PlantJsonEncoder::encodeCultivarOverride),
            "multiValues" to entry.multiValues.toJsonArray(PlantJsonEncoder::encodeMultiValue),
            "numericFacts" to entry.numericFacts.toJsonArray(PlantJsonEncoder::encodeNumericFact),
            "temporalFacts" to entry.temporalFacts.toJsonArray(PlantJsonEncoder::encodeTemporalFact),
            "notes" to entry.notes.toJsonArray(PlantJsonEncoder::encodeNote),
            "plantSources" to entry.plantSources.toJsonArray(PlantRelationsJsonCodec::encodePlantSource),
            "relationships" to entry.relationships.toJsonArray(PlantRelationsJsonCodec::encodeRelationship),
            "problemRelationships" to entry.problemRelationships.toJsonArray(PlantRelationsJsonCodec::encodeProblemRelationship),
        )

    fun starterTemplateJson(): String =
        """
        {
          "format": "$PLANT_PACK_FORMAT",
          "version": $PLANT_PACK_VERSION,
          "packId": "custom_starter_pack_example",
          "packName": "Custom Starter Pack (Sample - Replace Before Publishing)",
          "packVersion": "1.0.0",
          "origin": "user_imported",
          "sources": [
        ${starterSourceJson().prependIndent("    ")}
          ],
          "plants": [
        ${starterEntryJson().prependIndent("    ")}
          ]
        }
        """.trimIndent()

    private fun starterSourceJson(): String =
        """
        {
          "id": "source_example_rocket_guide",
          "sourceType": "extension_service",
          "status": "unverified",
          "title": "Sample Extension Reference (Replace with Real Citation)",
          "authorOrOrganisation": null,
          "publicationDate": null,
          "accessDate": null,
          "url": null,
          "geographicScope": "hemisphere",
          "hemisphere": "southern",
          "context": "sample_starter_template",
          "notes": "Replace with a verifiable publication, institution, or seed packet reference."
        }
        """.trimIndent()

    private fun starterEntryJson(): String =
        listOf(
            "{",
            starterPlantCoreJson().prependIndent("  ") + ",",
            starterCultivarJson().prependIndent("  ") + ",",
            starterMultiValuesJson().prependIndent("  ") + ",",
            starterFactsAndNotesJson().prependIndent("  "),
            "}",
        ).joinToString("\n")

    private fun starterPlantCoreJson(): String =
        """
        "plant": {
          "id": "plant_custom_rocket",
          "canonicalName": "Wild Rocket",
          "scientificName": "Diplotaxis tenuifolia",
          "genus": "Diplotaxis",
          "species": "tenuifolia",
          "family": "Brassicaceae",
          "lifecycle": "perennial",
          "description": "Sample entry: peppery salad green with a long harvest window. Replace or remove before publishing.",
          "status": "active",
          "growthRate": "fast",
          "supportRequirement": "none",
          "lightRequirement": "full_sun",
          "shadeTolerance": "moderate",
          "temperatureClass": "cool_season",
          "frostSensitivity": "tolerant",
          "heatTolerance": "moderate",
          "droughtTolerance": "moderate",
          "salinityTolerance": null,
          "waterloggingTolerance": "low",
          "maturity": "early",
          "maintenanceDemand": "low",
          "pollinationRequirement": "unknown",
          "containerSuitable": true,
          "fertilityRequirement": "moderate",
          "toxicity": "non_toxic",
          "dataOrigin": "user_imported"
        },
        "aliases": [
          { "alias": "Arugula", "aliasType": "common_name", "language": "en" },
          { "alias": "Wild Rucola", "aliasType": "synonym", "language": "en" },
          { "alias": "Wilde Roeket", "aliasType": "common_name", "language": "af" }
        ]
        """.trimIndent()

    private fun starterCultivarJson(): String =
        """
        "cultivars": [
          {
            "id": "cultivar_rocket_wasabi",
            "name": "Wasabi Rocket",
            "description": "Extra pungent serrated leaves.",
            "notes": "Performs well in cool-season containers.",
            "status": "active"
          }
        ],
        "cultivarOverrides": [
          {
            "cultivarId": "cultivar_rocket_wasabi",
            "daysToMaturityMin": 30,
            "daysToMaturityMax": 40,
            "daysToMaturityTypical": 35,
            "spacingCm": 18,
            "matureHeightCm": 30,
            "matureWidthCm": 25,
            "frostSensitivity": "tolerant",
            "lightRequirement": "full_sun",
            "growthHabit": "rosette",
            "containerSuitable": true,
            "diseaseResistanceNotes": "Tolerates flea beetle moderately well."
          }
        ]
        """.trimIndent()

    private fun starterMultiValuesJson(): String =
        """
        "multiValues": [
          { "kind": "plant_role", "valueId": "leafy_green" },
          { "kind": "plant_role", "valueId": "culinary" },
          { "kind": "food_production_category", "valueId": "leaf" },
          { "kind": "growth_habit", "valueId": "bushy" },
          { "kind": "root_behaviour", "valueId": "shallow" },
          { "kind": "growing_method", "valueId": "direct_sow" },
          { "kind": "propagation_method", "valueId": "seed" },
          { "kind": "planting_stock", "valueId": "seed" },
          { "kind": "water_requirement", "valueId": "moderate" },
          { "kind": "preferred_soil", "valueId": "loam" },
          { "kind": "soil_drainage", "valueId": "moderate" },
          { "kind": "rotation_group", "valueId": "rotationgroup_brassicaceae" }
        ]
        """.trimIndent()

    private fun starterFactsAndNotesJson(): String =
        """
        "numericFacts": [
          { "factKind": "spacing", "minValue": 15, "maxValue": 25, "typicalValue": 20, "unit": "centimetre" },
          { "factKind": "row_spacing", "typicalValue": 30, "unit": "centimetre" },
          { "factKind": "mature_height", "minValue": 25, "maxValue": 45, "typicalValue": 35, "unit": "centimetre" },
          { "factKind": "mature_width", "typicalValue": 30, "unit": "centimetre" },
          { "factKind": "seed_depth", "typicalValue": 0.5, "unit": "centimetre" },
          { "factKind": "preferred_ph", "minValue": 6.0, "maxValue": 7.0, "unit": "ph" },
          { "factKind": "days_to_maturity", "minValue": 35, "maxValue": 45, "typicalValue": 40, "unit": "day" }
        ],
        "temporalFacts": [
          {
            "factKind": "sowing_period",
            "startMonth": 3,
            "startDay": null,
            "endMonth": 9,
            "endDay": null,
            "season": "autumn",
            "hemisphere": "southern",
            "geographicScope": "hemisphere",
            "notes": "Cool-season sowing window for Southern Hemisphere temperate climates."
          },
          {
            "factKind": "transplanting_period",
            "startMonth": 4,
            "endMonth": 9,
            "season": "autumn",
            "hemisphere": "southern",
            "geographicScope": "hemisphere"
          },
          {
            "factKind": "harvest_period",
            "startMonth": 5,
            "endMonth": 11,
            "season": "winter",
            "hemisphere": "southern",
            "geographicScope": "hemisphere"
          }
        ],
        "notes": [
          { "noteKind": "culinary_uses", "text": "Cut outer leaves fresh for salads and garnishes." },
          { "noteKind": "watering", "text": "Keep soil evenly moist to slow bolting and soften pungency." }
        ],
        "plantSources": [
          {
            "sourceId": "source_example_rocket_guide",
            "sourceRelationship": "summarised",
            "notes": "Sample link; replace with real provenance for each compiled species."
          }
        ],
        "relationships": [],
        "problemRelationships": []
        """.trimIndent()
}

object PlantPackParser {
    fun parse(jsonText: String): ParsedPlantPackResult {
        val issues = mutableListOf<ValidationIssue>()
        val rootObj = parseRoot(jsonText, issues) ?: return ParsedPlantPackResult(null, null, issues)
        val version = validateHeader(rootObj, issues)
        val metadata = parseMetadata(rootObj, issues)
        val sources =
            decodeChildArray(rootObj, "sources", "$", issues) { o, p, iss ->
                BackupRecordParsers.parseSource(o, p, iss)
            }
        val entries = decodeEntries(rootObj, metadata, issues)
        val pack =
            if (issues.any { it.severity == IssueSeverity.ERROR }) {
                null
            } else {
                PlantPack(metadata = metadata, entries = entries, sources = sources)
            }
        return ParsedPlantPackResult(version, pack, issues)
    }

    private fun parseRoot(
        jsonText: String,
        issues: MutableList<ValidationIssue>,
    ): JsonValue.JsonObject? =
        try {
            SimpleJson.parse(jsonText).asObjectOrNull().also {
                if (it == null) issues += ValidationIssue(IssueSeverity.ERROR, "$", "Root JSON value must be an object.")
            }
        } catch (e: IllegalArgumentException) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$", "Malformed JSON: ${e.message}")
            null
        }

    private fun validateHeader(
        root: JsonValue.JsonObject,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        val format = root.fields["format"].asStringOrNull()
        if (format != PLANT_PACK_FORMAT) {
            issues +=
                ValidationIssue(
                    IssueSeverity.ERROR,
                    "$.format",
                    "Unsupported plant pack format '${format ?: "missing"}' (expected '$PLANT_PACK_FORMAT').",
                )
        }
        val version = root.fields["version"].asIntOrNull()
        if (version == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.version", "Missing numeric plant pack version.")
        } else if (version !in PLANT_PACK_MIN_VERSION..PLANT_PACK_VERSION) {
            issues +=
                ValidationIssue(
                    IssueSeverity.ERROR,
                    "$.version",
                    "Unsupported plant pack version $version (expected $PLANT_PACK_MIN_VERSION..$PLANT_PACK_VERSION).",
                )
        }
        return version
    }

    private fun parseMetadata(
        root: JsonValue.JsonObject,
        issues: MutableList<ValidationIssue>,
    ): PlantPackMetadata {
        val rawOrigin = root.fields["origin"].asStringOrNull()
        val origin =
            if (rawOrigin != null) {
                PlantJsonDecoder.validateVocab(rawOrigin, DataOrigin.entries, "$.origin", issues) ?: DataOrigin.USER_IMPORTED
            } else {
                DataOrigin.USER_IMPORTED
            }
        return PlantPackMetadata(
            packId = root.fields["packId"].asStringOrNull(),
            packName = root.fields["packName"].asStringOrNull(),
            packVersion = root.fields["packVersion"].asStringOrNull(),
            origin = origin,
        )
    }

    private fun decodeEntries(
        root: JsonValue.JsonObject,
        metadata: PlantPackMetadata,
        issues: MutableList<ValidationIssue>,
    ): List<PlantPackEntry> {
        val rawArray = root.fields["plants"].asArrayOrNull()
        if (rawArray == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.plants", "Plant pack must contain a 'plants' array.")
            return emptyList()
        }
        if (rawArray.items.isEmpty()) {
            issues += ValidationIssue(IssueSeverity.WARNING, "$.plants", "The 'plants' array is empty.")
            return emptyList()
        }
        return rawArray.items.mapIndexedNotNull { idx, item ->
            val obj = item.asObjectOrNull()
            if (obj == null) {
                issues += ValidationIssue(IssueSeverity.ERROR, "$.plants[$idx]", "Plant pack entry must be an object.")
                null
            } else {
                decodeEntry(obj, "$.plants[$idx]", metadata, issues)
            }
        }
    }

    private fun decodeEntry(
        obj: JsonValue.JsonObject,
        path: String,
        metadata: PlantPackMetadata,
        issues: MutableList<ValidationIssue>,
    ): PlantPackEntry? {
        val plantObj = obj.fields["plant"].asObjectOrNull() ?: obj
        val plantPath = if (obj.fields["plant"] != null) "$path.plant" else path
        val parsedPlant = PlantJsonDecoder.parsePlant(plantObj, plantPath, issues, metadata.origin) ?: return null
        val enrichedPlant =
            parsedPlant.copy(
                packId = parsedPlant.packId ?: metadata.packId,
                packVersion = parsedPlant.packVersion ?: metadata.packVersion,
            )
        val pid = enrichedPlant.id
        return PlantPackEntry(
            plant = enrichedPlant,
            aliases = decodeChildArray(obj, "aliases", path, issues) { o, p, iss -> PlantJsonDecoder.parseAlias(o, p, iss, pid) },
            cultivars =
                decodeChildArray(obj, "cultivars", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseCultivar(o, p, iss, pid, metadata.origin)?.copy(packId = metadata.packId)
                },
            cultivarOverrides =
                decodeChildArray(obj, "cultivarOverrides", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseCultivarOverride(o, p, iss, fallbackOrigin = metadata.origin)
                },
            multiValues =
                decodeChildArray(obj, "multiValues", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseMultiValue(o, p, iss, pid)
                },
            numericFacts =
                decodeChildArray(obj, "numericFacts", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseNumericFact(o, p, iss, pid)
                },
            temporalFacts =
                decodeChildArray(obj, "temporalFacts", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseTemporalFact(o, p, iss, pid)
                },
            notes = decodeChildArray(obj, "notes", path, issues) { o, p, iss -> PlantJsonDecoder.parseNote(o, p, iss, pid) },
            plantSources =
                decodeChildArray(obj, "plantSources", path, issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parsePlantSource(o, p, iss, pid)
                },
            relationships =
                decodeChildArray(obj, "relationships", path, issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parseRelationship(o, p, iss, pid)
                },
            problemRelationships =
                decodeChildArray(obj, "problemRelationships", path, issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parseProblemRelationship(o, p, iss, pid)
                },
        )
    }

    private inline fun <T> decodeChildArray(
        parent: JsonValue.JsonObject,
        key: String,
        parentPath: String,
        issues: MutableList<ValidationIssue>,
        mapper: (JsonValue.JsonObject, String, MutableList<ValidationIssue>) -> T?,
    ): List<T> {
        val raw = parent.fields[key] ?: return emptyList()
        val arr = raw.asArrayOrNull()
        if (arr == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$parentPath.$key", "Expected array for '$key'.")
            return emptyList()
        }
        return arr.items.mapIndexedNotNull { index, item ->
            val obj = item.asObjectOrNull()
            if (obj == null) {
                issues += ValidationIssue(IssueSeverity.ERROR, "$parentPath.$key[$index]", "Expected object item.")
                null
            } else {
                mapper(obj, "$parentPath.$key[$index]", issues)
            }
        }
    }
}
