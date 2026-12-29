package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val MAX_HOUR_OF_DAY = 23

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

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        state.update { it.copy(remindersEnabled = enabled) }
    }

    override suspend fun setReminderFrequency(frequency: ReminderFrequency) {
        state.update { it.copy(reminderFrequency = frequency) }
    }

    override suspend fun setQuietHours(
        enabled: Boolean,
        startHour: Int,
        endHour: Int,
    ) {
        state.update {
            it.copy(
                quietHoursEnabled = enabled,
                quietHoursStartHour = startHour.coerceIn(0, MAX_HOUR_OF_DAY),
                quietHoursEndHour = endHour.coerceIn(0, MAX_HOUR_OF_DAY),
            )
        }
    }

    override suspend fun setDisabledReminderCategories(categories: Set<String>) {
        state.update { it.copy(disabledReminderCategories = categories) }
    }

    override suspend fun recordReminderDelivery(
        sentAtMillis: Long,
        notifiedSignatures: Set<String>,
    ) {
        state.update {
            it.copy(
                lastReminderSentAtMillis = sentAtMillis,
                notifiedItemSignatures = notifiedSignatures,
            )
        }
    }

    override suspend fun setMapBasemap(basemap: MapBasemap) {
        state.update { it.copy(mapBasemap = basemap) }
    }

    override suspend fun setDismissedSetupGardenIds(gardenIds: Set<String>) {
        state.update { it.copy(dismissedSetupGardenIds = gardenIds) }
    }

    override suspend fun setWeatherEnabled(enabled: Boolean) {
        state.update { it.copy(weatherEnabled = enabled) }
    }

    override suspend fun setReminderTimeSlot(slot: ReminderTimeSlot) {
        state.update { it.copy(reminderTimeSlot = slot) }
    }
}
