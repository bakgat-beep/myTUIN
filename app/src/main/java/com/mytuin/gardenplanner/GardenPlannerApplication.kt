package com.mytuin.gardenplanner

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import org.maplibre.android.MapLibre

/**
 * Application entry point.
 *
 * Configures MapLibre and WorkManager with HiltWorkerFactory for
 * offline background reminder execution.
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

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
    }
}
