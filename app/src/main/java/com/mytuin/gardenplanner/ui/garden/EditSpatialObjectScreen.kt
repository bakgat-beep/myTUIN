package com.mytuin.gardenplanner.ui.garden

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSpatialObjectScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditSpatialObjectViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    var isFormDirty by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val attemptBack: () -> Unit = {
        if (isFormDirty && !uiState.isSaving) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = isFormDirty && !uiState.isSaving) {
        showDiscardDialog = true
    }

    LaunchedEffect(uiState.savedEvent) {
        if (uiState.savedEvent) {
            viewModel.onSavedHandled()
            onNavigateBack()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { EditSpatialObjectTopBar(scrollBehavior = scrollBehavior, onNavigateBack = attemptBack) },
    ) { innerPadding ->
        EditSpatialObjectBody(
            uiState = uiState,
            areas = areas,
            onSave = viewModel::save,
            onCancel = attemptBack,
            onDirtyChange = { isFormDirty = it },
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
private fun EditSpatialObjectTopBar(
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
    onNavigateBack: () -> Unit,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = { Text(stringResource(R.string.edit_spatial_object_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_action),
                )
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun EditSpatialObjectBody(
    uiState: EditSpatialObjectUiState,
    areas: List<Area>,
    onSave: (SpatialObjectFormData) -> Unit,
    onCancel: () -> Unit,
    onDirtyChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spatialObject = uiState.spatialObject
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        uiState.loadError || spatialObject == null ->
            ErrorState(
                message = stringResource(R.string.edit_spatial_object_load_error),
                modifier = modifier,
            )
        else ->
            EditSpatialObjectContent(
                spatialObject = spatialObject,
                areas = areas,
                isSaving = uiState.isSaving,
                saveError = uiState.saveError,
                onSave = onSave,
                onCancel = onCancel,
                onDirtyChange = onDirtyChange,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
fun EditSpatialObjectContent(
    spatialObject: SpatialObject,
    areas: List<Area>,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (SpatialObjectFormData) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onDirtyChange: ((Boolean) -> Unit)? = null,
) {
    val seed = SpatialObjectFormSeed.fromObject(spatialObject)
    val formState =
        rememberSpatialObjectFormState(
            mode = SpatialObjectFormMode.EDIT,
            seed = seed,
        )
    val dirty = formState.isDirty(seed)
    LaunchedEffect(dirty, onDirtyChange) {
        onDirtyChange?.invoke(dirty)
    }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        SpatialObjectFormFields(
            formState = formState,
            enabled = !isSaving,
            mode = SpatialObjectFormMode.EDIT,
            areas = areas,
            currentGeometryTypeLabel =
                stringResource(geometryTypeLabelRes(spatialObject.geometry.geometryType)),
        )
        if (saveError) {
            Text(
                text = stringResource(R.string.edit_spatial_object_save_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        SpatialObjectFormActions(
            isSaving = isSaving,
            onSave = {
                formState.attempted = true
                formState.toFormData()?.let(onSave)
            },
            onCancel = onCancel,
        )
    }
}

@StringRes
private fun geometryTypeLabelRes(type: GeometryType): Int =
    when (type) {
        GeometryType.POINT -> R.string.growing_space_detail_geometry_point
        GeometryType.LINE -> R.string.growing_space_detail_geometry_line
        GeometryType.POLYGON -> R.string.growing_space_detail_geometry_polygon
    }
