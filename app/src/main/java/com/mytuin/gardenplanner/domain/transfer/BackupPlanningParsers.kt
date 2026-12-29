package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType

internal object BackupPlanningParsers {
    fun parsePlan(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Plan? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val planType = BackupParseHelpers.reqVocabField(obj, "planType", path, ActivityType::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, PlanningStatus::fromId, issues)
        if (id == null || gId == null) return null
        if (planType == null || status == null) return null
        return Plan(
            id = id,
            gardenId = gId,
            planType = planType,
            status = status,
            recordStatus =
                BackupParseHelpers.optVocab(
                    "$path.recordStatus",
                    obj.fields["recordStatus"].asStringOrNull(),
                    RecordStatus::fromId,
                    issues,
                ),
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
            plannedStart = BackupParseHelpers.parseKnownDate(obj.fields["plannedStart"], "$path.plannedStart", issues),
            plannedEnd = BackupParseHelpers.parseKnownDate(obj.fields["plannedEnd"], "$path.plannedEnd", issues),
            quantity = obj.fields["quantity"].asDoubleOrNull(),
            unit = BackupParseHelpers.optVocab("$path.unit", obj.fields["unit"].asStringOrNull(), QuantityUnit::fromId, issues),
            priority =
                BackupParseHelpers.optVocab(
                    "$path.priority",
                    obj.fields["priority"].asStringOrNull(),
                    PlanningPriority::fromId,
                    issues,
                ),
            notes = obj.fields["notes"].asStringOrNull(),
            recurrence =
                BackupParseHelpers.optVocab(
                    "$path.recurrence",
                    obj.fields["recurrence"].asStringOrNull(),
                    PlanRecurrence::fromId,
                    issues,
                ),
            recurrenceIntervalDays = obj.fields["recurrenceIntervalDays"].asIntOrNull(),
            recurrenceDaysOfWeek = obj.fields["recurrenceDaysOfWeek"].asIntOrNull(),
            skippedOccurrenceCount = (obj.fields["skippedOccurrenceCount"].asIntOrNull() ?: 0).coerceAtLeast(0),
        )
    }

    fun parsePlanTarget(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): PlanTarget? {
        val planId = BackupParseHelpers.reqString(obj, "planId", path, issues)
        val targetType = BackupParseHelpers.reqVocabField(obj, "targetType", path, PlanTargetType::fromId, issues)
        val targetId = BackupParseHelpers.reqString(obj, "targetId", path, issues)
        return if (planId != null && targetType != null && targetId != null) {
            PlanTarget(
                planId = planId,
                targetType = targetType,
                targetId = targetId,
                completedAt = obj.fields["completedAt"].asLongOrNull(),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        } else {
            null
        }
    }

    fun parseRecommendation(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Recommendation? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val subjType = BackupParseHelpers.reqVocabField(obj, "subjectType", path, RecommendationSubjectType::fromId, issues)
        val subjId = BackupParseHelpers.reqString(obj, "subjectId", path, issues)
        val recType = BackupParseHelpers.reqVocabField(obj, "recommendationType", path, ActivityType::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, RecommendationStatus::fromId, issues)
        val confidence = BackupParseHelpers.reqVocabField(obj, "confidence", path, Confidence::fromId, issues)
        if (id == null || gId == null || subjType == null) return null
        if (subjId == null || recType == null) return null
        if (status == null || confidence == null) return null
        return Recommendation(
            id = id,
            gardenId = gId,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            subjectType = subjType,
            subjectId = subjId,
            recommendationType = recType,
            status = status,
            confidence = confidence,
            overallResult = obj.fields["overallResult"].asStringOrNull(),
            expiresAt = obj.fields["expiresAt"].asLongOrNull(),
            context = obj.fields["context"].asStringOrNull(),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseFactor(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): RecommendationFactor? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val recId = BackupParseHelpers.reqString(obj, "recommendationId", path, issues)
        val dim = BackupParseHelpers.reqVocabField(obj, "dimension", path, SuitabilityDimension::fromId, issues)
        val result = BackupParseHelpers.reqVocabField(obj, "result", path, RecommendationFactorResult::fromId, issues)
        val confidence = BackupParseHelpers.reqVocabField(obj, "confidence", path, Confidence::fromId, issues)
        if (id == null || recId == null || dim == null) return null
        if (result == null || confidence == null) return null
        return RecommendationFactor(
            id = id,
            recommendationId = recId,
            dimension = dim,
            result = result,
            confidence = confidence,
            weight = obj.fields["weight"].asDoubleOrNull(),
            reasonType =
                BackupParseHelpers.optVocab(
                    "$path.reasonType",
                    obj.fields["reasonType"].asStringOrNull(),
                    RecommendationReasonType::fromId,
                    issues,
                ),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseEvidence(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): RecommendationEvidence? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val recId = BackupParseHelpers.reqString(obj, "recommendationId", path, issues)
        val srcType = BackupParseHelpers.reqVocabField(obj, "sourceType", path, RecommendationEvidenceSourceType::fromId, issues)
        val srcId = BackupParseHelpers.reqString(obj, "sourceId", path, issues)
        val role =
            BackupParseHelpers.optVocab(
                "$path.role",
                obj.fields["role"].asStringOrNull(),
                RecommendationEvidenceRole::fromId,
                issues,
            )
        if (id == null || recId == null) return null
        if (srcType == null || srcId == null) return null
        return RecommendationEvidence(
            id = id,
            recommendationId = recId,
            sourceType = srcType,
            sourceId = srcId,
            role = role,
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseDecision(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): UserDecision? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val decisionType = BackupParseHelpers.reqVocabField(obj, "decisionType", path, UserDecisionType::fromId, issues)
        return if (id != null && gId != null && decisionType != null) {
            UserDecision(
                id = id,
                gardenId = gId,
                decisionType = decisionType,
                decidedAt = obj.fields["decidedAt"].asLongOrNull() ?: 0L,
                createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
                recommendationId = obj.fields["recommendationId"].asStringOrNull(),
                planId = obj.fields["planId"].asStringOrNull(),
                reason = obj.fields["reason"].asStringOrNull(),
                notes = obj.fields["notes"].asStringOrNull(),
            )
        } else {
            null
        }
    }

    fun parseInboxItem(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): InboxItem? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val itemType = BackupParseHelpers.reqVocabField(obj, "itemType", path, InboxItemType::fromId, issues)
        val priority = BackupParseHelpers.reqVocabField(obj, "priority", path, PlanningPriority::fromId, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, InboxItemStatus::fromId, issues)
        val relType =
            BackupParseHelpers.optVocab(
                "$path.relatedEntityType",
                obj.fields["relatedEntityType"].asStringOrNull(),
                InboxItemRelatedEntityType::fromId,
                issues,
            )
        if (id == null || gId == null || itemType == null) return null
        if (priority == null || status == null) return null
        return InboxItem(
            id = id,
            gardenId = gId,
            itemType = itemType,
            priority = priority,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
            title = obj.fields["title"].asStringOrNull(),
            description = obj.fields["description"].asStringOrNull(),
            relatedEntityType = relType,
            relatedEntityId = obj.fields["relatedEntityId"].asStringOrNull(),
            dueAt = obj.fields["dueAt"].asLongOrNull(),
            mutedUntil = obj.fields["mutedUntil"].asLongOrNull(),
        )
    }

    fun parseExperiment(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Experiment? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val gId = BackupParseHelpers.reqString(obj, "gardenId", path, issues)
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val question = BackupParseHelpers.reqString(obj, "question", path, issues)
        val status = BackupParseHelpers.reqVocabField(obj, "status", path, ExperimentStatus::fromId, issues)
        if (id == null || gId == null || name == null) return null
        if (question == null || status == null) return null
        return Experiment(
            id = id,
            gardenId = gId,
            name = name,
            question = question,
            status = status,
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
            hypothesis = obj.fields["hypothesis"].asStringOrNull(),
            startDate = BackupParseHelpers.parseKnownDate(obj.fields["startDate"], "$path.startDate", issues),
            endDate = BackupParseHelpers.parseKnownDate(obj.fields["endDate"], "$path.endDate", issues),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseExperimentLink(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): ExperimentLink? {
        val expId = BackupParseHelpers.reqString(obj, "experimentId", path, issues)
        val linkedType = BackupParseHelpers.reqVocabField(obj, "linkedType", path, ExperimentLinkType::fromId, issues)
        val linkedId = BackupParseHelpers.reqString(obj, "linkedId", path, issues)
        if (expId == null || linkedType == null || linkedId == null) return null
        return ExperimentLink(
            experimentId = expId,
            linkedType = linkedType,
            linkedId = linkedId,
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }
}
