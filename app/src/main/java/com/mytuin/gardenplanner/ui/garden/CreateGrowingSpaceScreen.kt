package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGrowingSpaceScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSpaceCreated: ((spaceId: String, autoPlaced: Boolean) -> Unit)? = null,
    viewModel: CreateGrowingSpaceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var autoPlaceOnMap by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(uiState.savedSpaceId) {
        val createdId = uiState.savedSpaceId
        if (createdId != null) {
            viewModel.onSavedHandled()
            if (onSpaceCreated != null) {
                onSpaceCreated(createdId, autoPlaceOnMap)
            } else {
                onNavigateBack()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.create_growing_space_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        CreateGrowingSpaceContent(
            seed = GrowingSpaceFormSeed(areaId = uiState.initialAreaId),
            mode = GrowingSpaceFormMode.CREATE,
            existingGeometryType = null,
            isSaving = uiState.isSaving,
            saveError = uiState.saveError,
            onSave = { data -> viewModel.save(data, autoPlaceOnMap = autoPlaceOnMap) },
            onCancel = onNavigateBack,
            unitSystem = uiState.unitSystem,
            areas = uiState.areas,
            autoPlaceOnMap = autoPlaceOnMap,
            onAutoPlaceOnMapChange = { autoPlaceOnMap = it },
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun CreateGrowingSpaceContent(
    seed: GrowingSpaceFormSeed,
    mode: GrowingSpaceFormMode,
    existingGeometryType: com.mytuin.gardenplanner.domain.vocabulary.GeometryType?,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (GrowingSpaceFormData) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    areas: List<com.mytuin.gardenplanner.domain.model.garden.Area> = emptyList(),
    autoPlaceOnMap: Boolean? = null,
    onAutoPlaceOnMapChange: ((Boolean) -> Unit)? = null,
) {
    val formState = rememberGrowingSpaceFormState(seed, unitSystem = unitSystem)

    CreateGrowingSpaceLayout(
        formState = formState,
        mode = mode,
        existingGeometryType = existingGeometryType,
        unitSystem = unitSystem,
        areas = areas,
        isSaving = isSaving,
        saveError = saveError,
        autoPlaceOnMap = autoPlaceOnMap,
        onAutoPlaceOnMapChange = onAutoPlaceOnMapChange,
        onSave = onSave,
        onCancel = onCancel,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun CreateGrowingSpaceLayout(
    formState: GrowingSpaceFormState,
    mode: GrowingSpaceFormMode,
    existingGeometryType: com.mytuin.gardenplanner.domain.vocabulary.GeometryType?,
    unitSystem: UnitSystem,
    areas: List<com.mytuin.gardenplanner.domain.model.garden.Area>,
    isSaving: Boolean,
    saveError: Boolean,
    autoPlaceOnMap: Boolean?,
    onAutoPlaceOnMapChange: ((Boolean) -> Unit)?,
    onSave: (GrowingSpaceFormData) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val handleSave: () -> Unit = {
        formState.attempted = true
        formState.toFormData(unitSystem)?.let(onSave)
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.screenMargin)
                .padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        GrowingSpaceFormFields(
            formState = formState,
            enabled = !isSaving,
            mode = mode,
            existingGeometryType = existingGeometryType,
            unitSystem = unitSystem,
            areas = areas,
        )
        if (autoPlaceOnMap != null && onAutoPlaceOnMapChange != null) {
            AutoPlaceOnMapCard(
                checked = autoPlaceOnMap,
                onCheckedChange = onAutoPlaceOnMapChange,
                enabled = !isSaving,
            )
        }
        if (saveError) {
            Text(
                text = stringResource(R.string.create_growing_space_save_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        GrowingSpaceFormActions(
            isSaving = isSaving,
            onSave = handleSave,
            onCancel = onCancel,
        )
    }
}

@Composable
private fun AutoPlaceOnMapCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
                Text(
                    text = stringResource(R.string.form_growing_space_auto_place_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.form_growing_space_auto_place_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = Modifier.testTag("growing_space_auto_place_switch"),
            )
        }
    }
}
