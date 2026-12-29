package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere

/**
 * State for the Create Garden screen.
 *
 * Errors are modelled as sealed enums so the ViewModel carries no
 * user-facing strings; the composable resolves via stringResource.
 */
data class CreateGardenUiState(
    val name: String = "",
    val description: String = "",
    val countryCode: String = "",
    val region: String = "",
    val locality: String = "",
    val timezone: String = "",
    val hemisphere: Hemisphere = Hemisphere.UNKNOWN,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val countries: List<Country> = emptyList(),
    val nameError: NameError? = null,
    val isSaving: Boolean = false,
    val saveError: SaveError? = null,
    val savedGardenId: String? = null,
) {
    enum class NameError {
        BLANK,
    }

    enum class SaveError {
        GENERIC,
        ACTIVATE_FAILED,
    }
}
