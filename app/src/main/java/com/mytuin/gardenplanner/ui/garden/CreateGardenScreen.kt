package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.ui.theme.Spacing

@Composable
fun CreateGardenScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateGardenViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.savedGardenId) {
        if (uiState.savedGardenId != null) {
            viewModel.onSaveHandled()
            onNavigateBack()
        }
    }

    CreateGardenContent(
        uiState = uiState,
        onNameChange = viewModel::onNameChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onCountrySelected = viewModel::onCountrySelected,
        onRegionChange = viewModel::onRegionChange,
        onLocalityChange = viewModel::onLocalityChange,
        onTimezoneChange = viewModel::onTimezoneChange,
        onHemisphereChange = viewModel::onHemisphereChange,
        onSave = viewModel::onSave,
        onCancel = onNavigateBack,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
fun CreateGardenContent(
    uiState: CreateGardenUiState,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onCountrySelected: (String) -> Unit = {},
    onRegionChange: (String) -> Unit = {},
    onLocalityChange: (String) -> Unit = {},
    onTimezoneChange: (String) -> Unit = {},
    onHemisphereChange: (Hemisphere) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                text = stringResource(R.string.create_garden_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            GardenFormFields(
                uiState = uiState,
                onNameChange = onNameChange,
                onDescriptionChange = onDescriptionChange,
                onCountrySelected = onCountrySelected,
                onRegionChange = onRegionChange,
                onLocalityChange = onLocalityChange,
                onTimezoneChange = onTimezoneChange,
                onHemisphereChange = onHemisphereChange,
                onSave = onSave,
            )
            Spacer(Modifier.height(Spacing.s))
        }
        if (uiState.saveError != null) {
            Box(modifier = Modifier.padding(horizontal = Spacing.screenMargin)) {
                SaveErrorMessage()
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.s)
                    .padding(bottom = Spacing.xs),
        ) {
            FormActions(
                isSaving = uiState.isSaving,
                onSave = onSave,
                onCancel = onCancel,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun GardenFormFields(
    uiState: CreateGardenUiState,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCountrySelected: (String) -> Unit,
    onRegionChange: (String) -> Unit,
    onLocalityChange: (String) -> Unit,
    onTimezoneChange: (String) -> Unit,
    onHemisphereChange: (Hemisphere) -> Unit,
    onSave: () -> Unit,
) {
    GardenIdentityFields(
        uiState = uiState,
        onNameChange = onNameChange,
        onDescriptionChange = onDescriptionChange,
        onSave = onSave,
    )
    GardenLocationFields(
        uiState = uiState,
        onCountrySelected = onCountrySelected,
        onRegionChange = onRegionChange,
        onLocalityChange = onLocalityChange,
        onTimezoneChange = onTimezoneChange,
        onHemisphereChange = onHemisphereChange,
    )
}

@Composable
private fun GardenIdentityFields(
    uiState: CreateGardenUiState,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    OutlinedTextField(
        value = uiState.name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.create_garden_name_label)) },
        isError = uiState.nameError != null,
        supportingText =
            uiState.nameError?.let {
                { Text(stringResource(R.string.create_garden_name_error_blank)) }
            },
        singleLine = true,
        enabled = !uiState.isSaving,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = uiState.description,
        onValueChange = onDescriptionChange,
        label = { Text(stringResource(R.string.create_garden_description_label)) },
        enabled = !uiState.isSaving,
        minLines = 2,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        keyboardActions = KeyboardActions(onDone = { onSave() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Suppress("LongParameterList")
@Composable
private fun GardenLocationFields(
    uiState: CreateGardenUiState,
    onCountrySelected: (String) -> Unit,
    onRegionChange: (String) -> Unit,
    onLocalityChange: (String) -> Unit,
    onTimezoneChange: (String) -> Unit,
    onHemisphereChange: (Hemisphere) -> Unit,
) {
    Text(
        text = stringResource(R.string.create_garden_location_section),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = Spacing.xs),
    )
    CountryDropdownField(
        countryCode = uiState.countryCode,
        countries = uiState.countries,
        onCountrySelected = onCountrySelected,
        enabled = !uiState.isSaving,
    )
    RegionDropdownField(
        region = uiState.region,
        countryCode = uiState.countryCode,
        onRegionChange = onRegionChange,
        enabled = !uiState.isSaving,
    )
    OutlinedTextField(
        value = uiState.locality,
        onValueChange = onLocalityChange,
        label = { Text(stringResource(R.string.garden_detail_locality_label)) },
        placeholder = { Text(stringResource(R.string.location_locality_placeholder)) },
        singleLine = true,
        enabled = !uiState.isSaving,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth(),
    )
    TimezoneDropdownField(
        timezone = uiState.timezone,
        countryCode = uiState.countryCode,
        onTimezoneChange = onTimezoneChange,
        enabled = !uiState.isSaving,
    )
    HemisphereDropdownField(
        selected = uiState.hemisphere,
        onSelect = onHemisphereChange,
        enabled = !uiState.isSaving,
    )
}

@Composable
private fun SaveErrorMessage() {
    Text(
        text = stringResource(R.string.create_garden_save_error_generic),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun FormActions(
    isSaving: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onCancel,
            enabled = !isSaving,
        ) {
            Text(stringResource(R.string.create_garden_cancel))
        }
        Button(
            onClick = onSave,
            enabled = !isSaving,
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(Spacing.l),
                    strokeWidth = Spacing.xs / 2,
                )
            } else {
                Text(stringResource(R.string.create_garden_save))
            }
        }
    }
}
