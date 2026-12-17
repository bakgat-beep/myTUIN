package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType

private const val FILL_OPACITY_NONE = 0.0f
private const val FILL_OPACITY_VERY_LIGHT = 0.20f
private const val FILL_OPACITY_LIGHT = 0.25f
private const val FILL_OPACITY_MEDIUM = 0.30f
private const val FILL_OPACITY_STRONG = 0.35f
private const val FILL_OPACITY_HEAVY = 0.40f

private const val STROKE_WIDTH_THIN = 1.0f
private const val STROKE_WIDTH_NORMAL = 2.0f
private const val STROKE_WIDTH_THICK = 3.0f

/**
 * Visual style for a MapShape (Step 9f).
 *
 * Colours are hex strings (MapLibre accepts "#RRGGBB" directly). The
 * palette follows V1_VISUAL_DESIGN_SPECIFICATION §5-7 (Forest, Sage,
 * Ochre, Clay, Stone) so the map and the rest of the app agree.
 *
 * Fill opacity and stroke width values are extracted to named
 * constants at the top of the file so that the shape-style table
 * reads as a table rather than as a list of magic numbers. The
 * `when` blocks are exhaustive over GrowingSpaceType and
 * InfrastructureType so the compiler catches a new vocabulary value
 * that lacks a colour; a Map lookup would lose that check. For that
 * reason this file is excluded from CyclomaticComplexMethod in
 * detekt.yml, alongside GrowingSpaceLabels.kt and
 * SpatialObjectLabels.kt.
 */
data class ShapeStyle(
    val fillColor: String,
    val fillOpacity: Float,
    val strokeColor: String,
    val strokeWidth: Float,
)

object MapShapeStyle {
    fun forKind(kind: MapShapeKind): ShapeStyle =
        when (kind) {
            is MapShapeKind.GrowingSpace -> kind.thematicStyle ?: forGrowingSpace(kind.type)
            is MapShapeKind.SpatialObject -> forSpatialObject(kind.type)
            is MapShapeKind.Area -> forArea(kind.areaType)
            is MapShapeKind.Plant ->
                when {
                    kind.isHistorical -> plantHistoricalStyle
                    kind.isPlanned -> plantPlannedStyle
                    else -> plantActiveStyle
                }
        }

    val overlayGoodStyle =
        ShapeStyle(
            fillColor = "#6C946F",
            fillOpacity = FILL_OPACITY_STRONG,
            strokeColor = "#4A6B53",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    val overlayPossibleStyle =
        ShapeStyle(
            fillColor = "#89A882",
            fillOpacity = FILL_OPACITY_MEDIUM,
            strokeColor = "#567A5A",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    val overlayModerateStyle =
        ShapeStyle(
            fillColor = "#CFA052",
            fillOpacity = FILL_OPACITY_STRONG,
            strokeColor = "#8F6A28",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    val overlayAlertStyle =
        ShapeStyle(
            fillColor = "#B96354",
            fillOpacity = FILL_OPACITY_HEAVY,
            strokeColor = "#7D352B",
            strokeWidth = STROKE_WIDTH_THICK,
        )

    val overlayCoolStyle =
        ShapeStyle(
            fillColor = "#627B8A",
            fillOpacity = FILL_OPACITY_STRONG,
            strokeColor = "#3B4C56",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    val overlayExpiredStyle =
        ShapeStyle(
            fillColor = "#A6998C",
            fillOpacity = FILL_OPACITY_LIGHT,
            strokeColor = "#73685D",
            strokeWidth = STROKE_WIDTH_THIN,
        )

    val overlayUnknownStyle =
        ShapeStyle(
            fillColor = "#918A7B",
            fillOpacity = FILL_OPACITY_VERY_LIGHT,
            strokeColor = "#686256",
            strokeWidth = STROKE_WIDTH_THIN,
        )

    private val plantActiveStyle =
        ShapeStyle(
            fillColor = "#6C946F",
            fillOpacity = FILL_OPACITY_STRONG,
            strokeColor = "#4A6B53",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    private val plantPlannedStyle =
        ShapeStyle(
            fillColor = "#9BB498",
            fillOpacity = FILL_OPACITY_LIGHT,
            strokeColor = "#567A5A",
            strokeWidth = STROKE_WIDTH_THIN,
        )

    private val plantHistoricalStyle =
        ShapeStyle(
            fillColor = "#949286",
            fillOpacity = FILL_OPACITY_LIGHT,
            strokeColor = "#615F56",
            strokeWidth = STROKE_WIDTH_THIN,
        )

    private fun forArea(areaType: AreaType): ShapeStyle =
        when (areaType) {
            AreaType.GARDEN ->
                ShapeStyle(
                    fillColor = "#E6DEC8",
                    fillOpacity = FILL_OPACITY_VERY_LIGHT,
                    strokeColor = "#8C826B",
                    strokeWidth = STROKE_WIDTH_NORMAL,
                )
            AreaType.ZONE ->
                ShapeStyle(
                    fillColor = "#DCE6D5",
                    fillOpacity = FILL_OPACITY_VERY_LIGHT,
                    strokeColor = "#6F8563",
                    strokeWidth = STROKE_WIDTH_NORMAL,
                )
            AreaType.SECTION ->
                ShapeStyle(
                    fillColor = "#EFE6D5",
                    fillOpacity = FILL_OPACITY_VERY_LIGHT,
                    strokeColor = "#9C8462",
                    strokeWidth = STROKE_WIDTH_THIN,
                )
        }

    private val growingSpaceDefault =
        ShapeStyle(
            fillColor = "#839E85",
            fillOpacity = FILL_OPACITY_STRONG,
            strokeColor = "#4A6B53",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    private val spatialObjectLine =
        ShapeStyle(
            fillColor = "#2B2A26",
            fillOpacity = FILL_OPACITY_NONE,
            strokeColor = "#2B2A26",
            strokeWidth = STROKE_WIDTH_THICK,
        )

    private val spatialObjectPolygon =
        ShapeStyle(
            fillColor = "#918A7B",
            fillOpacity = FILL_OPACITY_LIGHT,
            strokeColor = "#2B2A26",
            strokeWidth = STROKE_WIDTH_NORMAL,
        )

    private fun forGrowingSpace(type: GrowingSpaceType): ShapeStyle =
        when (type) {
            GrowingSpaceType.GARDEN_BED,
            GrowingSpaceType.RAISED_BED,
            GrowingSpaceType.IN_GROUND_BED,
            -> ShapeStyle("#8E6E4F", FILL_OPACITY_MEDIUM, "#59432F", STROKE_WIDTH_NORMAL)

            GrowingSpaceType.CONTAINER,
            GrowingSpaceType.POT,
            GrowingSpaceType.PLANTER,
            -> ShapeStyle("#B0674E", FILL_OPACITY_MEDIUM, "#6E3826", STROKE_WIDTH_NORMAL)

            GrowingSpaceType.GREENHOUSE,
            GrowingSpaceType.POLYTUNNEL,
            -> ShapeStyle("#627B8A", FILL_OPACITY_MEDIUM, "#3B4C56", STROKE_WIDTH_NORMAL)

            GrowingSpaceType.ORCHARD,
            GrowingSpaceType.LAWN,
            -> ShapeStyle("#5E8061", FILL_OPACITY_MEDIUM, "#3E5B43", STROKE_WIDTH_NORMAL)

            GrowingSpaceType.ROW,
            GrowingSpaceType.BORDER,
            GrowingSpaceType.VERTICAL_SPACE,
            GrowingSpaceType.NURSERY_AREA,
            GrowingSpaceType.MIXED_AREA,
            GrowingSpaceType.OTHER,
            -> growingSpaceDefault
        }

    private fun forSpatialObject(type: InfrastructureType): ShapeStyle =
        when (type) {
            InfrastructureType.FENCE,
            InfrastructureType.WALL,
            -> spatialObjectLine

            InfrastructureType.PATH,
            InfrastructureType.DRAIN,
            -> ShapeStyle("#A19988", FILL_OPACITY_VERY_LIGHT, "#6D675B", STROKE_WIDTH_NORMAL)

            InfrastructureType.BUILDING,
            InfrastructureType.SHED,
            InfrastructureType.GATE,
            -> ShapeStyle("#7A756B", FILL_OPACITY_HEAVY, "#2B2A26", STROKE_WIDTH_NORMAL)

            InfrastructureType.WATER_SOURCE,
            InfrastructureType.IRRIGATION,
            -> ShapeStyle("#627B8A", FILL_OPACITY_MEDIUM, "#3B4C56", STROKE_WIDTH_NORMAL)

            InfrastructureType.COMPOST_AREA,
            InfrastructureType.STORAGE_AREA,
            -> ShapeStyle("#8E6E4F", FILL_OPACITY_LIGHT, "#59432F", STROKE_WIDTH_NORMAL)

            InfrastructureType.GREENHOUSE_STRUCTURE,
            InfrastructureType.SUPPORT_STRUCTURE,
            InfrastructureType.TRELLIS,
            InfrastructureType.SHADE_STRUCTURE,
            InfrastructureType.LIGHTING,
            InfrastructureType.UTILITY,
            InfrastructureType.OTHER,
            -> spatialObjectPolygon
        }
}
