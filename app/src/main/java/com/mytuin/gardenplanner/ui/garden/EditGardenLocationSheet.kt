package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.garden.toNewGardenLocation
import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

private val LATITUDE_RANGE = -90.0..90.0
private val LONGITUDE_RANGE = -180.0..180.0
private val PICKER_LIST_MAX_HEIGHT = 400.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGardenLocationSheet(
    garden: Garden,
    countries: List<Country>,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (NewGardenLocation) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialLocation = remember(garden) { garden.toNewGardenLocation() }
    val formState = rememberLocationFormState(garden.id, initialLocation)
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val attemptDismiss: () -> Unit = {
        if (formState.isDirty(initialLocation) && !isSaving) showDiscardDialog = true else onDismiss()
    }
    val sheetState =
        rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target == SheetValue.Hidden && formState.isDirty(initialLocation) && !isSaving) {
                    showDiscardDialog = true
                    false
                } else {
                    true
                }
            },
        )
    ModalBottomSheet(
        onDismissRequest = attemptDismiss,
        sheetState = sheetState,
    ) {
        EditGardenLocationContent(
            initialLocation = initialLocation,
            countries = countries,
            isSaving = isSaving,
            saveError = saveError,
            onSave = onSave,
            onCancel = attemptDismiss,
            gardenId = garden.id,
            existingFormState = formState,
        )
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun EditGardenLocationContent(
    initialLocation: NewGardenLocation,
    countries: List<Country>,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (NewGardenLocation) -> Unit,
    onCancel: () -> Unit,
    gardenId: String? = null,
    existingFormState: LocationFormState? = null,
) {
    val formState = existingFormState ?: rememberLocationFormState(gardenId, initialLocation)
    val locationRequester = rememberCurrentLocationRequester(formState::applyDeviceLocation)

    val onSubmit: () -> Unit = {
        formState.attempted = true
        if (formState.errors.isValid) {
            onSave(formState.toNewGardenLocation())
        }
    }

    if (formState.pickerOpen) {
        CountryPickerDialog(
            countries = countries,
            selectedCode = formState.countryCode,
            onSelect = { code ->
                formState.selectCountry(code)
                formState.pickerOpen = false
            },
            onDismiss = { formState.pickerOpen = false },
        )
    }

    LocationFormColumn(
        formState = formState,
        countries = countries,
        locationRequester = locationRequester,
        isSaving = isSaving,
        saveError = saveError,
        onSubmit = onSubmit,
        onCancel = onCancel,
    )
}

@Suppress("LongParameterList")
@Composable
private fun LocationFormColumn(
    formState: LocationFormState,
    countries: List<Country>,
    locationRequester: CurrentLocationRequesterState,
    isSaving: Boolean,
    saveError: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = stringResource(R.string.edit_location_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        LocationFields(
            formState = formState,
            countries = countries,
            locationRequester = locationRequester,
            enabled = !isSaving,
        )
        if (saveError) {
            Text(
                text = stringResource(R.string.edit_location_save_error_generic),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        SubmitRow(
            isSaving = isSaving,
            onSave = onSubmit,
            onCancel = onCancel,
        )
    }
}

@Composable
private fun LocationFields(
    formState: LocationFormState,
    countries: List<Country>,
    locationRequester: CurrentLocationRequesterState,
    enabled: Boolean,
) {
    CountryFieldGroup(
        formState = formState,
        countries = countries,
        enabled = enabled,
    )
    RegionDropdownField(
        region = formState.region,
        countryCode = formState.countryCode,
        onRegionChange = { formState.region = it },
        enabled = enabled,
    )
    LocalityField(
        value = formState.locality,
        onChange = { formState.locality = it },
        enabled = enabled,
    )
    TimezoneDropdownField(
        timezone = formState.timezone,
        countryCode = formState.countryCode,
        onTimezoneChange = { formState.timezone = it },
        enabled = enabled,
    )
    HemisphereDropdownField(
        selected = formState.hemisphere,
        onSelect = { formState.hemisphere = it },
        enabled = enabled,
    )
    CoordinatesSection(
        formState = formState,
        locationRequester = locationRequester,
        enabled = enabled,
    )
}

@Composable
private fun CountryFieldGroup(
    formState: LocationFormState,
    countries: List<Country>,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        CountryDropdownField(
            countryCode = formState.countryCode,
            countries = countries,
            onCountrySelected = formState::selectCountry,
            onRawCodeChange = { formState.countryCode = it },
            isError = formState.errors.countryError,
            errorText =
                if (formState.errors.countryError) {
                    stringResource(R.string.edit_location_country_error)
                } else {
                    null
                },
            enabled = enabled,
        )
        TextButton(
            onClick = { formState.pickerOpen = true },
            enabled = enabled,
        ) {
            Text(stringResource(R.string.edit_location_pick_country_action))
        }
    }
}

@Composable
private fun LocalityField(
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.garden_detail_locality_label)) },
        placeholder = { Text(stringResource(R.string.location_locality_placeholder)) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CoordinatesSection(
    formState: LocationFormState,
    locationRequester: CurrentLocationRequesterState,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.edit_location_coordinates_toggle),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        UseCurrentLocationButton(
            state = locationRequester,
            enabled = enabled,
            testTag = "edit_location_use_current_location_button",
        )
        val parsedLat = NumberInputParser.parseFiniteDouble(formState.latitudeText)
        val parsedLon = NumberInputParser.parseFiniteDouble(formState.longitudeText)
        if (parsedLat != null && parsedLon != null && parsedLat in LATITUDE_RANGE && parsedLon in LONGITUDE_RANGE) {
            SatelliteOriginPickerCard(
                latitude = parsedLat,
                longitude = parsedLon,
                onOriginMoved = { newLat, newLon ->
                    formState.latitudeText = String.format(java.util.Locale.US, "%.6f", newLat)
                    formState.longitudeText = String.format(java.util.Locale.US, "%.6f", newLon)
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            CoordinateField(
                value = formState.latitudeText,
                onChange = { formState.latitudeText = it },
                labelRes = R.string.garden_detail_latitude_label,
                placeholderRes = R.string.location_latitude_placeholder,
                isError = formState.errors.latitudeError,
                errorRes = formState.errors.latitudeErrorRes,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            CoordinateField(
                value = formState.longitudeText,
                onChange = { formState.longitudeText = it },
                labelRes = R.string.garden_detail_longitude_label,
                placeholderRes = R.string.location_longitude_placeholder,
                isError = formState.errors.longitudeError,
                errorRes = formState.errors.longitudeErrorRes,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CoordinateField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes labelRes: Int,
    @StringRes placeholderRes: Int,
    isError: Boolean,
    @StringRes errorRes: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(labelRes)) },
        placeholder = { Text(stringResource(placeholderRes)) },
        isError = isError,
        supportingText =
            if (isError) {
                { Text(stringResource(errorRes)) }
            } else {
                null
            },
        singleLine = true,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                // Use Text keyboard so Southern/Western hemisphere users always have
                // both '-' and '.' available across soft keyboards (e.g. Samsung/Gboard).
                keyboardType = KeyboardType.Text,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        modifier = modifier,
    )
}

@Composable
private fun SubmitRow(
    isSaving: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel, enabled = !isSaving) {
            Text(stringResource(R.string.edit_location_cancel))
        }
        Button(onClick = onSave, enabled = !isSaving) {
            Text(stringResource(R.string.edit_location_save))
        }
    }
}

@Composable
private fun CountryPickerDialog(
    countries: List<Country>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered =
        if (query.isBlank()) {
            countries
        } else {
            countries.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.code.equals(query, ignoreCase = true)
            }
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.country_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.country_picker_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = PICKER_LIST_MAX_HEIGHT)) {
                    items(filtered, key = { it.code }) { country ->
                        val isSelected = country.code.equals(selectedCode.trim(), ignoreCase = true)
                        CountryPickerRow(
                            country = country,
                            isSelected = isSelected,
                            onSelect = { onSelect(country.code) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.edit_location_cancel))
            }
        },
    )
}

@Composable
private fun CountryPickerRow(
    country: Country,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(onClick = onSelect)
                .padding(horizontal = Spacing.s, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "${country.name} (${country.code})",
            style = MaterialTheme.typography.bodyLarge,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.selected_state_cd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Stable
class LocationFormState(
    initialLocation: NewGardenLocation,
    initialAttempted: Boolean,
    initialPickerOpen: Boolean,
) {
    var countryCode by mutableStateOf(initialLocation.countryCode ?: "")
    var region by mutableStateOf(initialLocation.region ?: "")
    var locality by mutableStateOf(initialLocation.locality ?: "")
    var latitudeText by mutableStateOf(initialLocation.latitude?.toString() ?: "")
    var longitudeText by mutableStateOf(initialLocation.longitude?.toString() ?: "")
    var timezone by mutableStateOf(initialLocation.timezone ?: "")
    var hemisphere by mutableStateOf(initialLocation.hemisphere)
    var attempted by mutableStateOf(initialAttempted)
    var pickerOpen by mutableStateOf(initialPickerOpen)

    internal val errors: LocationErrors
        get() =
            if (attempted) {
                validateLocation(countryCode, latitudeText, longitudeText)
            } else {
                LocationErrors.NONE
            }

    fun isDirty(initial: NewGardenLocation): Boolean =
        countryCode != (initial.countryCode ?: "") ||
            region != (initial.region ?: "") ||
            locality != (initial.locality ?: "") ||
            latitudeText != (initial.latitude?.toString() ?: "") ||
            longitudeText != (initial.longitude?.toString() ?: "") ||
            timezone != (initial.timezone ?: "") ||
            hemisphere != initial.hemisphere

    fun selectCountry(code: String) {
        val updated =
            GardenLocationInference.applyCountrySelection(
                current = toDraft(),
                rawCode = code,
                overwriteExisting = false,
            )
        applyDraft(updated)
    }

    fun applyDeviceLocation(result: DeviceLocationResult) {
        latitudeText = DeviceLocationMath.formatCoordinate(result.latitude)
        longitudeText = DeviceLocationMath.formatCoordinate(result.longitude)
        val updated = GardenLocationInference.applyDeviceLocation(current = toDraft(), location = result)
        applyDraft(updated)
    }

    private fun toDraft(): LocationFieldsDraft =
        LocationFieldsDraft(
            countryCode = countryCode,
            region = region,
            locality = locality,
            timezone = timezone,
            hemisphere = hemisphere,
        )

    private fun applyDraft(draft: LocationFieldsDraft) {
        countryCode = draft.countryCode
        region = draft.region
        locality = draft.locality
        timezone = draft.timezone
        hemisphere = draft.hemisphere
    }

    fun toNewGardenLocation(): NewGardenLocation =
        NewGardenLocation(
            countryCode = countryCode.trim().ifBlank { null },
            region = region.trim().ifBlank { null },
            locality = locality.trim().ifBlank { null },
            latitude = NumberInputParser.parseFiniteDouble(latitudeText),
            longitude = NumberInputParser.parseFiniteDouble(longitudeText),
            timezone = timezone.trim().ifBlank { null },
            hemisphere = hemisphere,
        )
}

private val LocationFormStateSaver =
    listSaver<LocationFormState, Any?>(
        save = {
            listOf(
                it.countryCode,
                it.region,
                it.locality,
                it.latitudeText,
                it.longitudeText,
                it.timezone,
                it.hemisphere.id,
                it.attempted,
                it.pickerOpen,
            )
        },
        restore = {
            LocationFormState(
                initialLocation =
                    NewGardenLocation(
                        countryCode = it[0] as String,
                        region = it[1] as String,
                        locality = it[2] as String,
                        latitude = NumberInputParser.parseFiniteDouble(it[3] as String),
                        longitude = NumberInputParser.parseFiniteDouble(it[4] as String),
                        timezone = it[5] as String,
                        hemisphere = Hemisphere.fromId(it[6] as String) ?: Hemisphere.UNKNOWN,
                    ),
                initialAttempted = it[7] as Boolean,
                initialPickerOpen = it[8] as Boolean,
            )
        },
    )

@Composable
private fun rememberLocationFormState(
    gardenId: String?,
    initialLocation: NewGardenLocation,
): LocationFormState =
    rememberSaveable(gardenId, saver = LocationFormStateSaver) {
        LocationFormState(
            initialLocation = initialLocation,
            initialAttempted = false,
            initialPickerOpen = false,
        )
    }

internal data class LocationErrors(
    val countryError: Boolean = false,
    val latitudeError: Boolean = false,
    val longitudeError: Boolean = false,
    @StringRes val latitudeErrorRes: Int = R.string.edit_location_latitude_error,
    @StringRes val longitudeErrorRes: Int = R.string.edit_location_longitude_error,
) {
    val isValid: Boolean
        get() = !countryError && !latitudeError && !longitudeError

    companion object {
        val NONE = LocationErrors()
    }
}

private fun validateLocation(
    countryCode: String,
    latitudeText: String,
    longitudeText: String,
): LocationErrors {
    val latPresent = latitudeText.isNotBlank()
    val lonPresent = longitudeText.isNotBlank()
    val lat = NumberInputParser.parseFiniteDouble(latitudeText)
    val lon = NumberInputParser.parseFiniteDouble(longitudeText)
    val latRangeInvalid = latPresent && (lat == null || lat !in LATITUDE_RANGE)
    val lonRangeInvalid = lonPresent && (lon == null || lon !in LONGITUDE_RANGE)
    val missingLatPair = !latPresent && lonPresent
    val missingLonPair = latPresent && !lonPresent
    return LocationErrors(
        countryError = !isValidCountryCode(countryCode),
        latitudeError = latRangeInvalid || missingLatPair,
        longitudeError = lonRangeInvalid || missingLonPair,
        latitudeErrorRes =
            if (missingLatPair) {
                R.string.edit_location_coordinate_pair_error
            } else {
                R.string.edit_location_latitude_error
            },
        longitudeErrorRes =
            if (missingLonPair) {
                R.string.edit_location_coordinate_pair_error
            } else {
                R.string.edit_location_longitude_error
            },
    )
}

private fun isValidCountryCode(code: String): Boolean {
    val trimmed = code.trim()
    if (trimmed.isEmpty()) return true
    return trimmed.length == 2 && trimmed.all { it in 'A'..'Z' || it in 'a'..'z' }
}
