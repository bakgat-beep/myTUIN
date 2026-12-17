package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(PlantsUiState())
        val uiState: StateFlow<PlantsUiState> = _uiState.asStateFlow()

        private var aliasesByPlantId: Map<String, List<String>> = emptyMap()
        private var cultivarsByPlantId: Map<String, List<String>> = emptyMap()
        private var allCultivars: List<Cultivar> = emptyList()
        private var cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap()
        private var rotationGroupIdsByPlantId: Map<String, Set<String>> = emptyMap()
        private var rolesByPlantId: Map<String, Set<PlantRole>> = emptyMap()
        private var suitablePlantIds: Set<String>? = null

        init {
            loadData()
        }

        private fun loadData() {
            observeCatalogPlants()
            observeMyGardenPlants()
            observeRotationGroups()
            observeSuitablePlants()
        }

        private fun observeCatalogPlants() {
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
                }.catch { e ->
                    Log.w(TAG, "Failed to observe catalog plants", e)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }.collect { snapshot ->
                    aliasesByPlantId = snapshot.aliasesByPlantId
                    allCultivars = snapshot.cultivars
                    cultivarOverridesById = snapshot.cultivarOverridesById
                    cultivarsByPlantId = snapshot.cultivars.groupBy(keySelector = { it.plantId }, valueTransform = { it.name })
                    rotationGroupIdsByPlantId = snapshot.rotationIdsByPlantId
                    rolesByPlantId = snapshot.rolesByPlantId
                    val families =
                        snapshot.plants
                            .mapNotNull { it.family?.trim()?.takeIf { f -> f.isNotEmpty() } }
                            .distinct()
                            .sorted()
                    _uiState.update { state ->
                        recomputeCatalogState(
                            state.copy(
                                isLoading = false,
                                hasError = false,
                                allPlants = snapshot.plants,
                                availableFamilies = families,
                            ),
                        )
                    }
                }
            }
        }

        private fun observeRotationGroups() {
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
                    }.collect { groups ->
                        _uiState.update { it.copy(availableRotationGroups = groups.sortedBy { g -> g.name }) }
                    }
            }
        }

        private fun observeMyGardenPlants() {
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
                                            plantName = instance.name ?: plant?.canonicalName ?: "Plant",
                                            cultivarName = cultivar?.name,
                                            spaceName = instance.growingSpaceId?.let { spaceMap[it]?.name },
                                            canonicalPlantName = plant?.canonicalName,
                                        )
                                    }
                            }
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe garden plant instances", e)
                        _uiState.update { it.copy(isLoading = false, hasError = true) }
                    }.collect { myPlants ->
                        _uiState.update { state ->
                            val updated =
                                state.copy(
                                    myPlants = myPlants,
                                    filteredMyPlants = filterMyPlants(myPlants, state.myPlantsQuery, state.selectedMyPlantsFilter),
                                )
                            recomputeCatalogState(updated)
                        }
                    }
            }
        }

        fun onSelectTab(tab: PlantsTab) {
            _uiState.update { it.copy(selectedTab = tab) }
        }

        fun onSearchQueryChange(query: String) {
            _uiState.update { state -> recomputeCatalogState(state.copy(searchQuery = query)) }
        }

        fun onCategorySelected(category: PlantCategory) {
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
            updateFilters { it.copy(suitableNowOnly = enabling) }
        }

        fun onResetFilters() {
            suitablePlantIds = null
            _uiState.update { state ->
                recomputeCatalogState(
                    state.copy(
                        selectedCategory = PlantCategory.ALL,
                        filters = PlantFilterState(),
                        isEvaluatingSuitability = false,
                    ),
                )
            }
        }

        fun onMyPlantsQueryChange(query: String) {
            _uiState.update { state ->
                state.copy(
                    myPlantsQuery = query,
                    filteredMyPlants = filterMyPlants(state.myPlants, query, state.selectedMyPlantsFilter),
                )
            }
        }

        fun onMyPlantsFilterSelected(filter: MyPlantsFilter) {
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
            viewModelScope.launch {
                _uiState.update { it.copy(isSavingCultivar = true, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                saveCustomCultivar(draft).fold(
                    onSuccess = { saved ->
                        _uiState.update { it.copy(isSavingCultivar = false, cultivarSaveError = null, cultivarSaveErrorRes = null) }
                        onSaved(saved)
                    },
                    onFailure = { error ->
                        Log.w(TAG, "Failed to save cultivar from library", error)
                        _uiState.update {
                            it.copy(
                                isSavingCultivar = false,
                                cultivarSaveError = error.message,
                                cultivarSaveErrorRes = if (error.message == null) R.string.plant_detail_error_save_cultivar else null,
                            )
                        }
                    },
                )
            }
        }

        fun clearCultivarSaveError() {
            _uiState.update { it.copy(cultivarSaveError = null, cultivarSaveErrorRes = null) }
        }

        private fun updateFilters(transform: (PlantFilterState) -> PlantFilterState) {
            _uiState.update { state ->
                recomputeCatalogState(state.copy(filters = transform(state.filters)))
            }
        }

        private fun observeSuitablePlants() {
            viewModelScope.launch {
                combine(
                    observeActiveGarden().map { it?.id }.distinctUntilChanged(),
                    _uiState.map { it.filters.suitableNowOnly }.distinctUntilChanged(),
                ) { gardenId, enabled -> gardenId to enabled }
                    .flatMapLatest { (gardenId, enabled) ->
                        if (!enabled) {
                            suitablePlantIds = null
                            _uiState.update { state -> recomputeCatalogState(state.copy(isEvaluatingSuitability = false)) }
                            flowOf(Unit)
                        } else if (gardenId == null) {
                            suitablePlantIds = emptySet()
                            _uiState.update { state -> recomputeCatalogState(state.copy(isEvaluatingSuitability = false)) }
                            flowOf(Unit)
                        } else {
                            evaluateSpaceRecommendations
                                .observeSpaceEvaluationTriggers(gardenId)
                                .mapLatest {
                                    _uiState.update { it.copy(isEvaluatingSuitability = true) }
                                    val ids = computeSuitablePlantIds(gardenId)
                                    suitablePlantIds = ids
                                    _uiState.update { state ->
                                        recomputeCatalogState(state.copy(isEvaluatingSuitability = false))
                                    }
                                }
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe suitable plants", e)
                        _uiState.update { it.copy(isEvaluatingSuitability = false) }
                    }.collect()
            }
        }

        private suspend fun computeSuitablePlantIds(gardenId: String): Set<String> =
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
                matchedIds
            } catch (e: DomainError) {
                Log.w(TAG, "Failed to evaluate suitable plants", e)
                emptySet()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to evaluate suitable plants", e)
                emptySet()
            }

        private fun recomputeCatalogState(state: PlantsUiState): PlantsUiState {
            val (filtered, hints) =
                computeFilteredPlants(
                    plants = state.allPlants,
                    query = state.searchQuery,
                    category = state.selectedCategory,
                    filters = state.filters,
                )
            val grouped = buildGroupedSearchResults(state, filtered)
            return state.copy(
                filteredPlants = filtered,
                matchedHintsByPlantId = hints,
                groupedSearchResults = grouped,
            )
        }

        private fun buildGroupedSearchResults(
            state: PlantsUiState,
            filteredPlants: List<Plant>,
        ): GroupedSearchResults? {
            val trimmed = state.searchQuery.trim().lowercase()
            if (trimmed.isEmpty()) return null
            val plantMap = state.allPlants.associateBy { it.id }
            val cultivarHits =
                allCultivars.mapNotNull { cultivar ->
                    val parent = plantMap[cultivar.plantId] ?: return@mapNotNull null
                    val matchesText =
                        cultivar.name.lowercase().contains(trimmed) ||
                            cultivar.description?.lowercase()?.contains(trimmed) == true
                    val override = cultivarOverridesById[cultivar.id]
                    val passesFacets = matchesCultivarCriteria(parent, override, state.selectedCategory, state.filters)
                    if (matchesText && passesFacets) {
                        CultivarSearchResult(cultivar = cultivar, parentPlant = parent)
                    } else {
                        null
                    }
                }
            val myPlantHits = filterMyPlants(state.myPlants, state.searchQuery, MyPlantsFilter.ALL)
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
            val trimmed = query.trim().lowercase()
            return items.filter { item ->
                val matchesQuery =
                    trimmed.isEmpty() ||
                        item.plantName.lowercase().contains(trimmed) ||
                        item.cultivarName?.lowercase()?.contains(trimmed) == true ||
                        item.spaceName?.lowercase()?.contains(trimmed) == true ||
                        item.canonicalPlantName?.lowercase()?.contains(trimmed) == true
                val lc = item.instance.lifecycle
                val matchesFilter =
                    when (filter) {
                        MyPlantsFilter.ALL -> true
                        MyPlantsFilter.GROWING -> lc in GROWING_LIFECYCLES
                        MyPlantsFilter.PLANNED -> lc == PlantInstanceLifecycle.PLANNED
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
        ): Pair<List<Plant>, Map<String, String>> {
            val trimmed = query.trim().lowercase()
            val facetMatched = plants.filter { matchesBaseCriteria(it, category, filters) }
            if (trimmed.isEmpty()) {
                return facetMatched to emptyMap()
            }
            val matched = mutableListOf<Plant>()
            val hints = mutableMapOf<String, String>()
            facetMatched.forEach { plant ->
                val result = matchPlantHint(plant, trimmed)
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
        ): Boolean =
            matchesCategory(plant, category) &&
                matchesOrigin(plant, filters.originFilter) &&
                (filters.lightRequirement == null || plant.lightRequirement == filters.lightRequirement) &&
                (filters.lifecycle == null || plant.lifecycle == filters.lifecycle) &&
                (filters.frostSensitivity == null || plant.frostSensitivity == filters.frostSensitivity) &&
                (!filters.containerOnly || plant.containerSuitable == true) &&
                (filters.family == null || plant.family.equals(filters.family, ignoreCase = true)) &&
                matchesRotation(plant, filters.rotationGroupId) &&
                matchesSuitableNow(plant, filters.suitableNowOnly)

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
        ): Boolean =
            rotationGroupId == null ||
                rotationGroupId in rotationGroupIdsByPlantId[plant.id].orEmpty()

        private fun matchesCultivarCriteria(
            parent: Plant,
            override: CultivarTraitOverride?,
            category: PlantCategory,
            filters: PlantFilterState,
        ): Boolean =
            matchesCultivarTraits(parent, override, filters) &&
                matchesCultivarPlantScope(parent, category, filters)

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
        ): Boolean =
            matchesCategory(parent, category) &&
                matchesOrigin(parent, filters.originFilter) &&
                (filters.lifecycle == null || parent.lifecycle == filters.lifecycle) &&
                (filters.family == null || parent.family.equals(filters.family, ignoreCase = true)) &&
                matchesRotation(parent, filters.rotationGroupId) &&
                matchesSuitableNow(parent, filters.suitableNowOnly)

        private fun matchesSuitableNow(
            plant: Plant,
            suitableNowOnly: Boolean,
        ): Boolean {
            if (!suitableNowOnly) return true
            val cached = suitablePlantIds ?: return false
            return plant.id in cached
        }

        private fun matchPlantHint(
            plant: Plant,
            trimmed: String,
        ): PlantMatchResult {
            if (plant.canonicalName.lowercase().contains(trimmed)) {
                return PlantMatchResult(matches = true, hint = null)
            }
            val secondaryMatch =
                aliasesByPlantId[plant.id].orEmpty().firstOrNull { it.lowercase().contains(trimmed) }
                    ?: cultivarsByPlantId[plant.id].orEmpty().firstOrNull { it.lowercase().contains(trimmed) }
                    ?: plant.scientificName?.takeIf { it.lowercase().contains(trimmed) }
                    ?: plant.family?.takeIf { it.lowercase().contains(trimmed) }
            return PlantMatchResult(matches = secondaryMatch != null, hint = secondaryMatch)
        }

        private fun matchesCategory(
            plant: Plant,
            category: PlantCategory,
        ): Boolean =
            when (category) {
                PlantCategory.ALL -> true
                PlantCategory.HERBS -> isHerbPlant(plant)
                PlantCategory.FRUIT -> isFruitPlant(plant)
                PlantCategory.VEGETABLES -> !isHerbPlant(plant) && !isFruitPlant(plant)
            }

        private fun isHerbPlant(plant: Plant): Boolean {
            val roles = rolesByPlantId[plant.id].orEmpty()
            if (roles.isNotEmpty()) return PlantRole.HERB in roles
            return plant.family.equals("Lamiaceae", ignoreCase = true) ||
                HERB_KEYWORDS.any { plant.canonicalName.contains(it, ignoreCase = true) }
        }

        private fun isFruitPlant(plant: Plant): Boolean {
            val roles = rolesByPlantId[plant.id].orEmpty()
            if (roles.isNotEmpty()) return PlantRole.FRUIT_CROP in roles
            return plant.family.equals("Rosaceae", ignoreCase = true) ||
                FRUIT_KEYWORDS.any { plant.canonicalName.contains(it, ignoreCase = true) }
        }

        private data class PlantMatchResult(
            val matches: Boolean,
            val hint: String?,
        )

        private data class CatalogSnapshot(
            val plants: List<Plant>,
            val aliasesByPlantId: Map<String, List<String>>,
            val cultivars: List<Cultivar>,
            val cultivarOverridesById: Map<String, CultivarTraitOverride>,
            val rotationIdsByPlantId: Map<String, Set<String>>,
            val rolesByPlantId: Map<String, Set<PlantRole>>,
        )

        private companion object {
            const val TAG = "PlantsViewModel"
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
