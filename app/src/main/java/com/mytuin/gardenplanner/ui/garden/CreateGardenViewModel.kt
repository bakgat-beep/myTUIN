package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.repository.CountryRepository
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.DateTimeException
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
        private var createdGardenId: String? = null

        init {
            viewModelScope.launch {
                val countries =
                    try {
                        countryRepository.getCountries()
                    } catch (e: DomainError) {
                        Log.w(TAG, "Failed to load countries", e)
                        emptyList()
                    } catch (e: IOException) {
                        Log.w(TAG, "Failed to load countries", e)
                        emptyList()
                    }
                val defaultZone =
                    try {
                        ZoneId.systemDefault().id
                    } catch (e: DateTimeException) {
                        Log.w(TAG, "Failed to read default timezone", e)
                        ""
                    }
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
            _uiState.update { current ->
                val updated =
                    GardenLocationInference.applyCountrySelection(
                        current =
                            LocationFieldsDraft(
                                countryCode = current.countryCode,
                                region = current.region,
                                locality = current.locality,
                                timezone = current.timezone,
                                hemisphere = current.hemisphere,
                            ),
                        rawCode = code,
                        overwriteExisting = true,
                    )
                current.copy(
                    countryCode = updated.countryCode,
                    region = updated.region,
                    hemisphere = updated.hemisphere,
                    timezone = updated.timezone,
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

        fun onUseCurrentLocation(location: DeviceLocationResult) {
            _uiState.update { current ->
                val updated =
                    GardenLocationInference.applyDeviceLocation(
                        current =
                            LocationFieldsDraft(
                                countryCode = current.countryCode,
                                region = current.region,
                                locality = current.locality,
                                timezone = current.timezone,
                                hemisphere = current.hemisphere,
                            ),
                        location = location,
                    )
                current.copy(
                    countryCode = updated.countryCode,
                    region = updated.region,
                    locality = updated.locality,
                    timezone = updated.timezone,
                    hemisphere = updated.hemisphere,
                    latitude = location.latitude,
                    longitude = location.longitude,
                )
            }
        }

        fun onClearCoordinates() {
            _uiState.update { it.copy(latitude = null, longitude = null) }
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
                        createdGardenId
                            ?: createGarden(
                                NewGarden(
                                    name = current.name,
                                    description = current.description.ifBlank { null },
                                    countryCode = current.countryCode.trim().ifBlank { null },
                                    region = current.region.trim().ifBlank { null },
                                    locality = current.locality.trim().ifBlank { null },
                                    latitude = current.latitude,
                                    longitude = current.longitude,
                                    timezone = current.timezone.trim().ifBlank { null },
                                    hemisphere = current.hemisphere,
                                ),
                            ).also { createdGardenId = it }
                    val activated =
                        runSuspendCatching { setActiveGarden(id) }
                            .onFailure { e -> Log.w(TAG, "Garden created ($id) but failed to set as active", e) }
                            .isSuccess
                    if (activated) {
                        _uiState.update { it.copy(isSaving = false, savedGardenId = id) }
                    } else {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveError = CreateGardenUiState.SaveError.ACTIVATE_FAILED,
                            )
                        }
                    }
                } catch (e: ValidationError) {
                    Log.w(TAG, "CreateGarden validation failed: field=${e.field}", e)
                    _uiState.update {
                        it.copy(isSaving = false, saveError = CreateGardenUiState.SaveError.GENERIC)
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "CreateGarden failed: ${e.message}", e)
                    _uiState.update {
                        it.copy(isSaving = false, saveError = CreateGardenUiState.SaveError.GENERIC)
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "CreateGarden failed with invalid argument", e)
                    _uiState.update {
                        it.copy(isSaving = false, saveError = CreateGardenUiState.SaveError.GENERIC)
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "CreateGarden failed with invalid state", e)
                    _uiState.update {
                        it.copy(isSaving = false, saveError = CreateGardenUiState.SaveError.GENERIC)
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
