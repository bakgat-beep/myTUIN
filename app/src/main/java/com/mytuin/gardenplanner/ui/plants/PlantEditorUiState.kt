package com.mytuin.gardenplanner.ui.plants

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

data class EditableRelationshipItem(
    val relatedPlantId: String,
    val relatedPlantName: String,
    val relationshipType: PlantRelationshipType,
    val reason: String = "",
    val sourceId: String? = null,
    val sourceTitle: String? = null,
)

data class EditableProblemItem(
    val existingProblemId: String? = null,
    val title: String,
    val category: ProblemCategory = ProblemCategory.PEST,
    val relationshipType: PlantProblemRelationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
    val severity: ProblemSeverity = ProblemSeverity.MODERATE,
    val preventionNotes: String = "",
    val sourceId: String? = null,
    val sourceTitle: String? = null,
)

data class EditableSourceItem(
    val existingSourceId: String? = null,
    val title: String,
    val authorOrOrganisation: String = "",
    val sourceType: SourceType = SourceType.USER,
    val sourceRelationship: SourceRelationship = SourceRelationship.DIRECT,
    val url: String = "",
    val status: SourceStatus = SourceStatus.UNVERIFIED,
    val geographicScope: GeographicScope? = null,
    val notes: String = "",
)

data class EditableCultivarItem(
    val localId: String,
    val existingCultivarId: String? = null,
    val draft: CultivarDraft,
    val dataOrigin: DataOrigin = DataOrigin.USER_CREATED,
    val isDirty: Boolean = existingCultivarId == null,
)

data class PlantEditorErrorSpec(
    @StringRes val resId: Int,
    @StringRes val labelResId: Int? = null,
    val rawArgs: List<String> = emptyList(),
)

data class PlantEditorUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val isBuiltInCopy: Boolean = false,
    val builtInSaveMode: BuiltInSaveMode = BuiltInSaveMode.EDIT_IN_PLACE,
    val isEditingExisting: Boolean = false,
    val plantId: String? = null,
    val activeGardenId: String? = null,
    val activeInstanceCount: Int = 0,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val canonicalName: String = "",
    val scientificName: String = "",
    val genus: String = "",
    val species: String = "",
    val family: String = "",
    val aliasesText: String = "",
    val description: String = "",
    val iconKey: String? = null,
    val lightRequirement: LightRequirement? = null,
    val lifecycle: PlantLifecycle? = null,
    val temperatureClass: TemperatureClass? = null,
    val frostSensitivity: FrostSensitivity? = null,
    val containerSuitable: Boolean? = null,
    val growthRate: GrowthRate? = null,
    val supportRequirement: SupportRequirement? = null,
    val maturity: MaturityClassification? = null,
    val maintenanceDemand: MaintenanceDemand? = null,
    val pollinationRequirement: PollinationRequirement? = null,
    val fertilityRequirement: FertilityRequirement? = null,
    val shadeTolerance: ShadeTolerance? = null,
    val heatTolerance: HeatTolerance? = null,
    val droughtTolerance: DroughtTolerance? = null,
    val salinityTolerance: SalinityTolerance? = null,
    val waterloggingTolerance: WaterloggingTolerance? = null,
    val waterRequirement: WaterRequirement? = null,
    val toxicity: Toxicity? = null,
    val selectedToxicParts: Set<ToxicPart> = emptySet(),
    val selectedHabits: Set<GrowthHabit> = emptySet(),
    val selectedRoles: Set<PlantRole> = emptySet(),
    val selectedFoodCategories: Set<FoodProductionCategory> = emptySet(),
    val selectedPropagationMethods: Set<PropagationMethod> = emptySet(),
    val selectedPreservationMethods: Set<PreservationMethod> = emptySet(),
    val selectedRotationGroupId: String? = null,
    val availableRotationGroups: List<RotationGroup> = emptyList(),
    val availableRelatedPlants: List<Plant> = emptyList(),
    val availableSources: List<Source> = emptyList(),
    val spacingCm: String = "",
    val matureHeightCm: String = "",
    val daysToMaturityMin: String = "",
    val daysToMaturityMax: String = "",
    val preferredPhMin: String = "",
    val preferredPhMax: String = "",
    val temperatureMinC: String = "",
    val temperatureMaxC: String = "",
    val sowingStartMonth: String = "",
    val sowingEndMonth: String = "",
    val transplantStartMonth: String = "",
    val transplantEndMonth: String = "",
    val harvestStartMonth: String = "",
    val harvestEndMonth: String = "",
    val safetyNotes: String = "",
    val careNotes: String = "",
    val culinaryNotes: String = "",
    val relationships: List<EditableRelationshipItem> = emptyList(),
    val problemLinks: List<EditableProblemItem> = emptyList(),
    val sourceAttributions: List<EditableSourceItem> = emptyList(),
    val cultivars: List<EditableCultivarItem> = emptyList(),
    val removedCultivarIds: Set<String> = emptySet(),
    val preservedNumericFacts: Map<PlantNumericFactKind, PlantNumericFact> = emptyMap(),
    val preservedTemporalFacts: Map<PlantTemporalFactKind, PlantTemporalFact> = emptyMap(),
    val preservedMultiValues: List<PlantMultiValue> = emptyList(),
    val preservedNotes: Map<PlantNoteKind, PlantNote> = emptyMap(),
    val initialSpacingText: String = "",
    val initialMatureHeightText: String = "",
    val initialDtmMinText: String = "",
    val initialDtmMaxText: String = "",
    val initialPhMinText: String = "",
    val initialPhMaxText: String = "",
    val initialTempMinText: String = "",
    val initialTempMaxText: String = "",
    val initialSowStartText: String = "",
    val initialSowEndText: String = "",
    val initialTransplantStartText: String = "",
    val initialTransplantEndText: String = "",
    val initialHarvestStartText: String = "",
    val initialHarvestEndText: String = "",
    val initialPrimaryWaterRequirement: WaterRequirement? = null,
    val initialPrimaryRotationGroupId: String? = null,
    val hasUnsavedChanges: Boolean = false,
    val errorMessage: String? = null,
    val errorMessageLocalized: PlantEditorErrorSpec? = null,
)
