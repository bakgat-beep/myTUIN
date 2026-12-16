package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList")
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
        private val initialPlantId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID]
        private val initialCultivarId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID]
        private val initialGrowingSpaceId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID]
        private val initialPlanId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID]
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
        private var cultivarLoadJob: Job? = null
        private var hasUserEditedDate = false
        private var activeGardenZoneId: ZoneId = ZoneOffset.UTC
        private var numericFactsByPlantId: Map<String, List<PlantNumericFact>> = emptyMap()
        private var cultivarsById: Map<String, Cultivar> = emptyMap()
        private var cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap()

        init {
            observeUnitPreferences()
            loadInitialData()
        }

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences.collect { prefs ->
                    _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                }
            }
        }

        private fun loadInitialData() {
            viewModelScope.launch {
                try {
                    val payload = fetchInitialPayload()
                    applyInitialPayload(payload)
                    val initialPlantIdResolved = payload.initialPlantIdResolved
                    if (initialPlantIdResolved != null) {
                        loadCultivars(initialPlantIdResolved, initialCultivarId)
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "Error loading initial data", e)
                    _uiState.update { it.copy(isLoading = false) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Error loading initial data", e)
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }

        private suspend fun fetchInitialPayload(): InitialPayload {
            val gardens = observeGardens().firstOrNull().orEmpty()
            val targetGarden = observeActiveGarden().firstOrNull()
            val targetGardenId = targetGarden?.id
            val plants = observePlants().firstOrNull().orEmpty().filter { it.isCatalogVisible() }
            val initialPlantIdResolved = (plants.firstOrNull { it.id == initialPlantId } ?: plants.firstOrNull())?.id
            numericFactsByPlantId = plantRepository.getAllNumericFacts().groupBy { it.plantId }
            cultivarsById = plantRepository.getAllCultivars().associateBy { it.id }
            cultivarOverridesById = plantKnowledgeWriteRepository.getAllCultivarOverrides().associateBy { it.cultivarId }
            val growingSpaces =
                if (targetGardenId != null) {
                    observeGrowingSpacesInGarden(targetGardenId).firstOrNull().orEmpty()
                } else {
                    emptyList()
                }
            val existingInstances =
                if (targetGardenId != null) {
                    observePlantInstancesInGarden(targetGardenId)
                        .firstOrNull()
                        .orEmpty()
                        .filter { it.status == RecordStatus.ACTIVE }
                } else {
                    emptyList()
                }
            return InitialPayload(
                gardens = gardens,
                targetGarden = targetGarden,
                plants = plants,
                initialPlantIdResolved = initialPlantIdResolved,
                growingSpaces = growingSpaces,
                existingInstances = existingInstances,
            )
        }

        private fun applyInitialPayload(payload: InitialPayload) {
            val resolvedZone = payload.targetGarden.resolvedZoneId()
            activeGardenZoneId = resolvedZone
            val gardenToday = Instant.ofEpochMilli(clock.nowMillis()).atZone(resolvedZone).toLocalDate()
            _uiState.update { state ->
                val updated =
                    state.copy(
                        isLoading = false,
                        gardens = payload.gardens,
                        selectedGardenId = payload.targetGarden?.id,
                        plants = payload.plants,
                        selectedPlantId = payload.initialPlantIdResolved,
                        growingSpaces = payload.growingSpaces,
                        selectedGrowingSpaceId = initialGrowingSpaceId,
                        existingInstances = payload.existingInstances,
                        coordX = initialCoordX,
                        coordY = initialCoordY,
                        date = if (hasUserEditedDate) state.date else gardenToday,
                    )
                withComputedCapacity(updated)
            }
        }

        private data class InitialPayload(
            val gardens: List<Garden>,
            val targetGarden: Garden?,
            val plants: List<Plant>,
            val initialPlantIdResolved: String?,
            val growingSpaces: List<GrowingSpace>,
            val existingInstances: List<PlantInstance>,
        )

        fun onPlantSelected(plantId: String) {
            _uiState.update { current ->
                withComputedCapacity(current.copy(selectedPlantId = plantId, selectedCultivarId = null))
            }
            loadCultivars(plantId, preselectCultivarId = null)
        }

        private fun loadCultivars(
            plantId: String,
            preselectCultivarId: String?,
        ) {
            cultivarLoadJob?.cancel()
            cultivarLoadJob =
                viewModelScope.launch {
                    val cultivars = observeCultivarsForPlant(plantId).firstOrNull().orEmpty().filter { it.isCatalogVisible() }
                    val matchedId = preselectCultivarId?.takeIf { target -> cultivars.any { it.id == target } }
                    _uiState.update { state ->
                        if (state.selectedPlantId != plantId) {
                            state
                        } else {
                            val updated =
                                state.copy(
                                    cultivars = cultivars,
                                    selectedCultivarId = matchedId ?: state.selectedCultivarId,
                                )
                            withComputedCapacity(updated)
                        }
                    }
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
                withComputedCapacity(current.copy(quantity = qty))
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

        fun savePlantInstance() {
            val state = _uiState.value
            if (state.isSaving) return
            val gardenId = state.selectedGardenId
            val plantId = state.selectedPlantId
            if (gardenId.isNullOrBlank() || plantId.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = "Please select a plant.") }
                return
            }
            val parsedQty = parseOptionalPositiveQuantity(state.quantity)
            if (parsedQty.isInvalid) {
                _uiState.update { it.copy(errorMessage = "Quantity must be a positive whole number.") }
                return
            }

            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            viewModelScope.launch {
                try {
                    transactionRunner.runInTransaction {
                        createPlantInstance(buildNewPlantInstance(gardenId, plantId, parsedQty.value, state))
                        markLinkedPlanProgress(plantId, state)
                    }
                    _uiState.update { it.copy(isSaving = false, saveSuccess = true) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save plant instance", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = "Failed to save") }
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
            val matched =
                targets.filter { target ->
                    target.completedAt == null &&
                        when (target.targetType) {
                            PlanTargetType.PLANT -> target.targetId == plantId
                            PlanTargetType.CULTIVAR -> target.targetId == state.selectedCultivarId
                            PlanTargetType.GROWING_SPACE -> target.targetId == state.selectedGrowingSpaceId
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
            )
        }

        private companion object {
            const val TAG = "CreatePlantInstanceVM"
        }
    }
