package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapFilterStateTest {
    private fun areaShape(id: String = "a1") = MapShape(id, MapShapeKind.Area(name = "Zone"), Geometry.Point(Coordinate(0.0, 0.0)))

    private fun gsShape(
        type: GrowingSpaceType = GrowingSpaceType.RAISED_BED,
        areaId: String? = null,
    ) = MapShape("gs1", MapShapeKind.GrowingSpace(type, areaId = areaId), Geometry.Point(Coordinate(0.0, 0.0)))

    private fun soShape(type: InfrastructureType = InfrastructureType.FENCE) =
        MapShape("so1", MapShapeKind.SpatialObject(type), Geometry.Point(Coordinate(0.0, 0.0)))

    @Test
    fun `default state shows every shape`() {
        val state = MapFilterState()
        assertTrue(state.isShapeVisible(areaShape()))
        assertTrue(state.isShapeVisible(gsShape()))
        assertTrue(state.isShapeVisible(soShape()))
        assertTrue(state.isDefault)
    }

    @Test
    fun `hiding areas makes only areas invisible`() {
        val state = MapFilterState(showAreas = false)
        assertFalse(state.isShapeVisible(areaShape()))
        assertTrue(state.isShapeVisible(gsShape()))
        assertTrue(state.isShapeVisible(soShape()))
        assertFalse(state.isDefault)
    }

    @Test
    fun `hiding growing spaces kind hides all its shapes`() {
        val state = MapFilterState(showGrowingSpaces = false)
        assertFalse(state.isShapeVisible(gsShape(GrowingSpaceType.RAISED_BED)))
        assertFalse(state.isShapeVisible(gsShape(GrowingSpaceType.POT)))
        assertTrue(state.isShapeVisible(soShape()))
    }

    @Test
    fun `hiding a specific growing space type hides only that type`() {
        val state = MapFilterState(hiddenGrowingSpaceTypes = setOf(GrowingSpaceType.POT))
        assertTrue(state.isShapeVisible(gsShape(GrowingSpaceType.RAISED_BED)))
        assertFalse(state.isShapeVisible(gsShape(GrowingSpaceType.POT)))
    }

    @Test
    fun `hiding a specific infrastructure type hides only that type`() {
        val state = MapFilterState(hiddenInfrastructureTypes = setOf(InfrastructureType.FENCE))
        assertTrue(state.isShapeVisible(soShape(InfrastructureType.PATH)))
        assertFalse(state.isShapeVisible(soShape(InfrastructureType.FENCE)))
    }

    @Test
    fun `visibleKindCount reflects layer switches`() {
        assertEquals(4, MapFilterState().visibleKindCount)
        assertEquals(3, MapFilterState(showAreas = false).visibleKindCount)
        assertEquals(
            0,
            MapFilterState(
                showAreas = false,
                showGrowingSpaces = false,
                showSpatialObjects = false,
                showPlants = false,
            ).visibleKindCount,
        )
    }

    @Test
    fun `hiding plants kind hides plant shapes`() {
        val state = MapFilterState(showPlants = false)
        val plantShape = MapShape("p1", MapShapeKind.Plant("Tomato", false), Geometry.Point(Coordinate(0.0, 0.0)))
        assertFalse(state.isShapeVisible(plantShape))
        assertTrue(MapFilterState().isShapeVisible(plantShape))
    }

    @Test
    fun `isDefault only true when no filters applied`() {
        assertTrue(MapFilterState().isDefault)
        assertFalse(MapFilterState(showAreas = false).isDefault)
        assertFalse(MapFilterState(showPlannedPlants = false).isDefault)
        assertFalse(MapFilterState(showActivePlants = false).isDefault)
        assertFalse(MapFilterState(showHistoricalPlants = true).isDefault)
        assertFalse(MapFilterState(activeOverlay = MapThematicOverlay.SOIL).isDefault)
        assertFalse(
            MapFilterState(hiddenGrowingSpaceTypes = setOf(GrowingSpaceType.POT)).isDefault,
        )
        assertFalse(
            MapFilterState(hiddenInfrastructureTypes = setOf(InfrastructureType.FENCE)).isDefault,
        )
    }

    @Test
    fun `plant lifecycle filters control planned, active, and historical plants independently`() {
        val active =
            MapShape("p_act", MapShapeKind.Plant("Tomato", isPlanned = false, isHistorical = false), Geometry.Point(Coordinate(0.0, 0.0)))
        val planned =
            MapShape("p_plan", MapShapeKind.Plant("Pea", isPlanned = true, isHistorical = false), Geometry.Point(Coordinate(0.0, 0.0)))
        val past =
            MapShape("p_past", MapShapeKind.Plant("Kale", isPlanned = false, isHistorical = true), Geometry.Point(Coordinate(0.0, 0.0)))

        val defaultState = MapFilterState()
        assertTrue(defaultState.isShapeVisible(active))
        assertTrue(defaultState.isShapeVisible(planned))
        assertFalse(defaultState.isShapeVisible(past))

        val historicalOnly =
            MapFilterState(
                showPlannedPlants = false,
                showActivePlants = false,
                showHistoricalPlants = true,
            )
        assertFalse(historicalOnly.isShapeVisible(active))
        assertFalse(historicalOnly.isShapeVisible(planned))
        assertTrue(historicalOnly.isShapeVisible(past))
    }

    @Test
    fun `selectedAreaId filters areas, spaces, objects, and plants`() {
        val state = MapFilterState(selectedAreaId = "area_1")
        assertFalse(state.isDefault)
        assertTrue(state.isShapeVisible(areaShape("area_1")))
        assertFalse(state.isShapeVisible(areaShape("area_2")))
        assertTrue(state.isShapeVisible(gsShape(areaId = "area_1")))
        assertFalse(state.isShapeVisible(gsShape(areaId = "area_2")))
        assertFalse(state.isShapeVisible(gsShape(areaId = null)))

        val plantInArea =
            MapShape("p1", MapShapeKind.Plant("Tomato", isPlanned = false, areaId = "area_1"), Geometry.Point(Coordinate(0.0, 0.0)))
        val plantOutside =
            MapShape("p2", MapShapeKind.Plant("Kale", isPlanned = false, areaId = "area_2"), Geometry.Point(Coordinate(0.0, 0.0)))
        assertTrue(state.isShapeVisible(plantInArea))
        assertFalse(state.isShapeVisible(plantOutside))
    }

    @Test
    fun `isDefault and hasPlantContentFilter reflect composable plant filters`() {
        assertFalse(MapFilterState().hasPlantContentFilter)
        assertTrue(MapFilterState(selectedPlantId = "p1").hasPlantContentFilter)
        assertFalse(MapFilterState(selectedPlantId = "p1").isDefault)
        assertTrue(MapFilterState(selectedPlantFamily = "Solanaceae").hasPlantContentFilter)
        assertFalse(MapFilterState(selectedPlantFamily = "Solanaceae").isDefault)
        assertTrue(MapFilterState(selectedCultivarId = "cv1").hasPlantContentFilter)
        assertFalse(MapFilterState(selectedCultivarId = "cv1").isDefault)
        assertTrue(MapFilterState(seasonFilter = MapSeasonFilter.ACTIVE_THIS_MONTH).hasPlantContentFilter)
        assertFalse(MapFilterState(seasonFilter = MapSeasonFilter.ACTIVE_THIS_MONTH).isDefault)
    }

    @Test
    fun `composable filters apply AND semantics on plants, growing spaces, and areas`() {
        val tomatoTag =
            SpacePlantFilterTag(
                plantId = "p_tom",
                family = "Solanaceae",
                cultivarId = "cv_roma",
                seasonMatch = MapSeasonMatch.ACTIVE,
            )
        val basilTag =
            SpacePlantFilterTag(
                plantId = "p_basil",
                family = "Lamiaceae",
                cultivarId = "cv_sweet",
                seasonMatch = MapSeasonMatch.UPCOMING,
            )
        val spaceTomato =
            MapShape(
                "gs_tom",
                MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, containedPlantTags = listOf(tomatoTag)),
                Geometry.Point(Coordinate(0.0, 0.0)),
            )
        val spaceBasil =
            MapShape(
                "gs_basil",
                MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, containedPlantTags = listOf(basilTag)),
                Geometry.Point(Coordinate(0.0, 0.0)),
            )
        val areaTomato =
            MapShape(
                "a_tom",
                MapShapeKind.Area(name = "Veg", containedPlantTags = listOf(tomatoTag)),
                Geometry.Point(Coordinate(0.0, 0.0)),
            )
        val plantTomato =
            MapShape(
                "pi_tom",
                MapShapeKind.Plant(
                    plantName = "Tomato",
                    isPlanned = false,
                    plantId = "p_tom",
                    plantFamily = "Solanaceae",
                    cultivarId = "cv_roma",
                    seasonMatch = MapSeasonMatch.ACTIVE,
                ),
                Geometry.Point(Coordinate(0.0, 0.0)),
            )

        val exactMatch =
            MapFilterState(
                selectedPlantId = "p_tom",
                selectedPlantFamily = "solanaceae",
                selectedCultivarId = "cv_roma",
                seasonFilter = MapSeasonFilter.ACTIVE_THIS_MONTH,
            )
        assertTrue(exactMatch.isShapeVisible(spaceTomato))
        assertFalse(exactMatch.isShapeVisible(spaceBasil))
        assertTrue(exactMatch.isShapeVisible(areaTomato))
        assertTrue(exactMatch.isShapeVisible(plantTomato))

        val mismatchSeason = exactMatch.copy(seasonFilter = MapSeasonFilter.UPCOMING)
        assertFalse(mismatchSeason.isShapeVisible(spaceTomato))
        assertFalse(mismatchSeason.isShapeVisible(areaTomato))
        assertFalse(mismatchSeason.isShapeVisible(plantTomato))

        val mismatchCrossTag =
            MapFilterState(
                selectedPlantId = "p_tom",
                selectedCultivarId = "cv_sweet",
            )
        val mixedSpace =
            MapShape(
                "gs_mix",
                MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, containedPlantTags = listOf(tomatoTag, basilTag)),
                Geometry.Point(Coordinate(0.0, 0.0)),
            )
        assertFalse(mismatchCrossTag.isShapeVisible(mixedSpace))
    }

    @Test
    fun `sanitizeFilters clears selectedSuitabilityPlantId when removed or archived`() {
        val initial =
            MapFilterState(
                activeOverlay = MapThematicOverlay.SUITABILITY,
                selectedSuitabilityPlantId = "plant_deleted",
            )
        val sanitized =
            MapFilterMetadataBuilder.sanitizeFilters(
                filters = initial,
                validAreaIds = emptySet(),
                options = MapFilterOptions(),
                validSuitabilityPlantIds = setOf("plant_tomato"),
            )
        assertEquals(null, sanitized.selectedSuitabilityPlantId)

        val kept =
            MapFilterMetadataBuilder.sanitizeFilters(
                filters = initial.copy(selectedSuitabilityPlantId = "plant_tomato"),
                validAreaIds = emptySet(),
                options = MapFilterOptions(),
                validSuitabilityPlantIds = setOf("plant_tomato"),
            )
        assertEquals("plant_tomato", kept.selectedSuitabilityPlantId)
    }
}
