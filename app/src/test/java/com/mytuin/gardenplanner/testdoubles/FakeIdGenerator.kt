package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.identifiers.IdGenerator

class FakeIdGenerator(
    private val nextGardenIdValue: String = "garden_test_id_0001",
    private val nextGrowingSpaceIdValue: String = "growingspace_test_id_0001",
    private val nextGrowingSpaceHistoryIdValue: String = "growingspacehistory_test_id_0001",
    private val nextAreaIdValue: String = "area_test_id_0001",
    private val nextSpatialObjectIdValue: String = "spatialobject_test_id_0001",
    private val nextSpatialObjectHistoryIdValue: String = "spatialobjecthisotry_test_id_0001",
    private val nextPlantInstanceIdValue: String = "plantinstance_test_id_0001",
    private val nextPlantInstanceHistoryIdValue: String = "plantinstancehistory_test_id_0001",
    private val nextActivityIdValue: String = "activity_test_id_0001",
    private val nextObservationIdValue: String = "observation_test_id_0001",
    private val nextMeasurementIdValue: String = "measurement_test_id_0001",
    private val nextHarvestIdValue: String = "harvest_test_id_0001",
    private val nextHarvestLossIdValue: String = "harvestloss_test_id_0001",
    private val nextProblemIdValue: String = "problem_test_id_0001",
    private val nextPlanIdValue: String = "plan_test_id_0001",
    private val nextSourceIdValue: String = "source_test_id_0001",
    private val nextSoilRecordIdValue: String = "soilrecord_test_id_0001",
    private val nextRecommendationIdValue: String = "recommendation_test_id_0001",
    private val nextRecommendationFactorIdValue: String = "recommendationfactor_test_id_0001",
    private val nextRecommendationEvidenceIdValue: String = "recommendationevidence_test_id_0001",
    private val nextUserDecisionIdValue: String = "userdecision_test_id_0001",
    private val nextExperimentIdValue: String = "experiment_test_id_0001",
    private val nextInboxItemIdValue: String = "inboxitem_test_id_0001",
    private val nextPlantIdValue: String = "plant_test_id_0001",
    private val nextPlantAliasIdValue: String = "plantalias_test_id_0001",
    private val nextCultivarIdValue: String = "cultivar_test_id_0001",
    private val nextRotationGroupIdValue: String = "rotationgroup_test_id_0001",
) : IdGenerator {
    private var plantSeq = 0
    private var aliasSeq = 0
    private var cultivarSeq = 0
    private var rotationGroupSeq = 0

    override fun newGardenId(): String = nextGardenIdValue

    override fun newGrowingSpaceId(): String = nextGrowingSpaceIdValue

    override fun newGrowingSpaceHistoryId(): String = nextGrowingSpaceHistoryIdValue

    override fun newAreaId(): String = nextAreaIdValue

    override fun newSpatialObjectId(): String = nextSpatialObjectIdValue

    override fun newSpatialObjectHistoryId(): String = nextSpatialObjectHistoryIdValue

    override fun newPlantInstanceId(): String = nextPlantInstanceIdValue

    override fun newPlantInstanceHistoryId(): String = nextPlantInstanceHistoryIdValue

    override fun newActivityId(): String = nextActivityIdValue

    override fun newObservationId(): String = nextObservationIdValue

    override fun newMeasurementId(): String = nextMeasurementIdValue

    override fun newHarvestId(): String = nextHarvestIdValue

    override fun newHarvestLossId(): String = nextHarvestLossIdValue

    override fun newProblemId(): String = nextProblemIdValue

    override fun newPlanId(): String = nextPlanIdValue

    override fun newSourceId(): String = nextSourceIdValue

    override fun newSoilRecordId(): String = nextSoilRecordIdValue

    override fun newRecommendationId(): String = nextRecommendationIdValue

    override fun newRecommendationFactorId(): String = nextRecommendationFactorIdValue

    override fun newRecommendationEvidenceId(): String = nextRecommendationEvidenceIdValue

    override fun newUserDecisionId(): String = nextUserDecisionIdValue

    override fun newExperimentId(): String = nextExperimentIdValue

    override fun newInboxItemId(): String = nextInboxItemIdValue

    override fun newPlantId(): String {
        plantSeq += 1
        return if (plantSeq == 1) nextPlantIdValue else "${nextPlantIdValue}_$plantSeq"
    }

    override fun newPlantAliasId(): String {
        aliasSeq += 1
        return if (aliasSeq == 1) nextPlantAliasIdValue else "${nextPlantAliasIdValue}_$aliasSeq"
    }

    override fun newCultivarId(): String {
        cultivarSeq += 1
        return if (cultivarSeq == 1) nextCultivarIdValue else "${nextCultivarIdValue}_$cultivarSeq"
    }

    override fun newRotationGroupId(): String {
        rotationGroupSeq += 1
        return if (rotationGroupSeq == 1) nextRotationGroupIdValue else "${nextRotationGroupIdValue}_$rotationGroupSeq"
    }
}
