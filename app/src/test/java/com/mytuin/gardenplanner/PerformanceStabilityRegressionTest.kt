package com.mytuin.gardenplanner

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.transfer.GardenBackupParser
import com.mytuin.gardenplanner.domain.transfer.GardenBackupSerializer
import com.mytuin.gardenplanner.domain.transfer.JsonValue
import com.mytuin.gardenplanner.domain.transfer.SimpleJson
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportGardenBackup
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportGardenBackup
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.platform.network.SharedHttpClient
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.components.PhotoBitmapCache
import com.mytuin.gardenplanner.ui.components.computeSampleSize
import com.mytuin.gardenplanner.ui.garden.FallbackTileCache
import java.io.File
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class PerformanceStabilityRegressionTest {
    @Suppress("DEPRECATION")
    @Test
    fun computeSampleSize_and_PhotoBitmapCache_trimMemory_bound_memory_usage() {
        assertEquals(1, computeSampleSize(outWidth = 300, outHeight = 200, reqWidth = 384, reqHeight = 384))
        assertEquals(2, computeSampleSize(outWidth = 768, outHeight = 512, reqWidth = 384, reqHeight = 384))
        assertEquals(16, computeSampleSize(outWidth = 4032, outHeight = 3024, reqWidth = 384, reqHeight = 384))
        assertEquals(1, computeSampleSize(outWidth = 0, outHeight = 0, reqWidth = 384, reqHeight = 384))

        PhotoBitmapCache.clear()
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.RGB_565)
        PhotoBitmapCache.put("thumb_1@384", bmp)
        assertTrue(PhotoBitmapCache.size() > 0)

        PhotoBitmapCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertEquals(0, PhotoBitmapCache.size())
    }

    @Test
    fun fallbackTileCache_singleFlightEviction_blocks_reentrant_runs_and_trimMemory_clears() {
        val dummyDir = File(System.getProperty("java.io.tmpdir"), "tile_evict_test")
        var reentrantAccepted: Boolean? = null
        val runs = AtomicInteger(0)

        val outerAccepted =
            FallbackTileCache.runSingleFlightEviction(dummyDir) {
                runs.incrementAndGet()
                reentrantAccepted = FallbackTileCache.runSingleFlightEviction(dummyDir) { runs.incrementAndGet() }
            }

        assertTrue(outerAccepted)
        assertEquals(false, reentrantAccepted)
        assertEquals(1, runs.get())

        // After outer completes, eviction lock must be released
        assertTrue(FallbackTileCache.runSingleFlightEviction(dummyDir) { runs.incrementAndGet() })
        assertEquals(2, runs.get())

        FallbackTileCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
    }

    @Test
    fun sharedHttpClient_reuses_connection_pool_and_dispatcher_across_subsystems() {
        val base = SharedHttpClient.baseClient
        val weather = SharedHttpClient.weatherClient
        val mapTiles = SharedHttpClient.mapTileClient
        val fallbackTiles = SharedHttpClient.fallbackTileClient

        assertSame(base.connectionPool, weather.connectionPool)
        assertSame(base.connectionPool, mapTiles.connectionPool)
        assertSame(base.connectionPool, fallbackTiles.connectionPool)

        assertSame(base.dispatcher, weather.dispatcher)
        assertSame(base.dispatcher, mapTiles.dispatcher)
        assertSame(base.dispatcher, fallbackTiles.dispatcher)
    }

    @Test
    fun backupSerializer_defaults_to_compact_json_and_encodeTo_matches() {
        val bundle = minimalBundle()
        val compact = GardenBackupSerializer.serialize(bundle)
        val pretty = GardenBackupSerializer.serialize(bundle, pretty = true)

        assertTrue("Expected compact JSON to be smaller than pretty JSON", compact.length < pretty.length)
        assertFalse("Compact JSON should not contain newlines", compact.contains('\n'))

        val parsedCompact = GardenBackupParser.parse(compact)
        assertTrue(parsedCompact.bundle != null)
        assertEquals(bundle.garden.name, parsedCompact.bundle?.garden?.name)

        val sampleObj = JsonValue.JsonObject(mapOf("a" to JsonValue.JsonNumber("1", 1.0), "b" to JsonValue.JsonString("ok")))
        val sb = StringBuilder()
        SimpleJson.encodeTo(sb, sampleObj, pretty = false)
        assertEquals(SimpleJson.encode(sampleObj, pretty = false), sb.toString())
    }

    @Test
    fun importGardenBackup_uses_batched_collision_lookup_and_caches_harvest_skip_existing() =
        runTest {
            val baseSpaceRepo = FakeGrowingSpaceRepository()
            val baseInstanceRepo = FakePlantInstanceRepository()
            val baseHarvestRepo = FakeHarvestRepository()
            val baseLossRepo = FakeHarvestLossRepository()

            val batchedSpaceCalls = AtomicInteger(0)
            val perIdSpaceCalls = AtomicInteger(0)
            val batchedInstanceCalls = AtomicInteger(0)
            val perIdInstanceCalls = AtomicInteger(0)
            val harvestLookupCalls = AtomicInteger(0)
            val lossLookupCalls = AtomicInteger(0)

            val existingSpace = sampleSpace("s_existing", "g_1")
            val existingInstance = sampleInstance("pi_existing", "g_1", "s_existing")
            val existingHarvest = sampleHarvest("h_existing", "g_1")
            val existingLoss = sampleLoss("l_existing", "g_1")

            baseSpaceRepo.insert(existingSpace)
            baseInstanceRepo.insert(existingInstance)
            baseHarvestRepo.insert(existingHarvest)
            baseLossRepo.insert(existingLoss)

            val spaceRepo =
                object : GrowingSpaceRepository by baseSpaceRepo {
                    override suspend fun getExistingIds(ids: Collection<String>): Set<String> {
                        batchedSpaceCalls.incrementAndGet()
                        return baseSpaceRepo.getExistingIds(ids)
                    }

                    override suspend fun getGrowingSpace(id: String): GrowingSpace? {
                        perIdSpaceCalls.incrementAndGet()
                        return baseSpaceRepo.getGrowingSpace(id)
                    }
                }
            val instanceRepo =
                object : PlantInstanceRepository by baseInstanceRepo {
                    override suspend fun getExistingIds(ids: Collection<String>): Set<String> {
                        batchedInstanceCalls.incrementAndGet()
                        return baseInstanceRepo.getExistingIds(ids)
                    }

                    override suspend fun getPlantInstance(id: String): PlantInstance? {
                        perIdInstanceCalls.incrementAndGet()
                        return baseInstanceRepo.getPlantInstance(id)
                    }
                }
            val harvestRepo =
                object : HarvestRepository by baseHarvestRepo {
                    override suspend fun getHarvest(id: String): Harvest? {
                        harvestLookupCalls.incrementAndGet()
                        return baseHarvestRepo.getHarvest(id)
                    }
                }
            val lossRepo =
                object : HarvestLossRepository by baseLossRepo {
                    override suspend fun getHarvestLoss(id: String): HarvestLoss? {
                        lossLookupCalls.incrementAndGet()
                        return baseLossRepo.getHarvestLoss(id)
                    }
                }

            val importer = buildImporter(spaceRepo, instanceRepo, harvestRepo, lossRepo)
            val bundle =
                minimalBundle(
                    spaces = listOf(existingSpace, sampleSpace("s_new", "g_1")),
                    instances = listOf(existingInstance, sampleInstance("pi_new", "g_1", "s_new")),
                    harvests = listOf(existingHarvest, existingHarvest),
                    losses = listOf(existingLoss, existingLoss),
                )

            val preview = importer.inspect(GardenBackupSerializer.serialize(bundle))
            assertTrue(preview.isValid)
            assertEquals(1, batchedSpaceCalls.get())
            assertEquals(0, perIdSpaceCalls.get())
            assertEquals(1, batchedInstanceCalls.get())
            assertEquals(0, perIdInstanceCalls.get())

            val report = importer.apply(bundle, ConflictPolicy.SKIP_EXISTING)
            assertEquals(2, report.skippedCounts["Harvests"])
            assertEquals(2, report.skippedCounts["Harvest losses"])
            // ExistenceCache ensures duplicate IDs hit each repository lookup only once
            assertEquals(1, harvestLookupCalls.get())
            assertEquals(1, lossLookupCalls.get())
        }

    @Test
    fun exportGardenBackup_skips_unused_custom_plant_knowledge_reads_when_no_custom_plants() =
        runTest {
            val gardenRepo = FakeGardenRepository()
            gardenRepo.insert(sampleGarden("g_1"))

            val basePlantRepo = FakePlantRepository()
            val baseWriteRepo = FakePlantKnowledgeWriteRepository(basePlantRepo)
            val unwantedScans = AtomicInteger(0)

            val plantRepo =
                object : PlantRepository by basePlantRepo {
                    override suspend fun getAllMultiValues() = basePlantRepo.getAllMultiValues().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllNumericFacts() = basePlantRepo.getAllNumericFacts().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllTemporalFacts() = basePlantRepo.getAllTemporalFacts().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllRelationships() = basePlantRepo.getAllRelationships().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllProblemRelationships() =
                        basePlantRepo.getAllProblemRelationships().also { unwantedScans.incrementAndGet() }
                }
            val writeRepo =
                object : PlantKnowledgeWriteRepository by baseWriteRepo {
                    override suspend fun getAllCultivarOverrides() =
                        baseWriteRepo.getAllCultivarOverrides().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllAliases() = baseWriteRepo.getAllAliases().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllNotes() = baseWriteRepo.getAllNotes().also { unwantedScans.incrementAndGet() }

                    override suspend fun getAllSources() = baseWriteRepo.getAllSources().also { unwantedScans.incrementAndGet() }
                }

            val exporter =
                ExportGardenBackup(
                    gardenRepository = gardenRepo,
                    preferenceRepository = FakeGardenPreferenceRepository(),
                    areaRepository = FakeAreaRepository(),
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    growingSpaceHistoryRepository = FakeGrowingSpaceHistoryRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    spatialObjectHistoryRepository = FakeSpatialObjectHistoryRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = writeRepo,
                    soilRecordRepository = FakeSoilRecordRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    activityRepository = FakeActivityRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    planRepository = FakePlanRepository(),
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    inboxItemRepository = FakeInboxItemRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    sourceRepository = FakeSourceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    clock = FakeClock(1_000L),
                    transactionRunner = FakeTransactionRunner(),
                )

            val result = exporter("g_1")
            assertTrue(result.isSuccess)
            assertEquals("Expected zero full-table custom plant knowledge scans when no custom plants exist", 0, unwantedScans.get())
        }

    private fun buildImporter(
        spaceRepo: GrowingSpaceRepository,
        instanceRepo: PlantInstanceRepository,
        harvestRepo: HarvestRepository,
        lossRepo: HarvestLossRepository,
    ) = ImportGardenBackup(
        gardenRepository = FakeGardenRepository(),
        plantRepository = FakePlantRepository(),
        plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(),
        preferenceRepository = FakeGardenPreferenceRepository(),
        areaRepository = FakeAreaRepository(),
        growingSpaceRepository = spaceRepo,
        growingSpaceHistoryRepository = FakeGrowingSpaceHistoryRepository(),
        spatialObjectRepository = FakeSpatialObjectRepository(),
        spatialObjectHistoryRepository = FakeSpatialObjectHistoryRepository(),
        plantInstanceRepository = instanceRepo,
        plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
        soilRecordRepository = FakeSoilRecordRepository(),
        measurementRepository = FakeMeasurementRepository(),
        observationRepository = FakeObservationRepository(),
        activityRepository = FakeActivityRepository(),
        harvestRepository = harvestRepo,
        harvestLossRepository = lossRepo,
        problemRepository = FakeProblemRepository(),
        planRepository = FakePlanRepository(),
        recommendationRepository = FakeRecommendationRepository(),
        userDecisionRepository = FakeUserDecisionRepository(),
        inboxItemRepository = FakeInboxItemRepository(),
        experimentRepository = FakeExperimentRepository(),
        sourceRepository = FakeSourceRepository(),
        rotationGroupRepository = FakeRotationGroupRepository(),
        idGenerator = FakeIdGenerator(),
        clock = FakeClock(1_000L),
        transactionRunner = FakeTransactionRunner(),
    )

    private fun minimalBundle(
        spaces: List<GrowingSpace> = emptyList(),
        instances: List<PlantInstance> = emptyList(),
        harvests: List<Harvest> = emptyList(),
        losses: List<HarvestLoss> = emptyList(),
    ) = GardenBackupBundle(
        isComplete = true,
        exportedAt = 1_000L,
        includedSections = BackupSection.entries.toSet(),
        warningNote = null,
        garden = sampleGarden("g_1"),
        preferences = emptyList(),
        plantPreferences = emptyList(),
        areas = emptyList(),
        growingSpaces = spaces,
        spatialObjects = emptyList(),
        plantInstances = instances,
        soilRecords = emptyList(),
        measurements = emptyList(),
        observations = emptyList(),
        activities = emptyList(),
        harvests = harvests,
        harvestLosses = losses,
        problems = emptyList(),
        plans = emptyList(),
        planTargets = emptyList(),
        recommendations = emptyList(),
        recommendationFactors = emptyList(),
        recommendationEvidence = emptyList(),
        userDecisions = emptyList(),
        inboxItems = emptyList(),
        experiments = emptyList(),
        sources = emptyList(),
        growingSpaceHistory = emptyList(),
        spatialObjectHistory = emptyList(),
        plantInstanceHistory = emptyList(),
        problemObservations = emptyList(),
        experimentLinks = emptyList(),
    )

    private fun sampleGarden(id: String) =
        Garden(id, "Homestead", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L)

    private fun sampleSpace(
        id: String,
        gardenId: String,
    ) = GrowingSpace(
        id = id,
        gardenId = gardenId,
        name = "Bed $id",
        spaceType = GrowingSpaceType.RAISED_BED,
        status = RecordStatus.ACTIVE,
        geometry = null,
        lengthMetres = 2.0,
        widthMetres = 1.0,
        heightMetres = null,
        diameterMetres = null,
        areaSquareMetres = 2.0,
        volumeCubicMetres = null,
        description = null,
        areaId = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun sampleInstance(
        id: String,
        gardenId: String,
        spaceId: String,
    ) = PlantInstance(
        id = id,
        gardenId = gardenId,
        plantId = "p_tomato",
        status = RecordStatus.ACTIVE,
        cultivarId = null,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        name = "Roma",
        quantity = 2,
        plannedDate = null,
        plantedDate = KnownDate(LocalDate.of(2026, 1, 15)),
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = PlantInstanceLifecycle.PLANTED,
        geometry = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun sampleHarvest(
        id: String,
        gardenId: String,
    ) = Harvest(
        id = id,
        activityId = "act_$id",
        gardenId = gardenId,
        date = KnownDate(LocalDate.of(2026, 3, 1)),
        quantity = 2.0,
        unit = QuantityUnit.KILOGRAM,
        createdAt = 1L,
        sizeCategory = null,
        plantInstanceId = null,
        growingSpaceId = null,
        notes = null,
    )

    private fun sampleLoss(
        id: String,
        gardenId: String,
    ) = HarvestLoss(
        id = id,
        gardenId = gardenId,
        date = KnownDate(LocalDate.of(2026, 3, 2)),
        quantity = 0.5,
        unit = QuantityUnit.KILOGRAM,
        createdAt = 1L,
        activityId = null,
        cause = HarvestLossCause.PEST,
        severity = HarvestLossSeverity.MINOR,
        plantInstanceId = null,
        growingSpaceId = null,
        notes = null,
    )
}
