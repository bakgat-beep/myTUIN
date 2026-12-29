package com.mytuin.gardenplanner.ui.garden

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.remember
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
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGrowingSpaceScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditGrowingSpaceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isFormDirty by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val attemptBack: () -> Unit = { if (isFormDirty && !uiState.isSaving) showDiscardDialog = true else onNavigateBack() }
    BackHandler(enabled = isFormDirty && !uiState.isSaving) { showDiscardDialog = true }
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
        topBar = { EditGrowingSpaceTopBar(uiState.space?.name, scrollBehavior, attemptBack) },
    ) { innerPadding ->
        EditGrowingSpaceBody(
            uiState = uiState,
            onSave = viewModel::save,
            onCancel = attemptBack,
            onDirtyChange = { isFormDirty = it },
            onRetry = viewModel::retry,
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

@Suppress("LongParameterList")
@Composable
private fun EditGrowingSpaceBody(
    uiState: EditGrowingSpaceUiState,
    onSave: (GrowingSpaceFormData) -> Unit,
    onCancel: () -> Unit,
    onDirtyChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val space = uiState.space
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        uiState.loadError || space == null ->
            ErrorState(
                message = stringResource(R.string.edit_growing_space_load_error),
                onRetry = onRetry,
                modifier = modifier,
            )
        else ->
            EditGrowingSpaceContent(
                space = space,
                isSaving = uiState.isSaving,
                saveError = uiState.saveError,
                onSave = onSave,
                onCancel = onCancel,
                unitSystem = uiState.unitSystem,
                areas = uiState.areas,
                onDirtyChange = onDirtyChange,
                modifier = modifier,
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditGrowingSpaceTopBar(
    spaceName: String?,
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
        title = {
            Text(text = spaceName ?: stringResource(R.string.edit_growing_space_title))
        },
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
fun EditGrowingSpaceContent(
    space: GrowingSpace,
    isSaving: Boolean,
    saveError: Boolean,
    onSave: (GrowingSpaceFormData) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    areas: List<com.mytuin.gardenplanner.domain.model.garden.Area> = emptyList(),
    onDirtyChange: ((Boolean) -> Unit)? = null,
) {
    val seed = remember(space, unitSystem) { GrowingSpaceFormSeed.fromSpace(space, unitSystem) }
    val formState = rememberGrowingSpaceFormState(seed, unitSystem = unitSystem, key = space.id)
    val dirty = formState.isDirty(seed)
    LaunchedEffect(dirty, onDirtyChange) {
        onDirtyChange?.invoke(dirty)
    }

    EditGrowingSpaceLayout(
        formState = formState,
        space = space,
        unitSystem = unitSystem,
        areas = areas,
        isSaving = isSaving,
        saveError = saveError,
        onSave = onSave,
        onCancel = onCancel,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun EditGrowingSpaceLayout(
    formState: GrowingSpaceFormState,
    space: GrowingSpace,
    unitSystem: UnitSystem,
    areas: List<com.mytuin.gardenplanner.domain.model.garden.Area>,
    isSaving: Boolean,
    saveError: Boolean,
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        GrowingSpaceFormFields(
            formState = formState,
            enabled = !isSaving,
            mode = GrowingSpaceFormMode.EDIT,
            existingGeometryType = space.geometry?.geometryType,
            unitSystem = unitSystem,
            areas = areas,
        )
        if (saveError) {
            Text(
                text = stringResource(R.string.edit_growing_space_save_error),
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
