package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapDrawStateTest {
    @Test
    fun `initial state is select mode with no vertices and geometry locked`() {
        val state = MapDrawState()
        assertEquals(MapEditMode.SELECT, state.mode)
        assertFalse(state.editGeometryEnabled)
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `enterDraw sets mode to DRAW and clears vertices`() {
        val state = MapDrawState()
        state.enterDraw()
        assertEquals(MapEditMode.DRAW, state.mode)
        assertTrue(state.editGeometryEnabled)
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `exitDraw returns to SELECT and clears vertices`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.exitDraw()
        assertEquals(MapEditMode.SELECT, state.mode)
        assertTrue(state.vertices.isEmpty())
        assertTrue(state.editGeometryEnabled)

        state.exitDraw(lockGeometry = true)
        assertFalse(state.editGeometryEnabled)
    }

    @Test
    fun `enterMove sets MOVE mode locks geometry and clears vertices`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(1.0, 2.0))
        state.enterMove()
        assertEquals(MapEditMode.MOVE, state.mode)
        assertFalse(state.editGeometryEnabled)
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `updateEditGeometryEnabled exits MOVE when enabled and exits DRAW when disabled`() {
        val state = MapDrawState()
        state.enterMove()
        state.updateEditGeometryEnabled(true)
        assertEquals(MapEditMode.SELECT, state.mode)
        assertTrue(state.editGeometryEnabled)

        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.updateEditGeometryEnabled(false)
        assertEquals(MapEditMode.SELECT, state.mode)
        assertFalse(state.editGeometryEnabled)
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `resetForSelectionChange returns to locked SELECT mode`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.resetForSelectionChange()
        assertEquals(MapEditMode.SELECT, state.mode)
        assertFalse(state.editGeometryEnabled)
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `growing space requires editGeometryEnabled to edit or drag in SELECT while MOVE allows rigid drag only`() {
        val bed =
            MapShape(
                id = "bed_1",
                kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Bed"),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 1.0),
            )
        assertFalse(canEditGeometry(bed, MapEditMode.SELECT, editGeometryEnabled = false))
        assertFalse(canMoveShape(bed, MapEditMode.SELECT, editGeometryEnabled = false))

        assertFalse(canEditGeometry(bed, MapEditMode.MOVE, editGeometryEnabled = false))
        assertTrue(canMoveShape(bed, MapEditMode.MOVE, editGeometryEnabled = false))

        assertTrue(canEditGeometry(bed, MapEditMode.SELECT, editGeometryEnabled = true))
        assertTrue(canMoveShape(bed, MapEditMode.SELECT, editGeometryEnabled = true))

        assertFalse(canEditGeometry(bed, MapEditMode.DRAW, editGeometryEnabled = true))
        assertFalse(canMoveShape(bed, MapEditMode.DRAW, editGeometryEnabled = true))
    }

    @Test
    fun `non growing space shapes remain editable in SELECT mode and rigid-only in MOVE mode`() {
        val obj =
            MapShape(
                id = "obj_1",
                kind = MapShapeKind.SpatialObject(InfrastructureType.PATH, "Path"),
                geometry = Geometry.LineString(listOf(Coordinate(0.0, 0.0), Coordinate(2.0, 0.0))),
            )
        val area =
            MapShape(
                id = "area_1",
                kind = MapShapeKind.Area(name = "Zone", areaType = AreaType.ZONE),
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0),
            )
        assertTrue(canEditGeometry(obj, MapEditMode.SELECT, editGeometryEnabled = false))
        assertTrue(canMoveShape(obj, MapEditMode.SELECT, editGeometryEnabled = false))
        assertFalse(canEditGeometry(obj, MapEditMode.MOVE, editGeometryEnabled = false))
        assertTrue(canMoveShape(obj, MapEditMode.MOVE, editGeometryEnabled = false))

        assertTrue(canEditGeometry(area, MapEditMode.SELECT, editGeometryEnabled = false))
        assertTrue(canMoveShape(area, MapEditMode.SELECT, editGeometryEnabled = false))
    }

    @Test
    fun `addVertex is a no-op when not in DRAW mode`() {
        val state = MapDrawState()
        state.addVertex(Coordinate(1.0, 2.0))
        assertTrue(state.vertices.isEmpty())
    }

    @Test
    fun `addVertex appends in DRAW mode`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(1.0, 2.0))
        state.addVertex(Coordinate(3.0, 4.0))
        assertEquals(listOf(Coordinate(1.0, 2.0), Coordinate(3.0, 4.0)), state.vertices)
    }

    @Test
    fun `clearVertices empties without changing mode`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.clearVertices()
        assertTrue(state.vertices.isEmpty())
        assertEquals(MapEditMode.DRAW, state.mode)
    }

    @Test
    fun `buildPolygon returns null with fewer than three vertices`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.addVertex(Coordinate(1.0, 0.0))
        assertNull(state.buildPolygon())
    }

    @Test
    fun `buildPolygon closes the ring when three vertices placed`() {
        val state = MapDrawState()
        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.addVertex(Coordinate(2.0, 0.0))
        state.addVertex(Coordinate(2.0, 1.0))
        val polygon = state.buildPolygon()
        assertNotNull(polygon)
        assertTrue(polygon is Geometry.Polygon)
        val ring = (polygon as Geometry.Polygon).ring
        assertEquals(4, ring.size)
        assertEquals(ring.first(), ring.last())
    }

    @Test
    fun `restored state preserves mode vertices and editGeometryEnabled`() {
        val state =
            MapDrawState(
                initialMode = MapEditMode.DRAW,
                initialVertices = listOf(Coordinate(1.0, 1.0)),
                initialEditGeometryEnabled = true,
            )
        assertEquals(MapEditMode.DRAW, state.mode)
        assertEquals(listOf(Coordinate(1.0, 1.0)), state.vertices)
        assertTrue(state.editGeometryEnabled)
    }

    @Test
    fun `undoLastVertex removes only the most recent vertex and is safe when empty`() {
        val state = MapDrawState()
        state.undoLastVertex()
        assertTrue(state.vertices.isEmpty())

        state.enterDraw()
        state.addVertex(Coordinate(0.0, 0.0))
        state.addVertex(Coordinate(2.0, 0.0))
        state.undoLastVertex()
        assertEquals(listOf(Coordinate(0.0, 0.0)), state.vertices)
    }
}
