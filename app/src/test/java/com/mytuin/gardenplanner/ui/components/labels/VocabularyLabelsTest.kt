package com.mytuin.gardenplanner.ui.components.labels

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingCategory
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class VocabularyLabelsTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `all core garden and planning vocabulary enums resolve to non-blank strings`() {
        assertAllResolvable(ActivityType.entries, ::activityTypeLabelRes)
        assertAllResolvable(ObservationType.entries, ::observationTypeLabelRes)
        assertAllResolvable(MeasurementProperty.entries, ::measurementPropertyLabelRes)
        assertAllResolvable(PlanningStatus.entries, ::planningStatusLabelRes)
        assertAllResolvable(PlanningPriority.entries, ::planningPriorityLabelRes)
        assertAllResolvable(PlanRecurrence.entries, ::planRecurrenceLabelRes)
        assertAllResolvable(ExperimentStatus.entries, ::experimentStatusLabelRes)
        assertAllResolvable(HarvestLossCause.entries, ::harvestLossCauseLabelRes, HarvestLossCause.UNKNOWN)
        assertAllResolvable(HarvestLossSeverity.entries, ::harvestLossSeverityLabelRes, HarvestLossSeverity.UNKNOWN)
        assertAllResolvable(Confidence.entries, ::confidenceLabelRes)
        assertAllResolvable(RecommendationEvidenceSourceType.entries, ::evidenceSourceTypeLabelRes)
        assertAllResolvable(SuitabilityDimension.entries, ::suitabilityDimensionLabelRes)
        assertAllResolvable(InboxItemType.entries, ::inboxItemTypeLabelRes)
        assertAllResolvable(InboxItemRelatedEntityType.entries, ::inboxEntityTypeLabelRes)
        assertAllResolvable(AreaType.entries, ::areaTypeLabelRes)
        assertAllResolvable(GardenPriority.entries, ::gardenPriorityLabelRes)
        assertAllResolvable(RecordStatus.entries, ::recordStatusLabelRes)
        assertAllResolvable(GrowingSpaceType.entries, ::growingSpaceTypeLabelRes)
        assertAllResolvable(ExperimentLinkType.entries, ::experimentLinkTypeLabelRes)
    }

    @Test
    fun `all plant and problem vocabulary enums resolve to non-blank strings`() {
        assertAllResolvable(LightRequirement.entries, ::lightRequirementLabelRes, LightRequirement.UNKNOWN)
        assertAllResolvable(PlantInstanceLifecycle.entries, ::plantInstanceLifecycleLabelRes)
        assertAllResolvable(PlantingStockType.entries, ::plantingStockTypeLabelRes, PlantingStockType.UNKNOWN)
        assertAllResolvable(PlantLifecycle.entries, ::plantLifecycleLabelRes, PlantLifecycle.UNKNOWN)
        assertAllResolvable(TemperatureClass.entries, ::temperatureClassLabelRes, TemperatureClass.UNKNOWN)
        assertAllResolvable(FrostSensitivity.entries, ::frostSensitivityLabelRes, FrostSensitivity.UNKNOWN)
        assertAllResolvable(WaterRequirement.entries, ::waterRequirementLabelRes, WaterRequirement.UNKNOWN)
        assertAllResolvable(SoilTexture.entries, ::soilTextureLabelRes, SoilTexture.UNKNOWN)
        assertAllResolvable(SoilDrainage.entries, ::soilDrainageLabelRes, SoilDrainage.UNKNOWN)
        assertAllResolvable(PlantNumericFactKind.entries, ::numericFactKindLabelRes)
        assertAllResolvable(PlantTemporalFactKind.entries, ::temporalFactKindLabelRes)
        assertAllResolvable(PlantRelationshipType.entries, ::plantRelationshipTypeLabelRes, PlantRelationshipType.UNKNOWN)
        assertAllResolvable(SourceType.entries, ::sourceTypeLabelRes)
        assertAllResolvable(SourceRelationship.entries, ::sourceRelationshipLabelRes, SourceRelationship.UNKNOWN)
        assertAllResolvable(Season.entries, ::seasonLabelRes, Season.UNKNOWN)
        assertAllResolvable(ProblemCategory.entries, ::problemCategoryLabelRes, ProblemCategory.UNKNOWN)
        assertAllResolvable(ProblemSeverity.entries, ::problemSeverityLabelRes, ProblemSeverity.UNKNOWN)
        assertAllResolvable(ProblemStatus.entries, ::problemStatusLabelRes, ProblemStatus.UNKNOWN)
    }

    @Test
    fun `activity methods intervention preservation and propagation vocabularies resolve to non-blank strings`() {
        assertAllResolvable(PlantingMethod.entries, ::plantingMethodLabelRes, PlantingMethod.UNKNOWN)
        assertAllResolvable(WateringMethod.entries, ::wateringMethodLabelRes, WateringMethod.UNKNOWN)
        assertAllResolvable(FeedingMethod.entries, ::feedingMethodLabelRes, FeedingMethod.UNKNOWN)
        assertAllResolvable(PruningMethod.entries, ::pruningMethodLabelRes, PruningMethod.UNKNOWN)
        assertAllResolvable(SoilWorkMethod.entries, ::soilWorkMethodLabelRes, SoilWorkMethod.UNKNOWN)
        assertAllResolvable(InterventionType.entries, ::interventionTypeLabelRes, InterventionType.UNKNOWN)
        assertAllResolvable(HarvestSizeCategory.entries, ::harvestSizeCategoryLabelRes)
        assertAllResolvable(PreservationMethod.entries, ::preservationMethodLabelRes, PreservationMethod.UNKNOWN)
        assertAllResolvable(PropagationMethod.entries, ::propagationMethodLabelRes, PropagationMethod.UNKNOWN)
    }

    @Test
    fun `decision recommendation and personal finding vocabularies resolve to non-blank strings`() {
        assertAllResolvable(UserDecisionType.entries, ::userDecisionTypeLabelRes)
        assertAllResolvable(RecommendationStatus.entries, ::recommendationStatusLabelRes)
        assertAllResolvable(RecommendationSubjectType.entries, ::recommendationSubjectTypeLabelRes)
        assertAllResolvable(
            RecommendationFactorResult.entries,
            ::recommendationFactorResultLabelRes,
            RecommendationFactorResult.UNKNOWN,
        )
        assertAllResolvable(
            RecommendationEvidenceRole.entries,
            ::recommendationEvidenceRoleLabelRes,
            RecommendationEvidenceRole.UNKNOWN,
        )
        assertAllResolvable(RecommendationReasonType.entries, ::recommendationReasonTypeLabelRes)
        assertAllResolvable(PersonalFindingCategory.entries, ::personalFindingCategoryLabelRes)
    }

    @Test
    fun `activityDetailMethodLabelRes resolves method variants and returns null when absent`() {
        assertEquals(
            R.string.planting_method_direct_sow,
            activityDetailMethodLabelRes(ActivityDetail.Planting(PlantingMethod.DIRECT_SOW)),
        )
        assertEquals(
            R.string.watering_method_drip,
            activityDetailMethodLabelRes(ActivityDetail.Watering(WateringMethod.DRIP)),
        )
        assertEquals(
            R.string.feeding_method_foliar_feed,
            activityDetailMethodLabelRes(ActivityDetail.Feeding(FeedingMethod.FOLIAR_FEED)),
        )
        assertEquals(
            R.string.pruning_method_deadheading,
            activityDetailMethodLabelRes(ActivityDetail.Pruning(PruningMethod.DEADHEADING)),
        )
        assertEquals(
            R.string.soil_work_method_mulching,
            activityDetailMethodLabelRes(ActivityDetail.SoilWork(SoilWorkMethod.MULCHING)),
        )
        assertEquals(
            R.string.intervention_type_pest_control,
            activityDetailMethodLabelRes(ActivityDetail.Intervention(InterventionType.PEST_CONTROL)),
        )
        assertNull(activityDetailMethodLabelRes(ActivityDetail.Planting(null)))
        assertNull(activityDetailMethodLabelRes(ActivityDetail.Intervention(null)))
        assertNull(activityDetailMethodLabelRes(ActivityDetail.Plain))
    }

    @Test
    fun `inboxItemTypeLabelResById resolves known ids and falls back cleanly`() {
        InboxItemType.entries.forEach { itemType ->
            assertEquals(inboxItemTypeLabelRes(itemType), inboxItemTypeLabelResById(itemType.id))
        }
        assertEquals(R.string.vocab_common_unknown, inboxItemTypeLabelResById("nonexistent_type"))
    }

    private fun <E : Enum<E>> assertAllResolvable(
        entries: List<E>,
        mapper: (E) -> Int,
        unknownValue: E? = null,
    ) {
        entries.forEach { entry ->
            val resId = mapper(entry)
            val resolved = context.getString(resId)
            assertTrue("${entry.name} resolved to blank string", resolved.isNotBlank())
            if (entry != unknownValue) {
                assertNotEquals(
                    "${entry.name} unexpectedly fell back to vocab_common_unknown",
                    R.string.vocab_common_unknown,
                    resId,
                )
            }
        }
    }
}
