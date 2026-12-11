package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace

sealed interface GrowingSpacesListUiState {
    data object Loading : GrowingSpacesListUiState

    data object NoSpaces : GrowingSpacesListUiState

    data class Ready(
        val spaces: List<GrowingSpace>,
        val areas: List<Area> = emptyList(),
        val selectedAreaFilter: String? = null,
        val hasUnassignedSpaces: Boolean = false,
        val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    ) : GrowingSpacesListUiState

    data object Error : GrowingSpacesListUiState

    companion object {
        const val UNASSIGNED_AREA_FILTER: String = "__unassigned__"
    }
}
