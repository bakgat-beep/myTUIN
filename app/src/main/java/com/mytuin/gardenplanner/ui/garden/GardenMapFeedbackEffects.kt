package com.mytuin.gardenplanner.ui.garden

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R

@Suppress("LongParameterList")
@Composable
internal fun GardenMapFeedbackEffects(
    editState: GardenMapEditUiState,
    suitabilityEvaluationFailed: Boolean,
    selectedSuitabilityPlantId: String?,
    rejectedDragNonce: Int,
    snackbarHostState: SnackbarHostState,
    callbacks: GardenMapScreenCallbacks,
    transientErrorRes: Int? = null,
) {
    ArchiveNoticeSnackbarEffect(
        archivedNotice = editState.lastArchived,
        snackbarHostState = snackbarHostState,
        callbacks = callbacks,
    )
    DetachedPlantNoticeSnackbarEffect(
        detachedNotice = editState.lastDetachedPlant,
        snackbarHostState = snackbarHostState,
        callbacks = callbacks,
    )
    PlantsOutsideSpaceNoticeSnackbarEffect(
        notice = editState.plantsOutsideSpaceNotice,
        snackbarHostState = snackbarHostState,
        onDismiss = callbacks.onDismissPlantsOutsideSpaceNotice,
    )
    EditFeedbackSnackbarEffects(
        hasError = editState.error,
        suitabilityEvaluationFailed = suitabilityEvaluationFailed,
        selectedSuitabilityPlantId = selectedSuitabilityPlantId,
        rejectedDragNonce = rejectedDragNonce,
        snackbarHostState = snackbarHostState,
        onErrorHandled = callbacks.onErrorHandled,
    )
    TransientMapErrorSnackbarEffect(
        errorRes = transientErrorRes,
        snackbarHostState = snackbarHostState,
        onHandled = callbacks.onTransientErrorHandled,
    )
}

@Composable
private fun TransientMapErrorSnackbarEffect(
    errorRes: Int?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
) {
    val message = errorRes?.let { stringResource(it) }
    LaunchedEffect(errorRes) {
        if (errorRes != null && message != null) {
            try {
                snackbarHostState.showSnackbar(message)
            } finally {
                onHandled()
            }
        }
    }
}

@Composable
private fun ArchiveNoticeSnackbarEffect(
    archivedNotice: ArchivedMapShapeNotice?,
    snackbarHostState: SnackbarHostState,
    callbacks: GardenMapScreenCallbacks,
) {
    val archivedFallbackLabel = archivedNotice?.let { noticeShapeKindLabel(it.kind) }
    val archivedMsg =
        archivedNotice?.let { notice ->
            stringResource(R.string.map_archive_snackbar_format, notice.shapeName ?: archivedFallbackLabel.orEmpty())
        }
    val undoLabel = stringResource(R.string.map_archive_undo_action)
    LaunchedEffect(archivedNotice?.nonce) {
        val notice = archivedNotice ?: return@LaunchedEffect
        val message = archivedMsg ?: return@LaunchedEffect
        var actionPerformed = false
        try {
            val result =
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
            actionPerformed = result == SnackbarResult.ActionPerformed
            if (actionPerformed) {
                callbacks.onUndoArchive(notice)
            }
        } finally {
            if (!actionPerformed) {
                callbacks.onDismissArchiveUndo()
            }
        }
    }
}

@Composable
private fun DetachedPlantNoticeSnackbarEffect(
    detachedNotice: DetachedPlantNotice?,
    snackbarHostState: SnackbarHostState,
    callbacks: GardenMapScreenCallbacks,
) {
    val fallbackLabel = stringResource(R.string.map_shape_kind_plant)
    val detachedMsg =
        detachedNotice?.let { notice ->
            stringResource(R.string.map_detached_plant_snackbar_format, notice.plantName ?: fallbackLabel)
        }
    val undoLabel = stringResource(R.string.map_archive_undo_action)
    LaunchedEffect(detachedNotice?.nonce) {
        val notice = detachedNotice ?: return@LaunchedEffect
        val message = detachedMsg ?: return@LaunchedEffect
        var actionPerformed = false
        try {
            val result =
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
            actionPerformed = result == SnackbarResult.ActionPerformed
            if (actionPerformed) {
                callbacks.onUndoDetachedPlant(notice)
            }
        } finally {
            if (!actionPerformed) {
                callbacks.onDismissDetachedPlant()
            }
        }
    }
}

@Composable
private fun PlantsOutsideSpaceNoticeSnackbarEffect(
    notice: PlantsOutsideSpaceNotice?,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
) {
    val outsideMsg =
        notice?.let {
            pluralStringResource(R.plurals.map_space_plants_outside_warning, it.outsideCount, it.outsideCount)
        }
    LaunchedEffect(notice?.nonce) {
        if (notice == null || outsideMsg == null) return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(
                message = outsideMsg,
                duration = SnackbarDuration.Long,
            )
        } finally {
            onDismiss()
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun EditFeedbackSnackbarEffects(
    hasError: Boolean,
    suitabilityEvaluationFailed: Boolean,
    selectedSuitabilityPlantId: String?,
    rejectedDragNonce: Int,
    snackbarHostState: SnackbarHostState,
    onErrorHandled: () -> Unit,
) {
    val saveErrorMsg = stringResource(R.string.map_edit_save_error)
    val suitabilityErrorMsg = stringResource(R.string.map_suitability_evaluation_error)
    val dragRejectedMsg = stringResource(R.string.map_edit_drag_rejected)
    var lastSuitabilityErrorPlantId by rememberSaveable { mutableStateOf<String?>(null) }
    var suitabilityErrorShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hasError) {
        if (hasError) {
            try {
                snackbarHostState.showSnackbar(saveErrorMsg)
            } finally {
                onErrorHandled()
            }
        }
    }
    LaunchedEffect(suitabilityEvaluationFailed, selectedSuitabilityPlantId) {
        if (!suitabilityEvaluationFailed) {
            suitabilityErrorShown = false
            lastSuitabilityErrorPlantId = null
        } else if (!suitabilityErrorShown || lastSuitabilityErrorPlantId != selectedSuitabilityPlantId) {
            suitabilityErrorShown = true
            lastSuitabilityErrorPlantId = selectedSuitabilityPlantId
            snackbarHostState.showSnackbar(suitabilityErrorMsg)
        }
    }
    LaunchedEffect(rejectedDragNonce) {
        if (rejectedDragNonce > 0) {
            snackbarHostState.showSnackbar(dragRejectedMsg)
        }
    }
}

@Composable
private fun noticeShapeKindLabel(kind: MapShapeKind): String =
    when (kind) {
        is MapShapeKind.GrowingSpace -> stringResource(R.string.map_shape_kind_growing_space)
        is MapShapeKind.SpatialObject -> stringResource(R.string.map_shape_kind_spatial_object)
        is MapShapeKind.Plant -> stringResource(R.string.map_shape_kind_plant)
        is MapShapeKind.Area -> stringResource(R.string.map_shape_kind_area)
    }
