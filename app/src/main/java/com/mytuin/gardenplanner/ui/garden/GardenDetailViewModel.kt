package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.toNewGardenLocation
import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.repository.CountryRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ActivateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGardenDetails
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGardenLocation
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.launchHandlingErrors
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class GardenDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeGarden: ObserveGarden,
        observeActiveGarden: ObserveActiveGarden,
        observeAreasInGarden: ObserveAreasInGarden,
        observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden,
        private val setActiveGarden: SetActiveGarden,
        private val archiveGarden: ArchiveGarden,
        private val updateGardenLocation: UpdateGardenLocation,
        private val updateGardenDetails: UpdateGardenDetails,
        private val activateGardenUseCase: ActivateGarden,
        private val createAreaUseCase: CreateArea,
        private val updateAreaUseCase: UpdateArea,
        private val archiveAreaUseCase: ArchiveArea,
        private val restoreAreaUseCase: RestoreArea,
        countryRepository: CountryRepository,
    ) : ViewModel() {
        private val gardenId: String =
            checkNotNull(savedStateHandle[Routes.GARDEN_DETAIL_ARG_GARDEN_ID]) {
                "GardenDetailViewModel requires gardenId nav argument"
            }

        private val observeGarden: ObserveGarden = observeGarden
        private val observeActiveGarden: ObserveActiveGarden = observeActiveGarden
        private val observeAreasInGarden: ObserveAreasInGarden = observeAreasInGarden
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden = observeGrowingSpacesInGarden
        private val observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden = observeSpatialObjectsInGarden
        private val countryRepository: CountryRepository = countryRepository

        private val showArchivedAreas = MutableStateFlow(false)
        private val _uiState = MutableStateFlow(GardenDetailUiState())
        val uiState: StateFlow<GardenDetailUiState> = _uiState.asStateFlow()

        private var priorLocation: NewGardenLocation? = null
        private var observeJob: Job? = null

        init {
            observeGardenData()
        }

        fun retry() {
            _uiState.update { it.copy(isLoading = true, loadError = false) }
            observeGardenData()
        }

        private fun observeGardenData() {
            observeJob?.cancel()
            val areaInputsFlow =
                combine(
                    observeAreasInGarden(gardenId, includeArchived = true),
                    observeGrowingSpacesInGarden(gardenId),
                    observeSpatialObjectsInGarden(gardenId),
                    showArchivedAreas,
                ) { allAreas, spaces, spatialObjects, showArchived ->
                    AreaSummaryInputs(allAreas, spaces, spatialObjects, showArchived)
                }

            observeJob =
                viewModelScope.launch {
                    val countriesDeferred =
                        async {
                            runSuspendCatching { countryRepository.getCountries() }
                                .onFailure { e -> Log.w(TAG, "Failed to load countries", e) }
                                .getOrDefault(emptyList())
                        }
                    combine(
                        observeGarden(gardenId),
                        observeActiveGarden(),
                        areaInputsFlow,
                    ) { garden, activeGarden, areaInputs ->
                        Triple(garden, activeGarden?.id == gardenId, areaInputs)
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe garden $gardenId", e)
                        _uiState.update { it.copy(isLoading = false, loadError = true) }
                    }.collect { (garden, isActive, areaInputs) ->
                        applyGardenSnapshot(
                            garden = garden,
                            isActive = isActive,
                            areaInputs = areaInputs,
                            countries = countriesDeferred.await(),
                        )
                    }
                }
        }

        private fun applyGardenSnapshot(
            garden: Garden?,
            isActive: Boolean,
            areaInputs: AreaSummaryInputs,
            countries: List<Country>,
        ) {
            val visibleAreas =
                if (areaInputs.showArchived) {
                    areaInputs.areas
                } else {
                    areaInputs.areas.filter { it.status != RecordStatus.ARCHIVED }
                }
            val hasArchived = areaInputs.areas.any { it.status == RecordStatus.ARCHIVED }
            val childCounts = computeChildCounts(areaInputs.areas, areaInputs.spaces, areaInputs.spatialObjects)
            _uiState.update {
                it.copy(
                    garden = garden,
                    areas = visibleAreas,
                    hasArchivedAreas = hasArchived,
                    showArchivedAreas = areaInputs.showArchived,
                    areaChildCounts = childCounts,
                    isActiveGarden = isActive,
                    countries = countries,
                    isLoading = false,
                    loadError = garden == null,
                )
            }
        }

        private fun computeChildCounts(
            areas: List<Area>,
            spaces: List<GrowingSpace>,
            spatialObjects: List<SpatialObject>,
        ): Map<String, AreaChildCounts> {
            val spaceCounts = spaces.mapNotNull { it.areaId }.groupingBy { it }.eachCount()
            val objectCounts = spatialObjects.mapNotNull { it.areaId }.groupingBy { it }.eachCount()
            return areas.associate { area ->
                area.id to
                    AreaChildCounts(
                        spaceCount = spaceCounts[area.id] ?: 0,
                        spatialObjectCount = objectCounts[area.id] ?: 0,
                    )
            }
        }

        fun openEditSheet() {
            val garden = _uiState.value.garden ?: return
            priorLocation = garden.toNewGardenLocation()
            _uiState.update {
                it.copy(
                    isEditSheetOpen = true,
                    isEditSaving = false,
                    editSaveError = false,
                )
            }
        }

        fun closeEditSheet() {
            _uiState.update {
                it.copy(
                    isEditSheetOpen = false,
                    isEditSaving = false,
                    editSaveError = false,
                )
            }
        }

        fun openEditDetailsDialog() {
            _uiState.update { it.copy(showEditDetailsDialog = true, editDetailsError = null) }
        }

        fun closeEditDetailsDialog() {
            _uiState.update { it.copy(showEditDetailsDialog = false, editDetailsError = null) }
        }

        fun saveGardenDetails(
            name: String,
            description: String?,
        ) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(editDetailsError = GardenDetailError.GARDEN_NAME_EMPTY) }
                return
            }
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to update garden details",
                onError = { _uiState.update { it.copy(editDetailsError = GardenDetailError.UPDATE_DETAILS_FAILED) } },
            ) {
                updateGardenDetails(
                    gardenId = gardenId,
                    name = trimmed,
                    description = description,
                )
                _uiState.update { it.copy(showEditDetailsDialog = false, editDetailsError = null) }
            }
        }

        fun activateGarden() {
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to activate garden $gardenId",
                onError = { _uiState.update { it.copy(actionError = GardenDetailError.ACTIVATE_FAILED) } },
            ) {
                activateGardenUseCase(gardenId)
            }
        }

        fun openAddAreaDialog() {
            _uiState.update { it.copy(showAddAreaDialog = true, areaError = null) }
        }

        fun closeAddAreaDialog() {
            _uiState.update { it.copy(showAddAreaDialog = false, areaError = null) }
        }

        fun createArea(
            name: String,
            areaType: AreaType,
            description: String?,
        ) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(areaError = GardenDetailError.AREA_NAME_EMPTY) }
                return
            }
            val cleanedDesc = description?.trim()?.ifEmpty { null }
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to create area",
                onError = { _uiState.update { it.copy(areaError = GardenDetailError.AREA_CREATE_FAILED) } },
            ) {
                createAreaUseCase(
                    NewArea(
                        gardenId = gardenId,
                        name = trimmed,
                        areaType = areaType,
                        description = cleanedDesc,
                    ),
                )
                _uiState.update { it.copy(showAddAreaDialog = false, areaError = null) }
            }
        }

        fun archiveArea(areaId: String) {
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to archive area $areaId",
                onError = { _uiState.update { it.copy(actionError = GardenDetailError.AREA_ARCHIVE_FAILED) } },
            ) {
                archiveAreaUseCase(areaId)
            }
        }

        fun restoreArea(areaId: String) {
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to restore area $areaId",
                onError = { _uiState.update { it.copy(actionError = GardenDetailError.AREA_RESTORE_FAILED) } },
            ) {
                restoreAreaUseCase(areaId)
            }
        }

        fun toggleShowArchivedAreas() {
            showArchivedAreas.value = !showArchivedAreas.value
        }

        fun openEditAreaDialog(area: Area) {
            _uiState.update { it.copy(editingArea = area, editAreaError = null) }
        }

        fun closeEditAreaDialog() {
            _uiState.update { it.copy(editingArea = null, editAreaError = null) }
        }

        fun saveEditedArea(
            areaId: String,
            name: String,
            areaType: AreaType,
            description: String?,
        ) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(editAreaError = GardenDetailError.AREA_NAME_EMPTY) }
                return
            }
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to update area $areaId",
                onError = { _uiState.update { it.copy(editAreaError = GardenDetailError.AREA_UPDATE_FAILED) } },
            ) {
                updateAreaUseCase.updateFields(
                    areaId = areaId,
                    name = trimmed,
                    areaType = areaType,
                    description = description,
                )
                _uiState.update { it.copy(editingArea = null, editAreaError = null) }
            }
        }

        fun saveLocation(newLocation: NewGardenLocation) {
            if (_uiState.value.isEditSaving) return
            val prior = priorLocation ?: return
            _uiState.update { it.copy(isEditSaving = true, editSaveError = false) }
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to update location",
                onError = { _uiState.update { it.copy(isEditSaving = false, editSaveError = true) } },
            ) {
                updateGardenLocation(gardenId, newLocation)
                _uiState.update {
                    it.copy(
                        isEditSaving = false,
                        isEditSheetOpen = false,
                        savedEvent = GardenDetailUiState.SavedEvent(prior),
                    )
                }
            }
        }

        fun onSavedEventHandled() {
            _uiState.update { it.copy(savedEvent = null) }
        }

        fun clearActionError() {
            _uiState.update { it.copy(actionError = null) }
        }

        fun setAsActive() {
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to set garden $gardenId as active",
                onError = { _uiState.update { it.copy(actionError = GardenDetailError.SET_ACTIVE_FAILED) } },
            ) {
                setActiveGarden(gardenId)
            }
        }

        fun archive() {
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to archive garden $gardenId",
                onError = { _uiState.update { it.copy(archiveError = true) } },
            ) {
                val wasActive = observeActiveGarden().first()?.id == gardenId
                if (wasActive) {
                    setActiveGarden(null)
                }
                try {
                    archiveGarden(gardenId)
                } catch (e: Exception) {
                    if (wasActive) {
                        try {
                            setActiveGarden(gardenId)
                        } catch (restoreErr: CancellationException) {
                            throw restoreErr
                        } catch (restoreErr: Exception) {
                            Log.w(TAG, "Failed to restore active garden $gardenId", restoreErr)
                        }
                    }
                    throw e
                }
                _uiState.update { it.copy(isArchived = true, archiveError = false) }
            }
        }

        fun undoLocation(prior: NewGardenLocation? = null) {
            val targetLocation = prior ?: _uiState.value.savedEvent?.priorLocation ?: return
            launchHandlingErrors(
                tag = TAG,
                logMessage = "Failed to undo location update",
                onError = { _uiState.update { it.copy(actionError = GardenDetailError.LOCATION_UNDO_FAILED) } },
            ) {
                updateGardenLocation(gardenId, targetLocation)
            }
        }

        private data class AreaSummaryInputs(
            val areas: List<Area>,
            val spaces: List<GrowingSpace>,
            val spatialObjects: List<SpatialObject>,
            val showArchived: Boolean,
        )

        private companion object {
            const val TAG = "GardenDetailViewModel"
        }
    }
