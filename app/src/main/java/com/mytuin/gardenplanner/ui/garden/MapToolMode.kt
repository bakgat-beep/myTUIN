package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace

sealed interface MapToolMode {
    data object Browse : MapToolMode

    data class PlacePlant(
        val targetSpaceId: String? = null,
        val targetSpaceName: String? = null,
    ) : MapToolMode

    data class PlaceSpace(
        val space: GrowingSpace,
    ) : MapToolMode

    data object PlaceNewSpace : MapToolMode

    data class PlaceArea(
        val area: Area,
    ) : MapToolMode

    data object PlaceNewArea : MapToolMode
}
