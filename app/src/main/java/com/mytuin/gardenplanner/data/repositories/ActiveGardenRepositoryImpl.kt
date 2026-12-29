package com.mytuin.gardenplanner.data.repositories

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.mytuin.gardenplanner.data.datastore.DisplayPreferencesKeys
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class ActiveGardenRepositoryImpl
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) : ActiveGardenRepository {
        override val activeGardenId: Flow<String?> =
            dataStore.data
                .catch { e ->
                    if (e is IOException) {
                        Log.w("ActiveGardenRepo", "Failed to read active garden ID; falling back to null", e)
                        emit(emptyPreferences())
                    } else {
                        throw e
                    }
                }.map { prefs -> prefs[DisplayPreferencesKeys.ACTIVE_GARDEN_ID] }

        override suspend fun setActiveGardenId(gardenId: String?) {
            dataStore.edit { prefs ->
                if (gardenId == null) {
                    prefs.remove(DisplayPreferencesKeys.ACTIVE_GARDEN_ID)
                } else {
                    prefs[DisplayPreferencesKeys.ACTIVE_GARDEN_ID] = gardenId
                }
            }
        }
    }
