package com.mytuin.gardenplanner.domain.identifiers

import java.util.UUID

/**
 * Generator for stable entity identifiers.
 *
 * D1: prefixed UUID v4, "<prefix>_<uuid>". Prefixes name the entity
 * type. IDs must never encode display names, translations or row
 * order (V1_DATABASE_SCHEMA §5; CORE_ARCHITECTURE §51).
 *
 * The experiment_link join table has no id: its identity is the
 * (experiment_id, linked_type, linked_id) triple.
 *
 * Domain layer: no Android, Compose, Room or Hilt dependencies.
 */
interface IdGenerator {
    fun newGardenId(): String

    fun newGrowingSpaceId(): String

    fun newGrowingSpaceHistoryId(): String

    fun newAreaId(): String

    fun newSpatialObjectId(): String

    fun newSpatialObjectHistoryId(): String

    fun newPlantInstanceId(): String

    fun newPlantInstanceHistoryId(): String

    fun newActivityId(): String

    fun newObservationId(): String

    fun newMeasurementId(): String

    fun newHarvestId(): String

    fun newHarvestLossId(): String

    fun newProblemId(): String

    fun newPlanId(): String

    fun newSourceId(): String

    fun newSoilRecordId(): String

    fun newRecommendationId(): String

    fun newRecommendationFactorId(): String

    fun newRecommendationEvidenceId(): String

    fun newUserDecisionId(): String

    fun newExperimentId(): String

    fun newInboxItemId(): String

    fun newPlantId(): String

    fun newPlantAliasId(): String

    fun newCultivarId(): String

    fun newRotationGroupId(): String = "rotationgroup_${UUID.randomUUID()}"
}
