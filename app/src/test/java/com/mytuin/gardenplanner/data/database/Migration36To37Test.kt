package com.mytuin.gardenplanner.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class Migration36To37Test {
    private lateinit var context: Context
    private val tempDbNames = mutableListOf<String>()
    private val openDbs = mutableListOf<GardenDatabase>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        openDbs.forEach { it.close() }
        openDbs.clear()
        tempDbNames.forEach { context.deleteDatabase(it) }
        tempDbNames.clear()
    }

    @Test
    fun migrate_v36_to_v37_creates_all_five_composite_indexes_and_avoids_temp_btree_sort() =
        runBlocking {
            val dbName = "mig_36_37_${System.nanoTime()}.db".also { tempDbNames += it }
            createRawV36Db(dbName) { raw ->
                raw.execSQL(
                    "INSERT INTO garden (id, name, created_at, updated_at, hemisphere, status) " +
                        "VALUES ('g1', 'Home', 100, 100, 'southern', 'active')",
                )
                raw.execSQL(
                    "INSERT INTO activity (id, garden_id, activity_type, occurred_at, created_at, data_origin, status) " +
                        "VALUES ('a1', 'g1', 'watering', 500, 500, 'user_created', 'active')",
                )
            }

            val migrated =
                Room
                    .databaseBuilder(context, GardenDatabase::class.java, dbName)
                    .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                    .addMigrations(Migrations.MIGRATION_36_37)
                    .allowMainThreadQueries()
                    .build()
                    .also { openDbs += it }

            val sqlite = migrated.openHelper.writableDatabase
            val indexNames = mutableSetOf<String>()
            sqlite.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
                while (cursor.moveToNext()) {
                    indexNames += cursor.getString(0)
                }
            }

            val expectedIndexes =
                listOf(
                    "index_activity_garden_id_occurred_at",
                    "index_observation_garden_id_observed_at",
                    "index_measurement_garden_id_measured_at_epoch_day",
                    "index_harvest_garden_id_date_epoch_day",
                    "index_plan_garden_id_status_planned_start_epoch_day",
                )
            expectedIndexes.forEach { expected ->
                assertTrue("Expected index $expected to exist, found: $indexNames", expected in indexNames)
            }

            val planDetails = mutableListOf<String>()
            sqlite
                .query("EXPLAIN QUERY PLAN SELECT * FROM activity WHERE garden_id = 'g1' ORDER BY occurred_at DESC")
                .use { cursor ->
                    while (cursor.moveToNext()) {
                        planDetails += cursor.getString(3)
                    }
                }
            val joinedPlan = planDetails.joinToString(" | ")
            assertTrue("Expected query plan to use composite index, got: $joinedPlan", joinedPlan.contains("index_activity_garden_id_occurred_at"))
            assertFalse("Expected query plan to avoid temp B-tree sort, got: $joinedPlan", joinedPlan.contains("USE TEMP B-TREE FOR ORDER BY"))

            // Confirm existing row remains intact after migration
            sqlite.query("SELECT COUNT(*) FROM activity WHERE garden_id = 'g1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }

    private fun createRawV36Db(
        dbName: String,
        seedBlock: (SQLiteDatabase) -> Unit,
    ) {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val schemaFile = File("schemas/com.mytuin.gardenplanner.data.database.GardenDatabase/36.json")
        assertTrue("Missing schema snapshot: ${schemaFile.absolutePath}", schemaFile.exists())
        val databaseObj = JSONObject(schemaFile.readText()).getJSONObject("database")
        val entities = databaseObj.getJSONArray("entities")
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            rawDb.execSQL("PRAGMA foreign_keys = OFF")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                rawDb.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                if (entity.has("indices")) {
                    val indices = entity.getJSONArray("indices")
                    for (j in 0 until indices.length()) {
                        rawDb.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                    }
                }
            }
            val setupQueries = databaseObj.optJSONArray("setupQueries")
            if (setupQueries != null) {
                for (i in 0 until setupQueries.length()) {
                    rawDb.execSQL(setupQueries.getString(i))
                }
            }
            seedBlock(rawDb)
            rawDb.version = 36
        } finally {
            rawDb.close()
        }
    }
}
