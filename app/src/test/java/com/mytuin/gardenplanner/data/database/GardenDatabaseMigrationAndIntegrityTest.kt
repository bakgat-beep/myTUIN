package com.mytuin.gardenplanner.data.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.seed.SeedCallback
import com.mytuin.gardenplanner.data.database.seed.SeedData
import com.mytuin.gardenplanner.data.entities.CultivarEntity
import com.mytuin.gardenplanner.data.entities.PlantAliasEntity
import com.mytuin.gardenplanner.data.entities.PlantEntity
import com.mytuin.gardenplanner.data.repositories.ActivityRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.AreaRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GardenRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GrowingSpaceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.HarvestLossRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.HarvestRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.MeasurementRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.ObservationRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlanRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantInstanceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantKnowledgeWriteRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.ProblemRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.RecommendationRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.RotationGroupRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.SoilRecordRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.UserDecisionRepositoryImpl
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceDetailsUpdate
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.transfer.BackupEntityParsers
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.transfer.GardenBackupSerializer
import com.mytuin.gardenplanner.domain.transfer.JsonValue
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantCsvSerializer
import com.mytuin.gardenplanner.domain.transfer.PlantJsonDecoder
import com.mytuin.gardenplanner.domain.transfer.PlantJsonEncoder
import com.mytuin.gardenplanner.domain.transfer.PlantPackEntry
import com.mytuin.gardenplanner.domain.transfer.SimpleJson
import com.mytuin.gardenplanner.domain.transfer.ValidationIssue
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.platform.identifiers.UuidIdGenerator
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class GardenDatabaseMigrationAndIntegrityTest {
    private lateinit var context: Context
    private val tempDbNames = mutableListOf<String>()
    private val openDbs = mutableListOf<GardenDatabase>()

    @Before
    fun setUp() {
        SeedCallback.resetVerifiedCache()
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        openDbs.forEach { it.close() }
        openDbs.clear()
        tempDbNames.forEach { context.deleteDatabase(it) }
        tempDbNames.clear()
    }

    private fun newDbName(prefix: String): String = "${prefix}_${System.nanoTime()}.db".also { tempDbNames += it }

    private fun createRawDbFromSchema(
        dbName: String,
        version: Int,
        dbVersion: Int = version,
        seedBlock: (SQLiteDatabase) -> Unit = {},
    ) {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val schemaFile = File("schemas/com.mytuin.gardenplanner.data.database.GardenDatabase/$version.json")
        assertTrue("Missing schema snapshot: ${schemaFile.absolutePath}", schemaFile.exists())
        val root = JSONObject(schemaFile.readText())
        val databaseObj = root.getJSONObject("database")
        val entities = databaseObj.getJSONArray("entities")
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            rawDb.execSQL("PRAGMA foreign_keys = OFF")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                rawDb.execSQL(createSql)
                if (entity.has("indices")) {
                    val indices = entity.getJSONArray("indices")
                    for (j in 0 until indices.length()) {
                        val idx = indices.getJSONObject(j)
                        val idxSql = idx.getString("createSql").replace("\${TABLE_NAME}", tableName)
                        rawDb.execSQL(idxSql)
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
            rawDb.version = dbVersion
        } finally {
            rawDb.close()
        }
    }

    private fun createRawV34Db(
        dbName: String,
        seedBlock: (SQLiteDatabase) -> Unit = {},
    ) {
        createRawDbFromSchema(dbName, version = 32, dbVersion = 34) { rawDb ->
            rawDb.execSQL("ALTER TABLE `plant` ADD COLUMN `icon_key` TEXT")
            rawDb.execSQL("ALTER TABLE `plant_instance` ADD COLUMN `icon_key` TEXT")
            rawDb.execSQL("ALTER TABLE `cultivar` ADD COLUMN `icon_key` TEXT")
            seedBlock(rawDb)
        }
    }

    private fun openMigrated(
        dbName: String,
        withSeed: Boolean = false,
    ): GardenDatabase =
        Room
            .databaseBuilder(context, GardenDatabase::class.java, dbName)
            .addCallback(GardenDatabaseFactory.foreignKeysCallback)
            .apply { if (withSeed) addCallback(SeedCallback) }
            .addMigrations(
                Migrations.MIGRATION_19_20,
                Migrations.MIGRATION_32_34,
                Migrations.MIGRATION_33_34,
                Migrations.MIGRATION_34_35,
            ).allowMainThreadQueries()
            .build()
            .also { openDbs += it }

    @Test
    fun factory_enables_foreign_keys_in_onConfigure() {
        val dbName = newDbName("fk_factory")
        val db = GardenDatabaseFactory.create(context, dbName).also { openDbs += it }
        db.openHelper.writableDatabase.query("PRAGMA foreign_keys").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_v32_to_v35_preserves_data_and_validates_schema() =
        runBlocking {
            val dbName = newDbName("mig_32_35")
            createRawDbFromSchema(dbName, 32) { raw ->
                raw.execSQL(
                    "INSERT INTO plant (id, canonical_name, status, created_at, updated_at) " +
                        "VALUES ('plant_legacy', 'Legacy Herb', 'active', 100, 100)",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status) " +
                        "VALUES ('cultivar_legacy', 'plant_legacy', 'Classic', 100, 100, 'active')",
                )
            }
            val migrated = openMigrated(dbName)
            val plant = migrated.plantDao().getById("plant_legacy")
            assertEquals("Legacy Herb", plant?.canonical_name)
            val cultivar = migrated.cultivarDao().getById("cultivar_legacy")
            assertEquals("Classic", cultivar?.name)
            assertEquals(null, cultivar?.icon_key)
        }

    @Test
    fun migrate_v34_to_v35_cleans_duplicates_and_enforces_uniqueness() =
        runBlocking {
            val dbName = newDbName("mig_34_35")
            createRawV34Db(dbName) { raw ->
                raw.execSQL(
                    "INSERT INTO plant (id, canonical_name, status, created_at, updated_at, icon_key) " +
                        "VALUES ('plant_tom', 'Tomato', 'active', 100, 100, 'tomato')",
                )
                raw.execSQL(
                    "INSERT INTO plant_alias (id, plant_id, alias, alias_type, language) " +
                        "VALUES ('a1', 'plant_tom', 'Love Apple', 'common_name', 'en')",
                )
                raw.execSQL(
                    "INSERT INTO plant_alias (id, plant_id, alias, alias_type, language) " +
                        "VALUES ('a2', 'plant_tom', 'love apple', 'common_name', 'en')",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status, icon_key) " +
                        "VALUES ('c1', 'plant_tom', 'Roma', 100, 100, 'active', 'tomato')",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status, icon_key) " +
                        "VALUES ('c2', 'plant_tom', 'Roma', 101, 101, 'active', 'pepper')",
                )
            }
            val migrated = openMigrated(dbName)
            assertEquals("tomato", migrated.plantDao().getById("plant_tom")?.icon_key)
            val aliases = migrated.plantAliasDao().getForPlant("plant_tom")
            assertEquals(1, aliases.size)
            assertEquals("a1", aliases.first().id)

            val cultivars = migrated.cultivarDao().getForPlant("plant_tom")
            assertEquals(2, cultivars.size)
            assertEquals(2, cultivars.map { it.name }.toSet().size)
            assertEquals("tomato", migrated.cultivarDao().getById("c1")?.icon_key)
            assertEquals("pepper", migrated.cultivarDao().getById("c2")?.icon_key)

            try {
                migrated.plantAliasDao().insert(
                    PlantAliasEntity("a3", "plant_tom", "LOVE APPLE", PlantAliasType.COMMON_NAME, "en"),
                )
                fail("Expected SQLiteConstraintException for case-insensitive duplicate alias")
            } catch (_: SQLiteConstraintException) {
                // expected
            }
            try {
                migrated.cultivarDao().insert(
                    CultivarEntity("c3", "plant_tom", "Roma", 102, 102, RecordStatus.ACTIVE),
                )
                fail("Expected SQLiteConstraintException for duplicate cultivar name")
            } catch (_: SQLiteConstraintException) {
                // expected
            }
        }

    @Test
    fun vocabulary_converters_fallback_for_unknown_enums_and_throw_for_structural() {
        val converters = VocabularyConverters()
        assertEquals(HeatTolerance.UNKNOWN, converters.idToHeatTolerance("retired_heat_id"))
        assertEquals(PlantLifecycle.UNKNOWN, converters.idToPlantLifecycle("retired_lifecycle"))
        try {
            converters.idToRecordStatus("not_a_status")
            fail("Expected IllegalStateException for invalid RecordStatus")
        } catch (_: IllegalStateException) {
            // expected
        }
    }

    @Test
    fun seed_maintenance_does_not_resurrect_deleted_children_on_edited_builtin_plant() =
        runBlocking {
            val dbName = newDbName("seed_guard")
            val first = openMigrated(dbName, withSeed = true)
            first.openHelper.writableDatabase.execSQL(
                "UPDATE plant SET updated_at = 999 WHERE id = 'plant_tomato'",
            )
            first.openHelper.writableDatabase.execSQL(
                "DELETE FROM plant_alias WHERE id = 'plantalias_plant_tomato_tamatie'",
            )
            first.openHelper.writableDatabase.execSQL(
                "DELETE FROM plant_numeric_fact WHERE plant_id = 'plant_tomato' AND fact_kind = 'spacing'",
            )
            // Force maintenance run manually to simulate future seed bump.
            SeedData.ensureStandardPlantsStatements.forEach { stmt ->
                first.openHelper.writableDatabase.execSQL(stmt)
            }
            val aliasIds = first.plantAliasDao().getForPlant("plant_tomato").map { it.id }
            assertFalse(
                "Deleted alias on edited built-in plant must not be resurrected",
                "plantalias_plant_tomato_tamatie" in aliasIds,
            )
        }

    @Test
    fun icon_key_round_trips_through_json_csv_and_backup() {
        val plant =
            Plant(
                id = "plant_icon_test",
                canonicalName = "Icon Berry",
                scientificName = null,
                genus = null,
                species = null,
                family = null,
                lifecycle = null,
                description = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
                growthRate = null,
                supportRequirement = null,
                lightRequirement = null,
                shadeTolerance = null,
                temperatureClass = null,
                frostSensitivity = null,
                heatTolerance = null,
                droughtTolerance = null,
                salinityTolerance = null,
                waterloggingTolerance = null,
                maturity = null,
                maintenanceDemand = null,
                pollinationRequirement = null,
                containerSuitable = null,
                fertilityRequirement = null,
                toxicity = null,
                dataOrigin = DataOrigin.USER_CREATED,
                iconKey = "strawberry",
            )
        val cultivar =
            Cultivar(
                id = "cultivar_icon_test",
                plantId = plant.id,
                name = "Sweet Ruby",
                description = null,
                notes = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
                dataOrigin = DataOrigin.USER_CREATED,
                iconKey = "cherry",
            )
        val issues = mutableListOf<ValidationIssue>()
        val plantObj = PlantJsonEncoder.encodePlant(plant) as JsonValue.JsonObject
        val cultivarObj = PlantJsonEncoder.encodeCultivar(cultivar) as JsonValue.JsonObject
        assertEquals("strawberry", PlantJsonDecoder.parsePlant(plantObj, "plant", issues)?.iconKey)
        assertEquals("cherry", PlantJsonDecoder.parseCultivar(cultivarObj, "cultivar", issues)?.iconKey)
        assertTrue(issues.isEmpty())

        val csv = PlantCsvSerializer.serialize(listOf(PlantPackEntry(plant = plant, cultivars = listOf(cultivar))))
        val decodedCsv = PlantCsvCodec.parse(csv)
        val pack = checkNotNull(decodedCsv.pack) { "Expected CSV parse success, got: ${decodedCsv.issues}" }
        assertEquals("strawberry", pack.entries.single().plant.iconKey)
        assertEquals(
            "cherry",
            pack.entries
                .single()
                .cultivars
                .single()
                .iconKey,
        )

        val garden =
            Garden(
                id = "g1",
                name = "Test Garden",
                description = null,
                countryCode = "ZA",
                region = null,
                locality = null,
                latitude = -33.9,
                longitude = 18.4,
                timezone = "Africa/Johannesburg",
                hemisphere = Hemisphere.SOUTHERN,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
            )
        val instance =
            PlantInstance(
                id = "pi_1",
                gardenId = "g1",
                plantId = plant.id,
                status = RecordStatus.ACTIVE,
                cultivarId = cultivar.id,
                growingSpaceId = null,
                spatialObjectId = null,
                name = null,
                quantity = null,
                plannedDate = null,
                plantedDate = null,
                expectedEndDate = null,
                removedDate = null,
                plantingStock = null,
                lifecycle = null,
                geometry = null,
                notes = null,
                createdAt = 1L,
                updatedAt = 1L,
                iconKey = "blueberry",
            )
        val bundle =
            GardenBackupBundle(
                isComplete = true,
                exportedAt = 1L,
                includedSections = BackupSection.entries.toSet(),
                warningNote = null,
                garden = garden,
                preferences = emptyList(),
                plantPreferences = emptyList(),
                areas = emptyList(),
                growingSpaces = emptyList(),
                spatialObjects = emptyList(),
                plantInstances = listOf(instance),
                soilRecords = emptyList(),
                measurements = emptyList(),
                observations = emptyList(),
                activities = emptyList(),
                harvests = emptyList(),
                harvestLosses = emptyList(),
                problems = emptyList(),
                plans = emptyList(),
                planTargets = emptyList(),
                recommendations = emptyList(),
                recommendationFactors = emptyList(),
                recommendationEvidence = emptyList(),
                userDecisions = emptyList(),
                inboxItems = emptyList(),
                experiments = emptyList(),
            )
        val backupJson = SimpleJson.parse(GardenBackupSerializer.serialize(bundle)) as JsonValue.JsonObject
        val rawInstances = backupJson.fields["plantInstances"] as JsonValue.JsonArray
        val parsedInstance = BackupEntityParsers.parsePlantInstance(rawInstances.items.single() as JsonValue.JsonObject, "pi[0]", issues)
        assertEquals("blueberry", parsedInstance?.iconKey)
    }

    @Test
    fun repositories_reject_cross_garden_and_cross_plant_references() =
        runBlocking {
            val dbName = newDbName("repo_integrity")
            val db = openMigrated(dbName)
            val idGen = UuidIdGenerator()
            val gardenRepo = GardenRepositoryImpl(db.gardenDao())
            val areaRepo = AreaRepositoryImpl(db.areaDao())
            val spaceRepo =
                GrowingSpaceRepositoryImpl(
                    db = db,
                    growingSpaceDao = db.growingSpaceDao(),
                    growingSpaceHistoryDao = db.growingSpaceHistoryDao(),
                    idGenerator = idGen,
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                )
            val piRepo =
                PlantInstanceRepositoryImpl(
                    db = db,
                    plantInstanceDao = db.plantInstanceDao(),
                    plantInstanceHistoryDao = db.plantInstanceHistoryDao(),
                    idGenerator = idGen,
                    gardenDao = db.gardenDao(),
                    plantDao = db.plantDao(),
                    cultivarDao = db.cultivarDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                )
            val planRepo =
                PlanRepositoryImpl(
                    planDao = db.planDao(),
                    planTargetDao = db.planTargetDao(),
                    gardenDao = db.gardenDao(),
                    plantDao = db.plantDao(),
                    cultivarDao = db.cultivarDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    areaDao = db.areaDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                )
            val activityRepo =
                ActivityRepositoryImpl(
                    activityDao = db.activityDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    planDao = db.planDao(),
                )
            val measurementRepo =
                MeasurementRepositoryImpl(
                    measurementDao = db.measurementDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    sourceDao = db.sourceDao(),
                )
            val observationRepo =
                ObservationRepositoryImpl(
                    db = db,
                    observationDao = db.observationDao(),
                    activityDao = db.activityDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                )
            val harvestRepo =
                HarvestRepositoryImpl(
                    db = db,
                    harvestDao = db.harvestDao(),
                    activityDao = db.activityDao(),
                    gardenDao = db.gardenDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                )
            val lossRepo =
                HarvestLossRepositoryImpl(
                    harvestLossDao = db.harvestLossDao(),
                    gardenDao = db.gardenDao(),
                    activityDao = db.activityDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                )
            val soilRepo =
                SoilRecordRepositoryImpl(
                    soilRecordDao = db.soilRecordDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                )
            val decisionRepo =
                UserDecisionRepositoryImpl(
                    userDecisionDao = db.userDecisionDao(),
                    gardenDao = db.gardenDao(),
                    recommendationDao = db.recommendationDao(),
                    planDao = db.planDao(),
                )

            gardenRepo.insert(
                Garden("g1", "One", null, "ZA", null, null, -33.9, 18.4, "Africa/Johannesburg", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            gardenRepo.insert(
                Garden("g2", "Two", null, "ZA", null, null, -33.9, 18.4, "Africa/Johannesburg", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            areaRepo.insert(Area("a1", "g1", "Area1", AreaType.ZONE, null, null, RecordStatus.ACTIVE, 1L, 1L))
            spaceRepo.insert(
                GrowingSpace(
                    id = "s1",
                    gardenId = "g1",
                    name = "Bed1",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = null,
                    widthMetres = null,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = null,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = "a1",
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            db.plantDao().insert(PlantEntity("p_tom", "Tomato", created_at = 1L, updated_at = 1L, status = RecordStatus.ACTIVE))
            db.plantDao().insert(PlantEntity("p_basil", "Basil", created_at = 1L, updated_at = 1L, status = RecordStatus.ACTIVE))
            db.cultivarDao().insert(CultivarEntity("c_basil", "p_basil", "Genovese", 1L, 1L, RecordStatus.ACTIVE))

            // Cross-plant cultivar rejected on insert and updateDetails
            assertValidationFails {
                piRepo.insert(
                    PlantInstance(
                        id = "pi_bad",
                        gardenId = "g1",
                        plantId = "p_tom",
                        status = RecordStatus.ACTIVE,
                        cultivarId = "c_basil",
                        growingSpaceId = null,
                        spatialObjectId = null,
                        name = null,
                        quantity = null,
                        plannedDate = null,
                        plantedDate = null,
                        expectedEndDate = null,
                        removedDate = null,
                        plantingStock = null,
                        lifecycle = null,
                        geometry = null,
                        notes = null,
                        createdAt = 1L,
                        updatedAt = 1L,
                    ),
                )
            }
            piRepo.insert(
                PlantInstance(
                    id = "pi1",
                    gardenId = "g1",
                    plantId = "p_tom",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "s1",
                    spatialObjectId = null,
                    name = null,
                    quantity = null,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = null,
                    geometry = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            assertValidationFails {
                piRepo.updateDetails(
                    "pi1",
                    PlantInstanceDetailsUpdate(
                        name = null,
                        quantity = null,
                        cultivarId = "c_basil",
                        plannedDate = null,
                        plantedDate = null,
                        plantingStock = null,
                        notes = null,
                    ),
                    2L,
                )
            }

            // Cross-garden Plan target and moving plan with targets rejected
            val plan1 =
                Plan(
                    id = "pl1",
                    gardenId = "g1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = null,
                    notes = null,
                )
            val plan2 = plan1.copy(id = "pl2", gardenId = "g2")
            planRepo.insert(plan1)
            planRepo.insert(plan2)
            assertValidationFails { planRepo.addTarget("pl2", PlanTargetType.GROWING_SPACE, "s1", null) }
            planRepo.addTarget("pl1", PlanTargetType.GROWING_SPACE, "s1", null)
            assertValidationFails {
                planRepo.update(plan1.copy(gardenId = "g2", updatedAt = 2L))
            }

            val day = KnownDate(LocalDate.of(2026, 10, 1))
            assertValidationFails {
                activityRepo.insert(
                    Activity(
                        id = "act_bad",
                        gardenId = "g2",
                        activityType = ActivityType.WATERING,
                        occurredAt = 1L,
                        createdAt = 1L,
                        areaId = "a1",
                        growingSpaceId = null,
                        spatialObjectId = null,
                        plantInstanceId = null,
                        planId = null,
                        quantity = null,
                        unit = null,
                        detail = ActivityDetail.Watering(null),
                        dataOrigin = null,
                        status = RecordStatus.ACTIVE,
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                measurementRepo.insert(
                    Measurement(
                        id = "m_bad",
                        gardenId = "g2",
                        property = MeasurementProperty.PH,
                        value = 6.5,
                        unit = QuantityUnit.PH,
                        measuredAt = day,
                        confidence = Confidence.MODERATE,
                        createdAt = 1L,
                        areaId = null,
                        growingSpaceId = "s1",
                        spatialObjectId = null,
                        plantInstanceId = null,
                        sourceId = null,
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                observationRepo.insert(
                    Observation(
                        id = "o_bad",
                        activityId = "act_o_bad",
                        gardenId = "g2",
                        observedAt = 1L,
                        observationType = ObservationType.GENERAL,
                        confidence = Confidence.MODERATE,
                        createdAt = 1L,
                        areaId = null,
                        growingSpaceId = null,
                        spatialObjectId = null,
                        plantInstanceId = "pi1",
                        structuredValues = null,
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                harvestRepo.insert(
                    Harvest(
                        id = "h_bad",
                        activityId = "act_h_bad",
                        gardenId = "g2",
                        date = day,
                        quantity = 1.0,
                        unit = QuantityUnit.KILOGRAM,
                        createdAt = 1L,
                        sizeCategory = null,
                        plantInstanceId = "pi1",
                        growingSpaceId = null,
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                lossRepo.insert(
                    HarvestLoss(
                        id = "hl_bad",
                        gardenId = "g2",
                        date = day,
                        quantity = 0.5,
                        unit = QuantityUnit.KILOGRAM,
                        createdAt = 1L,
                        activityId = null,
                        cause = HarvestLossCause.PEST,
                        severity = HarvestLossSeverity.MINOR,
                        plantInstanceId = null,
                        growingSpaceId = "s1",
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                soilRepo.insert(
                    SoilRecord(
                        id = "sr_bad",
                        gardenId = "g2",
                        status = RecordStatus.ACTIVE,
                        createdAt = 1L,
                        updatedAt = 1L,
                        areaId = "a1",
                        growingSpaceId = null,
                        name = null,
                        notes = null,
                    ),
                )
            }
            assertValidationFails {
                decisionRepo.insert(
                    UserDecision(
                        id = "ud_bad",
                        gardenId = "g2",
                        decisionType = UserDecisionType.ACCEPTED,
                        decidedAt = 1L,
                        createdAt = 1L,
                        recommendationId = null,
                        planId = "pl1",
                        reason = null,
                        notes = null,
                    ),
                )
            }
        }

    @Test
    fun migrate_v32_to_v35_via_factory_enforces_foreign_keys_and_validates_schema() =
        runBlocking {
            val dbName = newDbName("mig_32_35_factory")
            createRawDbFromSchema(dbName, 32) { raw ->
                raw.execSQL(
                    "INSERT INTO plant (id, canonical_name, status, created_at, updated_at) " +
                        "VALUES ('plant_legacy_f', 'Legacy Sage', 'active', 100, 100)",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status) " +
                        "VALUES ('cultivar_legacy_f', 'plant_legacy_f', 'Garden Sage', 100, 100, 'active')",
                )
            }
            val migrated = GardenDatabaseFactory.create(context, dbName).also { openDbs += it }
            migrated.openHelper.writableDatabase.query("PRAGMA foreign_keys").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            assertEquals("Legacy Sage", migrated.plantDao().getById("plant_legacy_f")?.canonical_name)
            assertEquals("Garden Sage", migrated.cultivarDao().getById("cultivar_legacy_f")?.name)
        }

    @Test
    fun migrate_v34_to_v35_disambiguates_without_colliding_with_existing_numbered_names() =
        runBlocking {
            val dbName = newDbName("mig_34_35_collision")
            createRawV34Db(dbName) { raw ->
                raw.execSQL(
                    "INSERT INTO plant (id, canonical_name, status, created_at, updated_at) " +
                        "VALUES ('plant_tom', 'Tomato', 'active', 100, 100)",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status) " +
                        "VALUES ('c1', 'plant_tom', 'Roma', 100, 100, 'active')",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status) " +
                        "VALUES ('c2', 'plant_tom', 'Roma', 101, 101, 'active')",
                )
                raw.execSQL(
                    "INSERT INTO cultivar (id, plant_id, name, created_at, updated_at, status) " +
                        "VALUES ('c3', 'plant_tom', 'Roma (2)', 102, 102, 'active')",
                )
            }
            val migrated = openMigrated(dbName)
            assertEquals("Roma", migrated.cultivarDao().getById("c1")?.name)
            assertEquals("Roma (3)", migrated.cultivarDao().getById("c2")?.name)
            assertEquals("Roma (2)", migrated.cultivarDao().getById("c3")?.name)
        }

    @Test
    fun seed_data_marks_builtin_cultivars_as_built_in() =
        runBlocking {
            val dbName = newDbName("seed_cultivars_origin")
            val db = openMigrated(dbName, withSeed = true)
            val cultivars = db.cultivarDao().getAll()
            assertTrue("Expected seeded cultivars", cultivars.isNotEmpty())
            assertTrue(
                "All seeded cultivars should carry data_origin = BUILT_IN",
                cultivars.all { it.data_origin == DataOrigin.BUILT_IN },
            )
        }

    @Test
    fun repositories_enforce_garden_move_plant_write_recommendation_and_rotation_guards() =
        runBlocking {
            val dbName = newDbName("repo_guards_v2")
            val db = openMigrated(dbName)
            val idGen = UuidIdGenerator()
            val gardenRepo = GardenRepositoryImpl(db.gardenDao())
            val activityRepo =
                ActivityRepositoryImpl(
                    activityDao = db.activityDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    planDao = db.planDao(),
                )
            val observationRepo =
                ObservationRepositoryImpl(
                    db = db,
                    observationDao = db.observationDao(),
                    activityDao = db.activityDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    spatialObjectDao = db.spatialObjectDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                )
            val problemRepo =
                ProblemRepositoryImpl(
                    problemDao = db.problemDao(),
                    problemObservationDao = db.problemObservationDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    observationDao = db.observationDao(),
                )
            val recRepo =
                RecommendationRepositoryImpl(
                    recommendationDao = db.recommendationDao(),
                    recommendationFactorDao = db.recommendationFactorDao(),
                    recommendationEvidenceDao = db.recommendationEvidenceDao(),
                    gardenDao = db.gardenDao(),
                    db = db,
                )
            val rotationRepo = RotationGroupRepositoryImpl(db.rotationGroupDao(), db.gardenDao())
            val plantWriteRepo =
                PlantKnowledgeWriteRepositoryImpl(
                    plantDao = db.plantDao(),
                    plantAliasDao = db.plantAliasDao(),
                    cultivarDao = db.cultivarDao(),
                    cultivarOverrideDao = db.cultivarOverrideDao(),
                    plantMultiValueDao = db.plantMultiValueDao(),
                    plantNumericFactDao = db.plantNumericFactDao(),
                    plantTemporalFactDao = db.plantTemporalFactDao(),
                    plantNoteDao = db.plantNoteDao(),
                    plantRelationshipDao = db.plantRelationshipDao(),
                    plantProblemRelationshipDao = db.plantProblemRelationshipDao(),
                    plantSourceDao = db.plantSourceDao(),
                )

            gardenRepo.insert(
                Garden("g1", "One", null, "ZA", null, null, -33.9, 18.4, "Africa/Johannesburg", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            gardenRepo.insert(
                Garden("g2", "Two", null, "ZA", null, null, -33.9, 18.4, "Africa/Johannesburg", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )

            // Activity update with linked observation cannot move to another garden
            val act =
                Activity(
                    id = "act_linked",
                    gardenId = "g1",
                    activityType = ActivityType.OBSERVATION,
                    occurredAt = 1L,
                    createdAt = 1L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Plain,
                    dataOrigin = null,
                    status = RecordStatus.ACTIVE,
                    notes = null,
                )
            activityRepo.insert(act)
            val obs =
                Observation(
                    id = "obs_linked",
                    activityId = act.id,
                    gardenId = "g1",
                    observedAt = 1L,
                    observationType = ObservationType.GENERAL,
                    confidence = Confidence.MODERATE,
                    createdAt = 1L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = null,
                )
            observationRepo.insert(obs)
            assertValidationFailsWithField("garden_id") {
                activityRepo.update(act.copy(gardenId = "g2"))
            }

            // Problem update with linked observation cannot move to another garden
            val prob =
                Problem(
                    id = "prob_linked",
                    gardenId = "g1",
                    name = "Aphids",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    severity = null,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = null,
                    priority = null,
                )
            problemRepo.insert(prob)
            problemRepo.linkObservation(prob.id, obs.id, null, null)
            assertValidationFailsWithField("garden_id") {
                problemRepo.update(prob.copy(gardenId = "g2"))
            }

            // Rotation group rejects unknown gardenId
            assertValidationFails {
                rotationRepo.upsertGroup(
                    RotationGroup(
                        id = idGen.newRotationGroupId(),
                        name = "Custom",
                        groupType = RotationGroupType.USER_DEFINED,
                        status = RecordStatus.ACTIVE,
                        gardenId = "missing_garden",
                        description = null,
                        createdAt = 1L,
                        updatedAt = 1L,
                    ),
                )
            }

            // Recommendation snapshot rejects mismatched factor/evidence recommendationId
            val rec =
                Recommendation(
                    id = "rec_1",
                    gardenId = "g1",
                    createdAt = 1L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p1",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.MODERATE,
                    overallResult = null,
                    expiresAt = null,
                    context = null,
                    notes = null,
                )
            assertValidationFailsWithField("recommendation_id") {
                recRepo.insertRecommendationSnapshot(
                    rec,
                    listOf(
                        RecommendationFactor(
                            id = "rf_bad",
                            recommendationId = "other_rec",
                            dimension = SuitabilityDimension.LIGHT,
                            result = RecommendationFactorResult.GOOD,
                            confidence = Confidence.MODERATE,
                            weight = null,
                            reasonType = null,
                            notes = null,
                        ),
                    ),
                    emptyList(),
                )
            }
            assertValidationFailsWithField("recommendation_id") {
                recRepo.insertRecommendationSnapshot(
                    rec,
                    emptyList(),
                    listOf(
                        RecommendationEvidence(
                            id = "re_bad",
                            recommendationId = "other_rec",
                            sourceType = RecommendationEvidenceSourceType.PLANT,
                            sourceId = "p1",
                            role = null,
                            notes = null,
                        ),
                    ),
                )
            }

            // PlantKnowledgeWriteRepositoryImpl validation checks
            db.plantDao().insert(PlantEntity("p1", "Tomato", created_at = 1L, updated_at = 1L, status = RecordStatus.ACTIVE))
            db.plantDao().insert(PlantEntity("p2", "Basil", created_at = 1L, updated_at = 1L, status = RecordStatus.ACTIVE))
            db.cultivarDao().insert(CultivarEntity("c_p1", "p1", "Roma", 1L, 1L, RecordStatus.ACTIVE))
            db.cultivarDao().insert(CultivarEntity("c_p2", "p2", "Genovese", 1L, 1L, RecordStatus.ACTIVE))

            assertValidationFailsWithField("plant_id") {
                plantWriteRepo.replaceNotesForPlant("p1", listOf(PlantNote("p2", PlantNoteKind.WATERING, "Wrong plant")))
            }
            assertValidationFailsWithField("kind") {
                plantWriteRepo.replaceMultiValuesByKind(
                    "p1",
                    PlantMultiValueKind.GROWING_METHOD,
                    listOf(PlantMultiValue.WaterRequirementLevel("p1", WaterRequirement.HIGH, null)),
                )
            }
            assertValidationFails {
                plantWriteRepo.upsertProblemRelationship(
                    PlantProblemRelationship(
                        plantId = "p1",
                        problemId = prob.id,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        cultivarId = "c_p2",
                        responseCharacteristic = null,
                        growthStage = null,
                        severity = null,
                        reason = null,
                        sourceId = null,
                        confidence = null,
                        notes = null,
                    ),
                )
            }
            assertValidationFailsWithField("plant_id") {
                plantWriteRepo.upsertCultivar(
                    Cultivar("c_bad_plant", "missing_plant", "Ghost", null, null, RecordStatus.ACTIVE, 1L, 1L),
                )
            }
            assertValidationFailsWithField("cultivar_name") {
                plantWriteRepo.upsertCultivar(
                    Cultivar("c_dup_case", "p1", "roma", null, null, RecordStatus.ACTIVE, 1L, 1L),
                )
            }
        }

    private suspend fun assertValidationFails(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected ValidationError")
        } catch (_: ValidationError) {
            // expected
        }
    }

    private suspend fun assertValidationFailsWithField(
        expectedField: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
            fail("Expected ValidationError($expectedField)")
        } catch (err: ValidationError) {
            assertEquals(expectedField, err.field)
        }
    }
}
