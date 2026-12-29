package com.mytuin.gardenplanner.domain.display

/**
 * Display and device-local preferences.
 *
 * DEC-042: per-device, not part of garden data, excluded from export.
 *
 * S1: languageCode is a plain ISO 639-1 string, not a vocabulary.
 * The app ships English and Afrikaans.
 */
data class DisplayPreferences(
    val themeMode: ThemeMode,
    val unitSystem: UnitSystem,
    val languageCode: String,
    val mutedInboxCategories: Set<String> = emptySet(),
    val mutedInboxSpaceIds: Set<String> = emptySet(),
    val dismissedSoilTestingPrompt: Boolean = false,
    val includeExperimentalRules: Boolean = true,
    val remindersEnabled: Boolean = false,
    val reminderFrequency: ReminderFrequency = ReminderFrequency.DEFAULT,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartHour: Int = DEFAULT_QUIET_START_HOUR,
    val quietHoursEndHour: Int = DEFAULT_QUIET_END_HOUR,
    val disabledReminderCategories: Set<String> = emptySet(),
    val lastReminderSentAtMillis: Long? = null,
    val notifiedItemSignatures: Set<String> = emptySet(),
    val mapBasemap: MapBasemap = MapBasemap.DEFAULT,
    val dismissedSetupGardenIds: Set<String> = emptySet(),
    val weatherEnabled: Boolean = false,
    val reminderTimeSlot: ReminderTimeSlot = ReminderTimeSlot.DEFAULT,
) {
    companion object {
        const val DEFAULT_LANGUAGE_CODE: String = ""
        const val DEFAULT_QUIET_START_HOUR: Int = 21
        const val DEFAULT_QUIET_END_HOUR: Int = 7

        val DEFAULTS: DisplayPreferences =
            DisplayPreferences(
                themeMode = ThemeMode.DEFAULT,
                unitSystem = UnitSystem.DEFAULT,
                languageCode = DEFAULT_LANGUAGE_CODE,
            )
    }
}
