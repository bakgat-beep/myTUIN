package com.mytuin.gardenplanner.domain.vocabulary

import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VocabularyValidatorTest {
    private val allVocabularies: List<Collection<VocabularyValue>> =
        listOf(
            Hemisphere.entries,
            RecordStatus.entries,
            PlantLifecycle.entries,
            PlantInstanceLifecycle.entries,
            PlantingStockType.entries,
            PlantAliasType.entries,
            GrowingSpaceType.entries,
            GeometryType.entries,
            GardenPriority.entries,
            GardenPreferenceKey.entries,
            GardenPlantPreferenceKind.entries,
            ThemeMode.entries,
            UnitSystem.entries,
            AreaType.entries,
            InfrastructureType.entries,
            ActivityType.entries,
            PlantingMethod.entries,
            WateringMethod.entries,
            FeedingMethod.entries,
            PruningMethod.entries,
            SoilWorkMethod.entries,
            InterventionType.entries,
            DataOrigin.entries,
            ObservationType.entries,
            Confidence.entries,
            MeasurementProperty.entries,
            HarvestSizeCategory.entries,
            HarvestLossCause.entries,
            HarvestLossSeverity.entries,
            ProblemCategory.entries,
            ProblemSeverity.entries,
            ProblemStatus.entries,
            ProblemEvidenceDirection.entries,
            PlanningStatus.entries,
            PlanningPriority.entries,
            PlanTargetType.entries,
            SourceType.entries,
            SourceStatus.entries,
            GeographicScope.entries,
            GrowthRate.entries,
            SupportRequirement.entries,
            LightRequirement.entries,
            ShadeTolerance.entries,
            TemperatureClass.entries,
            FrostSensitivity.entries,
            HeatTolerance.entries,
            DroughtTolerance.entries,
            SalinityTolerance.entries,
            WaterloggingTolerance.entries,
            MaturityClassification.entries,
            MaintenanceDemand.entries,
            PollinationRequirement.entries,
            PlantRole.entries,
            FoodProductionCategory.entries,
            GrowthHabit.entries,
            RootBehaviour.entries,
            GrowingMethod.entries,
            PropagationMethod.entries,
            QuantityUnit.entries,
            PlantMultiValueKind.entries,
            Season.entries,
            WaterRequirement.entries,
            SoilTexture.entries,
            SoilDrainage.entries,
            PlantNumericFactKind.entries,
            PlantTemporalFactKind.entries,
            PlantNoteKind.entries,
            PlantRelationshipType.entries,
            PlantProblemRelationshipType.entries,
            ProblemResponse.entries,
            SourceRelationship.entries,
            GrowthStage.entries,
            RotationGroupType.entries,
            RecommendationStatus.entries,
            RecommendationFactorResult.entries,
            SuitabilityDimension.entries,
            RecommendationReasonType.entries,
            UserDecisionType.entries,
            RecommendationSubjectType.entries,
            RecommendationEvidenceSourceType.entries,
            RecommendationEvidenceRole.entries,
            ExperimentStatus.entries,
            ExperimentLinkType.entries,
            InboxItemType.entries,
            InboxItemStatus.entries,
            InboxItemRelatedEntityType.entries,
            FertilityRequirement.entries,
            Toxicity.entries,
            ToxicPart.entries,
            PreservationMethod.entries,
            SupportType.entries,
            ProblemPriority.entries,
        )

    @Test
    fun every_id_of_every_vocabulary_is_accepted() {
        allVocabularies.forEach { vocabulary ->
            vocabulary.forEach { value ->
                assertTrue(
                    VocabularyValidator.isValid(vocabulary, value.id),
                    "expected '${value.id}' to be valid in its vocabulary",
                )
            }
        }
    }

    @Test
    fun no_vocabulary_contains_duplicate_ids() {
        allVocabularies.forEachIndexed { index, vocabulary ->
            val ids = vocabulary.map { it.id }
            val unique = ids.toSet()
            assertTrue(
                ids.size == unique.size,
                "vocabulary #$index contains duplicate ids: " +
                    ids.groupBy { it }.filterValues { it.size > 1 }.keys,
            )
        }
    }

    @Test
    fun every_id_is_lowercase_snake_case() {
        val pattern = Regex("^[a-z][a-z0-9]*(_[a-z0-9]+)*$")
        allVocabularies.forEach { vocabulary ->
            vocabulary.forEach { value ->
                assertTrue(
                    pattern.matches(value.id),
                    "id '${value.id}' does not match lowercase snake_case",
                )
            }
        }
    }

    @Test
    fun validation_is_case_sensitive() {
        assertTrue(VocabularyValidator.isValid(Hemisphere.entries, "northern"))
        assertFalse(VocabularyValidator.isValid(Hemisphere.entries, "Northern"))
        assertFalse(VocabularyValidator.isValid(Hemisphere.entries, "NORTHERN"))
    }

    @Test
    fun empty_and_whitespace_strings_are_rejected() {
        allVocabularies.forEach { vocabulary ->
            assertFalse(VocabularyValidator.isValid(vocabulary, ""))
            assertFalse(VocabularyValidator.isValid(vocabulary, " "))
            assertFalse(VocabularyValidator.isValid(vocabulary, "\t"))
            assertFalse(VocabularyValidator.isValid(vocabulary, " northern "))
        }
    }

    @Test
    fun unknown_is_a_valid_id_for_hemisphere() {
        assertTrue(VocabularyValidator.isValid(Hemisphere.entries, "unknown"))
    }
}
