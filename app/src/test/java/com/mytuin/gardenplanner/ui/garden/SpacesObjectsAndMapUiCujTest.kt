package com.mytuin.gardenplanner.ui.garden

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class SpacesObjectsAndMapUiCujTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun growingSpacesListContent_rendersFilterChipsEmptyAndErrorStates() {
        val northBed = sampleSpace("gs_1", "North Bed", areaId = "area_1")
        val terraceArea = Area("area_1", "g1", "Terrace", AreaType.ZONE, null, null, RecordStatus.ACTIVE, 1L, 1L)
        var selectedFilter: String? = "initial"
        var clickedSpaceId: String? = null
        var createClicked = false
        var stage by mutableStateOf(0)

        composeRule.setContent {
            MyTuinTheme {
                val state =
                    when (stage) {
                        0 ->
                            GrowingSpacesListUiState.Ready(
                                spaces = listOf(northBed),
                                areas = listOf(terraceArea),
                                selectedAreaFilter = null,
                                hasUnassignedSpaces = true,
                            )
                        1 -> GrowingSpacesListUiState.NoSpaces
                        else -> GrowingSpacesListUiState.Error
                    }
                GrowingSpacesListContent(
                    uiState = state,
                    onCreateSpace = { createClicked = true },
                    onSpaceClick = { clickedSpaceId = it },
                    onSelectAreaFilter = { selectedFilter = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("North Bed").assertIsDisplayed().performClick()
        assertEquals("gs_1", clickedSpaceId)

        composeRule.onNodeWithTag("spaces_area_filter_area_1").performClick()
        assertEquals("area_1", selectedFilter)

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.growing_spaces_list_empty_action)).performClick()
        assertEquals(true, createClicked)

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.growing_spaces_list_error)).assertIsDisplayed()
    }

    @Test
    fun growingSpaceDetailCreateAndEditContent_validateAndSubmitForms() {
        val existingSpace = sampleSpace("gs_bed_1", "Herb Bed", areaId = null)
        var createdData: GrowingSpaceFormData? = null
        var editedData: GrowingSpaceFormData? = null
        var editClicks = 0
        var archiveClicks = 0
        var stage by mutableStateOf(0)

        composeRule.setContent {
            MyTuinTheme {
                when (stage) {
                    0 ->
                        GrowingSpaceDetailContent(
                            uiState = GrowingSpaceDetailUiState(isLoading = false, space = existingSpace),
                            onEdit = { editClicks++ },
                            onArchive = { archiveClicks++ },
                            onRestore = {},
                            problemsSection = {},
                        )
                    1 ->
                        CreateGrowingSpaceContent(
                            seed = GrowingSpaceFormSeed(),
                            mode = GrowingSpaceFormMode.CREATE,
                            existingGeometryType = null,
                            isSaving = false,
                            saveError = false,
                            onSave = { createdData = it },
                            onCancel = {},
                            autoPlaceOnMap = true,
                            onAutoPlaceOnMapChange = {},
                        )
                    else ->
                        EditGrowingSpaceContent(
                            space = existingSpace,
                            isSaving = false,
                            saveError = false,
                            onSave = { editedData = it },
                            onCancel = {},
                        )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.growing_space_detail_edit_action)).performScrollTo().performClick()
        assertEquals(1, editClicks)

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("growing_space_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.form_growing_space_name_error_blank)).assertIsDisplayed()
        assertEquals(null, createdData)

        composeRule.onNodeWithTag("growing_space_name_input").performScrollTo().performTextInput("South Citrus Bed")
        composeRule.onNodeWithTag("growing_space_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("South Citrus Bed", createdData?.fields?.name)

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Herb Bed").assertIsDisplayed()
        composeRule.onNodeWithTag("growing_space_name_input").performTextClearance()
        composeRule.onNodeWithTag("growing_space_name_input").performTextInput("Herb Bed Updated")
        composeRule.onNodeWithTag("growing_space_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Herb Bed Updated", editedData?.fields?.name)
        assertEquals(0, archiveClicks)
    }

    @Test
    fun spatialObjectsListDetailCreateAndEditContent_workEndToEnd() {
        val shed =
            SpatialObject(
                id = "so_shed",
                gardenId = "g1",
                objectType = InfrastructureType.SHED,
                name = "Tool Shed",
                description = "Timber potting shed",
                areaId = null,
                geometry = rectPolygon(0.0, 0.0, 3.0, 2.0),
                notes = "North corner",
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
            )
        var createdObject: SpatialObjectFormData? = null
        var editedObject: SpatialObjectFormData? = null
        var archivedTriggered = false
        var stage by mutableStateOf(0)

        composeRule.setContent {
            MyTuinTheme {
                when (stage) {
                    0 ->
                        SpatialObjectsListContent(
                            uiState = SpatialObjectsListUiState.Ready(objects = listOf(shed), showArchived = false),
                            onCreateObject = {},
                            onObjectClick = {},
                        )
                    1 ->
                        SpatialObjectDetailContent(
                            uiState = SpatialObjectDetailUiState(isLoading = false, spatialObject = shed),
                            onEdit = {},
                            onArchive = { archivedTriggered = true },
                            onRestore = {},
                        )
                    2 ->
                        CreateSpatialObjectContent(
                            seed = SpatialObjectFormSeed(),
                            mode = SpatialObjectFormMode.CREATE,
                            areas = emptyList(),
                            isSaving = false,
                            saveError = false,
                            onSave = { createdObject = it },
                            onCancel = {},
                        )
                    else ->
                        EditSpatialObjectContent(
                            spatialObject = shed,
                            areas = emptyList(),
                            isSaving = false,
                            saveError = false,
                            onSave = { editedObject = it },
                            onCancel = {},
                        )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tool Shed").assertIsDisplayed()

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Timber potting shed").assertIsDisplayed()
        composeRule.onNodeWithText("North corner").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.spatial_object_detail_archive_action)).performClick()
        composeRule.waitForIdle()
        composeRule
            .onNode(
                hasText(context.getString(R.string.spatial_object_archive_confirm_confirm)) and hasAnyAncestor(isDialog()),
            ).performClick()
        assertEquals(true, archivedTriggered)

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.form_spatial_object_name_label)).performTextInput("Compost Bay")
        composeRule.onNodeWithText(context.getString(R.string.form_growing_space_geometry_x1_label)).performTextInput("0")
        composeRule.onNodeWithText(context.getString(R.string.form_growing_space_geometry_y1_label)).performTextInput("0")
        composeRule.onNodeWithText(context.getString(R.string.form_growing_space_geometry_x2_label)).performScrollTo().performTextInput("2")
        composeRule.onNodeWithText(context.getString(R.string.form_growing_space_geometry_y2_label)).performScrollTo().performTextInput("2")
        composeRule.onNodeWithText(context.getString(R.string.form_action_save)).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Compost Bay", (createdObject as? SpatialObjectFormData.ForCreate)?.name)

        composeRule.runOnIdle { stage = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.form_action_save)).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(editedObject)
        assertEquals("Tool Shed", (editedObject as? SpatialObjectFormData.ForEdit)?.fields?.name)
    }

    @Test
    fun mapSelectionEditorPanelAndHistoryContent_renderControlsAndCallbacks() {
        val bedShape =
            MapShape(
                id = "gs_bed_1",
                kind =
                    MapShapeKind.GrowingSpace(
                        type = GrowingSpaceType.RAISED_BED,
                        name = "Tomato Bed",
                        plantNames = listOf("Tomato"),
                    ),
                geometry = rectPolygon(0.0, 0.0, 2.0, 1.0),
            )
        var modeChanged: MapEditMode? = null
        var deleteClicked = false
        var addPlantSpaceId: String? = null
        var historySpaceFilter: String? = "unset"
        var stage by mutableStateOf(0)

        composeRule.setContent {
            MyTuinTheme {
                when (stage) {
                    0 ->
                        SelectedShapeContextCard(
                            shape = bedShape,
                            onAddPlantInSpace = { id, _ -> addPlantSpaceId = id },
                            onViewGrowingSpaceDetail = {},
                            onViewPlantInstanceDetail = {},
                            onDeletePlant = {},
                        )
                    1 ->
                        MapEditorControlPanel(
                            mode = MapEditMode.SELECT,
                            isSaving = false,
                            canCloseRing = false,
                            callbacks =
                                MapEditorCallbacks(
                                    onModeChange = { modeChanged = it },
                                    onDelete = { deleteClicked = true },
                                    onUndo = {},
                                    onCloseRing = {},
                                    onClearVertices = {},
                                    onCancelDraw = {},
                                ),
                        )
                    else -> {
                        val timeline =
                            GardenHistoryTimeline.build(
                                now = 10_000L,
                                spaces =
                                    listOf(
                                        GrowingSpaceHistorySnapshot(
                                            id = "gs_bed_1",
                                            type = GrowingSpaceType.RAISED_BED,
                                            createdAt = 1_000L,
                                            currentGeometry = rectPolygon(0.0, 0.0, 2.0, 1.0),
                                            history = emptyList(),
                                        ),
                                    ),
                                objects = emptyList(),
                            )!!
                        GardenMapHistoryContent(
                            uiState =
                                GardenMapHistoryUiState.Ready(
                                    gardenName = "Home Garden",
                                    timeline = timeline,
                                    shapes = listOf(bedShape),
                                    viewport = MapViewport.union(listOf(bedShape)),
                                    currentTime = 5_000L,
                                    origin = Wgs84(-33.9, 18.4),
                                    spaceFilterOptions = listOf("gs_bed_1" to "Tomato Bed"),
                                ),
                            onTimeChange = {},
                            onJumpToNow = {},
                            onSpaceFilterChange = { historySpaceFilter = it },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tomato Bed").assertIsDisplayed()
        composeRule
            .onNodeWithTag("map_selected_space_add_plant")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals("gs_bed_1", addPlantSpaceId)

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.map_editor_mode_draw)).performClick()
        assertEquals(MapEditMode.DRAW, modeChanged)
        composeRule.onNodeWithText(context.getString(R.string.map_editor_delete_action)).performClick()
        assertEquals(true, deleteClicked)

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_plantings_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Tomato Bed").performClick()
        assertEquals("gs_bed_1", historySpaceFilter)
        composeRule.onNodeWithTag("history_jump_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("history_toggle_plantings").performClick()
    }

    @Test
    fun growingSpaceMapEditorPanel_gatesGeometryAndSupportsMoveRotation() {
        var mode by mutableStateOf(MapEditMode.SELECT)
        var editGeometry by mutableStateOf(false)
        var lastRotation = 0.0
        var doneClicked = false

        composeRule.setContent {
            MyTuinTheme {
                MapEditorControlPanel(
                    mode = mode,
                    isSaving = false,
                    canCloseRing = false,
                    showGeometryEditToggle = true,
                    editGeometryEnabled = editGeometry,
                    callbacks =
                        MapEditorCallbacks(
                            onModeChange = { mode = it },
                            onDelete = {},
                            onUndo = {},
                            onCloseRing = {},
                            onClearVertices = {},
                            onCancelDraw = {},
                            onToggleEditGeometry = {
                                editGeometry = it
                                if (it && mode == MapEditMode.MOVE) mode = MapEditMode.SELECT
                            },
                            onRotateDegrees = { lastRotation = it },
                            onDone = {
                                doneClicked = true
                                mode = MapEditMode.SELECT
                                editGeometry = false
                            },
                        ),
                )
            }
        }
        composeRule.waitForIdle()

        // Locked by default: hint visible, Draw chip hidden
        composeRule.onNodeWithTag("map_editor_geometry_locked_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("map_editor_mode_draw_chip").assertDoesNotExist()

        // Turn on Edit geometry: Draw chip appears, hint disappears
        composeRule.onNodeWithTag("map_editor_edit_geometry_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_editor_mode_draw_chip").assertIsDisplayed()

        // Switch to Move mode: rotation controls visible and 48dp accessible
        composeRule.onNodeWithTag("map_editor_mode_move_chip").performClick()
        composeRule.waitForIdle()
        composeRule
            .onNodeWithTag("map_editor_rotate_right_90")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(-90.0, lastRotation, 1e-9)

        composeRule
            .onNodeWithTag("map_editor_rotate_left_15")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(15.0, lastRotation, 1e-9)

        composeRule.onNodeWithTag("map_editor_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(true, doneClicked)
        assertEquals(MapEditMode.SELECT, mode)
    }

    @Test
    fun mapEditorControls_doNotOverlapLayersFab_onCompactScreen() {
        assertEditorPanelDoesNotOverlapLayersFab()
    }

    @Test
    @Config(sdk = [30], qualifiers = "w800dp-h600dp")
    fun mapEditorControls_doNotOverlapLayersFab_onWideScreen() {
        assertEditorPanelDoesNotOverlapLayersFab()
    }

    private fun assertEditorPanelDoesNotOverlapLayersFab() {
        val bed = sampleSpace(id = "gs_bed_1", name = "Tomato Bed", areaId = null)
        val bedShape =
            MapShape(
                id = bed.id,
                kind = MapShapeKind.GrowingSpace(type = bed.spaceType, name = bed.name),
                geometry = bed.geometry!!,
            )
        val readyState =
            GardenMapUiState.Ready(
                gardenName = "Home Garden",
                origin = Wgs84(-33.9, 18.4),
                shapes = listOf(bedShape),
                viewport = MapViewport.union(listOf(bedShape)),
                gardenId = "g1",
                growingSpaces = listOf(bed),
            )
        val emptyFilterCallbacks =
            MapLayersCallbacks(
                onShowAreasChange = {},
                onShowGrowingSpacesChange = {},
                onShowSpatialObjectsChange = {},
                onShowPlantsChange = {},
                onToggleGrowingSpaceType = {},
                onToggleInfrastructureType = {},
                onReset = {},
            )
        val screenCallbacks =
            GardenMapScreenCallbacks(
                onSelectShape = {},
                onClearSelection = {},
                onSaveGeometry = { _, _, _, _ -> },
                onArchiveSelected = {},
                onUndoSelected = {},
                onNavigateToHistory = {},
                filterCallbacks = emptyFilterCallbacks,
            )

        composeRule.setContent {
            MyTuinTheme {
                GardenMapScreen(
                    uiState = readyState,
                    filterState = MapFilterState(),
                    editState =
                        GardenMapEditUiState(
                            selectedShapeId = bed.id,
                            pendingEnterMoveSpaceId = bed.id,
                        ),
                    callbacks = screenCallbacks,
                )
            }
        }
        composeRule.waitForIdle()

        val fabBounds = composeRule.onNodeWithTag("map_layers_fab").getUnclippedBoundsInRoot()
        val panelBounds = composeRule.onNodeWithTag("map_editor_control_panel").getUnclippedBoundsInRoot()
        val overlaps =
            fabBounds.left < panelBounds.right &&
                fabBounds.right > panelBounds.left &&
                fabBounds.top < panelBounds.bottom &&
                fabBounds.bottom > panelBounds.top
        assertFalse(
            "Expected layers FAB ($fabBounds) not to overlap editor panel ($panelBounds)",
            overlaps,
        )
    }

    private fun sampleSpace(
        id: String,
        name: String,
        areaId: String?,
    ): GrowingSpace =
        GrowingSpace(
            id = id,
            gardenId = "g1",
            name = name,
            spaceType = GrowingSpaceType.RAISED_BED,
            description = null,
            areaId = areaId,
            geometry = rectPolygon(0.0, 0.0, 2.0, 1.0),
            lengthMetres = 2.0,
            widthMetres = 1.0,
            heightMetres = 0.3,
            diameterMetres = null,
            areaSquareMetres = 2.0,
            volumeCubicMetres = 0.6,
            notes = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun rectPolygon(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ): Geometry.Polygon =
        Geometry.Polygon(
            listOf(
                Coordinate(x1, y1),
                Coordinate(x2, y1),
                Coordinate(x2, y2),
                Coordinate(x1, y2),
                Coordinate(x1, y1),
            ),
        )
}
