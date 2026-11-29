package com.mytuin.gardenplanner.data.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * Preference keys for the display DataStore.
 *
 * Keys are internal to the data layer; callers use the repository
 * interface and domain enums. If a key name ever changes, a DataStore
 * migration is required — the same discipline as a Room column rename.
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
}
