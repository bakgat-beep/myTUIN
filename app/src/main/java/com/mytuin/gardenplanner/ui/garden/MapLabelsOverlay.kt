package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import kotlin.math.roundToInt
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap

internal val PLANT_LABEL_OFFSET_DP = 21.dp
private const val LABEL_CULL_MARGIN_PX = 160f
private const val ALPHA_SURFACE_DEFAULT = 0.88f
private const val ALPHA_SURFACE_VARIANT = 0.86f
private const val ALPHA_CONTAINER_SELECTED = 0.94f
private const val ALPHA_PLANT_SELECTED = 0.96f
private const val ALPHA_PLANT_PLANNED = 0.90f
private const val ALPHA_PLANT_DEFAULT = 0.92f
private val BORDER_SELECTED_WIDTH = 1.5.dp
private val ICON_SIZE_SPACE = 12.dp
private val ICON_SIZE_PLANT = 14.dp
private val PILL_PADDING_H = 6.dp
private val PILL_PADDING_OBJECT_H = 5.dp
private val PILL_GAP_SMALL = 4.dp
private val PILL_GAP_TINY = 3.dp
private val PILL_PADDING_TINY_V = 1.5.dp

/**
 * Projected Material 3 label pills rendered synchronously over the
 * MapLibre canvas without requiring external glyph/font servers.
 */
@Suppress("LongParameterList")
@Composable
fun MapLabelsOverlay(
    map: MapLibreMap?,
    cameraTick: Int,
    shapes: List<MapShape>,
    origin: Wgs84,
    selectedShapeId: String? = null,
    onShapeTap: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    MapLabelsOverlay(
        map = map,
        cameraTickProvider = { cameraTick },
        shapes = shapes,
        origin = origin,
        selectedShapeId = selectedShapeId,
        onShapeTap = onShapeTap,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
internal fun MapLabelsOverlay(
    map: MapLibreMap?,
    cameraTickProvider: () -> Int,
    shapes: List<MapShape>,
    origin: Wgs84,
    selectedShapeId: String? = null,
    onShapeTap: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (map == null) return

    val anchorsById =
        remember(shapes) {
            shapes
                .mapNotNull { shape ->
                    MapEditorGeometryOps.centroidOf(shape.geometry)?.let { shape.id to it }
                }.toMap()
        }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    val plantOffsetPx = with(LocalDensity.current) { PLANT_LABEL_OFFSET_DP.toPx() }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { overlaySize = it },
    ) {
        shapes.forEach { shape ->
            val anchor = anchorsById[shape.id] ?: return@forEach
            key(shape.id) {
                val offsetY = if (shape.kind is MapShapeKind.Plant) plantOffsetPx else 0f
                ShapeLabelContent(
                    shape = shape,
                    isSelected = shape.id == selectedShapeId,
                    onShapeTap = onShapeTap,
                    modifier =
                        Modifier.positionProjectedAt(
                            map = map,
                            origin = origin,
                            anchor = anchor,
                            offsetY = offsetY,
                            overlaySize = overlaySize,
                            cameraTickProvider = cameraTickProvider,
                        ),
                )
            }
        }
    }
}

private fun isWithinCullBounds(
    screenX: Float,
    screenY: Float,
    overlaySize: IntSize,
): Boolean {
    if (!screenX.isFinite() || !screenY.isFinite()) return false
    if (overlaySize.width <= 0 || overlaySize.height <= 0) return true
    return screenX >= -LABEL_CULL_MARGIN_PX &&
        screenX <= overlaySize.width + LABEL_CULL_MARGIN_PX &&
        screenY >= -LABEL_CULL_MARGIN_PX &&
        screenY <= overlaySize.height + LABEL_CULL_MARGIN_PX
}

@Composable
internal fun ShapeLabelAtPoint(
    shape: MapShape,
    screenX: Float,
    screenY: Float,
    isSelected: Boolean,
    onShapeTap: ((String) -> Unit)?,
) {
    if (!screenX.isFinite() || !screenY.isFinite()) return
    val plantOffsetPx =
        if (shape.kind is MapShapeKind.Plant) {
            with(LocalDensity.current) { PLANT_LABEL_OFFSET_DP.toPx() }
        } else {
            0f
        }
    ShapeLabelContent(
        shape = shape,
        isSelected = isSelected,
        onShapeTap = onShapeTap,
        modifier = Modifier.positionCenteredAt(screenX, screenY + plantOffsetPx),
    )
}

@Composable
internal fun ShapeLabelContent(
    shape: MapShape,
    isSelected: Boolean,
    onShapeTap: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val clickHandler =
        remember(onShapeTap, shape.id) {
            onShapeTap?.let { handler -> { handler(shape.id) } }
        }

    when (val kind = shape.kind) {
        is MapShapeKind.GrowingSpace ->
            SpaceLabelPill(
                title = kind.name.ifBlank { stringResource(R.string.map_label_default_bed) },
                plantCount = kind.plantNames.size,
                totalPlantCount = kind.totalPlantCount,
                overlayBadge = kind.overlayBadge,
                overlayBadgeRes = kind.overlayBadgeRes,
                overlayBadgeArgs = kind.overlayBadgeArgs,
                isSelected = isSelected,
                onClick = clickHandler,
                modifier = modifier,
            )
        is MapShapeKind.SpatialObject ->
            if (kind.name.isNotBlank()) {
                ObjectLabelPill(
                    title = kind.name,
                    isSelected = isSelected,
                    onClick = clickHandler,
                    modifier = modifier,
                )
            }
        is MapShapeKind.Plant ->
            PlantLabelPill(
                title = kind.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) },
                iconKind = kind.iconKind(),
                isPlanned = kind.isPlanned,
                isHistorical = kind.isHistorical,
                isSelected = isSelected,
                onClick = clickHandler,
                modifier = modifier,
            )
        is MapShapeKind.Area ->
            if (kind.name.isNotBlank()) {
                AreaLabelPill(
                    title = kind.name,
                    spaceCount = kind.spaceCount,
                    isSelected = isSelected,
                    onClick = clickHandler,
                    modifier = modifier,
                )
            }
    }
}

private fun projectToScreen(
    map: MapLibreMap,
    origin: Wgs84,
    coordinate: Coordinate,
): android.graphics.PointF? =
    runCatching {
        val wgs = MetresToWgs84.toWgs84(origin, coordinate)
        if (!wgs.latitude.isFinite() || !wgs.longitude.isFinite()) return null
        val pt = map.projection.toScreenLocation(LatLng(wgs.latitude, wgs.longitude))
        pt.takeIf { it.x.isFinite() && it.y.isFinite() }
    }.getOrNull()

@Suppress("LongParameterList")
private fun Modifier.positionProjectedAt(
    map: MapLibreMap,
    origin: Wgs84,
    anchor: Coordinate,
    offsetY: Float,
    overlaySize: IntSize,
    cameraTickProvider: () -> Int,
): Modifier =
    layout { measurable, constraints ->
        // Read cameraTick only in the layout phase so pan/zoom repositions labels without recomposing pills.
        if (cameraTickProvider() < 0) return@layout layout(0, 0) {}
        val screenPt = projectToScreen(map, origin, anchor) ?: return@layout layout(0, 0) {}
        if (!isWithinCullBounds(screenPt.x, screenPt.y, overlaySize)) return@layout layout(0, 0) {}
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(0, 0) {
            placeable.placeRelative(
                x = (screenPt.x - placeable.width / 2f).roundToInt(),
                y = (screenPt.y + offsetY - placeable.height / 2f).roundToInt(),
            )
        }
    }

private fun Modifier.positionCenteredAt(
    centerX: Float,
    centerY: Float,
): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        if (!centerX.isFinite() || !centerY.isFinite()) {
            layout(0, 0) {}
        } else {
            layout(0, 0) {
                placeable.placeRelative(
                    x = (centerX - placeable.width / 2f).roundToInt(),
                    y = (centerY - placeable.height / 2f).roundToInt(),
                )
            }
        }
    }

@Suppress("LongParameterList")
@Composable
private fun SpaceLabelPill(
    title: String,
    plantCount: Int,
    totalPlantCount: Int,
    overlayBadge: String?,
    @androidx.annotation.StringRes overlayBadgeRes: Int? = null,
    overlayBadgeArgs: List<Any> = emptyList(),
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MapLabelTouchContainer(onClick = onClick, modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color =
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = ALPHA_CONTAINER_SELECTED)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = ALPHA_SURFACE_DEFAULT)
                },
            border =
                BorderStroke(
                    width = if (isSelected) BORDER_SELECTED_WIDTH else 1.dp,
                    color =
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                ),
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = PILL_PADDING_H, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(PILL_GAP_SMALL),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Yard,
                    contentDescription = null,
                    modifier = Modifier.size(ICON_SIZE_SPACE),
                    tint = MaterialTheme.colorScheme.primary,
                )
                val resolvedBadge =
                    when {
                        overlayBadgeRes == null -> overlayBadge
                        overlayBadgeArgs.isEmpty() -> stringResource(overlayBadgeRes)
                        overlayBadgeArgs.size == 1 -> stringResource(overlayBadgeRes, overlayBadgeArgs[0])
                        else -> stringResource(overlayBadgeRes, overlayBadgeArgs[0], overlayBadgeArgs[1])
                    }
                val baseLabel =
                    when {
                        plantCount <= 0 -> title
                        totalPlantCount > plantCount -> "$title · $plantCount ($totalPlantCount)"
                        else -> "$title · $plantCount"
                    }
                val fullLabel = if (!resolvedBadge.isNullOrBlank()) "$baseLabel · $resolvedBadge" else baseLabel
                Text(
                    text = fullLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ObjectLabelPill(
    title: String,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MapLabelTouchContainer(onClick = onClick, modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = ALPHA_SURFACE_VARIANT),
            border =
                if (isSelected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PILL_PADDING_OBJECT_H, vertical = 1.dp),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantLabelPill(
    title: String,
    iconKind: PlantIconKind,
    isPlanned: Boolean,
    isHistorical: Boolean,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MapLabelTouchContainer(onClick = onClick, modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color =
                when {
                    isSelected -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = ALPHA_PLANT_SELECTED)
                    isHistorical -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = ALPHA_SURFACE_VARIANT)
                    isPlanned -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = ALPHA_PLANT_PLANNED)
                    else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = ALPHA_PLANT_DEFAULT)
                },
            border =
                if (isSelected) {
                    BorderStroke(BORDER_SELECTED_WIDTH, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = PILL_PADDING_OBJECT_H, vertical = PILL_PADDING_TINY_V),
                horizontalArrangement = Arrangement.spacedBy(PILL_GAP_TINY),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlantIcon(
                    kind = iconKind,
                    modifier = Modifier.size(ICON_SIZE_PLANT),
                )
                val formattedTitle =
                    when {
                        isHistorical -> stringResource(R.string.map_label_past_format, title)
                        isPlanned -> stringResource(R.string.map_label_plan_format, title)
                        else -> title
                    }
                val labelColor =
                    when {
                        isSelected -> MaterialTheme.colorScheme.onTertiaryContainer
                        isHistorical -> MaterialTheme.colorScheme.onSurfaceVariant
                        isPlanned -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                Text(
                    text = formattedTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AreaLabelPill(
    title: String,
    spaceCount: Int,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MapLabelTouchContainer(onClick = onClick, modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color =
                if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = ALPHA_CONTAINER_SELECTED)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = ALPHA_SURFACE_VARIANT)
                },
            border =
                BorderStroke(
                    width = if (isSelected) BORDER_SELECTED_WIDTH else 1.dp,
                    color =
                        if (isSelected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                ),
        ) {
            val label = if (spaceCount > 0) "$title · $spaceCount" else title
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color =
                    if (isSelected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PILL_PADDING_H, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun MapLabelTouchContainer(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (onClick == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
    } else {
        Box(
            modifier =
                modifier
                    .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
