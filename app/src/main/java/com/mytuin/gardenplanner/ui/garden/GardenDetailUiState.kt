package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.location.Country

data class AreaChildCounts(
    val spaceCount: Int = 0,
    val spatialObjectCount: Int = 0,
)

enum class GardenDetailError {
    GARDEN_NAME_EMPTY,
    UPDATE_DETAILS_FAILED,
    ACTIVATE_FAILED,
    SET_ACTIVE_FAILED,
    LOCATION_UNDO_FAILED,
    AREA_NAME_EMPTY,
    AREA_CREATE_FAILED,
    AREA_UPDATE_FAILED,
    AREA_ARCHIVE_FAILED,
    AREA_RESTORE_FAILED,
}

/**
 * State for Garden Detail.
 *
 * Edit flow: sheet open/close, save in-flight, save error, and a
 * savedEvent that carries the prior location for undo (E2, E3 (a)).
 */
data class GardenDetailUiState(
    val garden: Garden? = null,
    val areas: List<Area> = emptyList(),
    val hasArchivedAreas: Boolean = false,
    val showArchivedAreas: Boolean = false,
    val areaChildCounts: Map<String, AreaChildCounts> = emptyMap(),
    val isLoading: Boolean = true,
    val loadError: Boolean = false,
    val isActiveGarden: Boolean = false,
    val isArchived: Boolean = false,
    val archiveError: Boolean = false,
    val countries: List<Country> = emptyList(),
    val isEditSheetOpen: Boolean = false,
    val isEditSaving: Boolean = false,
    val editSaveError: Boolean = false,
    val showEditDetailsDialog: Boolean = false,
    val showAddAreaDialog: Boolean = false,
    val editingArea: Area? = null,
    val editDetailsError: GardenDetailError? = null,
    val areaError: GardenDetailError? = null,
    val editAreaError: GardenDetailError? = null,
    val actionError: GardenDetailError? = null,
    val savedEvent: SavedEvent? = null,
) {
    /** Non-null after a successful save; drives the snackbar and undo. */
    data class SavedEvent(
        val priorLocation: NewGardenLocation,
    )
}
