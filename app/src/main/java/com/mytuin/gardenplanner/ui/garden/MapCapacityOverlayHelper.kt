package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact

/**
 * Evaluates the CAPACITY (bed occupancy / overcrowding) thematic map overlay
 * using [BedCapacityCalculator].
 */
internal object MapCapacityOverlayHelper {
    @Suppress("LongParameterList")
    fun evaluate(
        space: GrowingSpace,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        numericFactsByPlantId: Map<String, List<PlantNumericFact>>,
        cultivarsById: Map<String, Cultivar> = emptyMap(),
        cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
        fallbackSpacingCmByPlantId: Map<String, Double> = emptyMap(),
    ): SpaceOverlayVisual {
        val summary =
            BedCapacityCalculator.summarizeBedCapacity(
                space = space,
                instances = activeInstances,
                plantsById = plantMap,
                numericFactsByPlantId = numericFactsByPlantId,
                cultivarsById = cultivarsById,
                cultivarOverridesById = cultivarOverridesById,
                fallbackSpacingCmByPlantId = fallbackSpacingCmByPlantId,
            )
        val pct = summary.utilizationPercent?.toInt()
        return buildVisual(summary.status, pct, summary.activeInstanceCount)
    }

    private fun buildVisual(
        status: OccupancyStatus,
        pct: Int?,
        activeCount: Int,
    ): SpaceOverlayVisual =
        when (status) {
            OccupancyStatus.UNKNOWN_DIMENSIONS -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
            OccupancyStatus.OVERCROWDED ->
                pctOrFallback(MapShapeStyle.overlayAlertStyle, pct, "$pct%!", "Over!", R.string.map_badge_capacity_over)
            OccupancyStatus.FULL, OccupancyStatus.NEAR_CAPACITY ->
                pctOrFallback(MapShapeStyle.overlayModerateStyle, pct, "$pct%", "Full", R.string.map_badge_capacity_full)
            OccupancyStatus.EMPTY ->
                SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Empty", R.string.map_badge_capacity_empty)
            OccupancyStatus.PLENTY_OF_ROOM ->
                pctOrFallback(
                    style = MapShapeStyle.overlayGoodStyle,
                    pct = pct,
                    pctBadge = "$pct%",
                    fallbackBadge = "$activeCount pl",
                    fallbackRes = R.string.map_badge_capacity_plants,
                    fallbackArgs = listOf(activeCount),
                )
        }

    @Suppress("LongParameterList")
    private fun pctOrFallback(
        style: ShapeStyle,
        pct: Int?,
        pctBadge: String,
        fallbackBadge: String,
        fallbackRes: Int,
        fallbackArgs: List<Any> = emptyList(),
    ): SpaceOverlayVisual =
        if (pct != null) {
            SpaceOverlayVisual(style = style, badge = pctBadge)
        } else {
            SpaceOverlayVisual(style = style, badge = fallbackBadge, badgeRes = fallbackRes, badgeArgs = fallbackArgs)
        }
}
