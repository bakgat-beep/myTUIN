package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.plant.CreatePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.ObserveCultivarsForPlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class CreatePlantInstanceViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val observeActiveGarden: ObserveActiveGarden,
        private val observeGardens: ObserveGardens,
        private val observePlants: ObservePlants,
        private val observeCultivarsForPlant: ObserveCultivarsForPlant,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val createPlantInstance: CreatePlantInstance,
        private val plantRepository: PlantRepository,
        private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val planRepository: PlanRepository,
        private val completePlanTarget: CompletePlanTarget,
        private val updatePlanStatus: UpdatePlanStatus,
        private val completePlanOccurrence: CompletePlanOccurrence,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) : ViewModel() {
        private val initialPlantId: String? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID)?.takeIf { it.isNotBlank() }
        private val initialCultivarId: String? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID)?.takeIf { it.isNotBlank() }
        private val initialGrowingSpaceId: String? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID)?.takeIf { it.isNotBlank() }
        private val initialPlanId: String? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID)?.takeIf { it.isNotBlank() }
        private val initialCoordX: Double? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X)?.let(NumberInputParser::parseFiniteDouble)
        private val initialCoordY: Double? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y)?.let(NumberInputParser::parseFiniteDouble)

        private val _uiState =
            MutableStateFlow(
                CreatePlantInstanceUiState(
                    date = Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate(),
                ),
            )
        val uiState: StateFlow<CreatePlantInstanceUiState> = _uiState.asStateFlow()

        private val userSelectedGardenId = MutableStateFlow<String?>(null)
        private val userSelectedPlantId = MutableStateFlow<String?>(null)
        private var initialSelectionApplied = false
        private var initialCultivarApplied = false
        private var hasUserEditedDate = false
        private var activeGardenZoneId: ZoneId = ZoneOffset.UTC
        private var numericFactsByPlantId: Map<String, List<PlantNumericFact>> = emptyMap()
        private var cultivarsById: Map<String, Cultivar> = emptyMap()
        private var cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap()

        init {
            observeUnitPreferences()
            observeFormContext()
        }

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .catch { e ->
                        Log.w(TAG, "Failed to observe display preferences", e)
                    }.collect { prefs ->
                        _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                    }
            }
        }

        private fun observeFormContext() {
            viewModelScope.launch {
                val baseFlow = buildBaseContextFlow()
                val targetGardenFlow = buildTargetGardenFlow(baseFlow)
                val cultivarsFlow = buildCultivarsFlow(baseFlow)

                combine(
                    targetGardenFlow,
                    cultivarsFlow,
                ) { (base, resolvedGarden, spacePair), (cultivarsPlantId, selectedPlantCultivars) ->
                    SnapshotBundle(
                        base = base,
                        resolvedGarden = resolvedGarden,
                        growingSpaces = spacePair.first,
                        existingInstances = spacePair.second,
                        loadedCultivarsPlantId = cultivarsPlantId,
                        selectedPlantCultivars = selectedPlantCultivars,
                    )
                }.catch { e ->
                    Log.w(TAG, "Error loading form context", e)
                    _uiState.update { it.copy(isLoading = false, errorRes = R.string.create_plant_error_save_failed) }
                }.collect { snapshot ->
                    applySnapshot(snapshot)
                }
            }
        }

        private fun buildBaseContextFlow(): kotlinx.coroutines.flow.Flow<BaseContextBundle> {
            val gardensAndPlantsFlow =
                combine(
                    observeGardens().map { list -> list.filter { it.status == RecordStatus.ACTIVE } },
                    observeActiveGarden(),
                    observePlants().map { list -> list.filter { it.isCatalogVisible() } },
                ) { gardens, activeGarden, plants ->
                    Triple(gardens, activeGarden, plants)
                }
            val knowledgeFlow =
                combine(
                    plantRepository.observeAllNumericFacts(),
                    plantRepository.observeAllCultivars(),
                    plantKnowledgeWriteRepository.observeAllCultivarOverrides(),
                ) { numericFacts, allCultivars, overrides ->
                    Triple(numericFacts, allCultivars, overrides)
                }
            return combine(gardensAndPlantsFlow, knowledgeFlow) { (gardens, activeGarden, plants), (facts, cultivars, overrides) ->
                BaseContextBundle(
                    gardens = gardens,
                    activeGarden = activeGarden,
                    plants = plants,
                    numericFacts = facts,
                    allCultivars = cultivars,
                    overrides = overrides,
                )
            }
        }

        private fun buildTargetGardenFlow(baseFlow: kotlinx.coroutines.flow.Flow<BaseContextBundle>) =
            combine(baseFlow, userSelectedGardenId) { base, chosenGardenId ->
                val resolvedGarden =
                    chosenGardenId?.let { id -> base.gardens.firstOrNull { it.id == id } }
                        ?: base.activeGarden
                        ?: base.gardens.firstOrNull()
                base to resolvedGarden
            }.flatMapLatest { (base, resolvedGarden) ->
                val gardenId = resolvedGarden?.id
                if (gardenId == null) {
                    flowOf(Triple(base, resolvedGarden, emptyList<GrowingSpace>() to emptyList<PlantInstance>()))
                } else {
                    combine(
                        observeGrowingSpacesInGarden(gardenId).map { spaces -> spaces.filter { it.status == RecordStatus.ACTIVE } },
                        observePlantInstancesInGarden(gardenId).map { list -> list.filter { it.status == RecordStatus.ACTIVE } },
                    ) { spaces, instances ->
                        Triple(base, resolvedGarden, spaces to instances)
                    }
                }
            }

        private fun buildCultivarsFlow(baseFlow: kotlinx.coroutines.flow.Flow<BaseContextBundle>) =
            combine(baseFlow.map { it.plants }, userSelectedPlantId) { plants, chosen ->
                chosen ?: resolveEffectiveInitialPlantId(plants)
            }.distinctUntilChanged()
                .flatMapLatest { plantId ->
                    if (plantId == null) {
                        flowOf(null to emptyList())
                    } else {
                        observeCultivarsForPlant(plantId).map { list ->
                            plantId to list.filter { it.isCatalogVisible() }
                        }
                    }
                }

        private fun resolveEffectiveInitialPlantId(plants: List<Plant>): String? =
            if (initialPlantId == null) {
                plants.firstOrNull()?.id
            } else {
                plants.firstOrNull { it.id == initialPlantId }?.id
            }

        private fun applySnapshot(snapshot: SnapshotBundle) {
            numericFactsByPlantId = snapshot.base.numericFacts.groupBy { it.plantId }
            cultivarsById = snapshot.base.allCultivars.associateBy { it.id }
            cultivarOverridesById = snapshot.base.overrides.associateBy { it.cultivarId }

            val resolvedZone = snapshot.resolvedGarden.resolvedZoneId()
            activeGardenZoneId = resolvedZone
            val gardenToday = Instant.ofEpochMilli(clock.nowMillis()).atZone(resolvedZone).toLocalDate()

            val currentSnapshot = _uiState.value
            val wasInitialApplied = initialSelectionApplied
            var nextErrorRes = currentSnapshot.errorRes
            val resolvedPlantId =
                resolvePlantForSnapshot(
                    current = currentSnapshot,
                    plants = snapshot.base.plants,
                    initialApplied = wasInitialApplied,
                ) { err -> nextErrorRes = err }
            val (resolvedSpaceId, resolvedCoordX, resolvedCoordY) =
                resolveSpaceForSnapshot(
                    current = currentSnapshot,
                    spaces = snapshot.growingSpaces,
                    hasResolvedGarden = snapshot.resolvedGarden != null,
                    initialApplied = wasInitialApplied,
                ) { err -> if (nextErrorRes == null) nextErrorRes = err }
            val shouldFinalizeInitial =
                !wasInitialApplied &&
                    (initialGrowingSpaceId == null || snapshot.resolvedGarden != null)
            if (shouldFinalizeInitial) {
                initialSelectionApplied = true
            }
            if (!wasInitialApplied && resolvedPlantId != null && userSelectedPlantId.value == null) {
                userSelectedPlantId.value = resolvedPlantId
            }

            _uiState.update { current ->
                val resolvedCultivarId =
                    resolveCultivarForSnapshot(
                        current = current,
                        resolvedPlantId = resolvedPlantId,
                        loadedCultivarsPlantId = snapshot.loadedCultivarsPlantId,
                        cultivars = snapshot.selectedPlantCultivars,
                    )
                withComputedCapacity(
                    current.copy(
                        isLoading = false,
                        errorRes = nextErrorRes,
                        gardens = snapshot.base.gardens,
                        selectedGardenId = snapshot.resolvedGarden?.id,
                        plants = snapshot.base.plants,
                        selectedPlantId = resolvedPlantId,
                        cultivars = snapshot.selectedPlantCultivars,
                        selectedCultivarId = resolvedCultivarId,
                        growingSpaces = snapshot.growingSpaces,
                        selectedGrowingSpaceId = resolvedSpaceId,
                        existingInstances = snapshot.existingInstances,
                        coordX = resolvedCoordX,
                        coordY = resolvedCoordY,
                        date = if (hasUserEditedDate) current.date else gardenToday,
                    ),
                )
            }
        }

        private fun resolvePlantForSnapshot(
            current: CreatePlantInstanceUiState,
            plants: List<Plant>,
            initialApplied: Boolean,
            onError: (Int) -> Unit,
        ): String? {
            if (initialApplied) {
                return current.selectedPlantId?.takeIf { id -> plants.any { it.id == id } }
            }
            val matched = resolveEffectiveInitialPlantId(plants)
            if (initialPlantId != null && matched == null) {
                onError(R.string.create_plant_error_invalid_plant)
            }
            return matched
        }

        private fun resolveSpaceForSnapshot(
            current: CreatePlantInstanceUiState,
            spaces: List<GrowingSpace>,
            hasResolvedGarden: Boolean,
            initialApplied: Boolean,
            onError: (Int) -> Unit,
        ): Triple<String?, Double?, Double?> {
            if (!initialApplied) {
                val requestedSpace = initialGrowingSpaceId
                if (requestedSpace != null && !hasResolvedGarden) {
                    return Triple(null, initialCoordX, initialCoordY)
                }
                val matchedSpace = requestedSpace?.let { id -> spaces.firstOrNull { it.id == id } }
                return if (requestedSpace != null && matchedSpace == null) {
                    onError(R.string.create_plant_error_invalid_space)
                    Triple(null, null, null)
                } else {
                    Triple(matchedSpace?.id, initialCoordX, initialCoordY)
                }
            }
            val selectedId = current.selectedGrowingSpaceId
            val stillValid = selectedId == null || spaces.any { it.id == selectedId }
            return Triple(
                selectedId.takeIf { stillValid },
                current.coordX.takeIf { stillValid },
                current.coordY.takeIf { stillValid },
            )
        }

        private fun resolveCultivarForSnapshot(
            current: CreatePlantInstanceUiState,
            resolvedPlantId: String?,
            loadedCultivarsPlantId: String?,
            cultivars: List<Cultivar>,
        ): String? {
            val cultivarsReady = resolvedPlantId != null && loadedCultivarsPlantId == resolvedPlantId
            if (!initialCultivarApplied) {
                if (!cultivarsReady) return null
                initialCultivarApplied = true
                return initialCultivarId?.takeIf { target -> cultivars.any { it.id == target } }
            }
            return current.selectedCultivarId?.takeIf { target -> cultivars.any { it.id == target } }
        }

        private data class BaseContextBundle(
            val gardens: List<Garden>,
            val activeGarden: Garden?,
            val plants: List<Plant>,
            val numericFacts: List<PlantNumericFact>,
            val allCultivars: List<Cultivar>,
            val overrides: List<CultivarTraitOverride>,
        )

        private data class SnapshotBundle(
            val base: BaseContextBundle,
            val resolvedGarden: Garden?,
            val growingSpaces: List<GrowingSpace>,
            val existingInstances: List<PlantInstance>,
            val loadedCultivarsPlantId: String?,
            val selectedPlantCultivars: List<Cultivar>,
        )

        fun onGardenSelected(gardenId: String) {
            if (_uiState.value.selectedGardenId == gardenId) return
            userSelectedGardenId.value = gardenId
            val chosenGarden = _uiState.value.gardens.firstOrNull { it.id == gardenId }
            val resolvedZone = chosenGarden.resolvedZoneId()
            activeGardenZoneId = resolvedZone
            val gardenToday = Instant.ofEpochMilli(clock.nowMillis()).atZone(resolvedZone).toLocalDate()
            _uiState.update { current ->
                withComputedCapacity(
                    current.copy(
                        selectedGardenId = gardenId,
                        selectedGrowingSpaceId = null,
                        coordX = null,
                        coordY = null,
                        date = if (hasUserEditedDate) current.date else gardenToday,
                        errorMessage = null,
                        errorRes = null,
                    ),
                )
            }
        }

        fun onPlantSelected(plantId: String) {
            initialCultivarApplied = true
            userSelectedPlantId.value = plantId
            _uiState.update { current ->
                withComputedCapacity(
                    current.copy(
                        selectedPlantId = plantId,
                        selectedCultivarId = null,
                        cultivars = emptyList(),
                        errorMessage = null,
                        errorRes = null,
                    ),
                )
            }
        }

        fun onCultivarSelected(cultivarId: String?) {
            _uiState.update { current ->
                withComputedCapacity(current.copy(selectedCultivarId = cultivarId))
            }
        }

        fun onGrowingSpaceSelected(growingSpaceId: String?) {
            _uiState.update { current ->
                val spaceChanged = current.selectedGrowingSpaceId != growingSpaceId
                val updated =
                    current.copy(
                        selectedGrowingSpaceId = growingSpaceId,
                        coordX = if (spaceChanged) null else current.coordX,
                        coordY = if (spaceChanged) null else current.coordY,
                        errorMessage = null,
                        errorRes = null,
                    )
                withComputedCapacity(updated)
            }
        }

        fun onCoordinateSelected(
            x: Double,
            y: Double,
        ) {
            _uiState.update { it.copy(coordX = x, coordY = y) }
        }

        fun onClearCoordinate() {
            _uiState.update { it.copy(coordX = null, coordY = null) }
        }

        fun onCustomNameChanged(name: String) {
            _uiState.update { it.copy(customName = name) }
        }

        fun onQuantityChanged(qty: String) {
            _uiState.update { current ->
                withComputedCapacity(current.copy(quantity = qty, errorMessage = null, errorRes = null))
            }
        }

        fun onUseRecommendedQuantity(qty: Int) {
            if (qty <= 0) return
            onQuantityChanged(qty.toString())
        }

        private fun withComputedCapacity(state: CreatePlantInstanceUiState): CreatePlantInstanceUiState {
            val selectedPlant = state.plants.firstOrNull { it.id == state.selectedPlantId }
            val selectedCultivar =
                state.selectedCultivarId?.let { cid ->
                    state.cultivars.firstOrNull { it.id == cid } ?: cultivarsById[cid]
                }
            val spacingSpec =
                selectedPlant?.let { plant ->
                    BedCapacityCalculator.resolveSpacingSpec(
                        plant = plant,
                        numericFacts = numericFactsByPlantId[plant.id].orEmpty(),
                        cultivar = selectedCultivar,
                        cultivarOverride = selectedCultivar?.id?.let { cultivarOverridesById[it] },
                    )
                }
            val selectedSpace = state.growingSpaces.firstOrNull { it.id == state.selectedGrowingSpaceId }
            val capacity =
                selectedSpace?.let { space ->
                    BedCapacityCalculator.summarizeBedCapacity(
                        space = space,
                        instances = state.existingInstances,
                        plantsById = state.plants.associateBy { it.id },
                        numericFactsByPlantId = numericFactsByPlantId,
                        cultivarsById = cultivarsById,
                        cultivarOverridesById = cultivarOverridesById,
                    )
                }
            val parsedQty = NumberInputParser.parsePositiveInt(state.quantity.trim()) ?: 1
            val fitEstimate =
                if (capacity != null && spacingSpec != null) {
                    BedCapacityCalculator.estimateCropFit(capacity, spacingSpec, candidateQuantity = parsedQty)
                } else {
                    null
                }
            return state.copy(
                selectedPlantSpacingSpec = spacingSpec,
                selectedSpaceCapacity = capacity,
                selectedCropFit = fitEstimate,
            )
        }

        fun onIsPlantedChanged(isPlanted: Boolean) {
            _uiState.update { it.copy(isPlanted = isPlanted) }
        }

        fun onDateChanged(date: LocalDate) {
            hasUserEditedDate = true
            _uiState.update { it.copy(date = date) }
        }

        fun onStockChanged(stock: PlantingStockType) {
            _uiState.update { it.copy(selectedStock = stock) }
        }

        fun onNotesChanged(notes: String) {
            _uiState.update { it.copy(notes = notes) }
        }

        fun onIconKeyChanged(iconKey: String?) {
            _uiState.update { it.copy(iconKey = iconKey) }
        }

        fun savePlantInstance() {
            val state = _uiState.value
            if (state.isSaving) return
            val gardenId = state.selectedGardenId
            val plantId = state.selectedPlantId
            if (gardenId.isNullOrBlank() || plantId.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = null, errorRes = R.string.create_plant_error_generic) }
                return
            }
            val parsedQty = parseOptionalPositiveQuantity(state.quantity)
            if (parsedQty.isInvalid) {
                _uiState.update { it.copy(errorMessage = null, errorRes = R.string.create_plant_error_invalid_quantity) }
                return
            }

            _uiState.update { it.copy(isSaving = true, errorMessage = null, errorRes = null) }
            viewModelScope.launch {
                try {
                    transactionRunner.runInTransaction {
                        createPlantInstance(buildNewPlantInstance(gardenId, plantId, parsedQty.value, state))
                        if (state.isPlanted) {
                            markLinkedPlanProgress(plantId, state)
                        }
                    }
                    _uiState.update { it.copy(isSaving = false, saveSuccess = true) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    val safe = com.mytuin.gardenplanner.ui.components.safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorRes = if (safe == null) R.string.create_plant_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    val safe = com.mytuin.gardenplanner.ui.components.safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorRes = if (safe == null) R.string.create_plant_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = null, errorRes = R.string.create_plant_error_save_failed) }
                }
            }
        }

        private suspend fun markLinkedPlanProgress(
            plantId: String,
            state: CreatePlantInstanceUiState,
        ) {
            val planId = initialPlanId?.takeIf { it.isNotBlank() } ?: return
            val targets = planRepository.observeTargetsForPlan(planId).firstOrNull().orEmpty()
            if (targets.isEmpty()) {
                completePlanOccurrence(planId, emptyList(), zoneId = activeGardenZoneId)
                return
            }
            val plantTargets = targets.filter { it.targetType == PlanTargetType.PLANT }
            val cultivarTargets = targets.filter { it.targetType == PlanTargetType.CULTIVAR }
            val hasCropTargets = plantTargets.isNotEmpty() || cultivarTargets.isNotEmpty()
            val matchesPlanCrop =
                !hasCropTargets ||
                    plantTargets.any { it.targetId == plantId } ||
                    cultivarTargets.any { it.targetId == state.selectedCultivarId }
            val matched =
                targets.filter { target ->
                    target.completedAt == null &&
                        when (target.targetType) {
                            PlanTargetType.PLANT -> target.targetId == plantId
                            PlanTargetType.CULTIVAR -> target.targetId == state.selectedCultivarId
                            PlanTargetType.GROWING_SPACE ->
                                matchesPlanCrop && target.targetId == state.selectedGrowingSpaceId
                            else -> false
                        }
                }
            matched.forEach { target ->
                completePlanTarget(planId, target.targetType, target.targetId)
            }
            val remaining = targets.count { it !in matched && it.completedAt == null }
            if (remaining == 0) {
                completePlanOccurrence(planId, targets, zoneId = activeGardenZoneId)
            } else if (matched.isNotEmpty()) {
                updatePlanStatus(planId, PlanningStatus.PARTIALLY_COMPLETED)
            }
        }

        private data class ParsedQuantity(
            val value: Int?,
            val isInvalid: Boolean = false,
        )

        private fun parseOptionalPositiveQuantity(raw: String): ParsedQuantity {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ParsedQuantity(value = null)
            val parsed = NumberInputParser.parsePositiveInt(trimmed)
            return if (parsed == null) ParsedQuantity(value = null, isInvalid = true) else ParsedQuantity(value = parsed)
        }

        private fun buildNewPlantInstance(
            gardenId: String,
            plantId: String,
            qty: Int?,
            state: CreatePlantInstanceUiState,
        ): NewPlantInstance {
            val knownDate = KnownDate(state.date)
            val pointGeometry =
                if (state.coordX != null && state.coordY != null) {
                    Geometry.Point(Coordinate(state.coordX, state.coordY))
                } else {
                    null
                }
            return NewPlantInstance(
                gardenId = gardenId,
                plantId = plantId,
                cultivarId = state.selectedCultivarId?.takeIf { it.isNotBlank() },
                growingSpaceId = state.selectedGrowingSpaceId?.takeIf { it.isNotBlank() },
                name = state.customName.trim().takeIf { it.isNotBlank() },
                quantity = qty,
                plannedDate = if (!state.isPlanted) knownDate else null,
                plantedDate = if (state.isPlanted) knownDate else null,
                plantingStock = state.selectedStock,
                lifecycle =
                    if (state.isPlanted) {
                        PlantInstanceLifecycle.PLANTED
                    } else {
                        PlantInstanceLifecycle.PLANNED
                    },
                geometry = pointGeometry,
                notes = state.notes.trim().takeIf { it.isNotBlank() },
                iconKey = state.iconKey,
            )
        }

        private companion object {
            const val TAG = "CreatePlantInstanceVM"
        }
    }
