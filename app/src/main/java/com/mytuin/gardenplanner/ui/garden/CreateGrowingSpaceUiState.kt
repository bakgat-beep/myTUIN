package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem

data class CreateGrowingSpaceUiState(
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
    val savedSpaceId: String? = null,
)
