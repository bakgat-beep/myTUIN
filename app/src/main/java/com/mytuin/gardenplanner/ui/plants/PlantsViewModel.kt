package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlantsViewModel
    @Inject
    constructor(
        private val observePlants: ObservePlants,
        private val observeActiveGarden: ObserveActiveGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val plantRepository: PlantRepository,
        private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        private val rotationGroupRepository: RotationGroupRepository,
        private val evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        private val saveCustomCultivar: SaveCustomCultivar,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(restoreInitialState(savedStateHandle))
        val uiState: StateFlow<PlantsUiState> = _uiState.asStateFlow()

        private val catalogCache = AtomicReference(CatalogCache())
        private val suitableCache = AtomicReference<SuitableCache?>(null)
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default
        private val rotationGroupsLoaded = AtomicBoolean(false)
        private val cultivarSaveGeneration = AtomicLong(0L)
        private var catalogJob: kotlinx.coroutines.Job? = null
        private var myPlantsJob: kotlinx.coroutines.Job? = null
        private var rotationGroupsJob: kotlinx.coroutines.Job? = null
        private var suitableJob: kotlinx.coroutines.Job? = null
        private var displayPreferencesJob: kotlinx.coroutines.Job? = null

        init {
            loadData()
        }

        fun retry() {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    hasError = false,
                    myPlantsError = false,
                    rotationGroupsError = false,
                    suitabilityError = false,
                )
            }
            loadData()
        }

        private fun loadData() {
            observeCatalogPlants()
            observeMyGardenPlants()
            observeRotationGroups()
            observeSuitablePlants()
            observeDisplayPreferences()
        }

        private fun observeDisplayPreferences() {
            displayPreferencesJob?.cancel()
            displayPreferencesJob =
                viewModelScope.launch {
                    displayPreferencesRepository
                        .preferences
                        .catch { e -> Log.w(TAG, "Failed to observe display preferences", e) }
                        .collect { prefs ->
                            _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                        }
                }
        }

        private fun observeCatalogPlants() {
            catalogJob?.cancel()
            catalogJob =
                viewModelScope.launch {
                combine(
                    observePlants(),
                    plantRepository.observeAllAliases(),
                    plantRepository.observeAllCultivars(),
                    plantRepository.observeAllMultiValues(),
                    plantKnowledgeWriteRepository.observeAllCultivarOverrides(),
                ) { rawPlants, aliases, cultivars, multiValues, overrides ->
                    val plants = rawPlants.filter { it.isCatalogVisible() }
                    val visibleCultivars = cultivars.filter { it.isCatalogVisible() }
                    CatalogSnapshot(
                        rawPlantsById = rawPlants.associateBy { it.id },
                        plants = plants,
                        aliasesByPlantId = aliases.groupBy(keySelector = { it.plantId }, valueTransform = { it.alias }),
                        cultivars = visibleCultivars,
                        cultivarOverridesById = overrides.associateBy { it.cultivarId },
                        rotationIdsByPlantId =
                            multiValues
                                .filterIsInstance<PlantMultiValue.Rotation>()
                                .groupBy(keySelector = { it.plantId }, valueTransform = { it.rotationGroupId })
                                .mapValues { (_, list) -> list.toSet() },
                        rolesByPlantId =
                            multiValues
                                .filterIsInstance<PlantMultiValue.Role>()
                                .groupBy(keySelector = { it.plantId }, valueTransform = { it.role })
                                .mapValues { (_, list) -> list.toSet() },
                    )
                }.flowOn(computeDispatcher).catch { e ->
                    Log.w(TAG, "Failed to observe catalog plants", e)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }.collect { snapshot ->
                    catalogCache.set(
                        CatalogCache(
                            rawPlantsById = snapshot.rawPlantsById,
                            aliasesByPlantId = snapshot.aliasesByPlantId,
                            cultivarsByPlantId = snapshot.cultivars.groupBy(keySelector = { it.plantId }, valueTransform = { it.name }),
                            allCultivars = snapshot.cultivars,
                            cultivarOverridesById = snapshot.cultivarOverridesById,
                            rotationGroupIdsByPlantId = snapshot.rotationIdsByPlantId,
                            rolesByPlantId = snapshot.rolesByPlantId,
                        ),
                    )
                    val families =
                        snapshot.plants
                            .mapNotNull { it.family?.trim()?.takeIf { f -> f.isNotEmpty() } }
                            .distinctBy { it.lowercase(Locale.ROOT) }
                            .sortedBy { it.lowercase(Locale.ROOT) }
                    _uiState.update { state ->
                        val activeFamily = state.filters.family
                        val prunedFilters =
                            if (activeFamily != null && snapshot.plants.isNotEmpty() &&
                                families.none { it.equals(activeFamily, ignoreCase = true) }
                            ) {
                                state.filters.copy(family = null).also(::persistFilters)
                            } else {
                                state.filters
                            }
                        recomputeCatalogState(
                            state.copy(
                                isLoading = false,
                                hasError = false,
                                allPlants = snapshot.plants,
                                availableFamilies = families,
                                filters = prunedFilters,
                            ),
                        )
                    }
                }
            }
        }

        private fun observeRotationGroups() {
            rotationGroupsJob?.cancel()
            rotationGroupsJob =
                viewModelScope.launch {
                    observeActiveGarden()
                        .flatMapLatest { garden ->
                            if (garden == null) {
                                rotationGroupRepository.observeSystemGroups()
                            } else {
                                rotationGroupRepository.observeAvailableGroupsForGarden(garden.id)
                            }
                        }.catch { e ->
                            Log.w(TAG, "Failed to observe rotation groups", e)
                            _uiState.update { it.copy(rotationGroupsError = true) }
                        }.collect { groups ->
                            val sorted = groups.sortedBy { g -> g.name.lowercase(Locale.ROOT) }
                            rotationGroupsLoaded.set(true)
                            _uiState.update { state ->
                                val selectedGroup = state.filters.rotationGroupId
                                val prunedFilters =
                                    if (selectedGroup != null && sorted.none { it.id == selectedGroup }) {
                                        state.filters.copy(rotationGroupId = null).also(::persistFilters)
                                    } else {
                                        state.filters
                                    }
                                recomputeCatalogState(
                                    state.copy(
                                        rotationGroupsError = false,
                                        availableRotationGroups = sorted,
                                        filters = prunedFilters,
                                    ),
                                )
                            }
                        }
                }
        }

        private fun observeMyGardenPlants() {
            myPlantsJob?.cancel()
            myPlantsJob =
                viewModelScope.launch {
                observeActiveGarden()
                    .flatMapLatest { primaryGarden ->
                        if (primaryGarden == null) {
                            flowOf(emptyList())
                        } else {
                            combine(
                                observePlantInstancesInGarden(primaryGarden.id),
                                observeGrowingSpacesInGarden(primaryGarden.id),
                                observePlants(),
                                plantRepository.observeAllCultivars(),
                            ) { instances, spaces, plants, cultivars ->
                                val spaceMap = spaces.associateBy { it.id }
                                val plantMap = plants.associateBy { it.id }
                                val cultivarMap = cultivars.associateBy { it.id }
                                instances
                                    .filter { it.status == RecordStatus.ACTIVE }
                                    .map { instance ->
                                        val plant = plantMap[instance.plantId]
                                        val cultivar = instance.cultivarId?.let { cultivarMap[it] }
                                        UserPlantSummaryItem(
                                            instance = instance,
                                            plantName = instance.name ?: plant?.canonicalName.orEmpty(),
                                            cultivarName = cultivar?.name,
                                            spaceName = instance.growingSpaceId?.let { spaceMap[it]?.name },
                                            canonicalPlantName = plant?.canonicalName,
                                            parentPlantFamily = plant?.family,
                                            parentPlantIconKey = plant?.iconKey,
                                            cultivarIconKey = cultivar?.iconKey,
                                        )
                                    }
                            }
                        }
                    }.flowOn(computeDispatcher).catch { e ->
                        Log.w(TAG, "Failed to observe garden plant instances", e)
                        _uiState.update { it.copy(isLoading = false, myPlantsError = true) }
                    }.collect { myPlants ->
                        _uiState.update { state ->
                            val updated =
                                state.copy(
                                    myPlantsError = false,
                                    myPlants = myPlants,
                                    filteredMyPlants = filterMyPlants(myPlants, state.myPlantsQuery, state.selectedMyPlantsFilter),
                                )
                            recomputeCatalogState(updated)
                        }
                    }
            }
        }

        fun onSelectTab(tab: PlantsTab) {
            savedStateHandle[KEY_SELECTED_TAB] = tab.name
            _uiState.update { it.copy(selectedTab = tab) }
        }

        fun onSearchQueryChange(query: String) {
            savedStateHandle[KEY_SEARCH_QUERY] = query
            _uiState.update { state -> recomputeCatalogState(state.copy(searchQuery = query)) }
        }

        fun onCategorySelected(category: PlantCategory) {
            savedStateHandle[KEY_SELECTED_CATEGORY] = category.name
            _uiState.update { state -> recomputeCatalogState(state.copy(selectedCategory = category)) }
        }

        fun onFilterLightSelected(light: LightRequirement?) {
            updateFilters { it.copy(lightRequirement = if (it.lightRequirement == light) null else light) }
        }

        fun onFilterLifecycleSelected(lifecycle: PlantLifecycle?) {
            updateFilters { it.copy(lifecycle = if (it.lifecycle == lifecycle) null else lifecycle) }
        }

        fun onFilterFrostSelected(frost: FrostSensitivity?) {
            updateFilters { it.copy(frostSensitivity = if (it.frostSensitivity == frost) null else frost) }
        }

        fun onToggleContainerOnly() {
            updateFilters { it.copy(containerOnly = !it.containerOnly) }
        }

        fun onFilterRotationSelected(groupId: String?) {
            updateFilters { it.copy(rotationGroupId = if (it.rotationGroupId == groupId) null else groupId) }
        }

        fun onFilterFamilySelected(family: String?) {
            updateFilters { it.copy(family = if (it.family == family) null else family) }
        }

        fun onFilterOriginSelected(origin: PlantOriginFilter) {
            updateFilters { it.copy(originFilter = origin) }
        }

        fun onToggleSuitableNowOnly() {
            val enabling = !_uiState.value.filters.suitableNowOnly
            _uiState.update { state ->
                val updatedFilters = state.filters.copy(suitableNowOnly = enabling).also(::persistFilters)
                recomputeCatalogState(
                    state.copy(
                        filters = updatedFilters,
                        isEvaluatingSuitability = enabling && suitableCache.get() == null,
                        suitabilityError = false,
                    ),
                )
            }
        }

        fun onResetFilters() {
            suitableCache.set(null)
            savedStateHandle[KEY_SEARCH_QUERY] = ""
            savedStateHandle[KEY_SELECTED_CATEGORY] = PlantCategory.ALL.name
            val clearedFilters = PlantFilterState().also(::persistFilters)
            _uiState.update { state ->
                recomputeCatalogState(
                    state.copy(
                        searchQuery = "",
                        selectedCategory = PlantCategory.ALL,
                        filters = clearedFilters,
                        isEvaluatingSuitability = false,
                        suitabilityError = false,
                    ),
                )
            }
        }

        fun onMyPlantsQueryChange(query: String) {
            savedStateHandle[KEY_MY_PLANTS_QUERY] = query
            _uiState.update { state ->
                state.copy(
                    myPlantsQuery = query,
                    filteredMyPlants = filterMyPlants(state.myPlants, query, state.selectedMyPlantsFilter),
                )
            }
        }

        fun onMyPlantsFilterSelected(filter: MyPlantsFilter) {
            savedStateHandle[KEY_MY_PLANTS_FILTER] = filter.name
            _uiState.update { state ->
                state.copy(
                    selectedMyPlantsFilter = filter,
                    filteredMyPlants = filterMyPlants(state.myPlants, state.myPlantsQuery, filter),
                )
            }
        }

        fun saveCultivar(
            draft: CultivarDraft,
            onSaved: (Cultivar) -> Unit = {},
        ) {
            if (_uiState.value.isSavingCultivar) return
            val generation = cultivarSaveGeneration.incrementAndGet()
            viewModelScope.launch {
                _uiState.update { it.copy(isSavingCultivar = true, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                saveCustomCultivar(draft).fold(
                    onSuccess = { saved ->
                        _uiState.update { it.copy(isSavingCultivar = false, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                        if (cultivarSaveGeneration.get() == generation) {
                            onSaved(saved)
                        }
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Failed to save cultivar from library", error)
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

        fun onCultivarEditorDismissed() {
            cultivarSaveGeneration.incrementAndGet()
            clearCultivarSaveError()
        }

        fun clearCultivarSaveError() {
            _uiState.update { it.copy(cultivarSaveError = null, cultivarSaveErrorRes = null) }
        }

        private fun updateFilters(transform: (PlantFilterState) -> PlantFilterState) {
            _uiState.update { state ->
                val nextFilters = transform(state.filters).also(::persistFilters)
                recomputeCatalogState(state.copy(filters = nextFilters))
            }
        }

        private fun persistFilters(filters: PlantFilterState) {
            savedStateHandle[KEY_FILTER_LIGHT] = filters.lightRequirement?.name
            savedStateHandle[KEY_FILTER_LIFECYCLE] = filters.lifecycle?.name
            savedStateHandle[KEY_FILTER_FROST] = filters.frostSensitivity?.name
            savedStateHandle[KEY_FILTER_CONTAINER_ONLY] = filters.containerOnly
            savedStateHandle[KEY_FILTER_ROTATION_GROUP_ID] = filters.rotationGroupId
            savedStateHandle[KEY_FILTER_FAMILY] = filters.family
            savedStateHandle[KEY_FILTER_ORIGIN] = filters.originFilter.name
            savedStateHandle[KEY_FILTER_SUITABLE_NOW] = filters.suitableNowOnly
        }

        private fun observeSuitablePlants() {
            suitableJob?.cancel()
            suitableJob =
                viewModelScope.launch {
                    combine(
                        observeActiveGarden().map { it?.id }.distinctUntilChanged(),
                        _uiState.map { it.filters.suitableNowOnly }.distinctUntilChanged(),
                    ) { gardenId, enabled -> gardenId to enabled }
                        .flatMapLatest { (gardenId, enabled) ->
                            if (!enabled) {
                                suitableCache.set(null)
                                _uiState.update { state ->
                                    recomputeCatalogState(state.copy(isEvaluatingSuitability = false, suitabilityError = false))
                                }
                                flowOf(Unit)
                            } else if (gardenId == null) {
                                suitableCache.set(SuitableCache(gardenId = null, plantIds = emptySet()))
                                _uiState.update { state ->
                                    recomputeCatalogState(state.copy(isEvaluatingSuitability = false, suitabilityError = false))
                                }
                                flowOf(Unit)
                            } else {
                                if (suitableCache.get()?.gardenId != gardenId) {
                                    suitableCache.set(null)
                                    _uiState.update { state ->
                                        recomputeCatalogState(state.copy(isEvaluatingSuitability = true, suitabilityError = false))
                                    }
                                }
                                evaluateSpaceRecommendations
                                    .observeSpaceEvaluationTriggers(gardenId)
                                    .mapLatest {
                                        _uiState.update { it.copy(isEvaluatingSuitability = true, suitabilityError = false) }
                                        val result = computeSuitablePlantIds(gardenId)
                                        result.fold(
                                            onSuccess = { ids ->
                                                suitableCache.set(SuitableCache(gardenId = gardenId, plantIds = ids))
                                                _uiState.update { state ->
                                                    recomputeCatalogState(
                                                        state.copy(isEvaluatingSuitability = false, suitabilityError = false),
                                                    )
                                                }
                                            },
                                            onFailure = {
                                                suitableCache.set(null)
                                                _uiState.update { state ->
                                                    recomputeCatalogState(
                                                        state.copy(isEvaluatingSuitability = false, suitabilityError = true),
                                                    )
                                                }
                                            },
                                        )
                                    }
                            }
                        }.catch { e ->
                            Log.w(TAG, "Failed to observe suitable plants", e)
                            suitableCache.set(null)
                            _uiState.update { state ->
                                recomputeCatalogState(state.copy(isEvaluatingSuitability = false, suitabilityError = true))
                            }
                        }.collect()
                }
        }

        private suspend fun computeSuitablePlantIds(gardenId: String): Result<Set<String>> =
            try {
                val spaces =
                    observeGrowingSpacesInGarden(gardenId)
                        .first()
                        .filter { it.status == RecordStatus.ACTIVE }
                val reports =
                    coroutineScope {
                        spaces
                            .map { space ->
                                async { evaluateSpaceRecommendations(gardenId, space.id) }
                            }.awaitAll()
                    }
                val matchedIds = mutableSetOf<String>()
                reports.forEach { report ->
                    report
                        ?.evaluations
                        .orEmpty()
                        .filter { it.status in SUITABLE_STATUSES }
                        .forEach { matchedIds += it.plant.id }
                }
                Result.success(matchedIds)
            } catch (e: DomainError) {
                Log.w(TAG, "Failed to evaluate suitable plants", e)
                Result.failure(e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to evaluate suitable plants", e)
                Result.failure(e)
            }

        private fun recomputeCatalogState(state: PlantsUiState): PlantsUiState {
            val cache = catalogCache.get()
            val suitableIds = suitableCache.get()?.plantIds
            val (filtered, hints) =
                computeFilteredPlants(
                    plants = state.allPlants,
                    query = state.searchQuery,
                    category = state.selectedCategory,
                    filters = state.filters,
                    cache = cache,
                    suitableIds = suitableIds,
                )
            val grouped = buildGroupedSearchResults(state, filtered, cache, suitableIds)
            return state.copy(
                filteredPlants = filtered,
                matchedHintsByPlantId = hints,
                groupedSearchResults = grouped,
            )
        }

        private fun buildGroupedSearchResults(
            state: PlantsUiState,
            filteredPlants: List<Plant>,
            cache: CatalogCache,
            suitableIds: Set<String>?,
        ): GroupedSearchResults? {
            val trimmed = state.searchQuery.trim().lowercase(Locale.ROOT)
            if (trimmed.isEmpty()) return null
            val plantMap = state.allPlants.associateBy { it.id }
            val cultivarHits =
                cache.allCultivars.mapNotNull { cultivar ->
                    val parent = plantMap[cultivar.plantId] ?: return@mapNotNull null
                    val matchesText =
                        cultivar.name.lowercase(Locale.ROOT).contains(trimmed) ||
                            cultivar.description?.lowercase(Locale.ROOT)?.contains(trimmed) == true
                    val override = cache.cultivarOverridesById[cultivar.id]
                    val passesFacets =
                        matchesCultivarCriteria(parent, override, state.selectedCategory, state.filters, cache, suitableIds)
                    if (matchesText && passesFacets) {
                        CultivarSearchResult(cultivar = cultivar, parentPlant = parent)
                    } else {
                        null
                    }
                }
            val myPlantHits =
                filterMyPlants(state.myPlants, state.searchQuery, MyPlantsFilter.ALL).filter { item ->
                    val parent = plantMap[item.instance.plantId] ?: cache.rawPlantsById[item.instance.plantId] ?: return@filter false
                    val override = item.instance.cultivarId?.let { cache.cultivarOverridesById[it] }
                    matchesCultivarCriteria(parent, override, state.selectedCategory, state.filters, cache, suitableIds)
                }
            return GroupedSearchResults(
                plants = filteredPlants,
                cultivars = cultivarHits,
                myPlants = myPlantHits,
            )
        }

        private fun filterMyPlants(
            items: List<UserPlantSummaryItem>,
            query: String,
            filter: MyPlantsFilter,
        ): List<UserPlantSummaryItem> {
            val trimmed = query.trim().lowercase(Locale.ROOT)
            return items.filter { item ->
                val matchesQuery =
                    trimmed.isEmpty() ||
                        item.plantName.lowercase(Locale.ROOT).contains(trimmed) ||
                        item.cultivarName?.lowercase(Locale.ROOT)?.contains(trimmed) == true ||
                        item.spaceName?.lowercase(Locale.ROOT)?.contains(trimmed) == true ||
                        item.canonicalPlantName?.lowercase(Locale.ROOT)?.contains(trimmed) == true
                val lc = item.instance.lifecycle
                val matchesFilter =
                    when (filter) {
                        MyPlantsFilter.ALL -> true
                        MyPlantsFilter.GROWING -> lc in GROWING_LIFECYCLES
                        MyPlantsFilter.PLANNED -> lc == null || lc == PlantInstanceLifecycle.PLANNED
                        MyPlantsFilter.PAST -> lc in PAST_LIFECYCLES
                    }
                matchesQuery && matchesFilter
            }
        }

        private fun computeFilteredPlants(
            plants: List<Plant>,
            query: String,
            category: PlantCategory,
            filters: PlantFilterState,
            cache: CatalogCache,
            suitableIds: Set<String>?,
        ): Pair<List<Plant>, Map<String, String>> {
            val trimmed = query.trim().lowercase(Locale.ROOT)
            val facetMatched = plants.filter { matchesBaseCriteria(it, category, filters, cache, suitableIds) }
            if (trimmed.isEmpty()) {
                return facetMatched to emptyMap()
            }
            val matched = mutableListOf<Plant>()
            val hints = mutableMapOf<String, String>()
            facetMatched.forEach { plant ->
                val result = matchPlantHint(plant, trimmed, cache)
                if (result.matches) {
                    matched.add(plant)
                    result.hint?.let { hints[plant.id] = it }
                }
            }
            return matched to hints
        }

        private fun matchesBaseCriteria(
            plant: Plant,
            category: PlantCategory,
            filters: PlantFilterState,
            cache: CatalogCache,
            suitableIds: Set<String>?,
        ): Boolean =
            matchesCategory(plant, category, cache) &&
                matchesOrigin(plant, filters.originFilter) &&
                (filters.lightRequirement == null || plant.lightRequirement == filters.lightRequirement) &&
                (filters.lifecycle == null || plant.lifecycle == filters.lifecycle) &&
                (filters.frostSensitivity == null || plant.frostSensitivity == filters.frostSensitivity) &&
                (!filters.containerOnly || plant.containerSuitable == true) &&
                (filters.family == null || plant.family.equals(filters.family, ignoreCase = true)) &&
                matchesRotation(plant, filters.rotationGroupId, cache) &&
                matchesSuitableNow(plant, filters.suitableNowOnly, suitableIds)

        private fun matchesOrigin(
            plant: Plant,
            filter: PlantOriginFilter,
        ): Boolean =
            when (filter) {
                PlantOriginFilter.ALL -> true
                PlantOriginFilter.BUILT_IN -> plant.dataOrigin == DataOrigin.BUILT_IN
                PlantOriginFilter.CUSTOM_ONLY -> plant.dataOrigin != DataOrigin.BUILT_IN
            }

        private fun matchesRotation(
            plant: Plant,
            rotationGroupId: String?,
            cache: CatalogCache,
        ): Boolean =
            rotationGroupId == null ||
                rotationGroupId in cache.rotationGroupIdsByPlantId[plant.id].orEmpty()

        private fun matchesCultivarCriteria(
            parent: Plant,
            override: CultivarTraitOverride?,
            category: PlantCategory,
            filters: PlantFilterState,
            cache: CatalogCache,
            suitableIds: Set<String>?,
        ): Boolean =
            matchesCultivarTraits(parent, override, filters) &&
                matchesCultivarPlantScope(parent, category, filters, cache, suitableIds)

        private fun matchesCultivarTraits(
            parent: Plant,
            override: CultivarTraitOverride?,
            filters: PlantFilterState,
        ): Boolean {
            val effectiveLight = override?.lightRequirement ?: parent.lightRequirement
            val effectiveFrost = override?.frostSensitivity ?: parent.frostSensitivity
            val effectiveContainer = override?.containerSuitable ?: parent.containerSuitable
            return (filters.lightRequirement == null || effectiveLight == filters.lightRequirement) &&
                (filters.frostSensitivity == null || effectiveFrost == filters.frostSensitivity) &&
                (!filters.containerOnly || effectiveContainer == true)
        }

        private fun matchesCultivarPlantScope(
            parent: Plant,
            category: PlantCategory,
            filters: PlantFilterState,
            cache: CatalogCache,
            suitableIds: Set<String>?,
        ): Boolean =
            matchesCategory(parent, category, cache) &&
                matchesOrigin(parent, filters.originFilter) &&
                (filters.lifecycle == null || parent.lifecycle == filters.lifecycle) &&
                (filters.family == null || parent.family.equals(filters.family, ignoreCase = true)) &&
                matchesRotation(parent, filters.rotationGroupId, cache) &&
                matchesSuitableNow(parent, filters.suitableNowOnly, suitableIds)

        private fun matchesSuitableNow(
            plant: Plant,
            suitableNowOnly: Boolean,
            suitableIds: Set<String>?,
        ): Boolean {
            if (!suitableNowOnly) return true
            val cached = suitableIds ?: return false
            return plant.id in cached
        }

        private fun matchPlantHint(
            plant: Plant,
            trimmed: String,
            cache: CatalogCache,
        ): PlantMatchResult {
            if (plant.canonicalName.lowercase(Locale.ROOT).contains(trimmed)) {
                return PlantMatchResult(matches = true, hint = null)
            }
            val secondaryMatch =
                cache.aliasesByPlantId[plant.id].orEmpty().firstOrNull { it.lowercase(Locale.ROOT).contains(trimmed) }
                    ?: cache.cultivarsByPlantId[plant.id].orEmpty().firstOrNull { it.lowercase(Locale.ROOT).contains(trimmed) }
                    ?: plant.scientificName?.takeIf { it.lowercase(Locale.ROOT).contains(trimmed) }
                    ?: plant.family?.takeIf { it.lowercase(Locale.ROOT).contains(trimmed) }
            return PlantMatchResult(matches = secondaryMatch != null, hint = secondaryMatch)
        }

        private fun matchesCategory(
            plant: Plant,
            category: PlantCategory,
            cache: CatalogCache,
        ): Boolean =
            when (category) {
                PlantCategory.ALL -> true
                PlantCategory.HERBS -> isHerbPlant(plant, cache)
                PlantCategory.FRUIT -> isFruitPlant(plant, cache)
                PlantCategory.VEGETABLES -> !isHerbPlant(plant, cache) && !isFruitPlant(plant, cache)
            }

        private fun isHerbPlant(
            plant: Plant,
            cache: CatalogCache,
        ): Boolean {
            val roles = cache.rolesByPlantId[plant.id].orEmpty()
            if (roles.isNotEmpty()) return PlantRole.HERB in roles
            return plant.family.equals("Lamiaceae", ignoreCase = true) ||
                HERB_KEYWORDS.any { plant.canonicalName.contains(it, ignoreCase = true) }
        }

        private fun isFruitPlant(
            plant: Plant,
            cache: CatalogCache,
        ): Boolean {
            val roles = cache.rolesByPlantId[plant.id].orEmpty()
            if (roles.isNotEmpty()) return PlantRole.FRUIT_CROP in roles
            return plant.family.equals("Rosaceae", ignoreCase = true) ||
                FRUIT_KEYWORDS.any { plant.canonicalName.contains(it, ignoreCase = true) }
        }

        private data class PlantMatchResult(
            val matches: Boolean,
            val hint: String?,
        )

        private data class CatalogCache(
            val rawPlantsById: Map<String, Plant> = emptyMap(),
            val aliasesByPlantId: Map<String, List<String>> = emptyMap(),
            val cultivarsByPlantId: Map<String, List<String>> = emptyMap(),
            val allCultivars: List<Cultivar> = emptyList(),
            val cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
            val rotationGroupIdsByPlantId: Map<String, Set<String>> = emptyMap(),
            val rolesByPlantId: Map<String, Set<PlantRole>> = emptyMap(),
        )

        private data class SuitableCache(
            val gardenId: String?,
            val plantIds: Set<String>,
        )

        private data class CatalogSnapshot(
            val rawPlantsById: Map<String, Plant>,
            val plants: List<Plant>,
            val aliasesByPlantId: Map<String, List<String>>,
            val cultivars: List<Cultivar>,
            val cultivarOverridesById: Map<String, CultivarTraitOverride>,
            val rotationIdsByPlantId: Map<String, Set<String>>,
            val rolesByPlantId: Map<String, Set<PlantRole>>,
        )

        private companion object {
            const val TAG = "PlantsViewModel"
            const val KEY_SELECTED_TAB = "plants_selected_tab"
            const val KEY_SEARCH_QUERY = "plants_search_query"
            const val KEY_SELECTED_CATEGORY = "plants_selected_category"
            const val KEY_MY_PLANTS_QUERY = "plants_my_plants_query"
            const val KEY_MY_PLANTS_FILTER = "plants_my_plants_filter"
            const val KEY_FILTER_LIGHT = "plants_filter_light"
            const val KEY_FILTER_LIFECYCLE = "plants_filter_lifecycle"
            const val KEY_FILTER_FROST = "plants_filter_frost"
            const val KEY_FILTER_CONTAINER_ONLY = "plants_filter_container_only"
            const val KEY_FILTER_ROTATION_GROUP_ID = "plants_filter_rotation_group_id"
            const val KEY_FILTER_FAMILY = "plants_filter_family"
            const val KEY_FILTER_ORIGIN = "plants_filter_origin"
            const val KEY_FILTER_SUITABLE_NOW = "plants_filter_suitable_now"

            private fun restoreInitialState(handle: SavedStateHandle): PlantsUiState {
                val tab =
                    handle.get<String>(KEY_SELECTED_TAB)?.let { name ->
                        PlantsTab.entries.firstOrNull { it.name == name }
                    } ?: PlantsTab.MY_PLANTS
                val category =
                    handle.get<String>(KEY_SELECTED_CATEGORY)?.let { name ->
                        PlantCategory.entries.firstOrNull { it.name == name }
                    } ?: PlantCategory.ALL
                val myFilter =
                    handle.get<String>(KEY_MY_PLANTS_FILTER)?.let { name ->
                        MyPlantsFilter.entries.firstOrNull { it.name == name }
                    } ?: MyPlantsFilter.ALL
                val filters =
                    PlantFilterState(
                        lightRequirement =
                            handle.get<String>(KEY_FILTER_LIGHT)?.let { name ->
                                LightRequirement.entries.firstOrNull { it.name == name }
                            },
                        lifecycle =
                            handle.get<String>(KEY_FILTER_LIFECYCLE)?.let { name ->
                                PlantLifecycle.entries.firstOrNull { it.name == name }
                            },
                        frostSensitivity =
                            handle.get<String>(KEY_FILTER_FROST)?.let { name ->
                                FrostSensitivity.entries.firstOrNull { it.name == name }
                            },
                        containerOnly = handle.get<Boolean>(KEY_FILTER_CONTAINER_ONLY) == true,
                        rotationGroupId = handle.get<String>(KEY_FILTER_ROTATION_GROUP_ID),
                        family = handle.get<String>(KEY_FILTER_FAMILY),
                        originFilter =
                            handle.get<String>(KEY_FILTER_ORIGIN)?.let { name ->
                                PlantOriginFilter.entries.firstOrNull { it.name == name }
                            } ?: PlantOriginFilter.ALL,
                        suitableNowOnly = handle.get<Boolean>(KEY_FILTER_SUITABLE_NOW) == true,
                    )
                return PlantsUiState(
                    selectedTab = tab,
                    searchQuery = handle.get<String>(KEY_SEARCH_QUERY).orEmpty(),
                    selectedCategory = category,
                    filters = filters,
                    myPlantsQuery = handle.get<String>(KEY_MY_PLANTS_QUERY).orEmpty(),
                    selectedMyPlantsFilter = myFilter,
                )
            }

            val HERB_KEYWORDS = listOf("Basil", "Mint", "Thyme", "Rosemary", "Basielkruid", "Kruisement", "Tiemie", "Roosmaryn")
            val FRUIT_KEYWORDS = listOf("Strawberry", "Berry", "Apple", "Aarbei", "Bessie", "Appel")
            val SUITABLE_STATUSES =
                setOf(
                    RecommendationStatus.RECOMMENDED,
                    RecommendationStatus.CONDITIONAL,
                    RecommendationStatus.POSSIBLE,
                )
            val GROWING_LIFECYCLES =
                setOf(
                    PlantInstanceLifecycle.PLANTED,
                    PlantInstanceLifecycle.ESTABLISHED,
                    PlantInstanceLifecycle.DORMANT,
                )
            val PAST_LIFECYCLES =
                setOf(
                    PlantInstanceLifecycle.HARVESTED,
                    PlantInstanceLifecycle.REMOVED,
                    PlantInstanceLifecycle.FAILED,
                    PlantInstanceLifecycle.COMPLETED,
                )
        }
    }
