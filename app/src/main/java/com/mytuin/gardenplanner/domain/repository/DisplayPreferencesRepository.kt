package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for device-local display and notification preferences.
 *
 * DEC-042: per-device preferences are excluded from garden JSON export.
 */
interface DisplayPreferencesRepository {
    val preferences: Flow<DisplayPreferences>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setUnitSystem(system: UnitSystem)

    suspend fun setLanguageCode(code: String)

    suspend fun setMutedInboxCategories(categories: Set<String>)

    suspend fun setMutedInboxSpaceIds(spaceIds: Set<String>)

    suspend fun setDismissedSoilTestingPrompt(dismissed: Boolean)

    suspend fun setIncludeExperimentalRules(enabled: Boolean)

    suspend fun setRemindersEnabled(enabled: Boolean)

    suspend fun setReminderFrequency(frequency: ReminderFrequency)

    suspend fun setQuietHours(
        enabled: Boolean,
        startHour: Int,
        endHour: Int,
    )

    suspend fun setDisabledReminderCategories(categories: Set<String>)

    suspend fun recordReminderDelivery(
        sentAtMillis: Long,
        notifiedSignatures: Set<String>,
    )

    suspend fun setMapBasemap(basemap: MapBasemap)

    suspend fun setDismissedSetupGardenIds(gardenIds: Set<String>)

    suspend fun setWeatherEnabled(enabled: Boolean)

    suspend fun setReminderTimeSlot(slot: ReminderTimeSlot)
}
