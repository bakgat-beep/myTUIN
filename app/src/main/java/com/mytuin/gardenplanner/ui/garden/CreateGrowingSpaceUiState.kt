package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area

data class CreateGrowingSpaceUiState(
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val areas: List<Area> = emptyList(),
    val initialAreaId: String? = null,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
    val savedSpaceId: String? = null,
)
