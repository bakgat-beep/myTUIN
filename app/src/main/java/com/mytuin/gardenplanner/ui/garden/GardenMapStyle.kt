package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.renderPlantMarkerBitmap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection

/**
 * Style constants and layer setup for the Garden map (Step 9f).
 *
 * Renders shapes strictly against an inline offline background style
 * (LOCAL_STYLE_JSON) without remote tile or style network requests.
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

    const val SOURCE_GRID = "garden-grid"
    const val SOURCE_AREAS = "garden-areas"
    const val SOURCE_SPATIAL_OBJECTS = "garden-spatial-objects"
    const val SOURCE_GROWING_SPACES = "garden-growing-spaces"
    const val SOURCE_PLANTS = "garden-plants"

    const val LAYER_GRID_LINE = "garden-grid-line"
    const val LAYER_AREAS_FILL = "garden-areas-fill"
    const val LAYER_AREAS_LINE = "garden-areas-line"
    const val LAYER_SPATIAL_OBJECTS_FILL = "garden-spatial-objects-fill"
    const val LAYER_SPATIAL_OBJECTS_LINE = "garden-spatial-objects-line"
    const val LAYER_SPATIAL_OBJECTS_CIRCLE = "garden-spatial-objects-circle"
    const val LAYER_GROWING_SPACES_FILL = "garden-growing-spaces-fill"
    const val LAYER_GROWING_SPACES_LINE = "garden-growing-spaces-line"
    const val LAYER_GROWING_SPACES_CIRCLE = "garden-growing-spaces-circle"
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
}

private const val CIRCLE_RADIUS_PX = 5f
private const val CIRCLE_STROKE_WIDTH_PX = 2f
private const val PLANT_CIRCLE_RADIUS_PX = 8.5f
private const val DEFAULT_MARKER_BITMAP_PX = 64
private const val GRID_LINE_COLOR = "#DFDBD0"
private const val GRID_LINE_WIDTH_PX = 1f

object GardenMapStyle {
    fun install(
        style: Style,
        plantMarkerSizePx: Int = DEFAULT_MARKER_BITMAP_PX,
    ) {
        registerPlantMarkerImages(style, plantMarkerSizePx)

        style.addSource(GeoJsonSource(MapLibreStyleConstants.SOURCE_GRID, FeatureCollection.fromFeatures(emptyList())))
        style.addSource(GeoJsonSource(MapLibreStyleConstants.SOURCE_AREAS, FeatureCollection.fromFeatures(emptyList())))
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS, FeatureCollection.fromFeatures(emptyList())),
        )
        style.addSource(
            GeoJsonSource(MapLibreStyleConstants.SOURCE_GROWING_SPACES, FeatureCollection.fromFeatures(emptyList())),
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
        style.addLayer(plantsFill())
        style.addLayer(plantsLine())
        style.addLayer(plantsCircle())
        style.addLayer(plantsSymbol())
    }

    private fun registerPlantMarkerImages(
        style: Style,
        plantMarkerSizePx: Int,
    ) {
        PlantIconKind.entries.forEach { kind ->
            listOf(false, true).forEach { isPlanned ->
                val imageId = PlantIconResolver.mapLibreImageId(kind, isPlanned)
                val bitmap = renderPlantMarkerBitmap(kind, isPlanned, plantMarkerSizePx)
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

    private fun plantsSymbol() =
        SymbolLayer(MapLibreStyleConstants.LAYER_PLANTS_SYMBOL, MapLibreStyleConstants.SOURCE_PLANTS)
            .withProperties(
                PropertyFactory.iconImage(Expression.get(MapLibreStyleConstants.PROP_ICON_ID)),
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
                PropertyFactory.circleStrokeColor("#FAF9F5"),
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
                PropertyFactory.circleStrokeColor("#FAF9F5"),
                PropertyFactory.circleStrokeWidth(CIRCLE_STROKE_WIDTH_PX),
            )
}
