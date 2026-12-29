package com.mytuin.gardenplanner.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.seed.SeedCallback
import com.mytuin.gardenplanner.data.repositories.PlantRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.RotationGroupRepositoryImpl
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies SeedData inserts, backfill updates, and legacy vocabulary repairs
 * deserialize cleanly through VocabularyConverters on Room open/reopen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class SeedDataConverterTest {
    private lateinit var context: Context
    private val dbName = "seed_data_converter_test.db"
    private var db: GardenDatabase? = null

    @Before
    fun setUp() {
        SeedCallback.resetVerifiedCache()
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        db?.close()
        db = null
        context.deleteDatabase(dbName)
    }

    private fun openSeededDatabase(): GardenDatabase =
        Room
            .databaseBuilder(context, GardenDatabase::class.java, dbName)
            .addCallback(GardenDatabaseFactory.foreignKeysCallback)
            .addCallback(SeedCallback)
            .addMigrations(
                Migrations.MIGRATION_19_20,
                Migrations.MIGRATION_32_34,
                Migrations.MIGRATION_33_34,
                Migrations.MIGRATION_34_35,
            )
            .allowMainThreadQueries()
            .build()

    private fun createPlantRepository(database: GardenDatabase): PlantRepositoryImpl =
        PlantRepositoryImpl(
            plantDao = database.plantDao(),
            plantAliasDao = database.plantAliasDao(),
            cultivarDao = database.cultivarDao(),
            plantMultiValueDao = database.plantMultiValueDao(),
            plantNumericFactDao = database.plantNumericFactDao(),
            plantTemporalFactDao = database.plantTemporalFactDao(),
            plantNoteDao = database.plantNoteDao(),
            plantRelationshipDao = database.plantRelationshipDao(),
            plantProblemRelationshipDao = database.plantProblemRelationshipDao(),
            plantSourceDao = database.plantSourceDao(),
        )

    @Test
    fun seeded_database_loads_and_reopens_cleanly() =
        runBlocking {
            val firstOpen = openSeededDatabase().also { db = it }
            val plantRepo = createPlantRepository(firstOpen)
            val rotationRepo = RotationGroupRepositoryImpl(firstOpen.rotationGroupDao(), firstOpen.gardenDao())

            val plants = plantRepo.observePlants().first()
            assertTrue("Expected at least 33 seeded plants, got ${plants.size}", plants.size >= 33)
            val plantIds = plants.map { it.id }.toSet()
            listOf("plant_swiss_chard", "plant_butternut", "plant_lemon", "plant_spekboom", "plant_kei_apple")
                .forEach { expectedId ->
                    assertTrue("Missing expanded seed plant $expectedId", expectedId in plantIds)
                }

            val sources = firstOpen.sourceDao().observeAll().first()
            assertTrue("Expected at least 6 seeded sources, got ${sources.size}", sources.size >= 6)

            for (plant in plants) {
                assertFalse(plant.canonicalName.isBlank())
                assertNotNull(plantRepo.getPlant(plant.id))
                plantRepo.observeAliasesForPlant(plant.id).first()
                plantRepo.observeCultivarsForPlant(plant.id).first()
                plantRepo.observeAllMultiValuesForPlant(plant.id).first()
                plantRepo.observeNumericFactsForPlant(plant.id).first()
                plantRepo.observeTemporalFactsForPlant(plant.id).first()
                plantRepo.observeNotesForPlant(plant.id).first()
                plantRepo.observeRelationshipsForPlant(plant.id).first()
                plantRepo.observeProblemRelationshipsForPlant(plant.id).first()
                val plantSources = plantRepo.observeSourcesForPlant(plant.id).first()
                assertTrue("Expected source citation for ${plant.id}", plantSources.isNotEmpty())
            }

            val tomatoAliases = plantRepo.observeAliasesForPlant("plant_tomato").first()
            assertTrue(
                "Expected Afrikaans alias Tamatie for plant_tomato",
                tomatoAliases.any { it.language == "af" && it.alias.equals("Tamatie", ignoreCase = true) },
            )
            val spekboomAliases = plantRepo.observeAliasesForPlant("plant_spekboom").first()
            assertTrue(
                "Expected Afrikaans alias Spekboom for plant_spekboom",
                spekboomAliases.any { it.language == "af" && it.alias.equals("Spekboom", ignoreCase = true) },
            )
            val keiAppleAliases = plantRepo.observeAliasesForPlant("plant_kei_apple").first()
            assertTrue(
                "Expected Afrikaans alias Kei-appel for plant_kei_apple",
                keiAppleAliases.any { it.language == "af" && it.alias.equals("Kei-appel", ignoreCase = true) },
            )

            // Perennial/tree additions must keep unknown days_to_maturity honest (absent/NULL)
            listOf("plant_lemon", "plant_spekboom", "plant_kei_apple").forEach { treeId ->
                val facts = plantRepo.observeNumericFactsForPlant(treeId).first()
                assertFalse(
                    "Did not expect fabricated days_to_maturity for $treeId",
                    facts.any {
                        it.factKind == com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind.DAYS_TO_MATURITY
                    },
                )
            }

            val allMultiValues =
                plants.flatMap { plantRepo.observeAllMultiValuesForPlant(it.id).first() }
            assertTrue(
                "Expected seeded Propagation multi-values",
                allMultiValues.any { it is PlantMultiValue.Propagation },
            )
            assertTrue(
                "Expected seeded Preservation multi-values",
                allMultiValues.any { it is PlantMultiValue.Preservation },
            )

            val rotationGroups = rotationRepo.observeSystemGroups().first()
            assertFalse(rotationGroups.isEmpty())
            assertTrue(rotationGroups.any { it.id == "rotationgroup_amaranthaceae" })

            firstOpen.close()
            db = null

            val reopened = openSeededDatabase().also { db = it }
            val reopenedPlants = createPlantRepository(reopened).observePlants().first()
            assertTrue(reopenedPlants.size == plants.size)
            val reopenedSources = reopened.sourceDao().observeAll().first()
            assertTrue(reopenedSources.size == sources.size)
        }

    @Test
    fun reopening_legacy_invalid_vocabulary_database_heals_plant_rows() =
        runBlocking {
            val initialDb = openSeededDatabase().also { db = it }
            val plantRepoBefore = createPlantRepository(initialDb)
            assertTrue(plantRepoBefore.observePlants().first().isNotEmpty())

            val raw = initialDb.openHelper.writableDatabase
            raw.execSQL(
                "UPDATE plant SET heat_tolerance = 'high', " +
                    "pollination_requirement = 'cross_pollinated', maturity = 'moderate' " +
                    "WHERE id = 'plant_tomato'",
            )
            raw.execSQL(
                "UPDATE plant SET heat_tolerance = 'low', " +
                    "pollination_requirement = 'wind_pollinated', maturity = 'quick' " +
                    "WHERE id = 'plant_lettuce'",
            )
            raw.execSQL(
                "UPDATE plant SET heat_tolerance = 'very_low', " +
                    "pollination_requirement = 'insect_pollinated', maturity = 'slow' " +
                    "WHERE id = 'plant_spinach'",
            )
            raw.execSQL(
                "UPDATE plant SET pollination_requirement = 'insect_pollinated' " +
                    "WHERE id = 'plant_basil'",
            )

            initialDb.close()
            db = null
            SeedCallback.resetVerifiedCache()

            val healedDb = openSeededDatabase().also { db = it }
            val healedPlants = createPlantRepository(healedDb).observePlants().first()
            assertTrue(healedPlants.size >= 10)
            assertTrue(healedPlants.any { it.id == "plant_tomato" })
            assertTrue(healedPlants.any { it.id == "plant_lettuce" })
            assertTrue(healedPlants.any { it.id == "plant_spinach" })
            assertTrue(healedPlants.any { it.id == "plant_basil" })
        }

    @Test
    fun edited_and_archived_builtin_plants_are_not_overwritten_or_resurrected_on_reopen() =
        runBlocking {
            val initialDb = openSeededDatabase().also { db = it }
            val raw = initialDb.openHelper.writableDatabase
            raw.execSQL(
                "UPDATE plant SET canonical_name = 'My Heirloom Tomato', " +
                    "temperature_class = NULL, updated_at = 5000 " +
                    "WHERE id = 'plant_tomato'",
            )
            raw.execSQL(
                "UPDATE plant SET status = 'archived', updated_at = 6000 " +
                    "WHERE id = 'plant_basil'",
            )

            raw.query(com.mytuin.gardenplanner.data.database.seed.SeedData.needsSeedMaintenanceQuery).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue("Expected needsSeedMaintenanceQuery to be 0", cursor.getInt(0) == 0)
            }

            initialDb.close()
            db = null

            val reopened = openSeededDatabase().also { db = it }
            val plantRepo = createPlantRepository(reopened)
            val tomato = plantRepo.getPlant("plant_tomato")!!
            assertTrue(tomato.canonicalName == "My Heirloom Tomato")
            assertTrue(tomato.temperatureClass == null)
            val basil = plantRepo.getPlant("plant_basil")!!
            assertTrue(basil.status == com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ARCHIVED)
        }
}
