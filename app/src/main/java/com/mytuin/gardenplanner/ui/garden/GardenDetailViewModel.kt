package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.repository.CountryRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.time.Clock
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
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGardenLocation
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
        private val gardenRepository: GardenRepository,
        private val createAreaUseCase: CreateArea,
        private val updateAreaUseCase: UpdateArea,
        private val archiveAreaUseCase: ArchiveArea,
        private val restoreAreaUseCase: RestoreArea,
        private val clock: Clock,
        countryRepository: CountryRepository,
    ) : ViewModel() {
        private val gardenId: String =
            checkNotNull(savedStateHandle[Routes.GARDEN_DETAIL_ARG_GARDEN_ID]) {
                "GardenDetailViewModel requires gardenId nav argument"
            }

        private val showArchivedAreas = MutableStateFlow(false)
        private val _uiState = MutableStateFlow(GardenDetailUiState())
        val uiState: StateFlow<GardenDetailUiState> = _uiState.asStateFlow()

        private var priorLocation: NewGardenLocation? = null

        init {
            val countriesDeferred =
                viewModelScope.async {
                    try {
                        countryRepository.getCountries()
                    } catch (e: DomainError) {
                        Log.w(TAG, "Failed to load countries", e)
                        emptyList()
                    } catch (e: java.io.IOException) {
                        Log.w(TAG, "Failed to load countries", e)
                        emptyList()
                    }
                }

            val areaInputsFlow =
                combine(
                    observeAreasInGarden(gardenId, includeArchived = true),
                    observeGrowingSpacesInGarden(gardenId),
                    observeSpatialObjectsInGarden(gardenId),
                    showArchivedAreas,
                ) { allAreas, spaces, spatialObjects, showArchived ->
                    AreaSummaryInputs(allAreas, spaces, spatialObjects, showArchived)
                }

            viewModelScope.launch {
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
                    val countries = countriesDeferred.await()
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
                _uiState.update { it.copy(editDetailsError = "Garden name cannot be empty") }
                return
            }
            val cleanedDesc = description?.trim()?.ifEmpty { null }
            viewModelScope.launch {
                try {
                    gardenRepository.updateDetails(
                        id = gardenId,
                        name = trimmed,
                        description = cleanedDesc,
                        updatedAt = clock.nowMillis(),
                    )
                    _uiState.update { it.copy(showEditDetailsDialog = false, editDetailsError = null) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update garden details", e)
                    _uiState.update { it.copy(editDetailsError = e.message ?: "Unable to update details") }
                }
            }
        }

        fun activateGarden() {
            viewModelScope.launch {
                try {
                    gardenRepository.updateStatus(
                        id = gardenId,
                        status = RecordStatus.ACTIVE,
                        updatedAt = clock.nowMillis(),
                    )
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to activate garden $gardenId", e)
                }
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
                _uiState.update { it.copy(areaError = "Area name cannot be empty") }
                return
            }
            val cleanedDesc = description?.trim()?.ifEmpty { null }
            viewModelScope.launch {
                try {
                    createAreaUseCase(
                        NewArea(
                            gardenId = gardenId,
                            name = trimmed,
                            areaType = areaType,
                            description = cleanedDesc,
                        ),
                    )
                    _uiState.update { it.copy(showAddAreaDialog = false, areaError = null) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to create area", e)
                    _uiState.update { it.copy(areaError = e.message ?: "Unable to create area") }
                }
            }
        }

        fun archiveArea(areaId: String) {
            viewModelScope.launch {
                try {
                    archiveAreaUseCase(areaId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive area $areaId", e)
                }
            }
        }

        fun restoreArea(areaId: String) {
            viewModelScope.launch {
                try {
                    restoreAreaUseCase(areaId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to restore area $areaId", e)
                }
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
                _uiState.update { it.copy(editAreaError = "Area name cannot be empty") }
                return
            }
            viewModelScope.launch {
                try {
                    updateAreaUseCase.updateFields(
                        areaId = areaId,
                        name = trimmed,
                        areaType = areaType,
                        description = description,
                    )
                    _uiState.update { it.copy(editingArea = null, editAreaError = null) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update area $areaId", e)
                    _uiState.update { it.copy(editAreaError = e.message ?: "Unable to update area") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update area $areaId", e)
                    _uiState.update { it.copy(editAreaError = e.message ?: "Unable to update area") }
                }
            }
        }

        fun saveLocation(newLocation: NewGardenLocation) {
            if (_uiState.value.isEditSaving) return
            val prior = priorLocation ?: return
            _uiState.update { it.copy(isEditSaving = true, editSaveError = false) }
            viewModelScope.launch {
                try {
                    updateGardenLocation(gardenId, newLocation)
                    _uiState.update {
                        it.copy(
                            isEditSaving = false,
                            isEditSheetOpen = false,
                            savedEvent = GardenDetailUiState.SavedEvent(prior),
                        )
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update {
                        it.copy(isEditSaving = false, editSaveError = true)
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update {
                        it.copy(isEditSaving = false, editSaveError = true)
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update {
                        it.copy(isEditSaving = false, editSaveError = true)
                    }
                }
            }
        }

        fun onSavedEventHandled() {
            _uiState.update { it.copy(savedEvent = null) }
        }

        fun setAsActive() {
            viewModelScope.launch {
                try {
                    setActiveGarden(gardenId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to set garden $gardenId as active", e)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to set garden $gardenId as active", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to set garden $gardenId as active", e)
                }
            }
        }

        fun archive() {
            viewModelScope.launch {
                try {
                    archiveGarden(gardenId)
                    if (_uiState.value.isActiveGarden) {
                        setActiveGarden(null)
                    }
                    _uiState.update { it.copy(isArchived = true, archiveError = false) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive garden $gardenId", e)
                    _uiState.update { it.copy(archiveError = true) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to archive garden $gardenId", e)
                    _uiState.update { it.copy(archiveError = true) }
                }
            }
        }

        fun undoLocation() {
            val event = _uiState.value.savedEvent ?: return
            viewModelScope.launch {
                try {
                    updateGardenLocation(gardenId, event.priorLocation)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to undo location update", e)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to undo location update", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to undo location update", e)
                }
            }
        }

        private fun Garden.toNewGardenLocation(): NewGardenLocation =
            NewGardenLocation(
                countryCode = countryCode,
                region = region,
                locality = locality,
                latitude = latitude,
                longitude = longitude,
                timezone = timezone,
                hemisphere = hemisphere,
            )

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
