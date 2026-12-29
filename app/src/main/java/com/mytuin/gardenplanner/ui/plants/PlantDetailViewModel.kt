package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.catalog.CatalogPlantProblems
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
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
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.plant.CultivarTraitResolver
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.DeleteCultivar
import com.mytuin.gardenplanner.domain.usecases.plant.DeletePlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObserveCultivarsForPlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlantDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val saveCustomCultivar: SaveCustomCultivar,
        private val deletePlantUseCase: DeletePlant,
        private val deleteCultivarUseCase: DeleteCultivar,
        private val rotationGroupRepository: RotationGroupRepository,
        private val sourceRepository: SourceRepository,
        private val problemRepository: ProblemRepository,
        private val observeCultivarsForPlant: ObserveCultivarsForPlant,
        private val observeActiveGarden: ObserveActiveGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val plantId: String =
            checkNotNull(savedStateHandle[Routes.PLANT_DETAIL_ARG_PLANT_ID]) {
                "PlantDetailViewModel requires plantId nav argument"
            }
        private val initialCultivarId: String? =
            savedStateHandle.get<String>(Routes.PLANT_DETAIL_ARG_CULTIVAR_ID)?.takeIf { it.isNotBlank() }

        private val _uiState = MutableStateFlow(PlantDetailUiState(initialCultivarId = initialCultivarId))
        val uiState: StateFlow<PlantDetailUiState> = _uiState.asStateFlow()

        private val selectedCultivarBySpace = java.util.concurrent.ConcurrentHashMap<String, String>()
        private val spaceEvalJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
        private var observeDetailsJob: kotlinx.coroutines.Job? = null

        init {
            observeDisplayPreferences()
            observePlantDetails()
        }

        fun retry() {
            _uiState.update { it.copy(isLoading = true, loadError = false) }
            observePlantDetails()
        }

        private fun observeDisplayPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .map { it.unitSystem }
                    .distinctUntilChanged()
                    .collect { unitSystem ->
                        _uiState.update { it.copy(unitSystem = unitSystem) }
                    }
            }
        }

        private data class PlantKnowledgeBundle(
            val plant: Plant?,
            val aliases: List<PlantAlias>,
            val cultivars: List<Cultivar>,
            val numericFacts: List<PlantNumericFact>,
            val temporalFacts: List<PlantTemporalFact>,
        )

        private data class PlantAssociationsBundle(
            val multiValues: List<PlantMultiValue>,
            val relationships: List<PlantRelationship>,
            val problemRelationships: List<PlantProblemRelationship>,
            val sources: List<PlantSource>,
        )

        private data class PlantExtrasBundle(
            val notes: List<PlantNote>,
            val cultivarOverrides: List<CultivarTraitOverride>,
        )

        private data class GardenInstancesBundle(
            val garden: Garden?,
            val instances: List<PlantInstance>,
            val spaces: List<GrowingSpace>,
            val problems: List<Problem>,
            val evaluationTrigger: Long = 0L,
        )

        private fun observePlantDetails() {
            observeDetailsJob?.cancel()
            observeDetailsJob =
                viewModelScope.launch {
                    val plantFlow = plantRepository.observePlants().map { list -> list.firstOrNull { it.id == plantId } }
                val knowledgeFlow =
                    combine(
                        plantFlow,
                        plantRepository.observeAliasesForPlant(plantId),
                        observeCultivarsForPlant(plantId).map { list -> list.filter { it.isCatalogVisible() } },
                        plantRepository.observeNumericFactsForPlant(plantId),
                        plantRepository.observeTemporalFactsForPlant(plantId),
                    ) { plant, aliases, cultivars, numericFacts, temporalFacts ->
                        PlantKnowledgeBundle(plant, aliases, cultivars, numericFacts, temporalFacts)
                    }
                val associationsFlow =
                    combine(
                        plantRepository.observeAllMultiValuesForPlant(plantId),
                        plantRepository.observeRelationshipsForPlant(plantId),
                        plantRepository.observeProblemRelationshipsForPlant(plantId),
                        plantRepository.observeSourcesForPlant(plantId),
                    ) { multiValues, relationships, problemRels, sources ->
                        PlantAssociationsBundle(multiValues, relationships, problemRels, sources)
                    }
                val extrasFlow =
                    combine(
                        plantRepository.observeNotesForPlant(plantId),
                        writeRepository.observeCultivarOverridesForPlant(plantId),
                    ) { notes, overrides ->
                        PlantExtrasBundle(notes = notes, cultivarOverrides = overrides)
                    }
                val gardenFlow =
                    observeActiveGarden().flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(GardenInstancesBundle(null, emptyList(), emptyList(), emptyList()))
                        } else {
                            combine(
                                observePlantInstancesInGarden(garden.id),
                                observeGrowingSpacesInGarden(garden.id),
                                problemRepository.observeProblemsInGarden(garden.id),
                                evaluateSpaceRecommendations.observeSpaceEvaluationTriggers(garden.id),
                            ) { instances, spaces, problems, trigger ->
                                GardenInstancesBundle(garden, instances, spaces, problems, trigger)
                            }
                        }
                    }

                combine(knowledgeFlow, associationsFlow, gardenFlow, extrasFlow) { knowledge, assoc, gardenData, extras ->
                    CombinedSnapshot(knowledge, assoc, gardenData, extras)
                }.catch { e ->
                    Log.w(TAG, "Failed to load plant $plantId", e)
                    _uiState.update { it.copy(isLoading = false, loadError = true) }
                }.collect { snapshot ->
                    applySnapshot(snapshot.knowledge, snapshot.assoc, snapshot.gardenData, snapshot.extras)
                }
            }
        }

        private data class CombinedSnapshot(
            val knowledge: PlantKnowledgeBundle,
            val assoc: PlantAssociationsBundle,
            val gardenData: GardenInstancesBundle,
            val extras: PlantExtrasBundle,
        )

        private suspend fun applySnapshot(
            knowledge: PlantKnowledgeBundle,
            assoc: PlantAssociationsBundle,
            gardenData: GardenInstancesBundle,
            extras: PlantExtrasBundle,
        ) {
            val plant = knowledge.plant
            if (plant == null || plant.status == RecordStatus.ARCHIVED) {
                _uiState.update { it.copy(isLoading = false, loadError = true) }
                return
            }
            try {
                val overridesById = extras.cultivarOverrides.associateBy { it.cultivarId }
                val resolvedCultivars = resolveCultivars(plant, knowledge, assoc, overridesById)
                val rotationNames =
                    assoc.multiValues
                        .filterIsInstance<PlantMultiValue.Rotation>()
                        .mapNotNull { rotationGroupRepository.getGroup(it.rotationGroupId)?.name }
                val updated =
                    buildLoadedUiState(
                        plant = plant,
                        knowledge = knowledge,
                        assoc = assoc,
                        gardenData = gardenData,
                        extras = extras,
                        overridesById = overridesById,
                        resolvedCultivars = resolvedCultivars,
                        rotationNames = rotationNames,
                    )
                _uiState.update {
                    updated.copy(
                        unitSystem = it.unitSystem,
                        initialCultivarId = it.initialCultivarId,
                    )
                }
            } catch (e: DomainError) {
                Log.w(TAG, "Failed to resolve plant associations for $plantId", e)
                _uiState.update { it.copy(isLoading = false, loadError = true) }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to resolve plant associations for $plantId", e)
                _uiState.update { it.copy(isLoading = false, loadError = true) }
            }
        }

        private fun resolveCultivars(
            plant: Plant,
            knowledge: PlantKnowledgeBundle,
            assoc: PlantAssociationsBundle,
            overridesById: Map<String, CultivarTraitOverride>,
        ) = knowledge.cultivars.map { cultivar ->
            CultivarTraitResolver.resolve(
                cultivar = cultivar,
                parentPlant = plant,
                override = overridesById[cultivar.id],
                numericFacts = knowledge.numericFacts,
                multiValues = assoc.multiValues,
            )
        }

        @Suppress("LongParameterList")
        private suspend fun buildLoadedUiState(
            plant: Plant,
            knowledge: PlantKnowledgeBundle,
            assoc: PlantAssociationsBundle,
            gardenData: GardenInstancesBundle,
            extras: PlantExtrasBundle,
            overridesById: Map<String, CultivarTraitOverride>,
            resolvedCultivars: List<com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits>,
            rotationNames: List<String>,
        ): PlantDetailUiState =
            PlantDetailUiState(
                isLoading = false,
                loadError = false,
                plant = plant,
                aliases = knowledge.aliases,
                cultivars = knowledge.cultivars,
                cultivarDetails = resolvedCultivars,
                cultivarOverridesById = overridesById,
                numericFacts = knowledge.numericFacts,
                temporalFacts = knowledge.temporalFacts,
                multiValues = assoc.multiValues,
                notes = extras.notes,
                relationships = resolveRelatedPlants(assoc.relationships),
                rotationGroupNames = rotationNames,
                sources = resolveSources(assoc.sources),
                seasonalGuidance = buildSeasonalGuidance(gardenData.garden, knowledge.temporalFacts),
                spaceSuitabilities =
                    buildSpaceSuitabilities(
                        garden = gardenData.garden,
                        visibleCultivarIds = knowledge.cultivars.map { it.id }.toSet(),
                    ),
                activeGardenId = gardenData.garden?.id,
                commonProblems =
                    buildCommonProblems(
                        problemRels = assoc.problemRelationships,
                        gardenProblems = gardenData.problems,
                        plantInstances = gardenData.instances,
                        spaces = gardenData.spaces,
                    ),
                userInstances = buildUserInstances(gardenData.instances, gardenData.spaces),
            )

        fun saveCultivar(
            draft: CultivarDraft,
            onSaved: (Cultivar) -> Unit = {},
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSavingCultivar = true, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                saveCustomCultivar(draft.copy(plantId = plantId)).fold(
                    onSuccess = { saved ->
                        _uiState.update { it.copy(isSavingCultivar = false, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                        onSaved(saved)
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Failed to save cultivar", error)
                        val safeMessage = safeUserErrorMessage(error)
                        _uiState.update {
                            it.copy(
                                isSavingCultivar = false,
                                cultivarSaveError = safeMessage,
                                cultivarSaveErrorRes = if (safeMessage == null) R.string.plant_detail_error_save_cultivar else null,
                            )
                        }
                    },
                )
            }
        }

        fun clearCultivarSaveError() {
            _uiState.update { it.copy(cultivarSaveError = null, cultivarSaveErrorRes = null) }
        }

        fun deletePlant(onDeleted: () -> Unit) {
            runDeleteAction(
                logMessage = "Failed to delete plant $plantId",
                fallbackErrorRes = R.string.plant_delete_error,
                onDeleted = onDeleted,
            ) {
                deletePlantUseCase(plantId)
            }
        }

        fun deleteCultivar(
            cultivarId: String,
            onDeleted: () -> Unit = {},
        ) {
            runDeleteAction(
                logMessage = "Failed to delete cultivar $cultivarId",
                fallbackErrorRes = R.string.cultivar_delete_error,
                onDeleted = onDeleted,
            ) {
                deleteCultivarUseCase(cultivarId)
            }
        }

        private fun runDeleteAction(
            logMessage: String,
            fallbackErrorRes: Int,
            onDeleted: () -> Unit,
            action: suspend () -> Result<Unit>,
        ) {
            if (_uiState.value.isDeleting) return
            viewModelScope.launch {
                _uiState.update { it.copy(isDeleting = true, deleteError = null, deleteErrorRes = null) }
                action().fold(
                    onSuccess = {
                        _uiState.update { it.copy(isDeleting = false, deleteError = null, deleteErrorRes = null) }
                        onDeleted()
                    },
                    onFailure = { error ->
                        Log.w(TAG, logMessage, error)
                        val safeMessage = safeUserErrorMessage(error)
                        _uiState.update {
                            it.copy(
                                isDeleting = false,
                                deleteError = safeMessage,
                                deleteErrorRes = if (safeMessage == null) fallbackErrorRes else null,
                            )
                        }
                    },
                )
            }
        }

        fun clearDeleteError() {
            _uiState.update { it.copy(deleteError = null, deleteErrorRes = null) }
        }

        fun selectCultivarForSpace(
            spaceId: String,
            cultivarId: String,
        ) {
            selectedCultivarBySpace[spaceId] = cultivarId
            val gardenId = _uiState.value.activeGardenId ?: return
            spaceEvalJobs[spaceId]?.cancel()
            spaceEvalJobs[spaceId] =
                viewModelScope.launch {
                    val updated =
                        evaluateSpaceRecommendations.evaluatePlantCultivarInSpace(
                            gardenId = gardenId,
                            growingSpaceId = spaceId,
                            plantId = plantId,
                            cultivarId = cultivarId,
                        ) ?: return@launch
                    if (selectedCultivarBySpace[spaceId] != cultivarId) return@launch
                    _uiState.update { state ->
                        state.copy(
                            spaceSuitabilities =
                                state.spaceSuitabilities.map { spot ->
                                    if (spot.spaceId == spaceId) {
                                        spot.copy(
                                            status = updated.status,
                                            summaryLine = updated.summaryLine,
                                            evaluation = updated,
                                        )
                                    } else {
                                        spot
                                    }
                                },
                        )
                    }
                }
        }

        private suspend fun buildSpaceSuitabilities(
            garden: Garden?,
            visibleCultivarIds: Set<String>,
        ): List<SpaceSuitabilityUi> {
            val activeGarden = garden ?: return emptyList()
            selectedCultivarBySpace.entries.removeAll { it.value !in visibleCultivarIds }
            return evaluateSpaceRecommendations
                .evaluatePlantAcrossSpaces(gardenId = activeGarden.id, plantId = plantId)
                .map { item ->
                    val chosenCultivarId = selectedCultivarBySpace[item.space.id]
                    val resolvedEvaluation =
                        if (chosenCultivarId != null) {
                            evaluateSpaceRecommendations.evaluatePlantCultivarInSpace(
                                gardenId = activeGarden.id,
                                growingSpaceId = item.space.id,
                                plantId = plantId,
                                cultivarId = chosenCultivarId,
                            ) ?: item.evaluation
                        } else {
                            item.evaluation
                        }
                    SpaceSuitabilityUi(
                        spaceId = item.space.id,
                        spaceName = item.space.name,
                        spaceTypeLabel = item.space.spaceType.id,
                        status = resolvedEvaluation.status,
                        summaryLine = resolvedEvaluation.summaryLine,
                        spaceType = item.space.spaceType,
                        evaluation = resolvedEvaluation,
                    )
                }
        }

        private suspend fun buildCommonProblems(
            problemRels: List<PlantProblemRelationship>,
            gardenProblems: List<Problem>,
            plantInstances: List<PlantInstance>,
            spaces: List<GrowingSpace>,
        ): List<PlantCommonProblemUi> {
            val spacesById = spaces.associateBy { it.id }
            val matchingInstanceIds =
                plantInstances
                    .filter { it.plantId == plantId && it.status == RecordStatus.ACTIVE }
                    .map { it.id }
                    .toSet()
            val relUi = resolveProblemRelationships(problemRels, spacesById, matchingInstanceIds)
            val instanceProblems =
                gardenProblems
                    .filter { it.plantInstanceId != null && it.plantInstanceId in matchingInstanceIds }
                    .map { prob -> toGardenProblemUi(prob, spacesById) }
            val catalogUi = buildCatalogProblemUi()

            return mergeCommonProblems(instanceProblems, relUi, catalogUi)
        }

        private suspend fun resolveProblemRelationships(
            problemRels: List<PlantProblemRelationship>,
            spacesById: Map<String, GrowingSpace>,
            matchingInstanceIds: Set<String>,
        ): List<PlantCommonProblemUi> =
            problemRels.mapNotNull { rel ->
                val problem = problemRepository.getProblem(rel.problemId) ?: return@mapNotNull null
                val resolvedSeverity = rel.severity ?: problem.severity ?: ProblemSeverity.MODERATE
                val inActiveGardenSpace = problem.growingSpaceId != null && problem.growingSpaceId in spacesById
                val onThisPlant = problem.plantInstanceId != null && problem.plantInstanceId in matchingInstanceIds
                val isReportedHere = inActiveGardenSpace || onThisPlant
                PlantCommonProblemUi(
                    id = "rel_${rel.problemId}_${rel.relationshipType.id}",
                    title = problem.name,
                    categoryLabel = problem.problemType.id,
                    relationshipType = rel.relationshipType,
                    severityLabel = resolvedSeverity.id,
                    description = problem.description ?: rel.reason.orEmpty(),
                    prevention = rel.notes ?: problem.notes,
                    isReportedInGarden = isReportedHere,
                    spaceName = if (inActiveGardenSpace) spacesById[problem.growingSpaceId]?.name else null,
                    category = problem.problemType,
                    severity = resolvedSeverity,
                )
            }

        private fun toGardenProblemUi(
            prob: Problem,
            spacesById: Map<String, GrowingSpace>,
        ): PlantCommonProblemUi {
            val resolvedSeverity = prob.severity ?: ProblemSeverity.MODERATE
            return PlantCommonProblemUi(
                id = "garden_${prob.id}",
                title = prob.name,
                categoryLabel = prob.problemType.id,
                relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                severityLabel = resolvedSeverity.id,
                description = prob.description ?: prob.notes.orEmpty(),
                prevention = prob.notes,
                isReportedInGarden = true,
                spaceName = prob.growingSpaceId?.let { spacesById[it]?.name },
                category = prob.problemType,
                severity = resolvedSeverity,
            )
        }

        private fun buildCatalogProblemUi(): List<PlantCommonProblemUi> =
            CatalogPlantProblems.forPlant(plantId).mapIndexed { index, entry ->
                PlantCommonProblemUi(
                    id = "catalog_${plantId}_$index",
                    title = entry.problemName,
                    categoryLabel = entry.category.id,
                    relationshipType = entry.relationshipType,
                    severityLabel = entry.severity.id,
                    description = entry.symptoms,
                    prevention = entry.prevention,
                    isReportedInGarden = false,
                    spaceName = null,
                    category = entry.category,
                    severity = entry.severity,
                )
            }

        private fun mergeCommonProblems(
            instanceProblems: List<PlantCommonProblemUi>,
            relUi: List<PlantCommonProblemUi>,
            catalogUi: List<PlantCommonProblemUi>,
        ): List<PlantCommonProblemUi> {
            val combined = mutableListOf<PlantCommonProblemUi>()
            val indexByTitle = mutableMapOf<String, Int>()
            (instanceProblems + relUi + catalogUi).forEach { entry ->
                val normalized = entry.title.trim().lowercase()
                val existingIndex = indexByTitle[normalized]
                if (existingIndex == null) {
                    indexByTitle[normalized] = combined.size
                    combined.add(entry)
                } else {
                    val existing = combined[existingIndex]
                    combined[existingIndex] =
                        existing.copy(
                            description = existing.description.ifBlank { entry.description },
                            prevention = existing.prevention?.takeIf { it.isNotBlank() } ?: entry.prevention,
                            isReportedInGarden = existing.isReportedInGarden || entry.isReportedInGarden,
                            spaceName = existing.spaceName ?: entry.spaceName,
                        )
                }
            }
            return combined
        }

        private fun seasonDisplayFallback(season: Season): String =
            when (season) {
                Season.SPRING -> "Spring"
                Season.SUMMER -> "Summer"
                Season.AUTUMN -> "Autumn"
                Season.WINTER -> "Winter"
                Season.YEAR_ROUND -> "Year-round"
                Season.UNKNOWN -> "Unknown"
            }

        private suspend fun resolveRelatedPlants(relationships: List<PlantRelationship>): List<RelatedPlantUi> =
            relationships.map { rel ->
                val target = plantRepository.getPlant(rel.relatedPlantId)
                RelatedPlantUi(
                    relatedPlantId = rel.relatedPlantId,
                    relatedPlantName = target?.canonicalName ?: rel.relatedPlantId,
                    relationshipType = rel.relationshipType.id,
                    reason = rel.reason,
                    type = rel.relationshipType,
                    isNavigable = target != null && target.status == RecordStatus.ACTIVE,
                )
            }

        private suspend fun resolveSources(sources: List<PlantSource>): List<PlantSourceUi> =
            sources.mapNotNull { link ->
                val source = sourceRepository.getSource(link.sourceId) ?: return@mapNotNull null
                PlantSourceUi(
                    id = source.id,
                    title = source.title ?: source.authorOrOrganisation ?: source.id,
                    authorOrOrg = source.authorOrOrganisation,
                    sourceType = source.sourceType.id,
                    relationship = link.sourceRelationship?.id,
                    url = source.url,
                    typeEnum = source.sourceType,
                    relationshipEnum = link.sourceRelationship,
                    status = source.status,
                    publicationDate = source.publicationDate,
                    geographicScope = source.geographicScope,
                    notes = source.notes,
                    linkNotes = link.notes,
                )
            }

        private fun buildSeasonalGuidance(
            activeGarden: Garden?,
            temporalFacts: List<PlantTemporalFact>,
        ): SeasonalGuidanceUi? {
            if (activeGarden == null && temporalFacts.isEmpty()) return null
            val hemisphere = activeGarden?.hemisphere ?: Hemisphere.SOUTHERN
            val month = SeasonResolver.currentMonth(clock.nowMillis(), activeGarden.resolvedZoneId())
            val season = SeasonResolver.resolveSeason(month, hemisphere)
            val seasonLabel = "${SeasonResolver.monthName(month)} · ${seasonDisplayFallback(season)}"

            val buckets = SeasonalWindowBuckets()
            temporalFacts.forEach { fact ->
                collectSeasonalWindow(fact = fact, hemisphere = hemisphere, month = month, buckets = buckets)
            }
            if (buckets.isEmpty() && activeGarden == null) {
                return null
            }
            return SeasonalGuidanceUi(
                currentSeasonLabel = seasonLabel,
                activeWindowLabels = buckets.active.map { "${it.factKind.id}: ${it.monthRangeLabel}" },
                upcomingWindowLabels = buckets.upcoming.map { "${it.factKind.id}: ${it.monthRangeLabel}" },
                hemisphereNote = buckets.hemisphereNote,
                currentMonth = month,
                currentSeason = season,
                activeWindows = buckets.active,
                upcomingWindows = buckets.upcoming,
                adaptationSourceHemisphere = buckets.adaptationSourceHemisphere,
                adaptationTargetHemisphere = buckets.adaptationTargetHemisphere,
                adaptedWindowStartMonth = buckets.adaptedStartMonth,
                adaptedWindowEndMonth = buckets.adaptedEndMonth,
            )
        }

        private fun collectSeasonalWindow(
            fact: PlantTemporalFact,
            hemisphere: Hemisphere,
            month: Int,
            buckets: SeasonalWindowBuckets,
        ) {
            val adapted = SeasonResolver.adaptWindow(fact, hemisphere)
            if (buckets.hemisphereNote == null && adapted.adaptationSummary != null) {
                buckets.hemisphereNote = adapted.adaptationSummary
                buckets.adaptationSourceHemisphere = adapted.sourceHemisphere
                buckets.adaptationTargetHemisphere = adapted.targetHemisphere
                buckets.adaptedStartMonth = adapted.startMonth ?: 0
                buckets.adaptedEndMonth = adapted.endMonth ?: 0
            }
            val start = adapted.startMonth ?: return
            val end = adapted.endMonth ?: return
            val window =
                SeasonalWindowUi(
                    factKind = fact.factKind,
                    monthRangeLabel = SeasonResolver.monthRangeLabel(start, end),
                    startMonth = start,
                    endMonth = end,
                )
            if (SeasonResolver.isMonthInWindow(month, start, end)) {
                buckets.active.add(window)
            } else if (SeasonResolver.monthDistanceToWindow(month, start, end) in 1..UPCOMING_MONTH_RANGE) {
                buckets.upcoming.add(window)
            }
        }

        private class SeasonalWindowBuckets(
            val active: MutableList<SeasonalWindowUi> = mutableListOf(),
            val upcoming: MutableList<SeasonalWindowUi> = mutableListOf(),
            var hemisphereNote: String? = null,
            var adaptationSourceHemisphere: Hemisphere? = null,
            var adaptationTargetHemisphere: Hemisphere? = null,
            var adaptedStartMonth: Int = 0,
            var adaptedEndMonth: Int = 0,
        ) {
            fun isEmpty(): Boolean = active.isEmpty() && upcoming.isEmpty() && hemisphereNote == null
        }

        private fun buildUserInstances(
            instances: List<PlantInstance>,
            spaces: List<GrowingSpace>,
        ): List<UserPlantInstanceItem> {
            val spacesById = spaces.associateBy { it.id }
            return instances
                .filter { it.plantId == plantId && it.status == RecordStatus.ACTIVE }
                .map { instance ->
                    UserPlantInstanceItem(instance, instance.growingSpaceId?.let { spacesById[it]?.name })
                }
        }

        private companion object {
            const val TAG = "PlantDetailVM"
            const val UPCOMING_MONTH_RANGE = 2
        }
    }
