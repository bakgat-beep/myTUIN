package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.ui.theme.Spacing

private const val BYTES_PER_MEGABYTE = 1024.0 * 1024.0
private const val PERCENT_MAX_INT = 100
private const val PERCENT_MAX = 100f

data class BasemapSheetState(
    val activeGardenId: String?,
    val basemap: MapBasemap,
    val hasValidCoordinates: Boolean,
    val offlineCacheState: OfflineCacheState,
    val onSelectBasemap: (MapBasemap) -> Unit,
    val onDownloadOffline: () -> Unit,
    val onClearOffline: () -> Unit,
    val onSetCoordinates: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapBasemapSection(
    state: BasemapSheetState,
    onDismissSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.map_basemap_header),
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            MapBasemap.entries.forEach { option ->
                FilterChip(
                    selected = state.basemap == option,
                    onClick = { state.onSelectBasemap(option) },
                    label = { Text(stringResource(basemapLabelRes(option))) },
                    leadingIcon = {
                        Icon(
                            imageVector = basemapIcon(option),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("map_basemap_chip_${option.id}"),
                )
            }
        }
        if (state.basemap != MapBasemap.NONE) {
            if (!state.hasValidCoordinates) {
                MissingCoordinatesCard(
                    onSetCoordinates = {
                        onDismissSheet()
                        state.onSetCoordinates()
                    },
                )
            } else if (state.activeGardenId != null) {
                OfflineCacheCard(
                    cacheState = state.offlineCacheState,
                    onDownloadOffline = state.onDownloadOffline,
                    onClearOffline = state.onClearOffline,
                )
            }
        }
    }
}

@Composable
private fun MissingCoordinatesCard(onSetCoordinates: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.map_basemap_needs_coords_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(
                onClick = onSetCoordinates,
                modifier = Modifier.testTag("map_basemap_set_coords_button"),
            ) {
                Text(stringResource(R.string.map_basemap_set_coords_action))
            }
        }
    }
}

@Composable
private fun OfflineCacheCard(
    cacheState: OfflineCacheState,
    onDownloadOffline: () -> Unit,
    onClearOffline: () -> Unit,
) {
    var showClearConfirm by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    if (showClearConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.map_offline_clear_confirm_title)) },
            text = { Text(stringResource(R.string.map_offline_clear_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearOffline()
                    },
                    modifier = Modifier.testTag("map_offline_clear_confirm_button"),
                ) {
                    Text(stringResource(R.string.map_offline_clear_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.testTag("map_offline_clear_cancel_button"),
                ) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        )
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            when (cacheState) {
                OfflineCacheState.Idle -> {
                    OfflineIdleContent(onDownloadOffline = onDownloadOffline)
                }

                OfflineCacheState.Checking -> {
                    Text(
                        text = stringResource(R.string.map_offline_cache_checking),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is OfflineCacheState.Downloading -> {
                    OfflineDownloadingContent(progressPercent = cacheState.progressPercent)
                }

                is OfflineCacheState.Cached -> {
                    OfflineCachedContent(
                        sizeBytes = cacheState.sizeBytes,
                        onUpdate = onDownloadOffline,
                        onClear = { showClearConfirm = true },
                    )
                }

                is OfflineCacheState.Error -> {
                    OfflineErrorContent(
                        errorKind = cacheState.kind,
                        onRetry = onDownloadOffline,
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineIdleContent(onDownloadOffline: () -> Unit) {
    Text(
        text = stringResource(R.string.map_offline_cache_auto),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(
        onClick = onDownloadOffline,
        modifier = Modifier.testTag("map_offline_save_button"),
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudDownload,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.map_offline_cache_save_action),
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

@Composable
private fun OfflineDownloadingContent(progressPercent: Int) {
    val clamped = progressPercent.coerceIn(0, PERCENT_MAX_INT)
    Text(
        text = stringResource(R.string.map_offline_cache_downloading, clamped),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinearProgressIndicator(
        progress = { clamped / PERCENT_MAX },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.xs)
                .testTag("map_offline_progress"),
    )
}

@Composable
private fun OfflineCachedContent(
    sizeBytes: Long,
    onUpdate: () -> Unit,
    onClear: () -> Unit,
) {
    val sizeMb = sizeBytes.coerceAtLeast(0L) / BYTES_PER_MEGABYTE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudDone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.map_offline_cache_saved, sizeMb),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TextButton(
            onClick = onUpdate,
            modifier = Modifier.testTag("map_offline_update_button"),
        ) {
            Text(stringResource(R.string.map_offline_cache_update_action))
        }
        TextButton(
            onClick = onClear,
            modifier = Modifier.testTag("map_offline_clear_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.map_offline_cache_clear_action),
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }
    }
}

@Composable
private fun OfflineErrorContent(
    errorKind: OfflineCacheErrorKind,
    onRetry: () -> Unit,
) {
    val messageRes =
        when (errorKind) {
            OfflineCacheErrorKind.SAVE_FAILED -> R.string.map_offline_cache_error
            OfflineCacheErrorKind.STATUS_CHECK_FAILED -> R.string.map_offline_cache_error_check
            OfflineCacheErrorKind.CLEAR_FAILED -> R.string.map_offline_cache_error_clear
            OfflineCacheErrorKind.TILE_LIMIT_EXCEEDED -> R.string.map_offline_cache_error_limit
        }
    Text(
        text = stringResource(messageRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
    TextButton(
        onClick = onRetry,
        modifier = Modifier.testTag("map_offline_retry_button"),
    ) {
        Text(stringResource(R.string.error_retry))
    }
}

private fun basemapLabelRes(basemap: MapBasemap): Int =
    when (basemap) {
        MapBasemap.NONE -> R.string.map_basemap_none
        MapBasemap.SATELLITE -> R.string.map_basemap_satellite
        MapBasemap.STREET -> R.string.map_basemap_street
    }

private fun basemapIcon(basemap: MapBasemap): ImageVector =
    when (basemap) {
        MapBasemap.NONE -> Icons.Outlined.GridOn
        MapBasemap.SATELLITE -> Icons.Outlined.SatelliteAlt
        MapBasemap.STREET -> Icons.Outlined.Map
    }
