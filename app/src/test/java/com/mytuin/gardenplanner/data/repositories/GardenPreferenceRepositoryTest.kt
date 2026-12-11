package com.mytuin.gardenplanner.data.repositories

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.database.GardenDatabaseFactory
import com.mytuin.gardenplanner.data.database.RoomTransactionRunner
import com.mytuin.gardenplanner.data.database.seed.SeedCallback
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class GardenPreferenceRepositoryTest {
    private lateinit var db: GardenDatabase
    private lateinit var prefRepo: GardenPreferenceRepositoryImpl
    private lateinit var gardenRepo: GardenRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, GardenDatabase::class.java)
                .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                .addCallback(SeedCallback)
                .allowMainThreadQueries()
                .build()
        prefRepo =
            GardenPreferenceRepositoryImpl(
                gardenPreferenceDao = db.gardenPreferenceDao(),
                gardenDao = db.gardenDao(),
                plantDao = db.plantDao(),
                transactionRunner = RoomTransactionRunner(db),
            )
        gardenRepo = GardenRepositoryImpl(db.gardenDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun setPlantPreference_replacesExistingAndRollsBackWhenPlantMissing() =
        runBlocking {
            gardenRepo.insert(
                Garden(
                    id = "g1",
                    name = "Test",
                    description = null,
                    countryCode = "US",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "America/Los_Angeles",
                    hemisphere = Hemisphere.NORTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            prefRepo.setPlantPreference("g1", "plant_tomato", GardenPlantPreferenceKind.FAVOURITE)
            assertEquals(1, prefRepo.getPlantPreferences("g1", GardenPlantPreferenceKind.FAVOURITE).size)

            prefRepo.setPlantPreference("g1", "plant_tomato", GardenPlantPreferenceKind.AVOID)
            assertEquals(0, prefRepo.getPlantPreferences("g1", GardenPlantPreferenceKind.FAVOURITE).size)
            assertEquals(1, prefRepo.getPlantPreferences("g1", GardenPlantPreferenceKind.AVOID).size)

            assertThrows(NotFoundError::class.java) {
                runBlocking {
                    prefRepo.setPlantPreference("g1", "missing_plant", GardenPlantPreferenceKind.FAVOURITE)
                }
            }
            assertEquals(1, prefRepo.getPlantPreferences("g1", GardenPlantPreferenceKind.AVOID).size)
        }
}
