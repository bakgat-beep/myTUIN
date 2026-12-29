package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/**
 * FeatureCollection builders for the Garden map (Step 9f).
 *
 * Converts each MapShape into a MapLibre Feature with the style
 * properties that MapShapeStyle chose. Grouped by MapShapeKind so
 * each source receives only its own shapes and the layer stack keeps
 * the draw order the design intends (areas under, growing spaces on
 * top).
 *
 * The metre → WGS84 conversion happens here, using the garden
 * origin. It is the only place MapLibre types enter the codebase
 * alongside GardenMapStyle.
 */
object GardenMapFeatures {
    private const val GRID_PADDING_METRES = 10.0
    private const val COARSE_GRID_THRESHOLD = 60
    private const val COARSE_GRID_STEP = 5
    private const val FINE_GRID_STEP = 1
    private const val MAX_GRID_LINES_PER_AXIS = 120
    private const val MAX_GRID_COORD_METRES = 1_000_000.0

    private fun MapViewport.hasFiniteBounds(): Boolean = minX.isFinite() && maxX.isFinite() && minY.isFinite() && maxY.isFinite()

    fun grid(
        viewport: MapViewport,
        origin: Wgs84,
    ): FeatureCollection {
        if (!viewport.hasFiniteBounds()) {
            return FeatureCollection.fromFeatures(emptyList())
        }
        val minX = kotlin.math.floor((viewport.minX - GRID_PADDING_METRES).coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)).toLong()
        val maxX = kotlin.math.ceil((viewport.maxX + GRID_PADDING_METRES).coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)).toLong()
        val minY = kotlin.math.floor((viewport.minY - GRID_PADDING_METRES).coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)).toLong()
        val maxY = kotlin.math.ceil((viewport.maxY + GRID_PADDING_METRES).coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)).toLong()
        val spanX = (maxX - minX).coerceAtLeast(1L)
        val spanY = (maxY - minY).coerceAtLeast(1L)
        val baseStep =
            if (spanX > COARSE_GRID_THRESHOLD || spanY > COARSE_GRID_THRESHOLD) {
                COARSE_GRID_STEP.toLong()
            } else {
                FINE_GRID_STEP.toLong()
            }
        val maxSpan = maxOf(spanX, spanY)
        val minSafeStep =
            kotlin.math
                .ceil(maxSpan.toDouble() / MAX_GRID_LINES_PER_AXIS)
                .toLong()
                .coerceAtLeast(1L)
        val step = maxOf(baseStep, minSafeStep)
        val features = mutableListOf<Feature>()
        var x = minX
        while (x <= maxX) {
            features +=
                Feature.fromGeometry(
                    line(listOf(Coordinate(x.toDouble(), minY.toDouble()), Coordinate(x.toDouble(), maxY.toDouble())), origin),
                )
            x += step
        }
        var y = minY
        while (y <= maxY) {
            features +=
                Feature.fromGeometry(
                    line(listOf(Coordinate(minX.toDouble(), y.toDouble()), Coordinate(maxX.toDouble(), y.toDouble())), origin),
                )
            y += step
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun areas(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection = collection(shapes.filter { it.kind is MapShapeKind.Area }, origin)

    fun spatialObjects(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection = collection(shapes.filter { it.kind is MapShapeKind.SpatialObject }, origin)

    fun growingSpaces(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection = collection(shapes.filter { it.kind is MapShapeKind.GrowingSpace }, origin)

    fun plants(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection = collection(shapes.filter { it.kind is MapShapeKind.Plant }, origin)

    fun plantUnits(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection {
        val features = mutableListOf<Feature>()
        shapes.forEach { shape ->
            val plantKind = shape.kind as? MapShapeKind.Plant ?: return@forEach
            if (plantKind.spreadPoints.isEmpty()) return@forEach
            val style = MapShapeStyle.forKind(shape.kind)
            plantKind.spreadPoints.forEach { coord ->
                features +=
                    Feature.fromGeometry(point(coord, origin)).apply {
                        addStringProperty(MapLibreStyleConstants.PROP_SHAPE_ID, shape.id)
                        addStringProperty(MapLibreStyleConstants.PROP_FILL_COLOR, style.fillColor)
                        addNumberProperty(MapLibreStyleConstants.PROP_FILL_OPACITY, 0.78)
                        addStringProperty(MapLibreStyleConstants.PROP_STROKE_COLOR, style.strokeColor)
                    }
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    private fun collection(
        shapes: List<MapShape>,
        origin: Wgs84,
    ): FeatureCollection {
        val features = shapes.mapNotNull { shape -> feature(shape, origin) }
        return FeatureCollection.fromFeatures(features)
    }

    private fun feature(
        shape: MapShape,
        origin: Wgs84,
    ): Feature? {
        val style = MapShapeStyle.forKind(shape.kind)
        val label =
            when (val k = shape.kind) {
                is MapShapeKind.GrowingSpace -> k.name
                is MapShapeKind.SpatialObject -> k.name
                is MapShapeKind.Plant -> k.plantName
                is MapShapeKind.Area -> k.name
            }
        val geometry =
            when (val g = shape.geometry) {
                is Geometry.Point -> point(g.at, origin)
                is Geometry.LineString -> line(g.vertices, origin)
                is Geometry.Polygon -> polygon(g.ring, origin)
            }
        return Feature
            .fromGeometry(geometry)
            .apply {
                addStringProperty(MapLibreStyleConstants.PROP_SHAPE_ID, shape.id)
                addStringProperty(MapLibreStyleConstants.PROP_LABEL, label)
                addStringProperty(MapLibreStyleConstants.PROP_FILL_COLOR, style.fillColor)
                addNumberProperty(MapLibreStyleConstants.PROP_FILL_OPACITY, style.fillOpacity.toDouble())
                addStringProperty(MapLibreStyleConstants.PROP_STROKE_COLOR, style.strokeColor)
                addNumberProperty(MapLibreStyleConstants.PROP_STROKE_WIDTH, style.strokeWidth.toDouble())
                val plantKind = shape.kind as? MapShapeKind.Plant
                if (plantKind != null) {
                    val iconId =
                        com.mytuin.gardenplanner.ui.components.PlantIconResolver.mapLibreImageId(
                            kind = plantKind.iconKind(),
                            isPlanned = plantKind.isPlanned,
                            isHistorical = plantKind.isHistorical,
                            quantity = plantKind.quantity,
                        )
                    addStringProperty(MapLibreStyleConstants.PROP_ICON_ID, iconId)
                    addNumberProperty(
                        MapLibreStyleConstants.PROP_ICON_SCALE,
                        com.mytuin.gardenplanner.ui.components.PlantIconResolver
                            .quantityScaleFor(plantKind.quantity)
                            .toDouble(),
                    )
                }
            }
    }

    private fun point(
        coordinate: Coordinate,
        origin: Wgs84,
    ): Point {
        val wgs = MetresToWgs84.toWgs84(origin, coordinate)
        return Point.fromLngLat(wgs.longitude, wgs.latitude)
    }

    private fun line(
        vertices: List<Coordinate>,
        origin: Wgs84,
    ): LineString {
        val points = vertices.map { point(it, origin) }
        return LineString.fromLngLats(points)
    }

    private fun polygon(
        ring: List<Coordinate>,
        origin: Wgs84,
    ): Polygon {
        val points = ring.map { point(it, origin) }
        return Polygon.fromLngLats(listOf(points))
    }
}
