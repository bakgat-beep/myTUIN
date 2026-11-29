package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GrowingSpacesListViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        observeActiveGarden: ObserveActiveGarden,
        displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val rawGardenId: String? = savedStateHandle[Routes.GROWING_SPACES_ARG_GARDEN_ID]

        private val spacesFlow =
            if (rawGardenId.isNullOrBlank() || rawGardenId == "active") {
                observeActiveGarden().flatMapLatest { garden ->
                    val gardenId = garden?.id
                    if (gardenId == null) {
                        flowOf(emptyList())
                    } else {
                        observeGrowingSpacesInGarden(gardenId)
                    }
                }
            } else {
                observeGrowingSpacesInGarden(rawGardenId)
            }

        val uiState: StateFlow<GrowingSpacesListUiState> =
            combine(spacesFlow, displayPreferencesRepository.preferences) { spaces, prefs ->
                if (spaces.isEmpty()) {
                    GrowingSpacesListUiState.NoSpaces
                } else {
                    GrowingSpacesListUiState.Ready(spaces = spaces, unitSystem = prefs.unitSystem)
                }
            }.catch { emit(GrowingSpacesListUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = GrowingSpacesListUiState.Loading,
                )
    }
