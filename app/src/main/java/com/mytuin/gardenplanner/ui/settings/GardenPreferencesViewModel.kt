package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GardenPreferencesViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val plantRepository: PlantRepository,
        private val preferenceRepository: GardenPreferenceRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GardenPreferencesUiState())
        val uiState: StateFlow<GardenPreferencesUiState> = _uiState.asStateFlow()

        init {
            observeAll()
        }

        private fun observeAll() {
            viewModelScope.launch {
                val gardenBundleFlow =
                    observeActiveGarden().flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(GardenPrefBundle())
                        } else {
                            observeGardenPreferencesBundle(garden)
                        }
                    }
                combine(gardenBundleFlow, displayPreferencesRepository.preferences) { bundle, displayPrefs ->
                    bundle to displayPrefs
                }.catch { e ->
                    Log.w(TAG, "Failed to observe garden preferences", e)
                    _uiState.update { it.copy(isLoading = false) }
                }.collect { (bundle, displayPrefs) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            garden = bundle.garden,
                            themeMode = displayPrefs.themeMode,
                            unitSystem = displayPrefs.unitSystem,
                            includeExperimentalRules = displayPrefs.includeExperimentalRules,
                            scalarPriorities = bundle.scalarPriorities,
                            plants = bundle.plants,
                            plantPreferences = bundle.plantPreferences,
                        )
                    }
                }
            }
        }

        private fun observeGardenPreferencesBundle(garden: Garden) =
            combine(
                preferenceRepository.observePreferences(garden.id),
                preferenceRepository.observePlantPreferences(garden.id, GardenPlantPreferenceKind.FAVOURITE),
                preferenceRepository.observePlantPreferences(garden.id, GardenPlantPreferenceKind.AVOID),
                plantRepository.observePlants(),
            ) { prefs, favourites, avoids, plants ->
                val scalarMap =
                    GardenPreferenceKey.entries.associateWith { key ->
                        prefs.firstOrNull { it.key == key }?.priority
                    }
                val plantPrefMap = mutableMapOf<String, GardenPlantPreferenceKind>()
                favourites.forEach { plantPrefMap[it.plantId] = GardenPlantPreferenceKind.FAVOURITE }
                avoids.forEach { plantPrefMap[it.plantId] = GardenPlantPreferenceKind.AVOID }
                val visiblePlants =
                    plants
                        .filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                        .sortedBy { it.canonicalName }
                GardenPrefBundle(
                    garden = garden,
                    scalarPriorities = scalarMap,
                    plants = visiblePlants,
                    plantPreferences = plantPrefMap,
                )
            }

        fun setThemeMode(themeMode: ThemeMode) {
            viewModelScope.launch {
                displayPreferencesRepository.setThemeMode(themeMode)
            }
        }

        fun setUnitSystem(unitSystem: UnitSystem) {
            viewModelScope.launch {
                displayPreferencesRepository.setUnitSystem(unitSystem)
            }
        }

        fun setIncludeExperimentalRules(enabled: Boolean) {
            viewModelScope.launch {
                displayPreferencesRepository.setIncludeExperimentalRules(enabled)
            }
        }

        fun setPriority(
            key: GardenPreferenceKey,
            priority: GardenPriority?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                if (priority == null) {
                    preferenceRepository.clearPreference(gardenId, key)
                } else {
                    preferenceRepository.setPreference(GardenPreference(gardenId = gardenId, key = key, priority = priority))
                }
            }
        }

        fun setPlantPreference(
            plantId: String,
            kind: GardenPlantPreferenceKind?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                preferenceRepository.removePlantPreference(gardenId, plantId, GardenPlantPreferenceKind.FAVOURITE)
                preferenceRepository.removePlantPreference(gardenId, plantId, GardenPlantPreferenceKind.AVOID)
                if (kind != null) {
                    preferenceRepository.addPlantPreference(GardenPlantPreference(gardenId = gardenId, plantId = plantId, kind = kind))
                }
            }
        }

        private data class GardenPrefBundle(
            val garden: Garden? = null,
            val scalarPriorities: Map<GardenPreferenceKey, GardenPriority?> = emptyMap(),
            val plants: List<Plant> = emptyList(),
            val plantPreferences: Map<String, GardenPlantPreferenceKind> = emptyMap(),
        )

        private companion object {
            const val TAG = "GardenPreferencesVM"
        }
    }
