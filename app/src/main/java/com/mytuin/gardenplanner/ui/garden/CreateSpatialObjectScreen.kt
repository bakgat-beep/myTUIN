package com.mytuin.gardenplanner.ui.garden

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSpatialObjectScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateSpatialObjectViewModel = hiltViewModel(),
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

    LaunchedEffect(uiState.savedObjectId) {
        if (uiState.savedObjectId != null) {
            viewModel.onSavedHandled()
            onNavigateBack()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { CreateSpatialObjectTopBar(scrollBehavior = scrollBehavior, onNavigateBack = attemptBack) },
    ) { innerPadding ->
        CreateSpatialObjectContent(
            seed = SpatialObjectFormSeed(),
            mode = SpatialObjectFormMode.CREATE,
            areas = areas,
            isSaving = uiState.isSaving,
            saveError = uiState.saveError,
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
private fun CreateSpatialObjectTopBar(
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
        title = { Text(stringResource(R.string.create_spatial_object_title)) },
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

@Composable
fun CreateSpatialObjectContent(
    seed: SpatialObjectFormSeed,
    mode: SpatialObjectFormMode,
    areas: List<Area>,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (SpatialObjectFormData) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onDirtyChange: ((Boolean) -> Unit)? = null,
) {
    val formState = rememberSpatialObjectFormState(mode = mode, seed = seed)
    val dirty = formState.isDirty(seed)
    LaunchedEffect(dirty, onDirtyChange) {
        onDirtyChange?.invoke(dirty)
    }

    val handleSave: () -> Unit = {
        formState.attempted = true
        formState.toFormData()?.let(onSave)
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
            mode = mode,
            areas = areas,
            currentGeometryTypeLabel = null,
        )
        if (saveError) {
            Text(
                text = stringResource(R.string.create_spatial_object_save_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        SpatialObjectFormActions(
            isSaving = isSaving,
            onSave = handleSave,
            onCancel = onCancel,
        )
    }
}
