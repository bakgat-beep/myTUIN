package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.usecases.plant.DeletePlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomPlant
import com.mytuin.gardenplanner.domain.usecases.plant.TemporalWindowDraft
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class PlantEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val plantRepository: PlantRepository,
        private val rotationGroupRepository: RotationGroupRepository,
        private val problemRepository: ProblemRepository,
        private val sourceRepository: SourceRepository,
        private val observeActiveGarden: ObserveActiveGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val saveCustomPlant: SaveCustomPlant,
        private val deletePlant: DeletePlant,
        private val createSource: CreateSource,
    ) : ViewModel() {
        private val initialPlantId: String? =
            savedStateHandle.get<String>(Routes.PLANT_EDITOR_ARG_PLANT_ID)?.takeIf { it.isNotBlank() }

        private val _uiState = MutableStateFlow(PlantEditorUiState(isLoading = initialPlantId != null, plantId = initialPlantId))
        val uiState: StateFlow<PlantEditorUiState> = _uiState.asStateFlow()

        init {
            observeAvailableSources()
            loadInitialData()
        }

        private fun observeAvailableSources() {
            viewModelScope.launch {
                sourceRepository.observeAllSources().collect { sources ->
                    val sorted =
                        sources.sortedBy { src ->
                            (src.title?.takeIf(String::isNotBlank) ?: src.authorOrOrganisation ?: src.id).lowercase()
                        }
                    _uiState.update { it.copy(availableSources = sorted) }
                }
            }
        }

        private fun loadInitialData() {
            viewModelScope.launch {
                try {
                    val activeGarden = observeActiveGarden().first()
                    val groups =
                        if (activeGarden == null) {
                            rotationGroupRepository.observeSystemGroups().first()
                        } else {
                            rotationGroupRepository.observeAvailableGroupsForGarden(activeGarden.id).first()
                        }.sortedBy { it.name }
                    val catalogPlants =
                        plantRepository
                            .observePlants()
                            .first()
                            .filter { it.status == RecordStatus.ACTIVE && it.id != initialPlantId }
                            .sortedBy { it.canonicalName.lowercase() }
                    val activeInstanceCount =
                        if (activeGarden != null && initialPlantId != null) {
                            observePlantInstancesInGarden(activeGarden.id)
                                .first()
                                .count { it.plantId == initialPlantId && it.status == RecordStatus.ACTIVE }
                        } else {
                            0
                        }
                    _uiState.update {
                        it.copy(
                            activeGardenId = activeGarden?.id,
                            activeInstanceCount = activeInstanceCount,
                            availableRotationGroups = groups,
                            availableRelatedPlants = catalogPlants,
                        )
                    }
                    initialPlantId?.let { loadExistingPlant(it, catalogPlants) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to load plant editor data", e)
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load plant details.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to load plant editor data", e)
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load plant details.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to load plant editor data", e)
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load plant details.") }
                }
            }
        }

        private suspend fun loadExistingPlant(
            plantId: String,
            catalogPlants: List<Plant>,
        ) {
            val plant = plantRepository.getPlant(plantId)
            if (plant == null || plant.status == RecordStatus.ARCHIVED) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Plant not found.",
                        errorMessageLocalized = PlantEditorErrorSpec(R.string.plant_editor_error_not_found),
                    )
                }
                return
            }
            val aliases = plantRepository.observeAliasesForPlant(plantId).first()
            val multiValues = plantRepository.observeAllMultiValuesForPlant(plantId).first()
            val numericFacts = plantRepository.observeNumericFactsForPlant(plantId).first().associateBy { it.factKind }
            val temporalFacts = plantRepository.observeTemporalFactsForPlant(plantId).first().associateBy { it.factKind }
            val notes = plantRepository.observeNotesForPlant(plantId).first().associateBy { it.noteKind }
            val relationships = plantRepository.observeRelationshipsForPlant(plantId).first()
            val problemLinks = plantRepository.observeProblemRelationshipsForPlant(plantId).first()
            val sources = plantRepository.observeSourcesForPlant(plantId).first()
            val plantsById = catalogPlants.associateBy { it.id }

            val resolvedRelationships =
                relationships.map { rel ->
                    val name = plantsById[rel.relatedPlantId]?.canonicalName ?: plantRepository.getPlant(rel.relatedPlantId)?.canonicalName
                    val srcTitle = rel.sourceId?.let { resolveSourceDisplayTitle(it) }
                    EditableRelationshipItem(
                        relatedPlantId = rel.relatedPlantId,
                        relatedPlantName = name ?: rel.relatedPlantId,
                        relationshipType = rel.relationshipType,
                        reason = rel.reason.orEmpty(),
                        sourceId = rel.sourceId,
                        sourceTitle = srcTitle,
                    )
                }
            val resolvedProblems = resolveEditableProblems(problemLinks)
            val resolvedSources = resolveEditableSources(sources)

            _uiState.update {
                mapLoadedState(
                    base = it,
                    plant = plant,
                    aliases = aliases,
                    multiValues = multiValues,
                    numericFacts = numericFacts,
                    temporalFacts = temporalFacts,
                    notes = notes,
                    relationships = resolvedRelationships,
                    problemLinks = resolvedProblems,
                    sources = resolvedSources,
                )
            }
        }

        private suspend fun resolveSourceDisplayTitle(sourceId: String): String? =
            sourceRepository.getSource(sourceId)?.let { src ->
                src.title?.takeIf { it.isNotBlank() } ?: src.authorOrOrganisation?.takeIf { it.isNotBlank() } ?: src.id
            }

        private suspend fun resolveEditableProblems(problemLinks: List<PlantProblemRelationship>): List<EditableProblemItem> =
            problemLinks.mapNotNull { link ->
                val problem = problemRepository.getProblem(link.problemId) ?: return@mapNotNull null
                val srcTitle = link.sourceId?.let { resolveSourceDisplayTitle(it) }
                EditableProblemItem(
                    existingProblemId = problem.id,
                    title = problem.name,
                    category = problem.problemType,
                    relationshipType = link.relationshipType,
                    severity = link.severity ?: problem.severity ?: ProblemSeverity.MODERATE,
                    preventionNotes = link.notes ?: problem.notes.orEmpty(),
                    sourceId = link.sourceId,
                    sourceTitle = srcTitle,
                )
            }

        private suspend fun resolveEditableSources(sources: List<PlantSource>): List<EditableSourceItem> =
            sources.mapNotNull { link ->
                val src = sourceRepository.getSource(link.sourceId) ?: return@mapNotNull null
                EditableSourceItem(
                    existingSourceId = src.id,
                    title = src.title.orEmpty(),
                    authorOrOrganisation = src.authorOrOrganisation.orEmpty(),
                    sourceType = src.sourceType,
                    sourceRelationship = link.sourceRelationship ?: SourceRelationship.DIRECT,
                    url = src.url.orEmpty(),
                    status = src.status,
                    geographicScope = src.geographicScope,
                    notes = src.notes.orEmpty(),
                )
            }

        @Suppress("LongParameterList")
        private fun mapLoadedState(
            base: PlantEditorUiState,
            plant: Plant,
            aliases: List<PlantAlias>,
            multiValues: List<PlantMultiValue>,
            numericFacts: Map<PlantNumericFactKind, PlantNumericFact>,
            temporalFacts: Map<PlantTemporalFactKind, PlantTemporalFact>,
            notes: Map<PlantNoteKind, PlantNote>,
            relationships: List<EditableRelationshipItem>,
            problemLinks: List<EditableProblemItem>,
            sources: List<EditableSourceItem>,
        ): PlantEditorUiState {
            val loadedCore =
                base.copy(
                    isLoading = false,
                    isBuiltInCopy = plant.dataOrigin == DataOrigin.BUILT_IN,
                    builtInSaveMode = BuiltInSaveMode.EDIT_IN_PLACE,
                    isEditingExisting = true,
                    plantId = plant.id,
                    canonicalName = plant.canonicalName,
                    scientificName = plant.scientificName.orEmpty(),
                    family = plant.family.orEmpty(),
                    aliasesText = aliases.joinToString(", ") { a -> a.alias },
                    description = plant.description.orEmpty(),
                    lightRequirement = plant.lightRequirement,
                    lifecycle = plant.lifecycle,
                    temperatureClass = plant.temperatureClass,
                    frostSensitivity = plant.frostSensitivity,
                    containerSuitable = plant.containerSuitable,
                    growthRate = plant.growthRate,
                    supportRequirement = plant.supportRequirement,
                    toxicity = plant.toxicity,
                    selectedToxicParts = multiValues.filterIsInstance<PlantMultiValue.Toxic>().map { t -> t.part }.toSet(),
                    selectedHabits = multiValues.filterIsInstance<PlantMultiValue.Habit>().map { h -> h.habit }.toSet(),
                    selectedPropagationMethods = multiValues.filterIsInstance<PlantMultiValue.Propagation>().map { p -> p.method }.toSet(),
                    selectedPreservationMethods =
                        multiValues.filterIsInstance<PlantMultiValue.Preservation>().map { p -> p.method }.toSet(),
                    safetyNotes = notes[PlantNoteKind.SAFETY_NOTES]?.text.orEmpty(),
                    careNotes = notes[PlantNoteKind.OTHER_MAINTENANCE]?.text.orEmpty(),
                    culinaryNotes = notes[PlantNoteKind.CULINARY_USES]?.text.orEmpty(),
                    relationships = relationships,
                    problemLinks = problemLinks,
                    sourceAttributions = sources,
                    hasUnsavedChanges = false,
                )
            return withLoadedMetricsAndPreserved(loadedCore, multiValues, numericFacts, temporalFacts, notes)
        }

        private fun withLoadedMetricsAndPreserved(
            state: PlantEditorUiState,
            multiValues: List<PlantMultiValue>,
            numericFacts: Map<PlantNumericFactKind, PlantNumericFact>,
            temporalFacts: Map<PlantTemporalFactKind, PlantTemporalFact>,
            notes: Map<PlantNoteKind, PlantNote>,
        ): PlantEditorUiState {
            val dtm = numericFacts[PlantNumericFactKind.DAYS_TO_MATURITY]
            val ph = numericFacts[PlantNumericFactKind.PREFERRED_PH]
            val minTemp = numericFacts[PlantNumericFactKind.MINIMUM_TEMPERATURE]
            val maxTemp = numericFacts[PlantNumericFactKind.MAXIMUM_TEMPERATURE]
            val sow = temporalFacts[PlantTemporalFactKind.SOWING_PERIOD]
            val harvest = temporalFacts[PlantTemporalFactKind.HARVEST_PERIOD]
            val updated =
                state.copy(
                    waterRequirement = multiValues.filterIsInstance<PlantMultiValue.WaterRequirementLevel>().firstOrNull()?.requirement,
                    selectedRotationGroupId = multiValues.filterIsInstance<PlantMultiValue.Rotation>().firstOrNull()?.rotationGroupId,
                    spacingCm = formatFactInput(numericFacts[PlantNumericFactKind.SPACING]),
                    matureHeightCm = formatFactInput(numericFacts[PlantNumericFactKind.MATURE_HEIGHT]),
                    daysToMaturityMin = formatIntFact(dtm?.minValue),
                    daysToMaturityMax = formatIntFact(dtm?.maxValue),
                    preferredPhMin = formatRawNumber(ph?.minValue),
                    preferredPhMax = formatRawNumber(ph?.maxValue),
                    temperatureMinC = formatRawNumber(minTemp?.minValue ?: minTemp?.typicalValue),
                    temperatureMaxC = formatRawNumber(maxTemp?.maxValue ?: maxTemp?.typicalValue),
                    sowingStartMonth = sow?.startMonth?.toString().orEmpty(),
                    sowingEndMonth = sow?.endMonth?.toString().orEmpty(),
                    harvestStartMonth = harvest?.startMonth?.toString().orEmpty(),
                    harvestEndMonth = harvest?.endMonth?.toString().orEmpty(),
                    preservedRoles = multiValues.filterIsInstance<PlantMultiValue.Role>().map { it.role },
                    preservedFoodProductionCategories =
                        multiValues.filterIsInstance<PlantMultiValue.FoodProduction>().map { it.category },
                    preservedTransplantingWindow =
                        buildPreservedTransplantWindow(temporalFacts[PlantTemporalFactKind.TRANSPLANTING_PERIOD]),
                    preservedNumericFacts = numericFacts,
                    preservedTemporalFacts = temporalFacts,
                    preservedMultiValues = multiValues,
                    preservedNotes = notes,
                )
            return withInitialMetricSnapshots(updated)
        }

        private fun buildPreservedTransplantWindow(transplant: PlantTemporalFact?): TemporalWindowDraft? =
            transplant?.let {
                TemporalWindowDraft(
                    startMonth = it.startMonth,
                    endMonth = it.endMonth,
                    startDay = it.startDay,
                    endDay = it.endDay,
                    season = it.season,
                    hemisphere = it.hemisphere,
                    geographicScope = it.geographicScope,
                    notes = it.notes,
                )
            }

        private fun withInitialMetricSnapshots(state: PlantEditorUiState): PlantEditorUiState =
            state.copy(
                initialSpacingText = state.spacingCm,
                initialMatureHeightText = state.matureHeightCm,
                initialDtmMinText = state.daysToMaturityMin,
                initialDtmMaxText = state.daysToMaturityMax,
                initialPhMinText = state.preferredPhMin,
                initialPhMaxText = state.preferredPhMax,
                initialTempMinText = state.temperatureMinC,
                initialTempMaxText = state.temperatureMaxC,
                initialSowStartText = state.sowingStartMonth,
                initialSowEndText = state.sowingEndMonth,
                initialHarvestStartText = state.harvestStartMonth,
                initialHarvestEndText = state.harvestEndMonth,
                initialPrimaryWaterRequirement = state.waterRequirement,
                initialPrimaryRotationGroupId = state.selectedRotationGroupId,
            )

        private fun formatFactInput(fact: PlantNumericFact?): String =
            formatRawNumber(fact?.typicalValue ?: fact?.maxValue ?: fact?.minValue)

        private fun formatIntFact(value: Double?): String = value?.toInt()?.toString().orEmpty()

        private fun formatRawNumber(value: Double?): String {
            val raw = value ?: return ""
            return if (raw % 1.0 == 0.0) raw.toInt().toString() else raw.toString()
        }

        fun updateTextFields(transform: (PlantEditorUiState) -> PlantEditorUiState) {
            _uiState.update { transform(it).copy(hasUnsavedChanges = true, errorMessage = null, errorMessageLocalized = null) }
        }

        fun setBuiltInSaveMode(mode: BuiltInSaveMode) {
            updateTextFields { it.copy(builtInSaveMode = mode) }
        }

        fun toggleLight(value: LightRequirement) {
            updateTextFields { it.copy(lightRequirement = if (it.lightRequirement == value) null else value) }
        }

        fun toggleLifecycle(value: PlantLifecycle) {
            updateTextFields { it.copy(lifecycle = if (it.lifecycle == value) null else value) }
        }

        fun toggleTemperature(value: TemperatureClass) {
            updateTextFields { it.copy(temperatureClass = if (it.temperatureClass == value) null else value) }
        }

        fun toggleFrost(value: FrostSensitivity) {
            updateTextFields { it.copy(frostSensitivity = if (it.frostSensitivity == value) null else value) }
        }

        fun toggleContainer(value: Boolean?) {
            updateTextFields { it.copy(containerSuitable = if (it.containerSuitable == value) null else value) }
        }

        fun toggleGrowthRate(value: GrowthRate) {
            updateTextFields { it.copy(growthRate = if (it.growthRate == value) null else value) }
        }

        fun toggleSupport(value: SupportRequirement) {
            updateTextFields { it.copy(supportRequirement = if (it.supportRequirement == value) null else value) }
        }

        fun toggleWater(value: WaterRequirement) {
            updateTextFields { it.copy(waterRequirement = if (it.waterRequirement == value) null else value) }
        }

        fun toggleToxicity(value: Toxicity) {
            updateTextFields { it.copy(toxicity = if (it.toxicity == value) null else value) }
        }

        fun toggleToxicPart(part: ToxicPart) {
            updateTextFields { state ->
                val next = if (part in state.selectedToxicParts) state.selectedToxicParts - part else state.selectedToxicParts + part
                state.copy(selectedToxicParts = next)
            }
        }

        fun toggleHabit(habit: GrowthHabit) {
            updateTextFields { state ->
                val next = if (habit in state.selectedHabits) state.selectedHabits - habit else state.selectedHabits + habit
                state.copy(selectedHabits = next)
            }
        }

        fun togglePropagationMethod(method: PropagationMethod) {
            updateTextFields { state ->
                val next =
                    if (method in state.selectedPropagationMethods) {
                        state.selectedPropagationMethods - method
                    } else {
                        state.selectedPropagationMethods + method
                    }
                state.copy(selectedPropagationMethods = next)
            }
        }

        fun togglePreservationMethod(method: PreservationMethod) {
            updateTextFields { state ->
                val next =
                    if (method in state.selectedPreservationMethods) {
                        state.selectedPreservationMethods - method
                    } else {
                        state.selectedPreservationMethods + method
                    }
                state.copy(selectedPreservationMethods = next)
            }
        }

        fun toggleRotationGroup(groupId: String) {
            updateTextFields { it.copy(selectedRotationGroupId = if (it.selectedRotationGroupId == groupId) null else groupId) }
        }

        fun addRelationship(
            target: Plant,
            type: PlantRelationshipType,
            reason: String,
            sourceId: String? = null,
        ) {
            updateTextFields { state ->
                val resolvedTitle =
                    sourceId?.let { id ->
                        state.availableSources.firstOrNull { it.id == id }?.let { src ->
                            src.title?.takeIf { it.isNotBlank() } ?: src.authorOrOrganisation?.takeIf { it.isNotBlank() } ?: src.id
                        }
                    }
                val item =
                    EditableRelationshipItem(
                        relatedPlantId = target.id,
                        relatedPlantName = target.canonicalName,
                        relationshipType = type,
                        reason = reason.trim(),
                        sourceId = sourceId,
                        sourceTitle = resolvedTitle,
                    )
                val filtered = state.relationships.filterNot { it.relatedPlantId == target.id && it.relationshipType == type }
                state.copy(relationships = filtered + item)
            }
        }

        fun removeRelationship(index: Int) {
            updateTextFields { state ->
                state.copy(relationships = state.relationships.filterIndexed { i, _ -> i != index })
            }
        }

        fun addProblemLink(
            title: String,
            category: ProblemCategory,
            relationshipType: PlantProblemRelationshipType,
            severity: ProblemSeverity,
            preventionNotes: String,
            sourceId: String? = null,
        ) {
            val cleaned = title.trim()
            if (cleaned.isEmpty()) return
            updateTextFields { state ->
                val resolvedTitle =
                    sourceId?.let { id ->
                        state.availableSources.firstOrNull { it.id == id }?.let { src ->
                            src.title?.takeIf { it.isNotBlank() } ?: src.authorOrOrganisation?.takeIf { it.isNotBlank() } ?: src.id
                        }
                    }
                val item =
                    EditableProblemItem(
                        title = cleaned,
                        category = category,
                        relationshipType = relationshipType,
                        severity = severity,
                        preventionNotes = preventionNotes.trim(),
                        sourceId = sourceId,
                        sourceTitle = resolvedTitle,
                    )
                state.copy(problemLinks = state.problemLinks + item)
            }
        }

        fun removeProblemLink(index: Int) {
            updateTextFields { state ->
                state.copy(problemLinks = state.problemLinks.filterIndexed { i, _ -> i != index })
            }
        }

        fun addSourceAttribution(
            title: String,
            authorOrOrganisation: String,
            sourceType: SourceType,
            sourceRelationship: SourceRelationship,
            url: String,
        ) {
            if (title.isBlank() && authorOrOrganisation.isBlank()) return
            updateTextFields { state ->
                val item =
                    EditableSourceItem(
                        title = title.trim(),
                        authorOrOrganisation = authorOrOrganisation.trim(),
                        sourceType = sourceType,
                        sourceRelationship = sourceRelationship,
                        url = url.trim(),
                    )
                state.copy(sourceAttributions = state.sourceAttributions + item)
            }
        }

        fun addExistingSourceAttribution(
            source: Source,
            sourceRelationship: SourceRelationship = SourceRelationship.DIRECT,
        ) {
            updateTextFields { state ->
                val item =
                    EditableSourceItem(
                        existingSourceId = source.id,
                        title = source.title.orEmpty(),
                        authorOrOrganisation = source.authorOrOrganisation.orEmpty(),
                        sourceType = source.sourceType,
                        sourceRelationship = sourceRelationship,
                        url = source.url.orEmpty(),
                        status = source.status,
                        geographicScope = source.geographicScope,
                        notes = source.notes.orEmpty(),
                    )
                val filtered = state.sourceAttributions.filterNot { it.existingSourceId == source.id }
                state.copy(sourceAttributions = filtered + item)
            }
        }

        fun updateSourceAttributionRelationship(
            index: Int,
            sourceRelationship: SourceRelationship,
        ) {
            updateTextFields { state ->
                state.copy(
                    sourceAttributions =
                        state.sourceAttributions.mapIndexed { i, item ->
                            if (i == index) item.copy(sourceRelationship = sourceRelationship) else item
                        },
                )
            }
        }

        fun createLibrarySource(
            input: NewSource,
            onCreated: (Source) -> Unit = {},
        ) {
            viewModelScope.launch {
                try {
                    val id = createSource(input)
                    val created = sourceRepository.getSource(id) ?: return@launch
                    onCreated(created)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to create source", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to create source.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to create source", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to create source.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to create source", e)
                    _uiState.update { it.copy(errorMessage = "Failed to create source.") }
                }
            }
        }

        fun removeSourceAttribution(index: Int) {
            updateTextFields { state ->
                state.copy(sourceAttributions = state.sourceAttributions.filterIndexed { i, _ -> i != index })
            }
        }

        fun save(onSaved: (Plant) -> Unit) {
            val state = _uiState.value
            if (state.isSaving || state.isDeleting || state.isLoading) return
            val draft =
                when (val built = PlantEditorDraftMapper.buildDraft(state)) {
                    is DraftBuildResult.Valid -> built.draft
                    is DraftBuildResult.Invalid -> {
                        _uiState.update {
                            it.copy(
                                errorMessage = built.errorMessage,
                                errorMessageLocalized = built.localizedError,
                            )
                        }
                        return
                    }
                }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageLocalized = null) }
                saveCustomPlant(draft).fold(
                    onSuccess = { saved ->
                        _uiState.update { it.copy(isSaving = false, hasUnsavedChanges = false) }
                        onSaved(saved)
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Failed to save custom plant", error)
                        val safeMessage =
                            if (error is DomainError || error is IllegalArgumentException) {
                                error.message ?: "Failed to save plant."
                            } else {
                                "Failed to save plant."
                            }
                        val localized =
                            if (error is DomainError || error is IllegalArgumentException) {
                                null
                            } else {
                                PlantEditorErrorSpec(R.string.plant_editor_error_save_failed)
                            }
                        _uiState.update {
                            it.copy(isSaving = false, errorMessage = safeMessage, errorMessageLocalized = localized)
                        }
                    },
                )
            }
        }

        fun delete(onDeleted: () -> Unit) {
            val state = _uiState.value
            val targetId = state.plantId ?: return
            if (state.isSaving || state.isDeleting || state.isLoading) return
            viewModelScope.launch {
                _uiState.update { it.copy(isDeleting = true, errorMessage = null, errorMessageLocalized = null) }
                deletePlant(targetId).fold(
                    onSuccess = {
                        _uiState.update { it.copy(isDeleting = false, hasUnsavedChanges = false) }
                        onDeleted()
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Failed to delete plant $targetId", error)
                        val safeMessage =
                            if (error is DomainError || error is IllegalArgumentException) {
                                error.message ?: "Failed to delete plant."
                            } else {
                                "Failed to delete plant."
                            }
                        val localized =
                            if (error is DomainError || error is IllegalArgumentException) {
                                null
                            } else {
                                PlantEditorErrorSpec(R.string.plant_editor_error_delete_failed)
                            }
                        _uiState.update {
                            it.copy(isDeleting = false, errorMessage = safeMessage, errorMessageLocalized = localized)
                        }
                    },
                )
            }
        }

        private companion object {
            const val TAG = "PlantEditorVM"
        }
    }
