package com.mytuin.gardenplanner.data.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * Preference keys for the display DataStore.
 *
 * Keys are internal to the data layer; callers use the repository
 * interface and domain enums.
 */
internal object DisplayPreferencesKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val UNIT_SYSTEM = stringPreferencesKey("unit_system")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val ACTIVE_GARDEN_ID = stringPreferencesKey("active_garden_id")
    val MUTED_INBOX_CATEGORIES = stringSetPreferencesKey("muted_inbox_categories")
    val MUTED_INBOX_SPACE_IDS = stringSetPreferencesKey("muted_inbox_space_ids")
    val DISMISSED_SOIL_TESTING_PROMPT = booleanPreferencesKey("dismissed_soil_testing_prompt")
    val INCLUDE_EXPERIMENTAL_RULES = booleanPreferencesKey("include_experimental_rules")
    val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    val REMINDER_FREQUENCY = stringPreferencesKey("reminder_frequency")
    val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_HOURS_START_HOUR = intPreferencesKey("quiet_hours_start_hour")
    val QUIET_HOURS_END_HOUR = intPreferencesKey("quiet_hours_end_hour")
    val DISABLED_REMINDER_CATEGORIES = stringSetPreferencesKey("disabled_reminder_categories")
    val LAST_REMINDER_SENT_AT_MILLIS = longPreferencesKey("last_reminder_sent_at_millis")
    val NOTIFIED_ITEM_SIGNATURES = stringSetPreferencesKey("notified_item_signatures")
    val MAP_BASEMAP = stringPreferencesKey("map_basemap")
    val DISMISSED_SETUP_GARDEN_IDS = stringSetPreferencesKey("dismissed_setup_garden_ids")
    val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
    val REMINDER_TIME_SLOT = stringPreferencesKey("reminder_time_slot")
}
