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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class Migration35To36Test {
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
    fun migrate_v35_to_v36_adds_frost_recurrence_media_and_weather_tables_with_defaults() =
        runBlocking {
            val dbName = "mig_35_36_${System.nanoTime()}.db".also { tempDbNames += it }
            createRawV35Db(dbName) { raw ->
                raw.execSQL(
                    "INSERT INTO garden (id, name, created_at, updated_at, hemisphere, status) " +
                        "VALUES ('g1', 'Home', 100, 100, 'southern', 'active')",
                )
                raw.execSQL(
                    "INSERT INTO plan (id, garden_id, plan_type, status, created_at, updated_at) " +
                        "VALUES ('p1', 'g1', 'watering', 'planned', 100, 100)",
                )
            }

            val migrated =
                Room
                    .databaseBuilder(context, GardenDatabase::class.java, dbName)
                    .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                    .addMigrations(Migrations.MIGRATION_35_36, Migrations.MIGRATION_36_37)
                    .allowMainThreadQueries()
                    .build()
                    .also { openDbs += it }

            val garden = migrated.gardenDao().getById("g1")
            assertNotNull(garden)
            assertEquals(false, garden!!.frost_dates_user_confirmed)
            assertNull(garden.last_spring_frost_month)
            assertNull(garden.first_autumn_frost_month)
            assertNull(garden.hardiness_zone)

            val plan = migrated.planDao().getById("p1")
            assertNotNull(plan)
            assertEquals(0, plan!!.skipped_occurrence_count)
            assertNull(plan.recurrence_interval_days)
            assertNull(plan.recurrence_days_of_week)

            val sqlite = migrated.openHelper.writableDatabase
            sqlite.execSQL(
                "INSERT INTO media_attachment (id, garden_id, entity_type, entity_id, file_path, thumbnail_path, created_at) " +
                    "VALUES ('m1', 'g1', 'garden', 'g1', 'media/img_1.jpg', 'media/thumb_1.jpg', 200)",
            )
            sqlite.execSQL(
                "INSERT INTO weather_cache (garden_id, fetched_at, latitude, longitude, forecast_json, attribution) " +
                    "VALUES ('g1', 200, -33.92, 18.42, '{}', 'Weather data by Open-Meteo.com')",
            )
            sqlite.query("SELECT COUNT(*) FROM media_attachment").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            sqlite.query("SELECT COUNT(*) FROM weather_cache").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }

    private fun createRawV35Db(
        dbName: String,
        seedBlock: (SQLiteDatabase) -> Unit,
    ) {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val schemaFile = File("schemas/com.mytuin.gardenplanner.data.database.GardenDatabase/35.json")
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
            rawDb.version = 35
        } finally {
            rawDb.close()
        }
    }
}
