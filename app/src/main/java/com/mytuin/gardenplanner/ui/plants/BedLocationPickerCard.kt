package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.ui.garden.MapBedLayoutHelper
import com.mytuin.gardenplanner.ui.garden.MapEditorGeometryOps
import com.mytuin.gardenplanner.ui.theme.Spacing
import kotlin.math.min

private const val MIN_WORLD_SPAN = 0.5
private const val BOUNDS_PADDING_FRACTION = 0.12
private const val CANVAS_HEIGHT_DP = 176
private const val BG_ALPHA = 0.25f
private const val FILL_ALPHA = 0.7f
private const val CROSSHAIR_ALPHA = 0.6f
private const val BORDER_STROKE_DP = 3
private const val LINE_STROKE_DP = 4
private const val POINT_SPACE_RADIUS_DP = 18
private const val EXISTING_DOT_RADIUS_DP = 5
private const val CROSSHAIR_HALF_DP = 14
private const val CROSSHAIR_STROKE_DP = 1.5f
private const val PIN_RADIUS_DP = 8
private const val PIN_STROKE_DP = 2
private const val CENTER_DIVISOR = 2f

private data class PickerWorldBounds(
    val minX: Double,
    val maxY: Double,
    val worldWidth: Double,
    val worldHeight: Double,
) {
    fun screenTransform(
        widthPx: Float,
        heightPx: Float,
    ): Triple<Float, Float, Float> {
        val scale = min(widthPx / worldWidth.toFloat(), heightPx / worldHeight.toFloat())
        val offsetX = (widthPx - worldWidth.toFloat() * scale) / CENTER_DIVISOR
        val offsetY = (heightPx - worldHeight.toFloat() * scale) / CENTER_DIVISOR
        return Triple(scale, offsetX, offsetY)
    }

    fun toScreen(
        coord: Coordinate,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
    ): Offset =
        Offset(
            x = offsetX + ((coord.x - minX).toFloat() * scale),
            y = offsetY + ((maxY - coord.y).toFloat() * scale),
        )
}

private fun computePickerBounds(geometry: Geometry): PickerWorldBounds? {
    val rawBox = MapEditorGeometryOps.boundingBoxOf(geometry) ?: return null
    val spanX = rawBox.width.coerceAtLeast(MIN_WORLD_SPAN)
    val spanY = rawBox.height.coerceAtLeast(MIN_WORLD_SPAN)
    val padX = spanX * BOUNDS_PADDING_FRACTION
    val padY = spanY * BOUNDS_PADDING_FRACTION
    val minX = rawBox.minX - padX
    val maxX = rawBox.maxX + padX
    val minY = rawBox.minY - padY
    val maxY = rawBox.maxY + padY
    return PickerWorldBounds(
        minX = minX,
        maxY = maxY,
        worldWidth = (maxX - minX).coerceAtLeast(MIN_WORLD_SPAN),
        worldHeight = (maxY - minY).coerceAtLeast(MIN_WORLD_SPAN),
    )
}

/**
 * Interactive top-down preview of a GrowingSpace where users can tap
 * to choose or adjust a plant's exact coordinate inside the bed.
 */
@Composable
fun BedLocationPickerCard(
    space: GrowingSpace,
    existingPlantsInSpace: List<PlantInstance>,
    coordX: Double?,
    coordY: Double?,
    onCoordinateSelected: (Double, Double) -> Unit,
    onClearCoordinate: () -> Unit,
    modifier: Modifier = Modifier,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
) {
    val geometry = space.geometry ?: return
    val bounds = computePickerBounds(geometry) ?: return
    var showOutsideHint by remember(space.id) { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth().testTag("bed_location_picker_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(text = stringResource(R.string.create_plant_spot_header, space.name), style = MaterialTheme.typography.titleSmall)
            Text(
                text = formatPickerSpotText(coordX, coordY, unitSystem),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showOutsideHint) {
                Text(
                    text = stringResource(R.string.bed_picker_outside_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("bed_location_picker_outside_hint"),
                )
            }
            BedLocationCanvas(
                spaceId = space.id,
                spaceName = space.name,
                geometry = geometry,
                bounds = bounds,
                existingPlantsInSpace = existingPlantsInSpace,
                coordX = coordX,
                coordY = coordY,
                onCoordinateSelected = { x, y ->
                    showOutsideHint = false
                    onCoordinateSelected(x, y)
                },
                onTapOutside = { showOutsideHint = true },
            )
            if (coordX != null && coordY != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onClearCoordinate, modifier = Modifier.testTag("bed_location_picker_clear")) {
                        Text(stringResource(R.string.create_plant_spot_clear))
                    }
                }
            }
        }
    }
}

@Composable
private fun formatPickerSpotText(
    coordX: Double?,
    coordY: Double?,
    unitSystem: UnitSystem,
): String =
    when {
        coordX == null || coordY == null -> stringResource(R.string.create_plant_spot_tap_hint)
        unitSystem == UnitSystem.METRIC -> stringResource(R.string.create_plant_spot_selected_format, coordX, coordY)
        else ->
            stringResource(
                R.string.create_plant_spot_selected_feet_format,
                UnitConverter.lengthToDisplay(coordX, unitSystem),
                UnitConverter.lengthToDisplay(coordY, unitSystem),
            )
    }

@Suppress("LongParameterList")
@Composable
private fun BedLocationCanvas(
    spaceId: String,
    spaceName: String,
    geometry: Geometry,
    bounds: PickerWorldBounds,
    existingPlantsInSpace: List<PlantInstance>,
    coordX: Double?,
    coordY: Double?,
    onCoordinateSelected: (Double, Double) -> Unit,
    onTapOutside: () -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val pinRingColor = MaterialTheme.colorScheme.onPrimary
    val bedFillColor = MaterialTheme.colorScheme.secondaryContainer
    val existingDotColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val canvasDescription = stringResource(R.string.bed_picker_canvas_cd, spaceName)

    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CANVAS_HEIGHT_DP.dp)
                .testTag("bed_location_picker_canvas")
                .semantics { contentDescription = canvasDescription }
                .pointerInput(spaceId, bounds, geometry) {
                    detectTapGestures { offset ->
                        val (scale, offsetX, offsetY) =
                            bounds.screenTransform(size.width.toFloat(), size.height.toFloat())
                        if (scale <= 0f || !scale.isFinite()) return@detectTapGestures
                        val tappedX = bounds.minX + (offset.x - offsetX) / scale
                        val tappedY = bounds.maxY - (offset.y - offsetY) / scale
                        val tapped = Coordinate(tappedX, tappedY)
                        if (MapEditorGeometryOps.containsPoint(geometry, tapped)) {
                            onCoordinateSelected(tappedX, tappedY)
                        } else {
                            onTapOutside()
                        }
                    }
                },
    ) {
        val (scale, offsetX, offsetY) = bounds.screenTransform(size.width, size.height)
        val toScreen: (Coordinate) -> Offset = { coord -> bounds.toScreen(coord, scale, offsetX, offsetY) }

        drawRect(color = gridColor.copy(alpha = BG_ALPHA))
        drawPickerSpaceGeometry(geometry, toScreen, primaryColor, bedFillColor)
        drawExistingPlants(geometry, existingPlantsInSpace, toScreen, existingDotColor)
        if (coordX != null && coordY != null) {
            drawSelectedPin(toScreen(Coordinate(coordX, coordY)), primaryColor, pinRingColor)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPickerSpaceGeometry(
    geometry: Geometry,
    toScreen: (Coordinate) -> Offset,
    primaryColor: androidx.compose.ui.graphics.Color,
    bedFillColor: androidx.compose.ui.graphics.Color,
) {
    when (geometry) {
        is Geometry.Polygon -> drawPolygonGeometry(geometry, toScreen, primaryColor, bedFillColor)
        is Geometry.LineString ->
            for (i in 0 until geometry.vertices.lastIndex) {
                drawLine(
                    color = primaryColor,
                    start = toScreen(geometry.vertices[i]),
                    end = toScreen(geometry.vertices[i + 1]),
                    strokeWidth = LINE_STROKE_DP.dp.toPx(),
                )
            }
        is Geometry.Point ->
            drawCircle(color = bedFillColor, radius = POINT_SPACE_RADIUS_DP.dp.toPx(), center = toScreen(geometry.at))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPolygonGeometry(
    polygon: Geometry.Polygon,
    toScreen: (Coordinate) -> Offset,
    primaryColor: androidx.compose.ui.graphics.Color,
    bedFillColor: androidx.compose.ui.graphics.Color,
) {
    if (polygon.ring.isEmpty()) return
    val path = buildPolygonPath(polygon.ring, toScreen)
    drawPath(path = path, color = bedFillColor.copy(alpha = FILL_ALPHA))
    drawPath(path = path, color = primaryColor, style = Stroke(width = BORDER_STROKE_DP.dp.toPx()))
}

private fun buildPolygonPath(
    ring: List<Coordinate>,
    toScreen: (Coordinate) -> Offset,
): Path =
    Path().apply {
        val first = toScreen(ring.first())
        moveTo(first.x, first.y)
        ring.drop(1).forEach { pt ->
            val screen = toScreen(pt)
            lineTo(screen.x, screen.y)
        }
        close()
    }

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawExistingPlants(
    spaceGeometry: Geometry,
    instances: List<PlantInstance>,
    toScreen: (Coordinate) -> Offset,
    dotColor: androidx.compose.ui.graphics.Color,
) {
    val sorted = instances.sortedWith(compareBy({ it.createdAt }, { it.id }))
    val total = sorted.size.coerceAtLeast(1)
    val baseRadiusPx = EXISTING_DOT_RADIUS_DP.dp.toPx()
    sorted.forEachIndexed { index, plant ->
        val geom = plant.geometry
        val anchor =
            if (geom != null) {
                when (geom) {
                    is Geometry.Point -> geom.at
                    is Geometry.LineString, is Geometry.Polygon -> MapEditorGeometryOps.centroidOf(geom)
                }
            } else {
                MapBedLayoutHelper.orientedSlotPoint(spaceGeometry, index, total)
            } ?: return@forEachIndexed
        val qty = (plant.quantity ?: 1).coerceAtLeast(1)
        val alpha = if (geom != null) 0.9f else 0.55f
        val color = dotColor.copy(alpha = alpha)
        if (qty > 1) {
            val spreadPts =
                MapBedLayoutHelper.distributeUnits(
                    geometry = if (geom != null) geom else spaceGeometry,
                    quantity = qty,
                    maxUnits = 16,
                    centerOverride = anchor,
                    clusterRadiusMetres = 0.14,
                )
            spreadPts.forEach { pt ->
                drawCircle(color = color.copy(alpha = alpha * 0.45f), radius = baseRadiusPx * 0.55f, center = toScreen(pt))
            }
        }
        val radiusScale = if (qty >= 10) 1.45f else if (qty >= 5) 1.28f else if (qty >= 2) 1.15f else 1f
        drawCircle(color = color, radius = baseRadiusPx * radiusScale, center = toScreen(anchor))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSelectedPin(
    pin: Offset,
    primaryColor: androidx.compose.ui.graphics.Color,
    pinRingColor: androidx.compose.ui.graphics.Color,
) {
    val half = CROSSHAIR_HALF_DP.dp.toPx()
    val crosshairColor = primaryColor.copy(alpha = CROSSHAIR_ALPHA)
    val crosshairStroke = CROSSHAIR_STROKE_DP.dp.toPx()
    drawLine(color = crosshairColor, start = Offset(pin.x - half, pin.y), end = Offset(pin.x + half, pin.y), strokeWidth = crosshairStroke)
    drawLine(color = crosshairColor, start = Offset(pin.x, pin.y - half), end = Offset(pin.x, pin.y + half), strokeWidth = crosshairStroke)
    drawCircle(color = primaryColor, radius = PIN_RADIUS_DP.dp.toPx(), center = pin)
    drawCircle(
        color = pinRingColor,
        radius = PIN_RADIUS_DP.dp.toPx(),
        center = pin,
        style = Stroke(width = PIN_STROKE_DP.dp.toPx()),
    )
}
