package com.mytuin.gardenplanner.ui.garden

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGardenScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateGardenViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val locationRequester = rememberCurrentLocationRequester(viewModel::onUseCurrentLocation)
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val isDirty = uiState.isDirtyForm()
    val attemptBack: () -> Unit = {
        if (isDirty && !uiState.isSaving) showDiscardDialog = true else onNavigateBack()
    }
    BackHandler(enabled = isDirty && !uiState.isSaving) { showDiscardDialog = true }

    LaunchedEffect(uiState.savedGardenId) {
        if (uiState.savedGardenId != null) {
            viewModel.onSaveHandled()
            onNavigateBack()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CreateGardenTopBar(
                scrollBehavior = scrollBehavior,
                enabled = !uiState.isSaving,
                onNavigateBack = attemptBack,
            )
        },
    ) { innerPadding ->
        CreateGardenContent(
            uiState = uiState,
            onNameChange = viewModel::onNameChange,
            onDescriptionChange = viewModel::onDescriptionChange,
            onCountrySelected = viewModel::onCountrySelected,
            onRegionChange = viewModel::onRegionChange,
            onLocalityChange = viewModel::onLocalityChange,
            onTimezoneChange = viewModel::onTimezoneChange,
            onHemisphereChange = viewModel::onHemisphereChange,
            locationRequester = locationRequester,
            onClearCoordinates = viewModel::onClearCoordinates,
            onSave = viewModel::onSave,
            onCancel = attemptBack,
            showInlineTitle = false,
            modifier = Modifier.padding(innerPadding),
        )
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardDialog = false
                onNavigateBack()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGardenTopBar(
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
    enabled: Boolean,
    onNavigateBack: () -> Unit,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = { Text(stringResource(R.string.create_garden_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, enabled = enabled) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_action),
                )
            }
        },
    )
}

private fun CreateGardenUiState.isDirtyForm(): Boolean =
    name.isNotBlank() ||
        description.isNotBlank() ||
        region.isNotBlank() ||
        locality.isNotBlank() ||
        latitude != null ||
        longitude != null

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
    locationRequester: CurrentLocationRequesterState? = null,
    onClearCoordinates: () -> Unit = {},
    showInlineTitle: Boolean = true,
) {
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (showInlineTitle) {
                Text(
                    text = stringResource(R.string.create_garden_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            GardenFormFields(
                uiState = uiState,
                onNameChange = onNameChange,
                onDescriptionChange = onDescriptionChange,
                onCountrySelected = onCountrySelected,
                onRegionChange = onRegionChange,
                onLocalityChange = onLocalityChange,
                onTimezoneChange = onTimezoneChange,
                onHemisphereChange = onHemisphereChange,
                locationRequester = locationRequester,
                onClearCoordinates = onClearCoordinates,
                onSave = onSave,
            )
            Spacer(Modifier.height(Spacing.s))
        }
        uiState.saveError?.let { error ->
            Box(modifier = Modifier.padding(horizontal = Spacing.screenMargin)) {
                SaveErrorMessage(error)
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
    locationRequester: CurrentLocationRequesterState?,
    onClearCoordinates: () -> Unit,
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
        locationRequester = locationRequester,
        onClearCoordinates = onClearCoordinates,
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
                imeAction = ImeAction.Done,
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
    locationRequester: CurrentLocationRequesterState?,
    onClearCoordinates: () -> Unit,
) {
    Text(
        text = stringResource(R.string.create_garden_location_section),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = Spacing.xs),
    )
    if (locationRequester != null) {
        UseCurrentLocationButton(
            state = locationRequester,
            enabled = !uiState.isSaving,
            testTag = "create_garden_use_current_location_button",
        )
    }
    CapturedCoordinatesSummary(
        latitude = uiState.latitude,
        longitude = uiState.longitude,
        enabled = !uiState.isSaving,
        onClear = onClearCoordinates,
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
private fun CapturedCoordinatesSummary(
    latitude: Double?,
    longitude: Double?,
    enabled: Boolean,
    onClear: () -> Unit,
) {
    if (latitude == null || longitude == null) return
    Row(
        modifier = Modifier.fillMaxWidth().testTag("create_garden_coordinates_summary"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                stringResource(
                    R.string.location_coordinates_set_summary,
                    DeviceLocationMath.formatCoordinate(latitude),
                    DeviceLocationMath.formatCoordinate(longitude),
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onClear,
            enabled = enabled,
            modifier = Modifier.testTag("create_garden_clear_coordinates_button"),
        ) {
            Text(stringResource(R.string.location_clear_selection))
        }
    }
}

@Composable
private fun SaveErrorMessage(error: CreateGardenUiState.SaveError) {
    val resId =
        when (error) {
            CreateGardenUiState.SaveError.GENERIC -> R.string.create_garden_save_error_generic
            CreateGardenUiState.SaveError.ACTIVATE_FAILED -> R.string.create_garden_error_activate
        }
    Text(
        text = stringResource(resId),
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
                    modifier = Modifier.size(Spacing.l),
                    strokeWidth = Spacing.xs / 2,
                )
            } else {
                Text(stringResource(R.string.create_garden_save))
            }
        }
    }
}
