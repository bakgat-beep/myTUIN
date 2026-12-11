package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeGardenPreferenceRepository : GardenPreferenceRepository {
    private val prefs = MutableStateFlow<List<GardenPreference>>(emptyList())
    private val plantPrefs = MutableStateFlow<List<GardenPlantPreference>>(emptyList())

    override fun observePreferences(gardenId: String): Flow<List<GardenPreference>> =
        prefs.map { list -> list.filter { it.gardenId == gardenId } }

    override suspend fun getPreferences(gardenId: String): List<GardenPreference> = prefs.value.filter { it.gardenId == gardenId }

    override suspend fun getPreference(
        gardenId: String,
        key: GardenPreferenceKey,
    ): GardenPreference? = prefs.value.firstOrNull { it.gardenId == gardenId && it.key == key }

    override suspend fun setPreference(preference: GardenPreference) {
        prefs.update { list ->
            list.filterNot { it.gardenId == preference.gardenId && it.key == preference.key } + preference
        }
    }

    override suspend fun clearPreference(
        gardenId: String,
        key: GardenPreferenceKey,
    ) {
        prefs.update { list -> list.filterNot { it.gardenId == gardenId && it.key == key } }
    }

    override fun observePlantPreferences(
        gardenId: String,
        kind: GardenPlantPreferenceKind,
    ): Flow<List<GardenPlantPreference>> = plantPrefs.map { list -> list.filter { it.gardenId == gardenId && it.kind == kind } }

    override suspend fun getPlantPreferences(
        gardenId: String,
        kind: GardenPlantPreferenceKind,
    ): List<GardenPlantPreference> = plantPrefs.value.filter { it.gardenId == gardenId && it.kind == kind }

    override suspend fun addPlantPreference(preference: GardenPlantPreference) {
        plantPrefs.update { list ->
            list.filterNot {
                it.gardenId == preference.gardenId && it.plantId == preference.plantId && it.kind == preference.kind
            } + preference
        }
    }

    override suspend fun removePlantPreference(
        gardenId: String,
        plantId: String,
        kind: GardenPlantPreferenceKind,
    ) {
        plantPrefs.update { list ->
            list.filterNot {
                it.gardenId == gardenId && it.plantId == plantId && it.kind == kind
            }
        }
    }

    override suspend fun setPlantPreference(
        gardenId: String,
        plantId: String,
        kind: GardenPlantPreferenceKind?,
    ) {
        plantPrefs.update { list ->
            val cleared = list.filterNot { it.gardenId == gardenId && it.plantId == plantId }
            if (kind == null) {
                cleared
            } else {
                cleared + GardenPlantPreference(gardenId = gardenId, plantId = plantId, kind = kind)
            }
        }
    }
}
