package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision

const val BACKUP_FORMAT = "mytuin_backup"
const val BACKUP_VERSION = 1

enum class BackupSection(
    val label: String,
) {
    SPATIAL_LAYOUT("Areas, growing spaces & map objects"),
    PLANTS("Plant instances"),
    RECORDS_AND_SOIL("Activities, observations, measurements, soil & harvests"),
    PLANS_AND_DECISIONS("Plans, recommendations, decisions & inbox"),
    PREFERENCES("Garden & plant preferences"),
}

enum class ConflictPolicy {
    SKIP_EXISTING,
    IMPORT_AS_NEW_COPY,
}

enum class IssueSeverity {
    ERROR,
    WARNING,
}

data class ValidationIssue(
    val severity: IssueSeverity,
    val path: String,
    val message: String,
)

data class MissingPlantReference(
    val plantId: String,
    val instanceCount: Int,
    val sampleName: String?,
)

data class GardenBackupBundle(
    val isComplete: Boolean,
    val exportedAt: Long,
    val includedSections: Set<BackupSection>,
    val warningNote: String?,
    val garden: Garden,
    val preferences: List<GardenPreference>,
    val plantPreferences: List<GardenPlantPreference>,
    val areas: List<Area>,
    val growingSpaces: List<GrowingSpace>,
    val spatialObjects: List<SpatialObject>,
    val plantInstances: List<PlantInstance>,
    val soilRecords: List<SoilRecord>,
    val measurements: List<Measurement>,
    val observations: List<Observation>,
    val activities: List<Activity>,
    val harvests: List<Harvest>,
    val harvestLosses: List<HarvestLoss>,
    val problems: List<Problem>,
    val plans: List<Plan>,
    val planTargets: List<PlanTarget>,
    val recommendations: List<Recommendation>,
    val recommendationFactors: List<RecommendationFactor>,
    val recommendationEvidence: List<RecommendationEvidence>,
    val userDecisions: List<UserDecision>,
    val inboxItems: List<InboxItem>,
    val experiments: List<Experiment>,
    val sources: List<Source> = emptyList(),
    val growingSpaceHistory: List<GrowingSpaceHistory> = emptyList(),
    val spatialObjectHistory: List<SpatialObjectHistory> = emptyList(),
    val plantInstanceHistory: List<PlantInstanceHistory> = emptyList(),
    val problemObservations: List<ProblemObservation> = emptyList(),
    val experimentLinks: List<ExperimentLink> = emptyList(),
    val customPlants: List<Plant> = emptyList(),
    val customPlantAliases: List<PlantAlias> = emptyList(),
    val customCultivars: List<Cultivar> = emptyList(),
    val customCultivarOverrides: List<CultivarTraitOverride> = emptyList(),
    val customPlantMultiValues: List<PlantMultiValue> = emptyList(),
    val customPlantNumericFacts: List<PlantNumericFact> = emptyList(),
    val customPlantTemporalFacts: List<PlantTemporalFact> = emptyList(),
    val customPlantNotes: List<PlantNote> = emptyList(),
    val customRotationGroups: List<RotationGroup> = emptyList(),
    val customPlantRelationships: List<PlantRelationship> = emptyList(),
    val customPlantProblemRelationships: List<PlantProblemRelationship> = emptyList(),
    val customPlantSources: List<PlantSource> = emptyList(),
)

data class ImportPreviewSummary(
    val isValid: Boolean,
    val formatVersion: Int?,
    val gardenName: String?,
    val isCompleteBackup: Boolean,
    val entityCounts: Map<String, Int>,
    val collisions: List<String>,
    val issues: List<ValidationIssue>,
    val missingPlantReferences: List<MissingPlantReference> = emptyList(),
    val bundle: GardenBackupBundle? = null,
)

data class ImportResultReport(
    val importedGardenId: String?,
    val importedCounts: Map<String, Int>,
    val skippedCounts: Map<String, Int>,
    val warnings: List<String>,
)
