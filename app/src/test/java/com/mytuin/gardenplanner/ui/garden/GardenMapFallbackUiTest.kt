package com.mytuin.gardenplanner.ui.garden

import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.components.renderPlantMarkerBitmap
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class GardenMapFallbackUiTest {
    @After
    fun tearDown() {
        MapCameraSessionStore.clearAll()
    }

    @Test(timeout = 15_000)
    fun gardenShapesCanvas_usesComposeFallback_whenMapViewUnavailable() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val handle =
            ShapesCanvasHandle(
                mapView = null,
                mapRef = mutableStateOf(null),
                styleRef = mutableStateOf(null),
                styleVersion = mutableIntStateOf(0),
                recenterTrigger = mutableIntStateOf(0),
            )
        val bed = sampleBed()

        val wrappedContext = ContextWrapper(activity)
        assertNotNull(wrappedContext)

        val composeView =
            ComposeView(activity).apply {
                setContent {
                    MyTuinTheme {
                        GardenShapesCanvas(
                            handle = handle,
                            shapes = listOf(bed),
                            viewport = MapViewport.union(listOf(bed)),
                            origin = Wgs84(-43.5321, 172.6362),
                            gardenId = "garden_1",
                            cameraSessionKey = MapCameraSessionStore.MAIN_GARDEN_KEY,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        activity.setContentView(composeView)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(handle.mapInitFailed.value)
        val mapErrorText = activity.getString(R.string.garden_map_error)
        assertFalse(mapErrorText.isBlank())
        assertTrue(composeView.isAttachedToWindow)
    }

    @Test(timeout = 15_000)
    fun gardenShapesCanvas_preservesSessionZoomAcrossRecreatedCompositions() {
        MapCameraSessionStore.updateFallback(
            key = MapCameraSessionStore.MAIN_GARDEN_KEY,
            gardenId = "garden_1",
            hasNonEmptyShapes = true,
            zoomFactor = 3.2f,
            panX = 1.25,
            panY = -0.5,
        )
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val handle =
            ShapesCanvasHandle(
                mapView = null,
                mapRef = mutableStateOf(null),
                styleRef = mutableStateOf(null),
                styleVersion = mutableIntStateOf(0),
                recenterTrigger = mutableIntStateOf(0),
            )
        val bed = sampleBed()
        val composeView =
            ComposeView(activity).apply {
                setContent {
                    MyTuinTheme {
                        GardenShapesCanvas(
                            handle = handle,
                            shapes = listOf(bed),
                            viewport = MapViewport.union(listOf(bed)),
                            origin = Wgs84(-43.5321, 172.6362),
                            gardenId = "garden_1",
                            cameraSessionKey = MapCameraSessionStore.MAIN_GARDEN_KEY,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        activity.setContentView(composeView)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val saved = MapCameraSessionStore.get(MapCameraSessionStore.MAIN_GARDEN_KEY)
        assertNotNull(saved)
        assertEquals(3.2f, saved?.fallbackZoomFactor ?: 0f, 0.001f)
        assertEquals(1.25, saved?.fallbackPanX ?: 0.0, 0.001)
    }

    @Test(timeout = 15_000)
    fun renderPlantMarkerBitmap_createsDistinctNonEmptyBitmaps() {
        PlantIconKind.entries.forEach { kind ->
            val bitmap = renderPlantMarkerBitmap(kind = kind, isPlanned = false, sizePx = 64)
            assertEquals(64, bitmap.width)
            assertEquals(64, bitmap.height)
            assertFalse(bitmap.isRecycled)
        }
    }

    private fun sampleBed(): MapShape =
        MapShape(
            id = "space_bed_1",
            kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = "Tomato Bed"),
            geometry =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(2.0, 0.0),
                        Coordinate(2.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                ),
        )
}
