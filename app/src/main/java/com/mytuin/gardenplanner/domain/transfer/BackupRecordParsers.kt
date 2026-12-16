package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod

internal object BackupRecordParsers {
    fun parseSoilRecord(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): SoilRecord? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, RecordStatus::fromId, issues)
        return if (id != null && gId != null && status != null) {
            SoilRecord(
                id = id,
                gardenId = gId,
                status = status,
                createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
                updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
                areaId = obj.fields["areaId"].asStringOrNull(),
                growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
                name = obj.fields["name"].asStringOrNull(),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        } else {
            null
        }
    }

    fun parseMeasurement(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Measurement? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val property = BackupParseHelpers.reqVocabField(obj, "property", path, MeasurementProperty::fromId, issues)
        val unit = BackupParseHelpers.reqVocabField(obj, "unit", path, QuantityUnit::fromId, issues)
        val confidence = BackupParseHelpers.reqVocabField(obj, "confidence", path, Confidence::fromId, issues)
        val measuredAt = BackupParseHelpers.parseKnownDate(obj.fields["measuredAt"], "$path.measuredAt", issues)
        val value = obj.fields["value"].asDoubleOrNull()
        if (measuredAt == null || value == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Measurement requires numeric value and measuredAt.")
        }
        if (id == null || gId == null || property == null) return null
        if (unit == null || confidence == null) return null
        if (measuredAt == null || value == null) return null
        return Measurement(
            id = id,
            gardenId = gId,
            property = property,
            value = value,
            unit = unit,
            measuredAt = measuredAt,
            confidence = confidence,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            areaId = obj.fields["areaId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            spatialObjectId = obj.fields["spatialObjectId"].asStringOrNull(),
            plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
            sourceId = obj.fields["sourceId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseObservation(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Observation? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val actId = BackupParseHelpers.reqString(obj, "activityId", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val obsType = BackupParseHelpers.reqVocabField(obj, "observationType", path, ObservationType::fromId, issues)
        val confidence = BackupParseHelpers.reqVocabField(obj, "confidence", path, Confidence::fromId, issues)
        if (id == null || actId == null || gId == null) return null
        if (obsType == null || confidence == null) return null
        return Observation(
            id = id,
            activityId = actId,
            gardenId = gId,
            observedAt = obj.fields["observedAt"].asLongOrNull() ?: 0L,
            observationType = obsType,
            confidence = confidence,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            areaId = obj.fields["areaId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            spatialObjectId = obj.fields["spatialObjectId"].asStringOrNull(),
            plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
            structuredValues = obj.fields["structuredValues"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseActivity(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Activity? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val actType = BackupParseHelpers.reqVocabField(obj, "activityType", path, ActivityType::fromId, issues)
        return if (id != null && gId != null && actType != null) {
            Activity(
                id = id,
                gardenId = gId,
                activityType = actType,
                occurredAt = obj.fields["occurredAt"].asLongOrNull() ?: 0L,
                createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
                areaId = obj.fields["areaId"].asStringOrNull(),
                growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
                spatialObjectId = obj.fields["spatialObjectId"].asStringOrNull(),
                plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
                planId = obj.fields["planId"].asStringOrNull(),
                quantity = obj.fields["quantity"].asDoubleOrNull(),
                unit = BackupParseHelpers.optVocab("$path.unit", obj.fields["unit"].asStringOrNull(), QuantityUnit::fromId, issues),
                detail = parseActivityDetail(obj.fields["detail"].asObjectOrNull(), "$path.detail", issues),
                dataOrigin =
                    BackupParseHelpers.optVocab(
                        "$path.dataOrigin",
                        obj.fields["dataOrigin"].asStringOrNull(),
                        DataOrigin::fromId,
                        issues,
                    ),
                status = BackupParseHelpers.optVocab("$path.status", obj.fields["status"].asStringOrNull(), RecordStatus::fromId, issues),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        } else {
            null
        }
    }

    private fun parseActivityDetail(
        obj: JsonValue.JsonObject?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): ActivityDetail {
        val kind = obj?.fields?.get("kind")?.asStringOrNull() ?: return ActivityDetail.Plain
        val methodId = obj.fields["method"].asStringOrNull()
        return when (kind) {
            "planting" -> ActivityDetail.Planting(BackupParseHelpers.optVocab("$path.method", methodId, PlantingMethod::fromId, issues))
            "watering" -> ActivityDetail.Watering(BackupParseHelpers.optVocab("$path.method", methodId, WateringMethod::fromId, issues))
            "feeding" -> ActivityDetail.Feeding(BackupParseHelpers.optVocab("$path.method", methodId, FeedingMethod::fromId, issues))
            "pruning" -> ActivityDetail.Pruning(BackupParseHelpers.optVocab("$path.method", methodId, PruningMethod::fromId, issues))
            "soil_work" -> ActivityDetail.SoilWork(BackupParseHelpers.optVocab("$path.method", methodId, SoilWorkMethod::fromId, issues))
            "intervention" ->
                ActivityDetail.Intervention(
                    BackupParseHelpers.optVocab("$path.method", methodId, InterventionType::fromId, issues),
                )
            else -> ActivityDetail.Plain
        }
    }

    fun parseHarvest(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Harvest? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val actId = BackupParseHelpers.reqString(obj, "activityId", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val unit = BackupParseHelpers.reqVocabField(obj, "unit", path, QuantityUnit::fromId, issues)
        val date = BackupParseHelpers.parseKnownDate(obj.fields["date"], "$path.date", issues)
        val qty = obj.fields["quantity"].asDoubleOrNull()
        if (date == null || qty == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Harvest requires numeric quantity and date.")
        }
        if (id == null || actId == null || gId == null) return null
        if (unit == null || date == null || qty == null) return null
        return Harvest(
            id = id,
            activityId = actId,
            gardenId = gId,
            date = date,
            quantity = qty,
            unit = unit,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            sizeCategory =
                BackupParseHelpers.optVocab(
                    "$path.sizeCategory",
                    obj.fields["sizeCategory"].asStringOrNull(),
                    HarvestSizeCategory::fromId,
                    issues,
                ),
            preservationMethod =
                BackupParseHelpers.optVocab(
                    "$path.preservationMethod",
                    obj.fields["preservationMethod"].asStringOrNull(),
                    PreservationMethod::fromId,
                    issues,
                ),
            plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseHarvestLoss(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): HarvestLoss? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val unit = BackupParseHelpers.reqVocabField(obj, "unit", path, QuantityUnit::fromId, issues)
        val date = BackupParseHelpers.parseKnownDate(obj.fields["date"], "$path.date", issues)
        val qty = obj.fields["quantity"].asDoubleOrNull()
        if (date == null || qty == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "HarvestLoss requires numeric quantity and date.")
        }
        if (id == null || gId == null || unit == null) return null
        if (date == null || qty == null) return null
        return HarvestLoss(
            id = id,
            gardenId = gId,
            date = date,
            quantity = qty,
            unit = unit,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            activityId = obj.fields["activityId"].asStringOrNull(),
            cause = BackupParseHelpers.optVocab("$path.cause", obj.fields["cause"].asStringOrNull(), HarvestLossCause::fromId, issues),
            severity =
                BackupParseHelpers.optVocab(
                    "$path.severity",
                    obj.fields["severity"].asStringOrNull(),
                    HarvestLossSeverity::fromId,
                    issues,
                ),
            plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseProblem(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Problem? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val problemType = BackupParseHelpers.reqVocabField(obj, "problemType", path, ProblemCategory::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, ProblemStatus::fromId, issues)
        if (id == null || gId == null || name == null) return null
        if (problemType == null || status == null) return null
        return Problem(
            id = id,
            gardenId = gId,
            name = name,
            problemType = problemType,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
            severity =
                BackupParseHelpers.optVocab(
                    "$path.severity",
                    obj.fields["severity"].asStringOrNull(),
                    ProblemSeverity::fromId,
                    issues,
                ),
            confidence =
                BackupParseHelpers.optVocab(
                    "$path.confidence",
                    obj.fields["confidence"].asStringOrNull(),
                    Confidence::fromId,
                    issues,
                ),
            recordStatus =
                BackupParseHelpers.optVocab(
                    "$path.recordStatus",
                    obj.fields["recordStatus"].asStringOrNull(),
                    RecordStatus::fromId,
                    issues,
                ),
            description = obj.fields["description"].asStringOrNull(),
            areaId = obj.fields["areaId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            plantInstanceId = obj.fields["plantInstanceId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
            priority =
                BackupParseHelpers.optVocab(
                    "$path.priority",
                    obj.fields["priority"].asStringOrNull(),
                    ProblemPriority::fromId,
                    issues,
                ),
            resolvedAt = obj.fields["resolvedAt"].asLongOrNull(),
        )
    }

    fun parseProblemObservation(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): ProblemObservation? {
        val problemId = BackupParseHelpers.reqString(obj, "problemId", path, issues)
        val obsId = BackupParseHelpers.reqString(obj, "observationId", path, issues)
        if (problemId == null || obsId == null) return null
        val direction =
            BackupParseHelpers.optVocab(
                "$path.evidenceDirection",
                obj.fields["evidenceDirection"].asStringOrNull(),
                ProblemEvidenceDirection::fromId,
                issues,
            )
        return ProblemObservation(
            problemId = problemId,
            observationId = obsId,
            evidenceDirection = direction,
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseSource(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Source? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val sourceType = BackupParseHelpers.reqVocabField(obj, "sourceType", path, SourceType::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, SourceStatus::fromId, issues)
        if (id == null || sourceType == null || status == null) return null
        val scope =
            BackupParseHelpers.optVocab(
                "$path.geographicScope",
                obj.fields["geographicScope"].asStringOrNull(),
                GeographicScope::fromId,
                issues,
            )
        val hemisphere =
            BackupParseHelpers.optVocab(
                "$path.hemisphere",
                obj.fields["hemisphere"].asStringOrNull(),
                Hemisphere::fromId,
                issues,
            )
        return Source(
            id = id,
            sourceType = sourceType,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            title = obj.fields["title"].asStringOrNull(),
            authorOrOrganisation = obj.fields["authorOrOrganisation"].asStringOrNull(),
            publicationDate = BackupParseHelpers.parseKnownDate(obj.fields["publicationDate"], "$path.publicationDate", issues),
            accessDate = BackupParseHelpers.parseKnownDate(obj.fields["accessDate"], "$path.accessDate", issues),
            url = obj.fields["url"].asStringOrNull(),
            geographicScope = scope,
            hemisphere = hemisphere,
            context = obj.fields["context"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }
}
