package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceFields
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceGeometry
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EditGrowingSpaceViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeGrowingSpace: ObserveGrowingSpace,
        observeAreasInGarden: ObserveAreasInGarden,
        private val updateGrowingSpaceFields: UpdateGrowingSpaceFields,
        private val updateGrowingSpaceGeometry: UpdateGrowingSpaceGeometry,
        displayPreferencesRepository: DisplayPreferencesRepository,
        private val transactionRunner: TransactionRunner,
    ) : ViewModel() {
        private val growingSpaceId: String =
            checkNotNull(savedStateHandle[Routes.EDIT_GROWING_SPACE_ARG_ID]) {
                "EditGrowingSpaceViewModel requires growingSpaceId nav argument"
            }

        private val observeGrowingSpace: ObserveGrowingSpace = observeGrowingSpace
        private val observeAreasInGarden: ObserveAreasInGarden = observeAreasInGarden
        private val displayPreferencesRepository: DisplayPreferencesRepository = displayPreferencesRepository

        private val _uiState = MutableStateFlow(EditGrowingSpaceUiState())
        val uiState: StateFlow<EditGrowingSpaceUiState> = _uiState.asStateFlow()
        private var observeJob: Job? = null

        init {
            observeSpaceData()
        }

        fun retry() {
            _uiState.update { it.copy(isLoading = true, loadError = false) }
            observeSpaceData()
        }

        private fun observeSpaceData() {
            observeJob?.cancel()
            observeJob =
                viewModelScope.launch {
                    val spaceFlow = observeGrowingSpace(growingSpaceId)
                    val areasFlow =
                        spaceFlow.flatMapLatest { space ->
                            if (space == null) flowOf(emptyList()) else observeAreasInGarden(space.gardenId)
                        }
                    combine(
                        spaceFlow,
                        areasFlow,
                        displayPreferencesRepository.preferences,
                    ) { space, areas, prefs -> Triple(space, areas, prefs.unitSystem) }
                        .catch { e ->
                            Log.w(TAG, "Failed to observe growing space $growingSpaceId", e)
                            _uiState.update { it.copy(isLoading = false, loadError = true) }
                        }.collect { (space, areas, unitSystem) ->
                            _uiState.update {
                                it.copy(
                                    space = space,
                                    areas = areas,
                                    unitSystem = unitSystem,
                                    isLoading = false,
                                    loadError = space == null,
                                )
                            }
                        }
                }
        }

        fun save(formData: GrowingSpaceFormData) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, saveError = false) }
            viewModelScope.launch {
                try {
                    transactionRunner.runInTransaction {
                        updateGrowingSpaceFields(growingSpaceId, formData.fields)
                        when (val edit = formData.geometryEdit) {
                            is GeometryEdit.Unchanged -> Unit
                            is GeometryEdit.Replace ->
                                updateGrowingSpaceGeometry(
                                    growingSpaceId = growingSpaceId,
                                    newGeometry = edit.geometry,
                                    reason = "Edited via form",
                                )
                        }
                    }
                    _uiState.update { it.copy(isSaving = false, savedEvent = true) }
                } catch (e: DomainError) {
                    handleSaveError(e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError(e)
                } catch (e: IllegalStateException) {
                    handleSaveError(e)
                }
            }
        }

        private fun handleSaveError(error: Throwable) {
            Log.w(TAG, "Failed to save growing space", error)
            _uiState.update { it.copy(isSaving = false, saveError = true) }
        }

        fun onSavedHandled() {
            _uiState.update { it.copy(savedEvent = false) }
        }

        private companion object {
            const val TAG = "EditGrowingSpaceVM"
        }
    }
