package com.mytuin.gardenplanner

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mytuin.gardenplanner.ui.components.PhotoBitmapCache
import com.mytuin.gardenplanner.ui.garden.FallbackTileCache
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point.
 *
 * Configures WorkManager with HiltWorkerFactory for offline background
 * reminders. MapLibre is initialized lazily when the map or offline cache
 * manager is first accessed.
 */
@HiltAndroidApp
class GardenPlannerApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setWorkerFactory(workerFactory)
                .build()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        PhotoBitmapCache.trimMemory(level)
        FallbackTileCache.trimMemory(level)
    }

    @Deprecated("Deprecated in Android API 34+")
    override fun onLowMemory() {
        @Suppress("DEPRECATION")
        super.onLowMemory()
        PhotoBitmapCache.clear()
        FallbackTileCache.clearMemory()
    }
}
