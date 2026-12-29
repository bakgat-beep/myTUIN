package com.mytuin.gardenplanner.data.database

import android.util.Log
import androidx.room.TypeConverter
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemResponse
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RootBehaviour
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.SupportType
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

class VocabularyConverters {
    @TypeConverter
    fun hemisphereToId(value: Hemisphere): String = value.id

    @TypeConverter
    fun idToHemisphere(id: String): Hemisphere =
        Hemisphere.fromId(id)
            ?: fallbackUnknown("Hemisphere", id, Hemisphere.UNKNOWN)

    @TypeConverter
    fun recordStatusToId(value: RecordStatus): String = value.id

    @TypeConverter
    fun idToRecordStatus(id: String): RecordStatus =
        RecordStatus.fromId(id)
            ?: error("Unknown RecordStatus id stored in database: '$id'")

    @TypeConverter
    fun plantLifecycleToId(value: PlantLifecycle): String = value.id

    @TypeConverter
    fun idToPlantLifecycle(id: String): PlantLifecycle =
        PlantLifecycle.fromId(id)
            ?: fallbackUnknown("PlantLifecycle", id, PlantLifecycle.UNKNOWN)

    @TypeConverter
    fun plantInstanceLifecycleToId(value: PlantInstanceLifecycle): String = value.id

    @TypeConverter
    fun idToPlantInstanceLifecycle(id: String): PlantInstanceLifecycle =
        PlantInstanceLifecycle.fromId(id)
            ?: error("Unknown PlantInstanceLifecycle id stored in database: '$id'")

    @TypeConverter
    fun plantingStockTypeToId(value: PlantingStockType): String = value.id

    @TypeConverter
    fun idToPlantingStockType(id: String): PlantingStockType =
        PlantingStockType.fromId(id)
            ?: fallbackUnknown("PlantingStockType", id, PlantingStockType.UNKNOWN)

    @TypeConverter
    fun plantAliasTypeToId(value: PlantAliasType): String = value.id

    @TypeConverter
    fun idToPlantAliasType(id: String): PlantAliasType =
        PlantAliasType.fromId(id)
            ?: error("Unknown PlantAliasType id stored in database: '$id'")

    @TypeConverter
    fun growingSpaceTypeToId(value: GrowingSpaceType): String = value.id

    @TypeConverter
    fun idToGrowingSpaceType(id: String): GrowingSpaceType =
        GrowingSpaceType.fromId(id)
            ?: error("Unknown GrowingSpaceType id stored in database: '$id'")

    @TypeConverter
    fun geometryTypeToId(value: GeometryType): String = value.id

    @TypeConverter
    fun idToGeometryType(id: String): GeometryType =
        GeometryType.fromId(id)
            ?: error("Unknown GeometryType id stored in database: '$id'")

    @TypeConverter
    fun gardenPriorityToId(value: GardenPriority): String = value.id

    @TypeConverter
    fun idToGardenPriority(id: String): GardenPriority =
        GardenPriority.fromId(id)
            ?: error("Unknown GardenPriority id stored in database: '$id'")

    @TypeConverter
    fun gardenPreferenceKeyToId(value: GardenPreferenceKey): String = value.id

    @TypeConverter
    fun idToGardenPreferenceKey(id: String): GardenPreferenceKey =
        GardenPreferenceKey.fromId(id)
            ?: error("Unknown GardenPreferenceKey id stored in database: '$id'")

    @TypeConverter
    fun gardenPlantPreferenceKindToId(value: GardenPlantPreferenceKind): String = value.id

    @TypeConverter
    fun idToGardenPlantPreferenceKind(id: String): GardenPlantPreferenceKind =
        GardenPlantPreferenceKind.fromId(id)
            ?: error("Unknown GardenPlantPreferenceKind id stored in database: '$id'")

    @TypeConverter
    fun areaTypeToId(value: AreaType): String = value.id

    @TypeConverter
    fun idToAreaType(id: String): AreaType =
        AreaType.fromId(id)
            ?: error("Unknown AreaType id stored in database: '$id'")

    @TypeConverter
    fun infrastructureTypeToId(value: InfrastructureType): String = value.id

    @TypeConverter
    fun idToInfrastructureType(id: String): InfrastructureType =
        InfrastructureType.fromId(id)
            ?: error("Unknown InfrastructureType id stored in database: '$id'")

    @TypeConverter
    fun activityTypeToId(value: ActivityType): String = value.id

    @TypeConverter
    fun idToActivityType(id: String): ActivityType =
        ActivityType.fromId(id)
            ?: error("Unknown ActivityType id stored in database: '$id'")

    @TypeConverter
    fun plantingMethodToId(value: PlantingMethod): String = value.id

    @TypeConverter
    fun idToPlantingMethod(id: String): PlantingMethod =
        PlantingMethod.fromId(id)
            ?: fallbackUnknown("PlantingMethod", id, PlantingMethod.UNKNOWN)

    @TypeConverter
    fun wateringMethodToId(value: WateringMethod): String = value.id

    @TypeConverter
    fun idToWateringMethod(id: String): WateringMethod =
        WateringMethod.fromId(id)
            ?: fallbackUnknown("WateringMethod", id, WateringMethod.UNKNOWN)

    @TypeConverter
    fun feedingMethodToId(value: FeedingMethod): String = value.id

    @TypeConverter
    fun idToFeedingMethod(id: String): FeedingMethod =
        FeedingMethod.fromId(id)
            ?: fallbackUnknown("FeedingMethod", id, FeedingMethod.UNKNOWN)

    @TypeConverter
    fun pruningMethodToId(value: PruningMethod): String = value.id

    @TypeConverter
    fun idToPruningMethod(id: String): PruningMethod =
        PruningMethod.fromId(id)
            ?: fallbackUnknown("PruningMethod", id, PruningMethod.UNKNOWN)

    @TypeConverter
    fun soilWorkMethodToId(value: SoilWorkMethod): String = value.id

    @TypeConverter
    fun idToSoilWorkMethod(id: String): SoilWorkMethod =
        SoilWorkMethod.fromId(id)
            ?: fallbackUnknown("SoilWorkMethod", id, SoilWorkMethod.UNKNOWN)

    @TypeConverter
    fun interventionTypeToId(value: InterventionType): String = value.id

    @TypeConverter
    fun idToInterventionType(id: String): InterventionType =
        InterventionType.fromId(id)
            ?: fallbackUnknown("InterventionType", id, InterventionType.UNKNOWN)

    @TypeConverter
    fun dataOriginToId(value: DataOrigin): String = value.id

    @TypeConverter
    fun idToDataOrigin(id: String): DataOrigin =
        DataOrigin.fromId(id)
            ?: error("Unknown DataOrigin id stored in database: '$id'")

    @TypeConverter
    fun observationTypeToId(value: ObservationType): String = value.id

    @TypeConverter
    fun idToObservationType(id: String): ObservationType =
        ObservationType.fromId(id)
            ?: error("Unknown ObservationType id stored in database: '$id'")

    @TypeConverter
    fun confidenceToId(value: Confidence): String = value.id

    @TypeConverter
    fun idToConfidence(id: String): Confidence =
        Confidence.fromId(id)
            ?: error("Unknown Confidence id stored in database: '$id'")

    @TypeConverter
    fun measurementPropertyToId(value: MeasurementProperty): String = value.id

    @TypeConverter
    fun idToMeasurementProperty(id: String): MeasurementProperty =
        MeasurementProperty.fromId(id)
            ?: error("Unknown MeasurementProperty id stored in database: '$id'")

    @TypeConverter
    fun harvestSizeCategoryToId(value: HarvestSizeCategory): String = value.id

    @TypeConverter
    fun idToHarvestSizeCategory(id: String): HarvestSizeCategory =
        HarvestSizeCategory.fromId(id)
            ?: error("Unknown HarvestSizeCategory id stored in database: '$id'")

    @TypeConverter
    fun harvestLossCauseToId(value: HarvestLossCause): String = value.id

    @TypeConverter
    fun idToHarvestLossCause(id: String): HarvestLossCause =
        HarvestLossCause.fromId(id)
            ?: fallbackUnknown("HarvestLossCause", id, HarvestLossCause.UNKNOWN)

    @TypeConverter
    fun harvestLossSeverityToId(value: HarvestLossSeverity): String = value.id

    @TypeConverter
    fun idToHarvestLossSeverity(id: String): HarvestLossSeverity =
        HarvestLossSeverity.fromId(id)
            ?: fallbackUnknown("HarvestLossSeverity", id, HarvestLossSeverity.UNKNOWN)

    @TypeConverter
    fun problemCategoryToId(value: ProblemCategory): String = value.id

    @TypeConverter
    fun idToProblemCategory(id: String): ProblemCategory =
        ProblemCategory.fromId(id)
            ?: fallbackUnknown("ProblemCategory", id, ProblemCategory.UNKNOWN)

    @TypeConverter
    fun problemSeverityToId(value: ProblemSeverity): String = value.id

    @TypeConverter
    fun idToProblemSeverity(id: String): ProblemSeverity =
        ProblemSeverity.fromId(id)
            ?: fallbackUnknown("ProblemSeverity", id, ProblemSeverity.UNKNOWN)

    @TypeConverter
    fun problemStatusToId(value: ProblemStatus): String = value.id

    @TypeConverter
    fun idToProblemStatus(id: String): ProblemStatus =
        ProblemStatus.fromId(id)
            ?: fallbackUnknown("ProblemStatus", id, ProblemStatus.UNKNOWN)

    @TypeConverter
    fun problemEvidenceDirectionToId(value: ProblemEvidenceDirection): String = value.id

    @TypeConverter
    fun idToProblemEvidenceDirection(id: String): ProblemEvidenceDirection =
        ProblemEvidenceDirection.fromId(id)
            ?: fallbackUnknown("ProblemEvidenceDirection", id, ProblemEvidenceDirection.UNKNOWN)

    @TypeConverter
    fun planningStatusToId(value: PlanningStatus): String = value.id

    @TypeConverter
    fun idToPlanningStatus(id: String): PlanningStatus =
        PlanningStatus.fromId(id)
            ?: error("Unknown PlanningStatus id stored in database: '$id'")

    @TypeConverter
    fun planningPriorityToId(value: PlanningPriority): String = value.id

    @TypeConverter
    fun idToPlanningPriority(id: String): PlanningPriority =
        PlanningPriority.fromId(id)
            ?: error("Unknown PlanningPriority id stored in database: '$id'")

    @TypeConverter
    fun planTargetTypeToId(value: PlanTargetType): String = value.id

    @TypeConverter
    fun idToPlanTargetType(id: String): PlanTargetType =
        PlanTargetType.fromId(id)
            ?: error("Unknown PlanTargetType id stored in database: '$id'")

    @TypeConverter
    fun sourceTypeToId(value: SourceType): String = value.id

    @TypeConverter
    fun idToSourceType(id: String): SourceType =
        SourceType.fromId(id)
            ?: error("Unknown SourceType id stored in database: '$id'")

    @TypeConverter
    fun sourceStatusToId(value: SourceStatus): String = value.id

    @TypeConverter
    fun idToSourceStatus(id: String): SourceStatus =
        SourceStatus.fromId(id)
            ?: error("Unknown SourceStatus id stored in database: '$id'")

    @TypeConverter
    fun geographicScopeToId(value: GeographicScope): String = value.id

    @TypeConverter
    fun idToGeographicScope(id: String): GeographicScope =
        GeographicScope.fromId(id)
            ?: fallbackUnknown("GeographicScope", id, GeographicScope.UNKNOWN)

    @TypeConverter
    fun growthRateToId(value: GrowthRate): String = value.id

    @TypeConverter
    fun idToGrowthRate(id: String): GrowthRate =
        GrowthRate.fromId(id)
            ?: fallbackUnknown("GrowthRate", id, GrowthRate.UNKNOWN)

    @TypeConverter
    fun supportRequirementToId(value: SupportRequirement): String = value.id

    @TypeConverter
    fun idToSupportRequirement(id: String): SupportRequirement =
        SupportRequirement.fromId(id)
            ?: fallbackUnknown("SupportRequirement", id, SupportRequirement.UNKNOWN)

    @TypeConverter
    fun lightRequirementToId(value: LightRequirement): String = value.id

    @TypeConverter
    fun idToLightRequirement(id: String): LightRequirement =
        LightRequirement.fromId(id)
            ?: fallbackUnknown("LightRequirement", id, LightRequirement.UNKNOWN)

    @TypeConverter
    fun shadeToleranceToId(value: ShadeTolerance): String = value.id

    @TypeConverter
    fun idToShadeTolerance(id: String): ShadeTolerance =
        ShadeTolerance.fromId(id)
            ?: fallbackUnknown("ShadeTolerance", id, ShadeTolerance.UNKNOWN)

    @TypeConverter
    fun temperatureClassToId(value: TemperatureClass): String = value.id

    @TypeConverter
    fun idToTemperatureClass(id: String): TemperatureClass =
        TemperatureClass.fromId(id)
            ?: fallbackUnknown("TemperatureClass", id, TemperatureClass.UNKNOWN)

    @TypeConverter
    fun frostSensitivityToId(value: FrostSensitivity): String = value.id

    @TypeConverter
    fun idToFrostSensitivity(id: String): FrostSensitivity =
        FrostSensitivity.fromId(id)
            ?: fallbackUnknown("FrostSensitivity", id, FrostSensitivity.UNKNOWN)

    @TypeConverter
    fun heatToleranceToId(value: HeatTolerance): String = value.id

    @TypeConverter
    fun idToHeatTolerance(id: String): HeatTolerance =
        HeatTolerance.fromId(id)
            ?: fallbackUnknown("HeatTolerance", id, HeatTolerance.UNKNOWN)

    @TypeConverter
    fun droughtToleranceToId(value: DroughtTolerance): String = value.id

    @TypeConverter
    fun idToDroughtTolerance(id: String): DroughtTolerance =
        DroughtTolerance.fromId(id)
            ?: fallbackUnknown("DroughtTolerance", id, DroughtTolerance.UNKNOWN)

    @TypeConverter
    fun salinityToleranceToId(value: SalinityTolerance): String = value.id

    @TypeConverter
    fun idToSalinityTolerance(id: String): SalinityTolerance =
        SalinityTolerance.fromId(id)
            ?: fallbackUnknown("SalinityTolerance", id, SalinityTolerance.UNKNOWN)

    @TypeConverter
    fun waterloggingToleranceToId(value: WaterloggingTolerance): String = value.id

    @TypeConverter
    fun idToWaterloggingTolerance(id: String): WaterloggingTolerance =
        WaterloggingTolerance.fromId(id)
            ?: fallbackUnknown("WaterloggingTolerance", id, WaterloggingTolerance.UNKNOWN)

    @TypeConverter
    fun maturityClassificationToId(value: MaturityClassification): String = value.id

    @TypeConverter
    fun idToMaturityClassification(id: String): MaturityClassification =
        MaturityClassification.fromId(id)
            ?: fallbackUnknown("MaturityClassification", id, MaturityClassification.UNKNOWN)

    @TypeConverter
    fun maintenanceDemandToId(value: MaintenanceDemand): String = value.id

    @TypeConverter
    fun idToMaintenanceDemand(id: String): MaintenanceDemand =
        MaintenanceDemand.fromId(id)
            ?: fallbackUnknown("MaintenanceDemand", id, MaintenanceDemand.UNKNOWN)

    @TypeConverter
    fun pollinationRequirementToId(value: PollinationRequirement): String = value.id

    @TypeConverter
    fun idToPollinationRequirement(id: String): PollinationRequirement =
        PollinationRequirement.fromId(id)
            ?: fallbackUnknown("PollinationRequirement", id, PollinationRequirement.UNKNOWN)

    @TypeConverter
    fun plantRoleToId(value: PlantRole): String = value.id

    @TypeConverter
    fun idToPlantRole(id: String): PlantRole =
        PlantRole.fromId(id)
            ?: fallbackUnknown("PlantRole", id, PlantRole.UNKNOWN)

    @TypeConverter
    fun foodProductionCategoryToId(value: FoodProductionCategory): String = value.id

    @TypeConverter
    fun idToFoodProductionCategory(id: String): FoodProductionCategory =
        FoodProductionCategory.fromId(id)
            ?: fallbackUnknown("FoodProductionCategory", id, FoodProductionCategory.UNKNOWN)

    @TypeConverter
    fun growthHabitToId(value: GrowthHabit): String = value.id

    @TypeConverter
    fun idToGrowthHabit(id: String): GrowthHabit =
        GrowthHabit.fromId(id)
            ?: fallbackUnknown("GrowthHabit", id, GrowthHabit.UNKNOWN)

    @TypeConverter
    fun rootBehaviourToId(value: RootBehaviour): String = value.id

    @TypeConverter
    fun idToRootBehaviour(id: String): RootBehaviour =
        RootBehaviour.fromId(id)
            ?: fallbackUnknown("RootBehaviour", id, RootBehaviour.UNKNOWN)

    @TypeConverter
    fun growingMethodToId(value: GrowingMethod): String = value.id

    @TypeConverter
    fun idToGrowingMethod(id: String): GrowingMethod =
        GrowingMethod.fromId(id)
            ?: fallbackUnknown("GrowingMethod", id, GrowingMethod.UNKNOWN)

    @TypeConverter
    fun propagationMethodToId(value: PropagationMethod): String = value.id

    @TypeConverter
    fun idToPropagationMethod(id: String): PropagationMethod =
        PropagationMethod.fromId(id)
            ?: fallbackUnknown("PropagationMethod", id, PropagationMethod.UNKNOWN)

    @TypeConverter
    fun plantMultiValueKindToId(value: PlantMultiValueKind): String = value.id

    @TypeConverter
    fun idToPlantMultiValueKind(id: String): PlantMultiValueKind =
        PlantMultiValueKind.fromId(id)
            ?: error("Unknown PlantMultiValueKind id stored in database: '$id'")

    @TypeConverter
    fun quantityUnitToId(value: QuantityUnit): String = value.id

    @TypeConverter
    fun idToQuantityUnit(id: String): QuantityUnit =
        QuantityUnit.fromId(id)
            ?: error("Unknown QuantityUnit id stored in database: '$id'")

    @TypeConverter
    fun seasonToId(value: Season): String = value.id

    @TypeConverter
    fun idToSeason(id: String): Season =
        Season.fromId(id)
            ?: fallbackUnknown("Season", id, Season.UNKNOWN)

    @TypeConverter
    fun waterRequirementToId(value: WaterRequirement): String = value.id

    @TypeConverter
    fun idToWaterRequirement(id: String): WaterRequirement =
        WaterRequirement.fromId(id)
            ?: fallbackUnknown("WaterRequirement", id, WaterRequirement.UNKNOWN)

    @TypeConverter
    fun soilTextureToId(value: SoilTexture): String = value.id

    @TypeConverter
    fun idToSoilTexture(id: String): SoilTexture =
        SoilTexture.fromId(id)
            ?: fallbackUnknown("SoilTexture", id, SoilTexture.UNKNOWN)

    @TypeConverter
    fun soilDrainageToId(value: SoilDrainage): String = value.id

    @TypeConverter
    fun idToSoilDrainage(id: String): SoilDrainage =
        SoilDrainage.fromId(id)
            ?: fallbackUnknown("SoilDrainage", id, SoilDrainage.UNKNOWN)

    @TypeConverter
    fun plantNumericFactKindToId(value: PlantNumericFactKind): String = value.id

    @TypeConverter
    fun idToPlantNumericFactKind(id: String): PlantNumericFactKind =
        PlantNumericFactKind.fromId(id)
            ?: error("Unknown PlantNumericFactKind id stored in database: '$id'")

    @TypeConverter
    fun plantTemporalFactKindToId(value: PlantTemporalFactKind): String = value.id

    @TypeConverter
    fun idToPlantTemporalFactKind(id: String): PlantTemporalFactKind =
        PlantTemporalFactKind.fromId(id)
            ?: error("Unknown PlantTemporalFactKind id stored in database: '$id'")

    @TypeConverter
    fun plantNoteKindToId(value: PlantNoteKind): String = value.id

    @TypeConverter
    fun idToPlantNoteKind(id: String): PlantNoteKind =
        PlantNoteKind.fromId(id)
            ?: error("Unknown PlantNoteKind id stored in database: '$id'")

    @TypeConverter
    fun plantRelationshipTypeToId(value: PlantRelationshipType): String = value.id

    @TypeConverter
    fun idToPlantRelationshipType(id: String): PlantRelationshipType =
        PlantRelationshipType.fromId(id)
            ?: fallbackUnknown("PlantRelationshipType", id, PlantRelationshipType.UNKNOWN)

    @TypeConverter
    fun plantProblemRelationshipTypeToId(value: PlantProblemRelationshipType): String = value.id

    @TypeConverter
    fun idToPlantProblemRelationshipType(id: String): PlantProblemRelationshipType =
        PlantProblemRelationshipType.fromId(id)
            ?: error("Unknown PlantProblemRelationshipType id stored in database: '$id'")

    @TypeConverter
    fun problemResponseToId(value: ProblemResponse): String = value.id

    @TypeConverter
    fun idToProblemResponse(id: String): ProblemResponse =
        ProblemResponse.fromId(id)
            ?: fallbackUnknown("ProblemResponse", id, ProblemResponse.UNKNOWN)

    @TypeConverter
    fun sourceRelationshipToId(value: SourceRelationship): String = value.id

    @TypeConverter
    fun idToSourceRelationship(id: String): SourceRelationship =
        SourceRelationship.fromId(id)
            ?: fallbackUnknown("SourceRelationship", id, SourceRelationship.UNKNOWN)

    @TypeConverter
    fun growthStageToId(value: GrowthStage): String = value.id

    @TypeConverter
    fun idToGrowthStage(id: String): GrowthStage =
        GrowthStage.fromId(id)
            ?: fallbackUnknown("GrowthStage", id, GrowthStage.UNKNOWN)

    @TypeConverter
    fun rotationGroupTypeToId(value: RotationGroupType): String = value.id

    @TypeConverter
    fun idToRotationGroupType(id: String): RotationGroupType =
        RotationGroupType.fromId(id)
            ?: error("Unknown RotationGroupType id stored in database: '$id'")

    @TypeConverter
    fun recommendationStatusToId(value: RecommendationStatus): String = value.id

    @TypeConverter
    fun idToRecommendationStatus(id: String): RecommendationStatus =
        RecommendationStatus.fromId(id)
            ?: error("Unknown RecommendationStatus id stored in database: '$id'")

    @TypeConverter
    fun recommendationFactorResultToId(value: RecommendationFactorResult): String = value.id

    @TypeConverter
    fun idToRecommendationFactorResult(id: String): RecommendationFactorResult =
        RecommendationFactorResult.fromId(id)
            ?: fallbackUnknown("RecommendationFactorResult", id, RecommendationFactorResult.UNKNOWN)

    @TypeConverter
    fun suitabilityDimensionToId(value: SuitabilityDimension): String = value.id

    @TypeConverter
    fun idToSuitabilityDimension(id: String): SuitabilityDimension =
        SuitabilityDimension.fromId(id)
            ?: error("Unknown SuitabilityDimension id stored in database: '$id'")

    @TypeConverter
    fun recommendationReasonTypeToId(value: RecommendationReasonType): String = value.id

    @TypeConverter
    fun idToRecommendationReasonType(id: String): RecommendationReasonType =
        RecommendationReasonType.fromId(id)
            ?: error("Unknown RecommendationReasonType id stored in database: '$id'")

    @TypeConverter
    fun userDecisionTypeToId(value: UserDecisionType): String = value.id

    @TypeConverter
    fun idToUserDecisionType(id: String): UserDecisionType =
        UserDecisionType.fromId(id)
            ?: error("Unknown UserDecisionType id stored in database: '$id'")

    @TypeConverter
    fun recommendationSubjectTypeToId(value: RecommendationSubjectType): String = value.id

    @TypeConverter
    fun idToRecommendationSubjectType(id: String): RecommendationSubjectType =
        RecommendationSubjectType.fromId(id)
            ?: error("Unknown RecommendationSubjectType id stored in database: '$id'")

    @TypeConverter
    fun recommendationEvidenceSourceTypeToId(value: RecommendationEvidenceSourceType): String = value.id

    @TypeConverter
    fun idToRecommendationEvidenceSourceType(id: String): RecommendationEvidenceSourceType =
        RecommendationEvidenceSourceType.fromId(id)
            ?: error("Unknown RecommendationEvidenceSourceType id stored in database: '$id'")

    @TypeConverter
    fun recommendationEvidenceRoleToId(value: RecommendationEvidenceRole): String = value.id

    @TypeConverter
    fun idToRecommendationEvidenceRole(id: String): RecommendationEvidenceRole =
        RecommendationEvidenceRole.fromId(id)
            ?: fallbackUnknown("RecommendationEvidenceRole", id, RecommendationEvidenceRole.UNKNOWN)

    @TypeConverter
    fun experimentStatusToId(value: ExperimentStatus): String = value.id

    @TypeConverter
    fun idToExperimentStatus(id: String): ExperimentStatus =
        ExperimentStatus.fromId(id)
            ?: error("Unknown ExperimentStatus id stored in database: '$id'")

    @TypeConverter
    fun experimentLinkTypeToId(value: ExperimentLinkType): String = value.id

    @TypeConverter
    fun idToExperimentLinkType(id: String): ExperimentLinkType =
        ExperimentLinkType.fromId(id)
            ?: error("Unknown ExperimentLinkType id stored in database: '$id'")

    @TypeConverter
    fun inboxItemTypeToId(value: InboxItemType): String = value.id

    @TypeConverter
    fun idToInboxItemType(id: String): InboxItemType =
        InboxItemType.fromId(id)
            ?: error("Unknown InboxItemType id stored in database: '$id'")

    @TypeConverter
    fun inboxItemStatusToId(value: InboxItemStatus): String = value.id

    @TypeConverter
    fun idToInboxItemStatus(id: String): InboxItemStatus =
        InboxItemStatus.fromId(id)
            ?: error("Unknown InboxItemStatus id stored in database: '$id'")

    @TypeConverter
    fun inboxItemRelatedEntityTypeToId(value: InboxItemRelatedEntityType): String = value.id

    @TypeConverter
    fun idToInboxItemRelatedEntityType(id: String): InboxItemRelatedEntityType =
        InboxItemRelatedEntityType.fromId(id)
            ?: error("Unknown InboxItemRelatedEntityType id stored in database: '$id'")

    @TypeConverter
    fun fertilityRequirementToId(value: FertilityRequirement): String = value.id

    @TypeConverter
    fun idToFertilityRequirement(id: String): FertilityRequirement =
        FertilityRequirement.fromId(id)
            ?: fallbackUnknown("FertilityRequirement", id, FertilityRequirement.UNKNOWN)

    @TypeConverter
    fun toxicityToId(value: Toxicity): String = value.id

    @TypeConverter
    fun idToToxicity(id: String): Toxicity =
        Toxicity.fromId(id)
            ?: fallbackUnknown("Toxicity", id, Toxicity.UNKNOWN)

    @TypeConverter
    fun toxicPartToId(value: ToxicPart): String = value.id

    @TypeConverter
    fun idToToxicPart(id: String): ToxicPart =
        ToxicPart.fromId(id)
            ?: fallbackUnknown("ToxicPart", id, ToxicPart.UNKNOWN)

    @TypeConverter
    fun preservationMethodToId(value: PreservationMethod): String = value.id

    @TypeConverter
    fun idToPreservationMethod(id: String): PreservationMethod =
        PreservationMethod.fromId(id)
            ?: fallbackUnknown("PreservationMethod", id, PreservationMethod.UNKNOWN)

    @TypeConverter
    fun supportTypeToId(value: SupportType): String = value.id

    @TypeConverter
    fun idToSupportType(id: String): SupportType =
        SupportType.fromId(id)
            ?: fallbackUnknown("SupportType", id, SupportType.UNKNOWN)

    @TypeConverter
    fun problemPriorityToId(value: ProblemPriority): String = value.id

    @TypeConverter
    fun idToProblemPriority(id: String): ProblemPriority =
        ProblemPriority.fromId(id)
            ?: error("Unknown ProblemPriority id stored in database: '$id'")

    @TypeConverter
    fun planRecurrenceToId(value: PlanRecurrence): String = value.id

    @TypeConverter
    fun idToPlanRecurrence(id: String): PlanRecurrence =
        PlanRecurrence.fromId(id)
            ?: error("Unknown PlanRecurrence id stored in database: '$id'")

    @TypeConverter
    fun mediaEntityTypeToId(value: MediaEntityType): String = value.id

    @TypeConverter
    fun idToMediaEntityType(id: String): MediaEntityType =
        MediaEntityType.fromId(id)
            ?: error("Unknown MediaEntityType id stored in database: '$id'")

    private fun <T> fallbackUnknown(
        typeName: String,
        id: String,
        fallback: T,
    ): T {
        Log.w(TAG, "Unknown $typeName id stored in database: '$id'; falling back to $fallback")
        return fallback
    }

    private companion object {
        const val TAG = "VocabularyConverters"
    }
}
