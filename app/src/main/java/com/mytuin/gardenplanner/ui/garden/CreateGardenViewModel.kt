package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.repository.CountryRepository
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CreateGardenViewModel
    @Inject
    constructor(
        private val createGarden: CreateGarden,
        private val countryRepository: CountryRepository,
        private val setActiveGarden: SetActiveGarden,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(CreateGardenUiState())
        val uiState: StateFlow<CreateGardenUiState> = _uiState.asStateFlow()

        init {
            viewModelScope.launch {
                val countries = runCatching { countryRepository.getCountries() }.getOrDefault(emptyList())
                val defaultZone = runCatching { ZoneId.systemDefault().id }.getOrNull().orEmpty()
                _uiState.update { state ->
                    state.copy(
                        countries = countries,
                        timezone = state.timezone.ifBlank { defaultZone },
                    )
                }
            }
        }

        fun onNameChange(value: String) {
            _uiState.update { it.copy(name = value, nameError = null) }
        }

        fun onDescriptionChange(value: String) {
            _uiState.update { it.copy(description = value) }
        }

        fun onCountrySelected(code: String) {
            val normalized = code.trim().uppercase()
            _uiState.update { current ->
                val validRegionsForNew = GardenLocationReference.regionsForCountry(normalized)
                val nextRegion =
                    if (current.countryCode != normalized && current.region !in validRegionsForNew) {
                        ""
                    } else {
                        current.region
                    }
                val inferredHemisphere = GardenLocationReference.hemisphereForCountry(normalized)
                val nextHemisphere =
                    if (normalized.isEmpty()) {
                        Hemisphere.UNKNOWN
                    } else if (inferredHemisphere != Hemisphere.UNKNOWN) {
                        inferredHemisphere
                    } else {
                        current.hemisphere
                    }
                val suggestedZone = GardenLocationReference.defaultTimezoneForCountry(normalized)
                val nextTimezone = suggestedZone ?: current.timezone
                current.copy(
                    countryCode = normalized,
                    region = nextRegion,
                    hemisphere = nextHemisphere,
                    timezone = nextTimezone,
                )
            }
        }

        fun onRegionChange(value: String) {
            _uiState.update { it.copy(region = value) }
        }

        fun onLocalityChange(value: String) {
            _uiState.update { it.copy(locality = value) }
        }

        fun onTimezoneChange(value: String) {
            _uiState.update { it.copy(timezone = value) }
        }

        fun onHemisphereChange(hemisphere: Hemisphere) {
            _uiState.update { it.copy(hemisphere = hemisphere) }
        }

        fun onSave() {
            val current = _uiState.value
            if (current.isSaving) return
            if (current.name.isBlank()) {
                _uiState.update {
                    it.copy(nameError = CreateGardenUiState.NameError.BLANK)
                }
                return
            }
            _uiState.update {
                it.copy(isSaving = true, nameError = null, saveError = null)
            }
            viewModelScope.launch {
                try {
                    val id =
                        createGarden(
                            NewGarden(
                                name = current.name,
                                description = current.description.ifBlank { null },
                                countryCode = current.countryCode.trim().ifBlank { null },
                                region = current.region.trim().ifBlank { null },
                                locality = current.locality.trim().ifBlank { null },
                                timezone = current.timezone.trim().ifBlank { null },
                                hemisphere = current.hemisphere,
                            ),
                        )
                    setActiveGarden(id)
                    _uiState.update {
                        it.copy(isSaving = false, savedGardenId = id)
                    }
                } catch (e: ValidationError) {
                    Log.w(TAG, "CreateGarden validation failed: field=${e.field}", e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            saveError = CreateGardenUiState.SaveError.GENERIC,
                        )
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "CreateGarden failed: ${e.message}", e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            saveError = CreateGardenUiState.SaveError.GENERIC,
                        )
                    }
                }
            }
        }

        fun onSaveHandled() {
            _uiState.update { it.copy(savedGardenId = null, saveError = null) }
        }

        private companion object {
            const val TAG = "CreateGardenViewModel"
        }
    }
