package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

data class ParsedBackupResult(
    val formatVersion: Int?,
    val bundle: GardenBackupBundle?,
    val issues: List<ValidationIssue>,
)

/**
 * Validates and decodes a canonical JSON garden backup into domain models,
 * reporting structural, version, and vocabulary mismatches without throwing.
 */
object GardenBackupParser {
    fun parse(jsonText: String): ParsedBackupResult {
        val issues = mutableListOf<ValidationIssue>()
        val rootObj = parseRootObject(jsonText, issues) ?: return ParsedBackupResult(null, null, issues)
        val version = validateEnvelope(rootObj, issues)
        val garden = parseGarden(rootObj.fields["garden"].asObjectOrNull(), issues)
        val hasBlockingError = issues.any { it.severity == IssueSeverity.ERROR } || garden == null
        val bundle =
            if (hasBlockingError) {
                null
            } else {
                val decoded = decodeBundle(rootObj, garden, parseSections(rootObj), issues)
                decoded.takeIf { issues.none { it.severity == IssueSeverity.ERROR } }
            }
        return ParsedBackupResult(version, bundle, issues)
    }

    private fun parseRootObject(
        jsonText: String,
        issues: MutableList<ValidationIssue>,
    ): JsonValue.JsonObject? =
        try {
            val root = SimpleJson.parse(jsonText)
            root.asObjectOrNull().also {
                if (it == null) issues += ValidationIssue(IssueSeverity.ERROR, "$", "Root JSON value must be an object.")
            }
        } catch (e: IllegalArgumentException) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$", "Malformed JSON: ${e.message}")
            null
        }

    private fun validateEnvelope(
        root: JsonValue.JsonObject,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        val format = root.fields["format"].asStringOrNull()
        if (format != BACKUP_FORMAT) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.format", "Unsupported backup format '${format ?: "missing"}'.")
        }
        val version = root.fields["version"].asIntOrNull()
        if (version == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.version", "Missing numeric backup version.")
        } else if (version != BACKUP_VERSION) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.version", "Unsupported backup version $version (expected $BACKUP_VERSION).")
        }
        if (root.fields["garden"].asObjectOrNull() == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.garden", "Backup is missing required garden metadata.")
        }
        val isComplete = root.fields["complete"].asBooleanOrNull() ?: true
        if (!isComplete) {
            issues += ValidationIssue(IssueSeverity.WARNING, "$.complete", "This file is a selective export, not a complete backup.")
        }
        return version
    }

    private fun parseSections(root: JsonValue.JsonObject): Set<BackupSection> =
        root.fields["includedSections"]
            .asArrayOrNull()
            ?.items
            ?.mapNotNull { item -> item.asStringOrNull()?.let { runCatching { BackupSection.valueOf(it) }.getOrNull() } }
            ?.toSet()
            ?: BackupSection.entries.toSet()

    private fun decodeBundle(
        root: JsonValue.JsonObject,
        garden: Garden,
        sections: Set<BackupSection>,
        issues: MutableList<ValidationIssue>,
    ): GardenBackupBundle {
        val base =
            GardenBackupBundle(
                isComplete = root.fields["complete"].asBooleanOrNull() ?: true,
                exportedAt = root.fields["exportedAt"].asLongOrNull() ?: 0L,
                includedSections = sections,
                warningNote = root.fields["warningNote"].asStringOrNull(),
                garden = garden,
                preferences = decodeArray(root, "preferences", issues, BackupEntityParsers::parsePreference),
                plantPreferences = decodeArray(root, "plantPreferences", issues, BackupEntityParsers::parsePlantPreference),
                areas = decodeArray(root, "areas", issues, BackupEntityParsers::parseArea),
                growingSpaces = decodeArray(root, "growingSpaces", issues, BackupEntityParsers::parseGrowingSpace),
                spatialObjects = decodeArray(root, "spatialObjects", issues, BackupEntityParsers::parseSpatialObject),
                plantInstances = decodeArray(root, "plantInstances", issues, BackupEntityParsers::parsePlantInstance),
                soilRecords = decodeArray(root, "soilRecords", issues, BackupRecordParsers::parseSoilRecord),
                measurements = decodeArray(root, "measurements", issues, BackupRecordParsers::parseMeasurement),
                observations = decodeArray(root, "observations", issues, BackupRecordParsers::parseObservation),
                activities = decodeArray(root, "activities", issues, BackupRecordParsers::parseActivity),
                harvests = decodeArray(root, "harvests", issues, BackupRecordParsers::parseHarvest),
                harvestLosses = decodeArray(root, "harvestLosses", issues, BackupRecordParsers::parseHarvestLoss),
                problems = decodeArray(root, "problems", issues, BackupRecordParsers::parseProblem),
                plans = decodeArray(root, "plans", issues, BackupPlanningParsers::parsePlan),
                planTargets = decodeArray(root, "planTargets", issues, BackupPlanningParsers::parsePlanTarget),
                recommendations = decodeArray(root, "recommendations", issues, BackupPlanningParsers::parseRecommendation),
                recommendationFactors = decodeArray(root, "recommendationFactors", issues, BackupPlanningParsers::parseFactor),
                recommendationEvidence = decodeArray(root, "recommendationEvidence", issues, BackupPlanningParsers::parseEvidence),
                userDecisions = decodeArray(root, "userDecisions", issues, BackupPlanningParsers::parseDecision),
                inboxItems = decodeArray(root, "inboxItems", issues, BackupPlanningParsers::parseInboxItem),
                experiments = decodeArray(root, "experiments", issues, BackupPlanningParsers::parseExperiment),
                sources = decodeArray(root, "sources", issues, BackupRecordParsers::parseSource),
                growingSpaceHistory = decodeArray(root, "growingSpaceHistory", issues, BackupEntityParsers::parseGrowingSpaceHistory),
                spatialObjectHistory = decodeArray(root, "spatialObjectHistory", issues, BackupEntityParsers::parseSpatialObjectHistory),
                plantInstanceHistory = decodeArray(root, "plantInstanceHistory", issues, BackupEntityParsers::parsePlantInstanceHistory),
                problemObservations = decodeArray(root, "problemObservations", issues, BackupRecordParsers::parseProblemObservation),
                experimentLinks = decodeArray(root, "experimentLinks", issues, BackupPlanningParsers::parseExperimentLink),
            )
        return withCustomPlantArrays(base, root, issues)
    }

    private fun withCustomPlantArrays(
        base: GardenBackupBundle,
        root: JsonValue.JsonObject,
        issues: MutableList<ValidationIssue>,
    ): GardenBackupBundle =
        base.copy(
            customPlants = decodeArray(root, "customPlants", issues) { o, p, iss -> PlantJsonDecoder.parsePlant(o, p, iss) },
            customPlantAliases = decodeArray(root, "customPlantAliases", issues) { o, p, iss -> PlantJsonDecoder.parseAlias(o, p, iss) },
            customCultivars = decodeArray(root, "customCultivars", issues) { o, p, iss -> PlantJsonDecoder.parseCultivar(o, p, iss) },
            customCultivarOverrides =
                decodeArray(root, "customCultivarOverrides", issues) { o, p, iss ->
                    PlantJsonDecoder.parseCultivarOverride(o, p, iss)
                },
            customPlantMultiValues =
                decodeArray(root, "customPlantMultiValues", issues) { o, p, iss ->
                    PlantJsonDecoder.parseMultiValue(o, p, iss)
                },
            customPlantNumericFacts =
                decodeArray(root, "customPlantNumericFacts", issues) { o, p, iss ->
                    PlantJsonDecoder.parseNumericFact(o, p, iss)
                },
            customPlantTemporalFacts =
                decodeArray(root, "customPlantTemporalFacts", issues) { o, p, iss ->
                    PlantJsonDecoder.parseTemporalFact(o, p, iss)
                },
            customPlantNotes = decodeArray(root, "customPlantNotes", issues) { o, p, iss -> PlantJsonDecoder.parseNote(o, p, iss) },
            customRotationGroups =
                decodeArray(root, "customRotationGroups", issues) { o, p, iss ->
                    PlantJsonDecoder.parseRotationGroup(o, p, iss)
                },
            customPlantRelationships =
                decodeArray(root, "customPlantRelationships", issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parseRelationship(o, p, iss)
                },
            customPlantProblemRelationships =
                decodeArray(root, "customPlantProblemRelationships", issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parseProblemRelationship(o, p, iss)
                },
            customPlantSources =
                decodeArray(root, "customPlantSources", issues) { o, p, iss ->
                    PlantRelationsJsonCodec.parsePlantSource(o, p, iss)
                },
        )

    private inline fun <T> decodeArray(
        root: JsonValue.JsonObject,
        key: String,
        issues: MutableList<ValidationIssue>,
        mapper: (JsonValue.JsonObject, String, MutableList<ValidationIssue>) -> T?,
    ): List<T> {
        val raw = root.fields[key] ?: return emptyList()
        val arr = raw.asArrayOrNull()
        if (arr == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$.$key", "Expected array for '$key'.")
            return emptyList()
        }
        return arr.items.mapIndexedNotNull { index, item ->
            val obj = item.asObjectOrNull()
            if (obj == null) {
                issues += ValidationIssue(IssueSeverity.ERROR, "$.$key[$index]", "Expected object item.")
                null
            } else {
                mapper(obj, "$.$key[$index]", issues)
            }
        }
    }

    private fun parseGarden(
        obj: JsonValue.JsonObject?,
        issues: MutableList<ValidationIssue>,
    ): Garden? {
        if (obj == null) return null
        val id = BackupParseHelpers.reqString(obj, "id", "$.garden", issues)
        val name = BackupParseHelpers.reqString(obj, "name", "$.garden", issues)
        val hemisphere =
            BackupParseHelpers.reqVocabField(obj, "hemisphere", "$.garden", Hemisphere::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", "$.garden", RecordStatus::fromId, issues)
        if (id == null || name == null) return null
        if (hemisphere == null || status == null) return null
        return Garden(
            id = id,
            name = name,
            description = obj.fields["description"].asStringOrNull(),
            countryCode = obj.fields["countryCode"].asStringOrNull(),
            region = obj.fields["region"].asStringOrNull(),
            locality = obj.fields["locality"].asStringOrNull(),
            latitude = obj.fields["latitude"].asDoubleOrNull(),
            longitude = obj.fields["longitude"].asDoubleOrNull(),
            timezone = obj.fields["timezone"].asStringOrNull(),
            hemisphere = hemisphere,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
            lastSpringFrostMonth = obj.fields["lastSpringFrostMonth"].asIntOrNull(),
            lastSpringFrostDay = obj.fields["lastSpringFrostDay"].asIntOrNull(),
            firstAutumnFrostMonth = obj.fields["firstAutumnFrostMonth"].asIntOrNull(),
            firstAutumnFrostDay = obj.fields["firstAutumnFrostDay"].asIntOrNull(),
            hardinessZone = obj.fields["hardinessZone"].asStringOrNull(),
            frostDatesUserConfirmed = obj.fields["frostDatesUserConfirmed"].asBooleanOrNull() ?: false,
        )
    }
}

internal object BackupParseHelpers {
    fun reqString(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): String? {
        val value = obj.fields[key].asStringOrNull()
        if (value.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.$key", "Missing required string '$key'.")
        }
        return value?.takeUnless { it.isBlank() }
    }

    fun <T> reqVocabField(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        lookup: (String) -> T?,
        issues: MutableList<ValidationIssue>,
    ): T? {
        val id = reqString(obj, key, path, issues) ?: return null
        val resolved = lookup(id)
        if (resolved == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.$key", "Unknown canonical vocabulary id '$id'.")
        }
        return resolved
    }

    fun <T> optVocab(
        path: String,
        id: String?,
        lookup: (String) -> T?,
        issues: MutableList<ValidationIssue>,
    ): T? {
        val resolved = id?.let(lookup)
        if (id != null && resolved == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Unknown canonical vocabulary id '$id'.")
        }
        return resolved
    }

    fun parseKnownDate(
        raw: JsonValue?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): com.mytuin.gardenplanner.domain.model.garden.KnownDate? {
        if (raw == null || raw is JsonValue.JsonNull) return null
        val obj = raw.asObjectOrNull()
        val dateStr = obj?.fields?.get("date").asStringOrNull()
        val timeRaw = obj?.fields?.get("time")
        val hasInvalidTime = timeRaw != null && timeRaw !is JsonValue.JsonNull && timeRaw.asStringOrNull() == null
        when {
            obj == null -> issues += ValidationIssue(IssueSeverity.ERROR, path, "KnownDate must be a JSON object.")
            dateStr.isNullOrBlank() ->
                issues += ValidationIssue(IssueSeverity.ERROR, "$path.date", "KnownDate is missing required 'date' string.")
            hasInvalidTime -> issues += ValidationIssue(IssueSeverity.ERROR, "$path.time", "KnownDate 'time' must be a string.")
            else ->
                return try {
                    val date = LocalDate.parse(dateStr)
                    val time = timeRaw.asStringOrNull()?.let { LocalTime.parse(it) }
                    com.mytuin.gardenplanner.domain.model.garden
                        .KnownDate(date, time)
                } catch (e: DateTimeParseException) {
                    issues += ValidationIssue(IssueSeverity.ERROR, path, "Invalid KnownDate: ${e.message}")
                    null
                }
        }
        return null
    }

    fun parseGeometry(
        raw: JsonValue?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): com.mytuin.gardenplanner.domain.model.garden.Geometry? {
        if (raw == null || raw is JsonValue.JsonNull) return null
        val obj = raw.asObjectOrNull()
        if (obj == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Geometry must be a JSON object.")
            return null
        }
        val type = obj.fields["type"].asStringOrNull()
        if (type.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.type", "Geometry is missing 'type'.")
            return null
        }
        return try {
            when (type) {
                "point" ->
                    parseCoordinate(obj.fields["at"], "$path.at", issues)?.let {
                        com.mytuin.gardenplanner.domain.model.garden.Geometry
                            .Point(it)
                    }
                "line" ->
                    parseCoordinateList(obj.fields["vertices"], "$path.vertices", issues)?.let {
                        com.mytuin.gardenplanner.domain.model.garden.Geometry
                            .LineString(it)
                    }
                "polygon" ->
                    parseCoordinateList(obj.fields["ring"], "$path.ring", issues)?.let {
                        com.mytuin.gardenplanner.domain.model.garden.Geometry
                            .Polygon(it)
                    }
                else -> {
                    issues += ValidationIssue(IssueSeverity.ERROR, path, "Unknown geometry type '$type'.")
                    null
                }
            }
        } catch (e: IllegalArgumentException) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Invalid geometry: ${e.message}")
            null
        }
    }

    private fun parseCoordinateList(
        raw: JsonValue?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): List<com.mytuin.gardenplanner.domain.model.garden.Coordinate>? {
        val arr = raw.asArrayOrNull()
        if (arr == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Geometry coordinates must be an array.")
            return null
        }
        val coords = mutableListOf<com.mytuin.gardenplanner.domain.model.garden.Coordinate>()
        var allValid = true
        arr.items.forEachIndexed { index, item ->
            val coord = parseCoordinate(item, "$path[$index]", issues)
            if (coord == null) {
                allValid = false
            } else {
                coords += coord
            }
        }
        return coords.takeIf { allValid }
    }

    private fun parseCoordinate(
        raw: JsonValue?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): com.mytuin.gardenplanner.domain.model.garden.Coordinate? {
        val obj = raw.asObjectOrNull()
        val x =
            obj
                ?.fields
                ?.get("x")
                .asDoubleOrNull()
                ?.takeIf { it.isFinite() }
        val y =
            obj
                ?.fields
                ?.get("y")
                .asDoubleOrNull()
                ?.takeIf { it.isFinite() }
        return if (x != null && y != null) {
            com.mytuin.gardenplanner.domain.model.garden
                .Coordinate(x, y)
        } else {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Coordinate must be an object with finite numeric x and y.")
            null
        }
    }
}
