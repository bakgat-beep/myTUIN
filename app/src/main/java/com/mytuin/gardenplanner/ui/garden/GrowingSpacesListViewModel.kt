package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GrowingSpacesListViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        observeAreasInGarden: ObserveAreasInGarden,
        observeActiveGarden: ObserveActiveGarden,
        displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val rawGardenId: String? = savedStateHandle[Routes.GROWING_SPACES_ARG_GARDEN_ID]
        private val selectedAreaFilter = MutableStateFlow<String?>(null)
        private val retryTrigger = MutableStateFlow(0)

        private val gardenIdFlow =
            if (rawGardenId.isNullOrBlank() || rawGardenId == "active") {
                observeActiveGarden().map { it?.id }
            } else {
                flowOf(rawGardenId)
            }

        private val spacesFlow =
            gardenIdFlow.flatMapLatest { gardenId ->
                if (gardenId == null) flowOf(emptyList()) else observeGrowingSpacesInGarden(gardenId)
            }

        private val areasFlow =
            gardenIdFlow.flatMapLatest { gardenId ->
                if (gardenId == null) flowOf(emptyList()) else observeAreasInGarden(gardenId)
            }

        val uiState: StateFlow<GrowingSpacesListUiState> =
            retryTrigger
                .flatMapLatest {
                    combine(
                        spacesFlow,
                        areasFlow,
                        selectedAreaFilter,
                        displayPreferencesRepository.preferences,
                    ) { spaces, areas, filter, prefs ->
                        if (spaces.isEmpty()) {
                            GrowingSpacesListUiState.NoSpaces
                        } else {
                            val activeAreaIds = areas.map { it.id }.toSet()
                            val normalizedFilter =
                                when {
                                    filter == null -> null
                                    filter == GrowingSpacesListUiState.UNASSIGNED_AREA_FILTER -> filter
                                    filter in activeAreaIds -> filter
                                    else -> null
                                }
                            val filtered =
                                when (normalizedFilter) {
                                    null -> spaces
                                    GrowingSpacesListUiState.UNASSIGNED_AREA_FILTER -> spaces.filter { it.areaId == null }
                                    else -> spaces.filter { it.areaId == normalizedFilter }
                                }
                            GrowingSpacesListUiState.Ready(
                                spaces = filtered,
                                areas = areas,
                                selectedAreaFilter = normalizedFilter,
                                hasUnassignedSpaces = spaces.any { it.areaId == null },
                                unitSystem = prefs.unitSystem,
                            )
                        }
                    }.catch { e ->
                        Log.w("GrowingSpacesListVM", "Failed to observe growing spaces", e)
                        emit(GrowingSpacesListUiState.Error)
                    }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = GrowingSpacesListUiState.Loading,
                )

        fun retry() {
            retryTrigger.update { it + 1 }
        }

        fun selectAreaFilter(areaId: String?) {
            selectedAreaFilter.value = if (selectedAreaFilter.value == areaId) null else areaId
        }
    }
