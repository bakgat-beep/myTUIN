package com.mytuin.gardenplanner.ui.garden

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class MapOfflineCacheManagerTest {
    @Test
    fun http_client_configures_explicit_timeouts() {
        val client = MapOfflineCacheManager.sharedHttpClient
        assertTrue(client.connectTimeoutMillis > 0)
        assertTrue(client.readTimeoutMillis > 0)
        assertTrue(client.callTimeoutMillis > 0)
    }

    @Test
    fun region_origin_persists_to_shared_preferences_and_removes_cleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = "garden_test:satellite"
        val origin = Wgs84(-33.9249, 18.4241)

        MapOfflineCacheManager.persistRegionOrigin(context, key, origin)
        val loaded = MapOfflineCacheManager.loadPersistedRegionOrigin(context, key)
        assertEquals(origin.latitude, loaded!!.latitude, 0.00001)
        assertEquals(origin.longitude, loaded.longitude, 0.00001)

        MapOfflineCacheManager.removePersistedRegionOrigin(context, key)
        assertNull(MapOfflineCacheManager.loadPersistedRegionOrigin(context, key))
    }
}
