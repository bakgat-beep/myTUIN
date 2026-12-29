package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.model.garden.NewGrowingSpace
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@HiltViewModel
class CreateGrowingSpaceViewModel
    @Inject
    @Suppress("LongParameterList")
    constructor(
        savedStateHandle: SavedStateHandle,
        private val createGrowingSpace: CreateGrowingSpace,
        private val createGarden: CreateGarden,
        private val observeActiveGarden: ObserveActiveGarden,
        private val observeGardens: ObserveGardens,
        private val setActiveGarden: SetActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val observeAreasInGarden: ObserveAreasInGarden,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val initialGardenId: String? = savedStateHandle[Routes.CREATE_GROWING_SPACE_ARG_GARDEN_ID]
        private val initialAreaId: String? =
            savedStateHandle
                .get<String>(Routes.CREATE_GROWING_SPACE_ARG_AREA_ID)
                ?.takeIf { it.isNotBlank() && it !in PLACEHOLDER_IDS }
        private var resolvedGardenId: String? =
            initialGardenId?.takeIf { it.isNotBlank() && it !in PLACEHOLDER_IDS }
        private val gardenResolutionMutex = Mutex()

        private val _uiState =
            MutableStateFlow(
                CreateGrowingSpaceUiState(initialAreaId = initialAreaId),
            )
        val uiState: StateFlow<CreateGrowingSpaceUiState> = _uiState.asStateFlow()

        init {
            viewModelScope.launch {
                val existingGardenId = resolveExistingGardenId() ?: return@launch
                observeAreasInGarden(existingGardenId)
                    .catch { e -> Log.w(TAG, "Failed to observe areas in $existingGardenId", e) }
                    .collect { areas ->
                        _uiState.update { it.copy(areas = areas) }
                    }
            }
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .catch { e -> Log.w(TAG, "Failed to observe display preferences", e) }
                    .collect { prefs ->
                        _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                    }
            }
        }

        private suspend fun resolveExistingGardenId(): String? =
            gardenResolutionMutex.withLock {
                resolvedGardenId?.let { return@withLock it }
                val activeGarden = observeActiveGarden().firstOrNull()
                if (activeGarden != null) {
                    resolvedGardenId = activeGarden.id
                    return@withLock activeGarden.id
                }
                val anyGarden = observeGardens().firstOrNull()?.firstOrNull()
                if (anyGarden != null) {
                    setActiveGarden(anyGarden.id)
                    resolvedGardenId = anyGarden.id
                    return@withLock anyGarden.id
                }
                null
            }

        private suspend fun resolveOrCreateTargetGardenId(defaultGardenName: String): String =
            resolveExistingGardenId() ?: gardenResolutionMutex.withLock {
                resolvedGardenId?.let { return@withLock it }
                val newId = createGarden(NewGarden(name = defaultGardenName))
                setActiveGarden(newId)
                resolvedGardenId = newId
                newId
            }

        fun save(
            formData: GrowingSpaceFormData,
            autoPlaceOnMap: Boolean = false,
            defaultGardenName: String = "",
        ) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, saveError = false) }
            viewModelScope.launch {
                try {
                    val targetGardenId = resolveOrCreateTargetGardenId(defaultGardenName)
                    val explicitGeometry = (formData.geometryEdit as? GeometryEdit.Replace)?.geometry
                    val geometry =
                        explicitGeometry ?: if (autoPlaceOnMap) {
                            computeAutoPlacementGeometry(targetGardenId, formData)
                        } else {
                            null
                        }
                    val id =
                        createGrowingSpace(
                            NewGrowingSpace(
                                gardenId = targetGardenId,
                                name = formData.fields.name,
                                spaceType = formData.fields.spaceType,
                                geometry = geometry,
                                lengthMetres = formData.fields.lengthMetres,
                                widthMetres = formData.fields.widthMetres,
                                heightMetres = formData.fields.heightMetres,
                                diameterMetres = formData.fields.diameterMetres,
                                areaSquareMetres = formData.fields.areaSquareMetres,
                                volumeCubicMetres = formData.fields.volumeCubicMetres,
                                description = formData.fields.description,
                                areaId = formData.fields.areaId,
                                notes = formData.fields.notes,
                            ),
                        )
                    _uiState.update { it.copy(isSaving = false, savedSpaceId = id) }
                } catch (e: DomainError) {
                    Log.e(TAG, "Failed to create growing space", e)
                    _uiState.update { it.copy(isSaving = false, saveError = true) }
                } catch (e: IllegalArgumentException) {
                    Log.e(TAG, "Failed to create growing space", e)
                    _uiState.update { it.copy(isSaving = false, saveError = true) }
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Failed to create growing space", e)
                    _uiState.update { it.copy(isSaving = false, saveError = true) }
                }
            }
        }

        private suspend fun computeAutoPlacementGeometry(
            gardenId: String,
            formData: GrowingSpaceFormData,
        ): com.mytuin.gardenplanner.domain.model.garden.Geometry {
            val occupied =
                growingSpaceRepository
                    .observeGrowingSpacesInGarden(gardenId)
                    .firstOrNull()
                    .orEmpty()
                    .mapNotNull { it.geometry }
            val fallbackSize = formData.fields.diameterMetres?.takeIf { it > MIN_AUTO_DIM_M }
            val width = formData.fields.widthMetres?.takeIf { it > MIN_AUTO_DIM_M } ?: fallbackSize ?: DEFAULT_AUTO_WIDTH_M
            val length = formData.fields.lengthMetres?.takeIf { it > MIN_AUTO_DIM_M } ?: fallbackSize ?: DEFAULT_AUTO_LENGTH_M
            return MapEditorGeometryOps.nextNonOverlappingRect(occupied, width, length)
        }

        fun onSavedHandled() {
            _uiState.update { it.copy(savedSpaceId = null) }
        }

        private companion object {
            const val TAG = "CreateGrowingSpaceVM"
            const val MIN_AUTO_DIM_M = 0.2
            const val DEFAULT_AUTO_WIDTH_M = 1.5
            const val DEFAULT_AUTO_LENGTH_M = 2.0
            val PLACEHOLDER_IDS = setOf("active", "{gardenId}", "null")
        }
    }
