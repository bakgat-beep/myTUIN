package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.renderPlantMarkerBitmap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.FeatureCollection

/**
 * Style constants and layer setup for the Garden map (Step 9f).
 *
 * Uses an inline offline base style (LOCAL_STYLE_JSON) so shapes always
 * render offline, and optionally installs a remote cached raster basemap
 * underneath the 1 m grid when garden coordinates are configured.
 */
object MapLibreStyleConstants {
    const val LOCAL_STYLE_JSON: String = """
        {
          "version": 8,
          "name": "myTUIN Garden Canvas",
          "sources": {},
          "layers": [
            {
              "id": "garden-canvas-background",
              "type": "background",
              "paint": {
                "background-color": "#F4F1EA"
              }
            }
          ]
        }
    """

    const val SOURCE_BASEMAP_SATELLITE = "garden-basemap-satellite"
    const val SOURCE_BASEMAP_STREET = "garden-basemap-street"
    const val SOURCE_GRID = "garden-grid"
    const val SOURCE_AREAS = "garden-areas"
    const val SOURCE_SPATIAL_OBJECTS = "garden-spatial-objects"
    const val SOURCE_GROWING_SPACES = "garden-growing-spaces"
    const val SOURCE_PLANT_UNITS = "garden-plant-units"
    const val SOURCE_PLANTS = "garden-plants"

    const val LAYER_BASEMAP_SATELLITE = "garden-basemap-satellite-layer"
    const val LAYER_BASEMAP_STREET = "garden-basemap-street-layer"
    const val LAYER_GRID_LINE = "garden-grid-line"
    const val LAYER_AREAS_FILL = "garden-areas-fill"
    const val LAYER_AREAS_LINE = "garden-areas-line"
    const val LAYER_SPATIAL_OBJECTS_FILL = "garden-spatial-objects-fill"
    const val LAYER_SPATIAL_OBJECTS_LINE = "garden-spatial-objects-line"
    const val LAYER_SPATIAL_OBJECTS_CIRCLE = "garden-spatial-objects-circle"
    const val LAYER_GROWING_SPACES_FILL = "garden-growing-spaces-fill"
    const val LAYER_GROWING_SPACES_LINE = "garden-growing-spaces-line"
    const val LAYER_GROWING_SPACES_CIRCLE = "garden-growing-spaces-circle"
    const val LAYER_PLANT_UNITS_CIRCLE = "garden-plant-units-circle"
    const val LAYER_PLANTS_FILL = "garden-plants-fill"
    const val LAYER_PLANTS_LINE = "garden-plants-line"
    const val LAYER_PLANTS_CIRCLE = "garden-plants-circle"
    const val LAYER_PLANTS_SYMBOL = "garden-plants-symbol"

    // GeoJSON feature property names. Feature properties carry the
    // colour and opacity values looked up by MapShapeStyle.
    const val PROP_FILL_COLOR = "fillColor"
    const val PROP_FILL_OPACITY = "fillOpacity"
    const val PROP_STROKE_COLOR = "strokeColor"
    const val PROP_STROKE_WIDTH = "strokeWidth"
    const val PROP_SHAPE_ID = "shapeId"
    const val PROP_LABEL = "label"
    const val PROP_ICON_ID = "iconId"
    const val PROP_ICON_SCALE = "iconScale"
}

private const val CIRCLE_RADIUS_PX = 5f
private const val CIRCLE_STROKE_WIDTH_PX = 2f
private const val PLANT_CIRCLE_RADIUS_PX = 8.5f
private const val DEFAULT_MARKER_BITMAP_PX = 64
private const val LAYER_BACKGROUND = "garden-canvas-background"
private const val CANVAS_BG_LIGHT = "#F4F1EA"
private const val CANVAS_BG_DARK = "#1F211D"
private const val GRID_LINE_COLOR = "#DFDBD0"
private const val GRID_LINE_COLOR_DARK = "#45433A"
private const val GRID_LINE_COLOR_SATELLITE = "#FFFFFF"
private const val GRID_LINE_COLOR_STREET = "#2B2A26"
private const val GRID_OPACITY_NONE = 1.0f
private const val GRID_OPACITY_SATELLITE = 0.35f
private const val GRID_OPACITY_STREET = 0.18f
private const val GRID_LINE_WIDTH_PX = 1f
private const val TILE_JSON_VERSION = "2.2.0"
private const val RASTER_FADE_DURATION_MS = 180f
private const val POINT_CIRCLE_STROKE_COLOR = "#FAF9F5"
private const val POINT_CIRCLE_STROKE_COLOR_DARK = "#2B2E27"

object GardenMapStyle {
    fun install(
        style: Style,
        plantMarkerSizePx: Int = DEFAULT_MARKER_BITMAP_PX,
        darkTheme: Boolean = false,
    ) {
        registerPlantMarkerImages(style, plantMarkerSizePx, darkTheme)

        style.addSource(GeoJsonSource(MapLibreStyleConstants.SOURCE_GRID, FeatureCollection.fromFeatures(emptyList())))
        style.addSource(GeoJsonSource(MapLibreStyleConstants.SOURCE_AREAS, FeatureCollection.fromFeatures(emptyList())))
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS, FeatureCollection.fromFeatures(emptyList())),
        )
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_GROWING_SPACES, FeatureCollection.fromFeatures(emptyList())),
        )
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_PLANT_UNITS, FeatureCollection.fromFeatures(emptyList())),
        )
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_PLANTS, FeatureCollection.fromFeatures(emptyList())),
        )

        style.addLayer(gridLine())
        style.addLayer(areasFill())
        style.addLayer(areasLine())
        style.addLayer(spatialObjectsFill())
        style.addLayer(spatialObjectsLine())
        style.addLayer(spatialObjectsCircle())
        style.addLayer(growingSpacesFill())
        style.addLayer(growingSpacesLine())
        style.addLayer(growingSpacesCircle())
        style.addLayer(plantUnitsCircle())
        style.addLayer(plantsFill())
        style.addLayer(plantsLine())
        style.addLayer(plantsCircle())
        style.addLayer(plantsSymbol())
    }

    /**
     * Installs or swaps the remote raster basemap underneath the 1 m grid
     * and adapts grid line colour/opacity so measurements stay legible.
     */
    fun applyBasemap(
        style: Style,
        basemap: MapBasemap,
        hasValidCoordinates: Boolean,
        darkTheme: Boolean = false,
    ) {
        if (!style.isFullyLoaded) return
        val effective = MapBasemapConfig.effectiveBasemap(basemap, hasValidCoordinates)
        if (effective != MapBasemap.SATELLITE) {
            removeBasemapPair(style, MapLibreStyleConstants.LAYER_BASEMAP_SATELLITE, MapLibreStyleConstants.SOURCE_BASEMAP_SATELLITE)
        }
        if (effective != MapBasemap.STREET) {
            removeBasemapPair(style, MapLibreStyleConstants.LAYER_BASEMAP_STREET, MapLibreStyleConstants.SOURCE_BASEMAP_STREET)
        }
        when (effective) {
            MapBasemap.SATELLITE ->
                ensureBasemapInstalled(
                    style = style,
                    sourceId = MapLibreStyleConstants.SOURCE_BASEMAP_SATELLITE,
                    layerId = MapLibreStyleConstants.LAYER_BASEMAP_SATELLITE,
                    tileUrl = MapBasemapConfig.SATELLITE_TILE_URL,
                    attribution = MapBasemapConfig.SATELLITE_ATTRIBUTION,
                )
            MapBasemap.STREET ->
                ensureBasemapInstalled(
                    style = style,
                    sourceId = MapLibreStyleConstants.SOURCE_BASEMAP_STREET,
                    layerId = MapLibreStyleConstants.LAYER_BASEMAP_STREET,
                    tileUrl = MapBasemapConfig.STREET_TILE_URL,
                    attribution = MapBasemapConfig.STREET_ATTRIBUTION,
                )
            MapBasemap.NONE -> Unit
        }
        updateGridContrast(style, effective, darkTheme)
        updateCanvasThemeColors(style, darkTheme)
    }

    private fun ensureBasemapInstalled(
        style: Style,
        sourceId: String,
        layerId: String,
        tileUrl: String,
        attribution: String,
    ) {
        if (style.getLayer(layerId) != null) return
        if (style.getSource(sourceId) == null) {
            val tileSet =
                TileSet(TILE_JSON_VERSION, tileUrl).apply {
                    minZoom = MapBasemapConfig.MIN_TILE_ZOOM.toFloat()
                    maxZoom = MapBasemapConfig.MAX_TILE_ZOOM.toFloat()
                    scheme = "xyz"
                    this.attribution = attribution
                }
            style.addSource(RasterSource(sourceId, tileSet, MapBasemapConfig.TILE_SIZE_PX))
        }
        val layer =
            RasterLayer(layerId, sourceId)
                .withProperties(PropertyFactory.rasterFadeDuration(RASTER_FADE_DURATION_MS))
        if (style.getLayer(MapLibreStyleConstants.LAYER_GRID_LINE) != null) {
            style.addLayerBelow(layer, MapLibreStyleConstants.LAYER_GRID_LINE)
        } else {
            style.addLayer(layer)
        }
    }

    private fun removeBasemapPair(
        style: Style,
        layerId: String,
        sourceId: String,
    ) {
        if (style.getLayer(layerId) != null) {
            style.removeLayer(layerId)
        }
        if (style.getSource(sourceId) != null) {
            style.removeSource(sourceId)
        }
    }

    private fun updateGridContrast(
        style: Style,
        basemap: MapBasemap,
        darkTheme: Boolean,
    ) {
        val gridLayer = style.getLayerAs<LineLayer>(MapLibreStyleConstants.LAYER_GRID_LINE) ?: return
        val (color, opacity) =
            when (basemap) {
                MapBasemap.NONE -> (if (darkTheme) GRID_LINE_COLOR_DARK else GRID_LINE_COLOR) to GRID_OPACITY_NONE
                MapBasemap.SATELLITE -> GRID_LINE_COLOR_SATELLITE to GRID_OPACITY_SATELLITE
                // Keep street-map grid lines dark even in app dark mode since OSM tiles are bright.
                MapBasemap.STREET -> GRID_LINE_COLOR_STREET to GRID_OPACITY_STREET
            }
        gridLayer.setProperties(
            PropertyFactory.lineColor(color),
            PropertyFactory.lineOpacity(opacity),
        )
    }

    private fun updateCanvasThemeColors(
        style: Style,
        darkTheme: Boolean,
    ) {
        style
            .getLayerAs<BackgroundLayer>(LAYER_BACKGROUND)
            ?.setProperties(PropertyFactory.backgroundColor(if (darkTheme) CANVAS_BG_DARK else CANVAS_BG_LIGHT))
        val ringColor = if (darkTheme) POINT_CIRCLE_STROKE_COLOR_DARK else POINT_CIRCLE_STROKE_COLOR
        style
            .getLayerAs<CircleLayer>(MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_CIRCLE)
            ?.setProperties(PropertyFactory.circleStrokeColor(ringColor))
        style
            .getLayerAs<CircleLayer>(MapLibreStyleConstants.LAYER_GROWING_SPACES_CIRCLE)
            ?.setProperties(PropertyFactory.circleStrokeColor(ringColor))
    }

    internal fun registerPlantMarkerImages(
        style: Style,
        plantMarkerSizePx: Int,
        darkTheme: Boolean = false,
    ) {
        val variants =
            listOf(
                false to false,
                true to false,
                false to true,
            )
        PlantIconKind.entries.forEach { kind ->
            variants.forEach { (isPlanned, isHistorical) ->
                val imageId = PlantIconResolver.mapLibreImageId(kind, isPlanned, isHistorical)
                val bitmap =
                    renderPlantMarkerBitmap(
                        kind = kind,
                        isPlanned = isPlanned,
                        sizePx = plantMarkerSizePx,
                        isHistorical = isHistorical,
                        darkTheme = darkTheme,
                    )
                style.addImage(imageId, bitmap)
            }
        }
    }

    /**
     * Lazily registers badge-decorated marker bitmaps for any multi-plant [MapShape]s
     * currently displayed so icons reflect real planted counts without pre-rendering
     * every possible integer × 34 species upfront.
     */
    internal fun ensurePlantMarkerImagesForShapes(
        style: Style,
        shapes: List<MapShape>,
        plantMarkerSizePx: Int,
        darkTheme: Boolean = false,
        forceRefresh: Boolean = false,
    ) {
        if (!style.isFullyLoaded) return
        shapes.forEach { shape ->
            val plant = shape.kind as? MapShapeKind.Plant ?: return@forEach
            val qty = plant.quantity?.takeIf { it > 1 } ?: return@forEach
            val kind = plant.iconKind()
            val imageId = PlantIconResolver.mapLibreImageId(kind, plant.isPlanned, plant.isHistorical, qty)
            if (forceRefresh || style.getImage(imageId) == null) {
                val bitmap =
                    renderPlantMarkerBitmap(
                        kind = kind,
                        isPlanned = plant.isPlanned,
                        sizePx = plantMarkerSizePx,
                        isHistorical = plant.isHistorical,
                        darkTheme = darkTheme,
                        quantity = qty,
                    )
                style.addImage(imageId, bitmap)
            }
        }
    }

    private fun gridLine() =
        LineLayer(MapLibreStyleConstants.LAYER_GRID_LINE, MapLibreStyleConstants.SOURCE_GRID)
            .withProperties(
                PropertyFactory.lineColor(GRID_LINE_COLOR),
                PropertyFactory.lineWidth(GRID_LINE_WIDTH_PX),
            )

    private fun plantsFill() =
        FillLayer(MapLibreStyleConstants.LAYER_PLANTS_FILL, MapLibreStyleConstants.SOURCE_PLANTS)
            .withProperties(
                PropertyFactory.fillColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.fillOpacity(Expression.get(MapLibreStyleConstants.PROP_FILL_OPACITY)),
                PropertyFactory.fillOutlineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
            )

    private fun plantsLine() =
        LineLayer(MapLibreStyleConstants.LAYER_PLANTS_LINE, MapLibreStyleConstants.SOURCE_PLANTS)
            .withProperties(
                PropertyFactory.lineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.lineWidth(Expression.get(MapLibreStyleConstants.PROP_STROKE_WIDTH)),
            )

    private fun plantsCircle() =
        CircleLayer(MapLibreStyleConstants.LAYER_PLANTS_CIRCLE, MapLibreStyleConstants.SOURCE_PLANTS)
            .withProperties(
                PropertyFactory.circleColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.circleRadius(PLANT_CIRCLE_RADIUS_PX),
                PropertyFactory.circleStrokeColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.circleStrokeWidth(CIRCLE_STROKE_WIDTH_PX),
            )

    private fun plantUnitsCircle() =
        CircleLayer(MapLibreStyleConstants.LAYER_PLANT_UNITS_CIRCLE, MapLibreStyleConstants.SOURCE_PLANT_UNITS)
            .withProperties(
                PropertyFactory.circleColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.circleOpacity(Expression.get(MapLibreStyleConstants.PROP_FILL_OPACITY)),
                PropertyFactory.circleRadius(4.5f),
                PropertyFactory.circleStrokeColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.circleStrokeWidth(1.5f),
            ).apply {
                minZoom = 19.0f
            }

    private fun plantsSymbol() =
        SymbolLayer(MapLibreStyleConstants.LAYER_PLANTS_SYMBOL, MapLibreStyleConstants.SOURCE_PLANTS)
            .withProperties(
                PropertyFactory.iconImage(Expression.get(MapLibreStyleConstants.PROP_ICON_ID)),
                PropertyFactory.iconSize(Expression.get(MapLibreStyleConstants.PROP_ICON_SCALE)),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            )

    private fun areasFill() =
        FillLayer(MapLibreStyleConstants.LAYER_AREAS_FILL, MapLibreStyleConstants.SOURCE_AREAS)
            .withProperties(
                PropertyFactory.fillColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.fillOpacity(Expression.get(MapLibreStyleConstants.PROP_FILL_OPACITY)),
            )

    private fun areasLine() =
        LineLayer(MapLibreStyleConstants.LAYER_AREAS_LINE, MapLibreStyleConstants.SOURCE_AREAS)
            .withProperties(
                PropertyFactory.lineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.lineWidth(Expression.get(MapLibreStyleConstants.PROP_STROKE_WIDTH)),
            )

    private fun spatialObjectsFill() =
        FillLayer(MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_FILL, MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS)
            .withProperties(
                PropertyFactory.fillColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.fillOpacity(Expression.get(MapLibreStyleConstants.PROP_FILL_OPACITY)),
                PropertyFactory.fillOutlineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
            )

    private fun spatialObjectsLine() =
        LineLayer(MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_LINE, MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS)
            .withProperties(
                PropertyFactory.lineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.lineWidth(Expression.get(MapLibreStyleConstants.PROP_STROKE_WIDTH)),
            )

    private fun spatialObjectsCircle() =
        CircleLayer(MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_CIRCLE, MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS)
            .withProperties(
                PropertyFactory.circleColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.circleRadius(CIRCLE_RADIUS_PX),
                PropertyFactory.circleStrokeColor(POINT_CIRCLE_STROKE_COLOR),
                PropertyFactory.circleStrokeWidth(CIRCLE_STROKE_WIDTH_PX),
            )

    private fun growingSpacesFill() =
        FillLayer(MapLibreStyleConstants.LAYER_GROWING_SPACES_FILL, MapLibreStyleConstants.SOURCE_GROWING_SPACES)
            .withProperties(
                PropertyFactory.fillColor(Expression.get(MapLibreStyleConstants.PROP_FILL_COLOR)),
                PropertyFactory.fillOpacity(Expression.get(MapLibreStyleConstants.PROP_FILL_OPACITY)),
                PropertyFactory.fillOutlineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
            )

    private fun growingSpacesLine() =
        LineLayer(MapLibreStyleConstants.LAYER_GROWING_SPACES_LINE, MapLibreStyleConstants.SOURCE_GROWING_SPACES)
            .withProperties(
                PropertyFactory.lineColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.lineWidth(Expression.get(MapLibreStyleConstants.PROP_STROKE_WIDTH)),
            )

    private fun growingSpacesCircle() =
        CircleLayer(MapLibreStyleConstants.LAYER_GROWING_SPACES_CIRCLE, MapLibreStyleConstants.SOURCE_GROWING_SPACES)
            .withProperties(
                PropertyFactory.circleColor(Expression.get(MapLibreStyleConstants.PROP_STROKE_COLOR)),
                PropertyFactory.circleRadius(CIRCLE_RADIUS_PX),
                PropertyFactory.circleStrokeColor(POINT_CIRCLE_STROKE_COLOR),
                PropertyFactory.circleStrokeWidth(CIRCLE_STROKE_WIDTH_PX),
            )
}
