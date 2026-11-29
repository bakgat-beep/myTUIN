package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace

sealed interface GrowingSpacesListUiState {
    data object Loading : GrowingSpacesListUiState

    data object NoSpaces : GrowingSpacesListUiState

    data class Ready(
        val spaces: List<GrowingSpace>,
        val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    ) : GrowingSpacesListUiState

    data object Error : GrowingSpacesListUiState
}
