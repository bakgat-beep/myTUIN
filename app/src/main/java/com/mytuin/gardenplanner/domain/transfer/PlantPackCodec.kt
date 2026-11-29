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
        )

    fun starterTemplateJson(): String =
        """
        {
          "format": "$PLANT_PACK_FORMAT",
          "version": $PLANT_PACK_VERSION,
          "packId": "custom_starter_pack",
          "packName": "Custom Starter Plants",
          "packVersion": "1.0.0",
          "origin": "user_imported",
          "plants": [
        ${starterEntryJson().prependIndent("    ")}
          ]
        }
        """.trimIndent()

    private fun starterEntryJson(): String =
        """
        {
          "plant": {
            "id": "plant_custom_borage",
            "canonicalName": "Borage",
            "scientificName": "Borago officinalis",
            "family": "Boraginaceae",
            "lifecycle": "annual",
            "description": "Edible blue star-shaped flowers that attract pollinators.",
            "lightRequirement": "full_sun",
            "temperatureClass": "cool_season",
            "frostSensitivity": "moderately_sensitive",
            "containerSuitable": true,
            "toxicity": "non_toxic"
          },
          "aliases": [{ "alias": "Starflower", "aliasType": "common_name" }],
          "cultivars": [
            {
              "id": "cultivar_borage_alba",
              "name": "Alba",
              "description": "White-flowered selection with mild cucumber flavour."
            }
          ],
          "cultivarOverrides": [
            {
              "cultivarId": "cultivar_borage_alba",
              "daysToMaturityMin": 50,
              "daysToMaturityMax": 60,
              "spacingCm": 30,
              "containerSuitable": true
            }
          ],
          "multiValues": [
            { "kind": "plant_role", "valueId": "pollinator_support" },
            { "kind": "water_requirement", "valueId": "low" }
          ],
          "numericFacts": [
            { "factKind": "spacing", "typicalValue": 35, "unit": "centimetre" },
            { "factKind": "days_to_maturity", "minValue": 55, "maxValue": 65, "unit": "day" }
          ],
          "temporalFacts": [
            { "factKind": "sowing_period", "startMonth": 4, "endMonth": 6 },
            { "factKind": "harvest_period", "startMonth": 6, "endMonth": 9 }
          ],
          "notes": [
            { "noteKind": "culinary_uses", "text": "Use fresh leaves and blossoms in salads and cold drinks." }
          ]
        }
        """.trimIndent()
}

object PlantPackParser {
    fun parse(jsonText: String): ParsedPlantPackResult {
        val issues = mutableListOf<ValidationIssue>()
        val rootObj = parseRoot(jsonText, issues) ?: return ParsedPlantPackResult(null, null, issues)
        val version = validateHeader(rootObj, issues)
        val metadata = parseMetadata(rootObj, issues)
        val entries = decodeEntries(rootObj, metadata, issues)
        val pack =
            if (issues.any { it.severity == IssueSeverity.ERROR }) {
                null
            } else {
                PlantPack(metadata = metadata, entries = entries)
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
        } else if (version != PLANT_PACK_VERSION) {
            issues +=
                ValidationIssue(
                    IssueSeverity.ERROR,
                    "$.version",
                    "Unsupported plant pack version $version (expected $PLANT_PACK_VERSION).",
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
        return PlantPackEntry(
            plant = enrichedPlant,
            aliases =
                decodeChildArray(
                    obj,
                    "aliases",
                    path,
                    issues,
                ) { o, p, iss -> PlantJsonDecoder.parseAlias(o, p, iss, enrichedPlant.id) },
            cultivars =
                decodeChildArray(obj, "cultivars", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseCultivar(o, p, iss, enrichedPlant.id, metadata.origin)?.copy(
                        packId = metadata.packId,
                    )
                },
            cultivarOverrides =
                decodeChildArray(obj, "cultivarOverrides", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseCultivarOverride(o, p, iss)
                },
            multiValues =
                decodeChildArray(obj, "multiValues", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseMultiValue(o, p, iss, enrichedPlant.id)
                },
            numericFacts =
                decodeChildArray(obj, "numericFacts", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseNumericFact(o, p, iss, enrichedPlant.id)
                },
            temporalFacts =
                decodeChildArray(obj, "temporalFacts", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseTemporalFact(o, p, iss, enrichedPlant.id)
                },
            notes =
                decodeChildArray(obj, "notes", path, issues) { o, p, iss ->
                    PlantJsonDecoder.parseNote(o, p, iss, enrichedPlant.id)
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
