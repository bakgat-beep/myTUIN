package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus

internal object MapOverlayLegendHelper {
    fun legendFor(overlay: MapThematicOverlay): List<MapOverlayLegendItem> =
        when (overlay) {
            MapThematicOverlay.NONE -> emptyList()
            MapThematicOverlay.SOIL ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_soil_good, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_soil_caution, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_soil_conflict, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.LIGHT ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_light_full, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_light_partial, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_light_shade, MapShapeStyle.overlayCoolStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.WATER ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_water_good, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_water_wet, MapShapeStyle.overlayCoolStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_water_dry, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.ROTATION ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_rotation_clean, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_rotation_repeat, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.PROBLEMS ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_problems_clear, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_problems_minor, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_problems_urgent, MapShapeStyle.overlayAlertStyle.fillColor),
                )
            MapThematicOverlay.EXPERIMENTS ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_experiments_active, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_experiments_other, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.CAPACITY ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_capacity_ok, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_capacity_near, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_capacity_over, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.SUITABILITY ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_suitability_good, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_possible, MapShapeStyle.overlayPossibleStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_conditional, MapShapeStyle.overlayCoolStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_marginal, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_unsuitable, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_expired, MapShapeStyle.overlayExpiredStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_suitability_insufficient, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
        }

    fun evaluateSuitability(
        space: GrowingSpace,
        context: MapOverlayContext,
    ): SpaceOverlayVisual =
        when (context.suitabilityBySpaceId[space.id]) {
            RecommendationStatus.RECOMMENDED ->
                SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Best", R.string.map_badge_suitability_best)
            RecommendationStatus.POSSIBLE ->
                SpaceOverlayVisual(MapShapeStyle.overlayPossibleStyle, "Good", R.string.map_badge_suitability_possible)
            RecommendationStatus.CONDITIONAL ->
                SpaceOverlayVisual(MapShapeStyle.overlayCoolStyle, "If met", R.string.map_badge_suitability_conditional)
            RecommendationStatus.MARGINAL ->
                SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, "Marginal", R.string.map_badge_suitability_marginal)
            RecommendationStatus.NOT_RECOMMENDED,
            RecommendationStatus.UNSUITABLE,
            ->
                SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Avoid", R.string.map_badge_suitability_unsuitable)
            RecommendationStatus.INSUFFICIENT_INFORMATION ->
                SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, "Low data", R.string.map_badge_suitability_insufficient)
            RecommendationStatus.EXPIRED ->
                SpaceOverlayVisual(MapShapeStyle.overlayExpiredStyle, "Expired", R.string.map_badge_suitability_expired)
            null ->
                SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
}
