package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType

data class RelatedPlantUi(
    val relatedPlantId: String,
    val relatedPlantName: String,
    val relationshipType: String,
    val reason: String?,
    val type: PlantRelationshipType? = null,
    val isNavigable: Boolean = true,
)

data class PlantSourceUi(
    val id: String,
    val title: String,
    val authorOrOrg: String?,
    val sourceType: String,
    val relationship: String?,
    val url: String?,
    val typeEnum: SourceType? = null,
    val relationshipEnum: SourceRelationship? = null,
    val status: SourceStatus = SourceStatus.UNVERIFIED,
    val publicationDate: KnownDate? = null,
    val geographicScope: GeographicScope? = null,
    val notes: String? = null,
    val linkNotes: String? = null,
)

data class SeasonalWindowUi(
    val factKind: PlantTemporalFactKind,
    val monthRangeLabel: String,
    val startMonth: Int = 0,
    val endMonth: Int = 0,
)

data class SeasonalGuidanceUi(
    val currentSeasonLabel: String,
    val activeWindowLabels: List<String>,
    val upcomingWindowLabels: List<String>,
    val hemisphereNote: String?,
    val currentMonth: Int = 1,
    val currentSeason: Season = Season.UNKNOWN,
    val activeWindows: List<SeasonalWindowUi> = emptyList(),
    val upcomingWindows: List<SeasonalWindowUi> = emptyList(),
    val adaptationSourceHemisphere: Hemisphere? = null,
    val adaptationTargetHemisphere: Hemisphere? = null,
    val adaptedWindowStartMonth: Int = 0,
    val adaptedWindowEndMonth: Int = 0,
)

data class SpaceSuitabilityUi(
    val spaceId: String,
    val spaceName: String,
    val spaceTypeLabel: String,
    val status: RecommendationStatus,
    val summaryLine: String,
    val spaceType: GrowingSpaceType? = null,
    val evaluation: PlantRecommendationEvaluation? = null,
)

data class PlantCommonProblemUi(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val relationshipType: PlantProblemRelationshipType,
    val severityLabel: String,
    val description: String,
    val prevention: String?,
    val isReportedInGarden: Boolean,
    val spaceName: String?,
    val category: ProblemCategory? = null,
    val severity: ProblemSeverity? = null,
)

data class PlantDetailUiState(
    val isLoading: Boolean = true,
    val plant: Plant? = null,
    val aliases: List<PlantAlias> = emptyList(),
    val cultivars: List<Cultivar> = emptyList(),
    val cultivarDetails: List<ResolvedCultivarTraits> = emptyList(),
    val cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
    val initialCultivarId: String? = null,
    val numericFacts: List<PlantNumericFact> = emptyList(),
    val temporalFacts: List<PlantTemporalFact> = emptyList(),
    val multiValues: List<PlantMultiValue> = emptyList(),
    val notes: List<PlantNote> = emptyList(),
    val relationships: List<RelatedPlantUi> = emptyList(),
    val rotationGroupNames: List<String> = emptyList(),
    val sources: List<PlantSourceUi> = emptyList(),
    val seasonalGuidance: SeasonalGuidanceUi? = null,
    val spaceSuitabilities: List<SpaceSuitabilityUi> = emptyList(),
    val commonProblems: List<PlantCommonProblemUi> = emptyList(),
    val userInstances: List<UserPlantInstanceItem> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val isSavingCultivar: Boolean = false,
    val cultivarSaveError: String? = null,
    val cultivarSaveErrorRes: Int? = null,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val deleteErrorRes: Int? = null,
    val loadError: Boolean = false,
    val activeGardenId: String? = null,
)

data class UserPlantInstanceItem(
    val instance: PlantInstance,
    val spaceName: String?,
)
