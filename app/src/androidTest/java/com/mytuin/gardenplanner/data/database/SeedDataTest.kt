package com.mytuin.gardenplanner.data.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests for the seed-data mechanism.
 */
@RunWith(AndroidJUnit4::class)
class SeedDataTest {
    private val dbName = "seed-data-test.db"

    private lateinit var context: Context
    private lateinit var db: GardenDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        db = GardenDatabaseFactory.create(context, dbName)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun first_database_creation_seeds_plants() =
        runBlocking {
            val plants = db.plantDao().observeAll().first()
            assertTrue(plants.size >= 2)
        }

    @Test
    fun seed_rows_have_the_expected_ids_and_names() =
        runBlocking {
            val plants = db.plantDao().observeAll().first()
            val plantIds = plants.map { it.id }.toSet()
            assertTrue(plantIds.contains("plant_tomato"))
            assertTrue(plantIds.contains("plant_carrot"))
            assertTrue(plantIds.none { it.startsWith("plant_example_") })
        }

    @Test
    fun seed_rows_are_active() =
        runBlocking {
            val plants = db.plantDao().observeAll().first()
            plants.forEach { plant ->
                assertEquals(RecordStatus.ACTIVE, plant.status)
            }
        }

    @Test
    fun seeding_runs_only_once_per_database_file() =
        runBlocking {
            val initialCount =
                db
                    .plantDao()
                    .observeAll()
                    .first()
                    .size

            // Close and reopen the same file.
            db.close()
            db = GardenDatabaseFactory.create(context, dbName)

            val plants = db.plantDao().observeAll().first()
            assertEquals("seeding must not double-apply", initialCount, plants.size)
        }
}
