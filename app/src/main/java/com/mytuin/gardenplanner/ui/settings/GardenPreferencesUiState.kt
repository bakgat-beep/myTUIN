package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority

data class GardenPreferencesUiState(
    val isLoading: Boolean = true,
    val garden: Garden? = null,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val includeExperimentalRules: Boolean = true,
    val scalarPriorities: Map<GardenPreferenceKey, GardenPriority?> = emptyMap(),
    val plants: List<Plant> = emptyList(),
    val plantPreferences: Map<String, GardenPlantPreferenceKind> = emptyMap(),
    val statusMessage: String? = null,
)
