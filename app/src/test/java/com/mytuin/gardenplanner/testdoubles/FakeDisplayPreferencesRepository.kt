package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeDisplayPreferencesRepository(
    initial: DisplayPreferences = DisplayPreferences.DEFAULTS,
) : DisplayPreferencesRepository {
    private val state = MutableStateFlow(initial)

    override val preferences: Flow<DisplayPreferences> = state.asStateFlow()

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.update { it.copy(themeMode = mode) }
    }

    override suspend fun setUnitSystem(system: UnitSystem) {
        state.update { it.copy(unitSystem = system) }
    }

    override suspend fun setLanguageCode(code: String) {
        state.update { it.copy(languageCode = code) }
    }

    override suspend fun setMutedInboxCategories(categories: Set<String>) {
        state.update { it.copy(mutedInboxCategories = categories) }
    }

    override suspend fun setMutedInboxSpaceIds(spaceIds: Set<String>) {
        state.update { it.copy(mutedInboxSpaceIds = spaceIds) }
    }

    override suspend fun setDismissedSoilTestingPrompt(dismissed: Boolean) {
        state.update { it.copy(dismissedSoilTestingPrompt = dismissed) }
    }

    override suspend fun setIncludeExperimentalRules(enabled: Boolean) {
        state.update { it.copy(includeExperimentalRules = enabled) }
    }
}
