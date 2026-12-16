package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemResponse
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue

/**
 * JSON encoders and decoders for Plant Pack v2 provenance links and
 * knowledge relationships (`plantSources`, `relationships`,
 * `problemRelationships`).
 */
internal object PlantRelationsJsonCodec {
    fun encodePlantSource(ps: PlantSource): JsonValue =
        jsonObj(
            "plantId" to ps.plantId.toJson(),
            "sourceId" to ps.sourceId.toJson(),
            "sourceRelationship" to ps.sourceRelationship?.id.toJson(),
            "notes" to ps.notes.toJson(),
        )

    fun encodeRelationship(r: PlantRelationship): JsonValue =
        jsonObj(
            "plantId" to r.plantId.toJson(),
            "relatedPlantId" to r.relatedPlantId.toJson(),
            "relationshipType" to r.relationshipType.id.toJson(),
            "strength" to r.strength.toJson(),
            "reason" to r.reason.toJson(),
            "sourceId" to r.sourceId.toJson(),
            "confidence" to r.confidence?.id.toJson(),
            "notes" to r.notes.toJson(),
        )

    fun encodeProblemRelationship(r: PlantProblemRelationship): JsonValue =
        jsonObj(
            "plantId" to r.plantId.toJson(),
            "problemId" to r.problemId.toJson(),
            "relationshipType" to r.relationshipType.id.toJson(),
            "cultivarId" to r.cultivarId.toJson(),
            "responseCharacteristic" to r.responseCharacteristic?.id.toJson(),
            "growthStage" to r.growthStage?.id.toJson(),
            "severity" to r.severity?.id.toJson(),
            "reason" to r.reason.toJson(),
            "sourceId" to r.sourceId.toJson(),
            "confidence" to r.confidence?.id.toJson(),
            "notes" to r.notes.toJson(),
        )

    fun parsePlantSource(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantSource? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val sourceId = BackupParseHelpers.reqString(obj, "sourceId", path, issues)
        val relationship = optVocab(obj, "sourceRelationship", path, SourceRelationship.entries, issues)
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Plant source link is missing plantId.")
        }
        return if (plantId.isNullOrBlank() || sourceId == null) {
            null
        } else {
            PlantSource(
                plantId = plantId,
                sourceId = sourceId,
                sourceRelationship = relationship,
                notes = obj.fields["notes"].asStringOrNull(),
            )
        }
    }

    fun parseRelationship(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantRelationship? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val relatedPlantId = BackupParseHelpers.reqString(obj, "relatedPlantId", path, issues)
        val typeRaw = BackupParseHelpers.reqString(obj, "relationshipType", path, issues)
        val type = typeRaw?.let { PlantJsonDecoder.validateVocab(it, PlantRelationshipType.entries, "$path.relationshipType", issues) }
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Relationship is missing plantId.")
        } else if (relatedPlantId != null && relatedPlantId == plantId) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.relatedPlantId", "A plant cannot relate to itself.")
            return null
        }
        return if (plantId.isNullOrBlank() || relatedPlantId == null || type == null) {
            null
        } else {
            PlantRelationship(
                plantId = plantId,
                relatedPlantId = relatedPlantId,
                relationshipType = type,
                strength = obj.fields["strength"].asStringOrNull(),
                reason = obj.fields["reason"].asStringOrNull(),
                sourceId = obj.fields["sourceId"].asStringOrNull(),
                confidence = optVocab(obj, "confidence", path, Confidence.entries, issues),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        }
    }

    fun parseProblemRelationship(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantProblemRelationship? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val problemId = BackupParseHelpers.reqString(obj, "problemId", path, issues)
        val typeRaw = BackupParseHelpers.reqString(obj, "relationshipType", path, issues)
        val type =
            typeRaw?.let {
                PlantJsonDecoder.validateVocab(it, PlantProblemRelationshipType.entries, "$path.relationshipType", issues)
            }
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Problem relationship is missing plantId.")
        }
        return if (plantId.isNullOrBlank() || problemId == null || type == null) {
            null
        } else {
            PlantProblemRelationship(
                plantId = plantId,
                problemId = problemId,
                relationshipType = type,
                cultivarId = obj.fields["cultivarId"].asStringOrNull(),
                responseCharacteristic = optVocab(obj, "responseCharacteristic", path, ProblemResponse.entries, issues),
                growthStage = optVocab(obj, "growthStage", path, GrowthStage.entries, issues),
                severity = optVocab(obj, "severity", path, ProblemSeverity.entries, issues),
                reason = obj.fields["reason"].asStringOrNull(),
                sourceId = obj.fields["sourceId"].asStringOrNull(),
                confidence = optVocab(obj, "confidence", path, Confidence.entries, issues),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        }
    }

    private fun <T> optVocab(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        entries: List<T>,
        issues: MutableList<ValidationIssue>,
    ): T? where T : Enum<T>, T : VocabularyValue {
        val raw = obj.fields[key].asStringOrNull() ?: return null
        return PlantJsonDecoder.validateVocab(raw, entries, "$path.$key", issues)
    }
}
