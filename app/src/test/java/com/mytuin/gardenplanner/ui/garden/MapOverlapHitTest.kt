package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapOverlapHitTest {
    @Test
    fun `hitTestAllShapes returns overlapping shapes in priority order with distinct ids`() {
        val fence =
            MapShape(
                id = "so_fence",
                kind = MapShapeKind.SpatialObject(InfrastructureType.FENCE, "Outer Fence"),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 10.0, 10.0),
            )
        val outerBed =
            MapShape(
                id = "gs_outer",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.GREENHOUSE, name = "Greenhouse"),
                geometry = MapEditorGeometryOps.rectangle(1.0, 1.0, 8.0, 8.0),
            )
        val innerBed =
            MapShape(
                id = "gs_inner",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Tomato Bed"),
                geometry = MapEditorGeometryOps.rectangle(2.0, 2.0, 6.0, 6.0),
            )
        val plant =
            MapShape(
                id = "pi_1",
                kind = MapShapeKind.Plant("Roma Tomato", isPlanned = false, growingSpaceId = "gs_inner"),
                geometry = Geometry.Point(Coordinate(4.0, 4.0)),
            )

        val hits =
            hitTestAllShapes(
                shapes = listOf(fence, outerBed, innerBed, plant),
                coord = Coordinate(4.0, 4.0),
                toleranceMetres = 0.25,
            )

        assertEquals(listOf("pi_1", "so_fence", "gs_outer", "gs_inner"), hits)
        assertEquals(hits.distinct(), hits)
    }

    @Test
    fun `hitTestAllShapes returns empty list when tap misses all shapes`() {
        val bed =
            MapShape(
                id = "gs_1",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Bed"),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0),
            )

        val hits =
            hitTestAllShapes(
                shapes = listOf(bed),
                coord = Coordinate(10.0, 10.0),
                toleranceMetres = 0.5,
            )

        assertTrue(hits.isEmpty())
    }

    @Test
    fun `hitTestAllShapes matches edge within tolerance without duplicating contained shape`() {
        val bed =
            MapShape(
                id = "gs_bed",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Bed"),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0),
            )

        val insideHits = hitTestAllShapes(listOf(bed), Coordinate(0.05, 2.0), toleranceMetres = 0.25)
        val edgeHits = hitTestAllShapes(listOf(bed), Coordinate(-0.1, 2.0), toleranceMetres = 0.25)

        assertEquals(listOf("gs_bed"), insideHits)
        assertEquals(listOf("gs_bed"), edgeHits)
    }

    @Test
    fun `hitTestAllShapes returns areas after foreground plants, spatial objects, and spaces`() {
        val area =
            MapShape(
                id = "area_1",
                kind = MapShapeKind.Area(name = "South Zone"),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 10.0, 10.0),
            )
        val bed =
            MapShape(
                id = "gs_1",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Bed", areaId = "area_1"),
                geometry = MapEditorGeometryOps.rectangle(2.0, 2.0, 5.0, 5.0),
            )

        val hits = hitTestAllShapes(listOf(area, bed), Coordinate(3.0, 3.0), toleranceMetres = 0.25)
        assertEquals(listOf("gs_1", "area_1"), hits)
    }
}
