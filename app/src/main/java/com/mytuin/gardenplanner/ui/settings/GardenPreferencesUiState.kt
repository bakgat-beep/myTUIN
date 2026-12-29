package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority

data class GardenPreferencesUiState(
    val isLoading: Boolean = true,
    val garden: Garden? = null,
    val includeExperimentalRules: Boolean = true,
    val weatherEnabled: Boolean = false,
    val remindersEnabled: Boolean = false,
    val reminderFrequency: ReminderFrequency = ReminderFrequency.DEFAULT,
    val reminderTimeSlot: ReminderTimeSlot = ReminderTimeSlot.DEFAULT,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartHour: Int = DisplayPreferences.DEFAULT_QUIET_START_HOUR,
    val quietHoursEndHour: Int = DisplayPreferences.DEFAULT_QUIET_END_HOUR,
    val disabledReminderCategories: Set<String> = emptySet(),
    val hasNotificationPermission: Boolean = true,
    val isCheckingReminders: Boolean = false,
    val scalarPriorities: Map<GardenPreferenceKey, GardenPriority?> = emptyMap(),
    val plants: List<Plant> = emptyList(),
    val plantPreferences: Map<String, GardenPlantPreferenceKind> = emptyMap(),
    val statusMessage: String? = null,
    val statusMessageRes: Int? = null,
    val statusMessageArg: Int? = null,
    val errorMessage: String? = null,
    val errorMessageRes: Int? = null,
)
