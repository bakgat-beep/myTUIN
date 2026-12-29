package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus

internal object BackupEntityParsers {
    fun parsePreference(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): GardenPreference? {
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val key = BackupParseHelpers.reqVocabField(obj, "key", path, GardenPreferenceKey::fromId, issues)
        val priority = BackupParseHelpers.reqVocabField(obj, "priority", path, GardenPriority::fromId, issues)
        return if (gId != null && key != null && priority != null) GardenPreference(gId, key, priority) else null
    }

    fun parsePlantPreference(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): GardenPlantPreference? {
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val plantId = BackupParseHelpers.reqString(obj, "plantId", path, issues)
        val kind = BackupParseHelpers.reqVocabField(obj, "kind", path, GardenPlantPreferenceKind::fromId, issues)
        return if (gId != null && plantId != null && kind != null) GardenPlantPreference(gId, plantId, kind) else null
    }

    fun parseArea(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Area? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val areaType = BackupParseHelpers.reqVocabField(obj, "areaType", path, AreaType::fromId, issues)
        val status = BackupParseHelpers.optVocab("$path.status", obj.fields["status"].asStringOrNull(), RecordStatus::fromId, issues)
        val geom = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues)
        if (id == null || gId == null) return null
        if (name == null || areaType == null) return null
        return Area(
            id = id,
            gardenId = gId,
            name = name,
            areaType = areaType,
            description = obj.fields["description"].asStringOrNull(),
            geometry = geom,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
        )
    }

    fun parseGrowingSpace(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): GrowingSpace? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val spaceType = BackupParseHelpers.reqVocabField(obj, "spaceType", path, GrowingSpaceType::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, RecordStatus::fromId, issues)
        if (id == null || gId == null || name == null) return null
        if (spaceType == null || status == null) return null
        return GrowingSpace(
            id = id,
            gardenId = gId,
            name = name,
            spaceType = spaceType,
            status = status,
            geometry = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues),
            lengthMetres = obj.fields["lengthMetres"].asDoubleOrNull(),
            widthMetres = obj.fields["widthMetres"].asDoubleOrNull(),
            heightMetres = obj.fields["heightMetres"].asDoubleOrNull(),
            diameterMetres = obj.fields["diameterMetres"].asDoubleOrNull(),
            areaSquareMetres = obj.fields["areaSquareMetres"].asDoubleOrNull(),
            volumeCubicMetres = obj.fields["volumeCubicMetres"].asDoubleOrNull(),
            description = obj.fields["description"].asStringOrNull(),
            areaId = obj.fields["areaId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
        )
    }

    fun parseSpatialObject(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): SpatialObject? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val objectType = BackupParseHelpers.reqVocabField(obj, "objectType", path, InfrastructureType::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, RecordStatus::fromId, issues)
        val geom = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues)
        if (geom == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.geometry", "SpatialObject requires non-null geometry.")
        }
        if (id == null || gId == null || objectType == null) return null
        if (status == null || geom == null) return null
        return SpatialObject(
            id = id,
            gardenId = gId,
            objectType = objectType,
            geometry = geom,
            status = status,
            name = obj.fields["name"].asStringOrNull(),
            description = obj.fields["description"].asStringOrNull(),
            areaId = obj.fields["areaId"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
        )
    }

    fun parsePlantInstance(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): PlantInstance? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val plantId = BackupParseHelpers.reqString(obj, "plantId", path, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, RecordStatus::fromId, issues)
        if (id == null || gId == null) return null
        if (plantId == null || status == null) return null
        return PlantInstance(
            id = id,
            gardenId = gId,
            plantId = plantId,
            status = status,
            cultivarId = obj.fields["cultivarId"].asStringOrNull(),
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            spatialObjectId = obj.fields["spatialObjectId"].asStringOrNull(),
            name = obj.fields["name"].asStringOrNull(),
            quantity = obj.fields["quantity"].asIntOrNull(),
            plannedDate = BackupParseHelpers.parseKnownDate(obj.fields["plannedDate"], "$path.plannedDate", issues),
            plantedDate = BackupParseHelpers.parseKnownDate(obj.fields["plantedDate"], "$path.plantedDate", issues),
            expectedEndDate = BackupParseHelpers.parseKnownDate(obj.fields["expectedEndDate"], "$path.expectedEndDate", issues),
            removedDate = BackupParseHelpers.parseKnownDate(obj.fields["removedDate"], "$path.removedDate", issues),
            plantingStock =
                BackupParseHelpers.optVocab(
                    "$path.plantingStock",
                    obj.fields["plantingStock"].asStringOrNull(),
                    PlantingStockType::fromId,
                    issues,
                ),
            lifecycle =
                BackupParseHelpers.optVocab(
                    "$path.lifecycle",
                    obj.fields["lifecycle"].asStringOrNull(),
                    PlantInstanceLifecycle::fromId,
                    issues,
                ),
            geometry = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues),
            iconKey = obj.fields["iconKey"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
        )
    }

    fun parseGrowingSpaceHistory(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): GrowingSpaceHistory? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val spaceId = BackupParseHelpers.reqString(obj, "growingSpaceId", path, issues)
        val validFrom = obj.fields["validFrom"].asLongOrNull()
        val validTo = obj.fields["validTo"].asLongOrNull()
        val recordedAt = obj.fields["recordedAt"].asLongOrNull()
        if (validFrom == null || validTo == null || recordedAt == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "GrowingSpaceHistory requires validFrom, validTo, and recordedAt.")
            return null
        }
        if (id == null || spaceId == null) return null
        return GrowingSpaceHistory(
            id = id,
            growingSpaceId = spaceId,
            geometry = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues),
            lengthMetres = obj.fields["lengthMetres"].asDoubleOrNull(),
            widthMetres = obj.fields["widthMetres"].asDoubleOrNull(),
            heightMetres = obj.fields["heightMetres"].asDoubleOrNull(),
            diameterMetres = obj.fields["diameterMetres"].asDoubleOrNull(),
            areaSquareMetres = obj.fields["areaSquareMetres"].asDoubleOrNull(),
            volumeCubicMetres = obj.fields["volumeCubicMetres"].asDoubleOrNull(),
            validFrom = validFrom,
            validTo = validTo,
            recordedAt = recordedAt,
            reason = obj.fields["reason"].asStringOrNull(),
        )
    }

    fun parseSpatialObjectHistory(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): SpatialObjectHistory? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val objectId = BackupParseHelpers.reqString(obj, "spatialObjectId", path, issues)
        val geom = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues)
        val validFrom = obj.fields["validFrom"].asLongOrNull()
        val validTo = obj.fields["validTo"].asLongOrNull()
        val recordedAt = obj.fields["recordedAt"].asLongOrNull()
        val hasAllTimestamps = validFrom != null && validTo != null && recordedAt != null
        if (geom == null || !hasAllTimestamps) {
            issues +=
                ValidationIssue(
                    IssueSeverity.ERROR,
                    path,
                    "SpatialObjectHistory requires geometry, validFrom, validTo, and recordedAt.",
                )
            return null
        }
        if (id == null || objectId == null) return null
        return SpatialObjectHistory(
            id = id,
            spatialObjectId = objectId,
            geometry = geom,
            validFrom = validFrom,
            validTo = validTo,
            recordedAt = recordedAt,
            reason = obj.fields["reason"].asStringOrNull(),
        )
    }

    fun parsePlantInstanceHistory(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): PlantInstanceHistory? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val instId = BackupParseHelpers.reqString(obj, "plantInstanceId", path, issues)
        val validFrom = obj.fields["validFrom"].asLongOrNull()
        val validTo = obj.fields["validTo"].asLongOrNull()
        val recordedAt = obj.fields["recordedAt"].asLongOrNull()
        if (validFrom == null || validTo == null || recordedAt == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "PlantInstanceHistory requires validFrom, validTo, and recordedAt.")
            return null
        }
        if (id == null || instId == null) return null
        return PlantInstanceHistory(
            id = id,
            plantInstanceId = instId,
            growingSpaceId = obj.fields["growingSpaceId"].asStringOrNull(),
            spatialObjectId = obj.fields["spatialObjectId"].asStringOrNull(),
            geometry = BackupParseHelpers.parseGeometry(obj.fields["geometry"], "$path.geometry", issues),
            validFrom = validFrom,
            validTo = validTo,
            recordedAt = recordedAt,
            reason = obj.fields["reason"].asStringOrNull(),
        )
    }
}
