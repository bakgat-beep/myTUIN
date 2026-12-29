package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.MapBasemap
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * State for the Garden history screen (Step 9i + V1 planting history).
 */
sealed interface GardenMapHistoryUiState {
    data object Loading : GardenMapHistoryUiState

    data object NoGarden : GardenMapHistoryUiState

    data object NoShapes : GardenMapHistoryUiState

    data object NoHistory : GardenMapHistoryUiState

    data object Error : GardenMapHistoryUiState

    data class Ready(
        val gardenName: String,
        val origin: Wgs84,
        val timeline: GardenHistoryTimeline,
        val currentTime: Long,
        val shapes: List<MapShape>,
        val viewport: MapViewport,
        val plantingsAtTime: List<HistoricalPlantingEntry> = emptyList(),
        val spaceFilterOptions: List<Pair<String, String>> = emptyList(),
        val selectedSpaceFilterId: String? = null,
        val zoneId: ZoneId = ZoneOffset.UTC,
        val hasValidCoordinates: Boolean = false,
        val mapBasemap: MapBasemap = MapBasemap.NONE,
    ) : GardenMapHistoryUiState
}
