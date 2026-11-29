package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstance
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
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
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val planRepository: PlanRepository,
        private val completePlanTarget: CompletePlanTarget,
        private val updatePlanStatus: UpdatePlanStatus,
        private val completePlanOccurrence: CompletePlanOccurrence,
        private val transactionRunner: TransactionRunner,
    ) : ViewModel() {
        private val initialPlantId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID]
        private val initialCultivarId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID]
        private val initialGrowingSpaceId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID]
        private val initialPlanId: String? = savedStateHandle[Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID]
        private val initialCoordX: Double? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X)?.toDoubleOrNull()
        private val initialCoordY: Double? =
            savedStateHandle.get<String>(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y)?.toDoubleOrNull()

        private val _uiState = MutableStateFlow(CreatePlantInstanceUiState())
        val uiState: StateFlow<CreatePlantInstanceUiState> = _uiState.asStateFlow()
        private var cultivarLoadJob: Job? = null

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
                    val gardens = observeGardens().firstOrNull().orEmpty()
                    val targetGarden = observeActiveGarden().firstOrNull()
                    val targetGardenId = targetGarden?.id

                    val plants =
                        observePlants()
                            .firstOrNull()
                            .orEmpty()
                            .filter { it.isCatalogVisible() }
                    val initialPlant = plants.firstOrNull { it.id == initialPlantId } ?: plants.firstOrNull()
                    val initialPlantIdResolved = initialPlant?.id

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

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            gardens = gardens,
                            selectedGardenId = targetGardenId,
                            plants = plants,
                            selectedPlantId = initialPlantIdResolved,
                            growingSpaces = growingSpaces,
                            selectedGrowingSpaceId = initialGrowingSpaceId,
                            existingInstances = existingInstances,
                            coordX = initialCoordX,
                            coordY = initialCoordY,
                        )
                    }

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

        fun onPlantSelected(plantId: String) {
            _uiState.update { it.copy(selectedPlantId = plantId, selectedCultivarId = null) }
            loadCultivars(plantId, preselectCultivarId = null)
        }

        private fun loadCultivars(
            plantId: String,
            preselectCultivarId: String?,
        ) {
            cultivarLoadJob?.cancel()
            cultivarLoadJob =
                viewModelScope.launch {
                    val cultivars = observeCultivarsForPlant(plantId).firstOrNull().orEmpty()
                    val matchedId = preselectCultivarId?.takeIf { target -> cultivars.any { it.id == target } }
                    _uiState.update { state ->
                        if (state.selectedPlantId != plantId) {
                            state
                        } else {
                            state.copy(
                                cultivars = cultivars,
                                selectedCultivarId = matchedId ?: state.selectedCultivarId,
                            )
                        }
                    }
                }
        }

        fun onCultivarSelected(cultivarId: String?) {
            _uiState.update { it.copy(selectedCultivarId = cultivarId) }
        }

        fun onGrowingSpaceSelected(growingSpaceId: String?) {
            _uiState.update { current ->
                val spaceChanged = current.selectedGrowingSpaceId != growingSpaceId
                current.copy(
                    selectedGrowingSpaceId = growingSpaceId,
                    coordX = if (spaceChanged) null else current.coordX,
                    coordY = if (spaceChanged) null else current.coordY,
                )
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
            _uiState.update { it.copy(quantity = qty) }
        }

        fun onIsPlantedChanged(isPlanted: Boolean) {
            _uiState.update { it.copy(isPlanted = isPlanted) }
        }

        fun onDateChanged(date: LocalDate) {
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
                completePlanOccurrence(planId, emptyList())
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
                completePlanOccurrence(planId, targets)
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
            val parsed = trimmed.toIntOrNull()?.takeIf { it > 0 }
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
