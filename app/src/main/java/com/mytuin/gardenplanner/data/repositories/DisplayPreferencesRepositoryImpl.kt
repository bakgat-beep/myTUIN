package com.mytuin.gardenplanner.data.repositories

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.mytuin.gardenplanner.data.datastore.DisplayPreferencesKeys
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val MAX_HOUR_OF_DAY = 23

/**
 * DataStore-backed display and device reminder preferences.
 *
 * DEC-042: per-device, not exported, not migrated by the garden schema
 * mechanism. Unrecognised stored enum IDs fall back to enum defaults.
 */
@Suppress("TooManyFunctions")
class DisplayPreferencesRepositoryImpl
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) : DisplayPreferencesRepository {
        override val preferences: Flow<DisplayPreferences> =
            dataStore.data.map { prefs -> prefs.toDisplayPreferences() }

        override suspend fun setThemeMode(mode: ThemeMode) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.THEME_MODE] = mode.id
            }
        }

        override suspend fun setUnitSystem(system: UnitSystem) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.UNIT_SYSTEM] = system.id
            }
        }

        override suspend fun setLanguageCode(code: String) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.LANGUAGE_CODE] = code
            }
        }

        override suspend fun setMutedInboxCategories(categories: Set<String>) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.MUTED_INBOX_CATEGORIES] = categories
            }
        }

        override suspend fun setMutedInboxSpaceIds(spaceIds: Set<String>) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.MUTED_INBOX_SPACE_IDS] = spaceIds
            }
        }

        override suspend fun setDismissedSoilTestingPrompt(dismissed: Boolean) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.DISMISSED_SOIL_TESTING_PROMPT] = dismissed
            }
        }

        override suspend fun setIncludeExperimentalRules(enabled: Boolean) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.INCLUDE_EXPERIMENTAL_RULES] = enabled
            }
        }

        override suspend fun setRemindersEnabled(enabled: Boolean) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.REMINDERS_ENABLED] = enabled
            }
        }

        override suspend fun setReminderFrequency(frequency: ReminderFrequency) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.REMINDER_FREQUENCY] = frequency.id
            }
        }

        override suspend fun setQuietHours(
            enabled: Boolean,
            startHour: Int,
            endHour: Int,
        ) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.QUIET_HOURS_ENABLED] = enabled
                prefs[DisplayPreferencesKeys.QUIET_HOURS_START_HOUR] = startHour.coerceIn(0, MAX_HOUR_OF_DAY)
                prefs[DisplayPreferencesKeys.QUIET_HOURS_END_HOUR] = endHour.coerceIn(0, MAX_HOUR_OF_DAY)
            }
        }

        override suspend fun setDisabledReminderCategories(categories: Set<String>) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.DISABLED_REMINDER_CATEGORIES] = categories
            }
        }

        override suspend fun recordReminderDelivery(
            sentAtMillis: Long,
            notifiedSignatures: Set<String>,
        ) {
            dataStore.edit { prefs ->
                prefs[DisplayPreferencesKeys.LAST_REMINDER_SENT_AT_MILLIS] = sentAtMillis
                prefs[DisplayPreferencesKeys.NOTIFIED_ITEM_SIGNATURES] = notifiedSignatures
            }
        }
    }

private fun Preferences.toDisplayPreferences(): DisplayPreferences =
    DisplayPreferences(
        themeMode =
            this[DisplayPreferencesKeys.THEME_MODE]
                ?.let { ThemeMode.fromId(it) }
                ?: ThemeMode.DEFAULT,
        unitSystem =
            this[DisplayPreferencesKeys.UNIT_SYSTEM]
                ?.let { UnitSystem.fromId(it) }
                ?: UnitSystem.DEFAULT,
        languageCode =
            this[DisplayPreferencesKeys.LANGUAGE_CODE]
                ?: DisplayPreferences.DEFAULT_LANGUAGE_CODE,
        mutedInboxCategories = this[DisplayPreferencesKeys.MUTED_INBOX_CATEGORIES].orEmpty(),
        mutedInboxSpaceIds = this[DisplayPreferencesKeys.MUTED_INBOX_SPACE_IDS].orEmpty(),
        dismissedSoilTestingPrompt = this[DisplayPreferencesKeys.DISMISSED_SOIL_TESTING_PROMPT] ?: false,
        includeExperimentalRules = this[DisplayPreferencesKeys.INCLUDE_EXPERIMENTAL_RULES] ?: true,
        remindersEnabled = this[DisplayPreferencesKeys.REMINDERS_ENABLED] ?: false,
        reminderFrequency =
            this[DisplayPreferencesKeys.REMINDER_FREQUENCY]
                ?.let { ReminderFrequency.fromId(it) }
                ?: ReminderFrequency.DEFAULT,
        quietHoursEnabled = this[DisplayPreferencesKeys.QUIET_HOURS_ENABLED] ?: true,
        quietHoursStartHour =
            (this[DisplayPreferencesKeys.QUIET_HOURS_START_HOUR] ?: DisplayPreferences.DEFAULT_QUIET_START_HOUR)
                .coerceIn(0, MAX_HOUR_OF_DAY),
        quietHoursEndHour =
            (this[DisplayPreferencesKeys.QUIET_HOURS_END_HOUR] ?: DisplayPreferences.DEFAULT_QUIET_END_HOUR)
                .coerceIn(0, MAX_HOUR_OF_DAY),
        disabledReminderCategories = this[DisplayPreferencesKeys.DISABLED_REMINDER_CATEGORIES].orEmpty(),
        lastReminderSentAtMillis = this[DisplayPreferencesKeys.LAST_REMINDER_SENT_AT_MILLIS],
        notifiedItemSignatures = this[DisplayPreferencesKeys.NOTIFIED_ITEM_SIGNATURES].orEmpty(),
    )
