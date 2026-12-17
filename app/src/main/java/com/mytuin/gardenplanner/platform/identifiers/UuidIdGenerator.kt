package com.mytuin.gardenplanner.platform.identifiers

import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import java.util.UUID
import javax.inject.Inject

class UuidIdGenerator
    @Inject
    constructor() : IdGenerator {
        override fun newGardenId(): String = "garden_${UUID.randomUUID()}"

        override fun newGrowingSpaceId(): String = "growingspace_${UUID.randomUUID()}"

        override fun newGrowingSpaceHistoryId(): String = "growingspacehistory_${UUID.randomUUID()}"

        override fun newAreaId(): String = "area_${UUID.randomUUID()}"

        override fun newSpatialObjectId(): String = "spatialobject_${UUID.randomUUID()}"

        override fun newSpatialObjectHistoryId(): String = "spatialobjecthistory_${UUID.randomUUID()}"

        override fun newPlantInstanceId(): String = "plantinstance_${UUID.randomUUID()}"

        override fun newPlantInstanceHistoryId(): String = "plantinstancehistory_${UUID.randomUUID()}"

        override fun newActivityId(): String = "activity_${UUID.randomUUID()}"

        override fun newObservationId(): String = "observation_${UUID.randomUUID()}"

        override fun newMeasurementId(): String = "measurement_${UUID.randomUUID()}"

        override fun newHarvestId(): String = "harvest_${UUID.randomUUID()}"

        override fun newHarvestLossId(): String = "harvestloss_${UUID.randomUUID()}"

        override fun newProblemId(): String = "problem_${UUID.randomUUID()}"

        override fun newPlanId(): String = "plan_${UUID.randomUUID()}"

        override fun newSourceId(): String = "source_${UUID.randomUUID()}"

        override fun newSoilRecordId(): String = "soilrecord_${UUID.randomUUID()}"

        override fun newRecommendationId(): String = "recommendation_${UUID.randomUUID()}"

        override fun newRecommendationFactorId(): String = "recommendationfactor_${UUID.randomUUID()}"

        override fun newRecommendationEvidenceId(): String = "recommendationevidence_${UUID.randomUUID()}"

        override fun newUserDecisionId(): String = "userdecision_${UUID.randomUUID()}"

        override fun newExperimentId(): String = "experiment_${UUID.randomUUID()}"

        override fun newInboxItemId(): String = "inboxitem_${UUID.randomUUID()}"

        override fun newPlantId(): String = "plant_${UUID.randomUUID()}"

        override fun newPlantAliasId(): String = "plantalias_${UUID.randomUUID()}"

        override fun newCultivarId(): String = "cultivar_${UUID.randomUUID()}"

        override fun newRotationGroupId(): String = "rotationgroup_${UUID.randomUUID()}"
    }
