package com.mytuin.gardenplanner.domain.transfer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.database.GardenDatabaseFactory
import com.mytuin.gardenplanner.data.database.RoomTransactionRunner
import com.mytuin.gardenplanner.data.repositories.ActivityRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.AreaRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.ExperimentRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GardenPreferenceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GardenRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GrowingSpaceHistoryRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.GrowingSpaceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.HarvestLossRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.HarvestRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.InboxItemRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.MeasurementRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.ObservationRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlanRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantInstanceHistoryRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantInstanceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantKnowledgeWriteRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.PlantRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.ProblemRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.RecommendationRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.RotationGroupRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.SoilRecordRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.SourceRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.SpatialObjectHistoryRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.SpatialObjectRepositoryImpl
import com.mytuin.gardenplanner.data.repositories.UserDecisionRepositoryImpl
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportGardenBackup
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class GardenBackupAtomicityTest {
    private lateinit var db: GardenDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, GardenDatabase::class.java)
                .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun mid_import_failure_rolls_back_all_previously_written_entities() =
        runBlocking {
            val baseMeasurementRepo =
                MeasurementRepositoryImpl(
                    db.measurementDao(),
                    db.gardenDao(),
                    db.areaDao(),
                    db.growingSpaceDao(),
                    db.spatialObjectDao(),
                    db.plantInstanceDao(),
                    db.sourceDao(),
                )
            val failingMeasurementRepo =
                object : MeasurementRepository by baseMeasurementRepo {
                    override suspend fun insert(measurement: Measurement) {
                        error("Simulated disk/constraint failure mid-import")
                    }
                }
            val gardenRepo = GardenRepositoryImpl(db.gardenDao())
            val idGen = FakeIdGenerator()
            val spaceRepo =
                GrowingSpaceRepositoryImpl(
                    db,
                    db.growingSpaceDao(),
                    db.growingSpaceHistoryDao(),
                    idGen,
                    db.gardenDao(),
                    db.areaDao(),
                )
            val importer = buildImporter(gardenRepo, spaceRepo, failingMeasurementRepo)

            val bundle =
                GardenBackupBundle(
                    isComplete = true,
                    exportedAt = 1000L,
                    includedSections = BackupSection.entries.toSet(),
                    warningNote = null,
                    garden =
                        Garden(
                            id = "g-atomic",
                            name = "Atomic Yard",
                            description = null,
                            countryCode = null,
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1000L,
                            updatedAt = 1000L,
                        ),
                    preferences = emptyList(),
                    plantPreferences = emptyList(),
                    areas = emptyList(),
                    growingSpaces =
                        listOf(
                            GrowingSpace(
                                id = "s-atomic",
                                gardenId = "g-atomic",
                                name = "Bed 1",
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
                                createdAt = 1000L,
                                updatedAt = 1000L,
                            ),
                        ),
                    spatialObjects = emptyList(),
                    plantInstances = emptyList(),
                    soilRecords = emptyList(),
                    measurements =
                        listOf(
                            Measurement(
                                id = "m-atomic",
                                gardenId = "g-atomic",
                                property = MeasurementProperty.PH,
                                value = 6.5,
                                unit = QuantityUnit.PH,
                                measuredAt = KnownDate(LocalDate.of(2026, 5, 1)),
                                confidence = Confidence.HIGH,
                                createdAt = 1000L,
                                areaId = null,
                                growingSpaceId = "s-atomic",
                                spatialObjectId = null,
                                plantInstanceId = null,
                                sourceId = null,
                                notes = null,
                            ),
                        ),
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
                    sources = emptyList<Source>(),
                )

            val thrown = runCatching { importer.apply(bundle, ConflictPolicy.SKIP_EXISTING) }
            assertTrue(thrown.isFailure)
            assertNull(db.gardenDao().getById("g-atomic"))
            assertNull(db.growingSpaceDao().getById("s-atomic"))
        }

    private fun buildImporter(
        gardenRepo: GardenRepositoryImpl,
        spaceRepo: GrowingSpaceRepositoryImpl,
        measurementRepo: MeasurementRepository,
    ): ImportGardenBackup {
        val idGen = FakeIdGenerator()
        val plantInstanceRepo =
            PlantInstanceRepositoryImpl(
                db,
                db.plantInstanceDao(),
                db.plantInstanceHistoryDao(),
                idGen,
                db.gardenDao(),
                db.plantDao(),
                db.cultivarDao(),
                db.growingSpaceDao(),
                db.spatialObjectDao(),
            )
        return ImportGardenBackup(
            gardenRepository = gardenRepo,
            plantRepository =
                PlantRepositoryImpl(
                    db.plantDao(),
                    db.plantAliasDao(),
                    db.cultivarDao(),
                    db.plantMultiValueDao(),
                    db.plantNumericFactDao(),
                    db.plantTemporalFactDao(),
                    db.plantNoteDao(),
                    db.plantRelationshipDao(),
                    db.plantProblemRelationshipDao(),
                    db.plantSourceDao(),
                ),
            plantKnowledgeWriteRepository =
                PlantKnowledgeWriteRepositoryImpl(
                    db.plantDao(),
                    db.plantAliasDao(),
                    db.cultivarDao(),
                    db.cultivarOverrideDao(),
                    db.plantMultiValueDao(),
                    db.plantNumericFactDao(),
                    db.plantTemporalFactDao(),
                    db.plantNoteDao(),
                    db.plantRelationshipDao(),
                    db.plantProblemRelationshipDao(),
                    db.plantSourceDao(),
                ),
            preferenceRepository =
                GardenPreferenceRepositoryImpl(
                    db.gardenPreferenceDao(),
                    db.gardenDao(),
                    db.plantDao(),
                    RoomTransactionRunner(db),
                ),
            areaRepository = AreaRepositoryImpl(db.areaDao()),
            growingSpaceRepository = spaceRepo,
            growingSpaceHistoryRepository = GrowingSpaceHistoryRepositoryImpl(db.growingSpaceHistoryDao()),
            spatialObjectRepository =
                SpatialObjectRepositoryImpl(
                    db,
                    db.spatialObjectDao(),
                    db.spatialObjectHistoryDao(),
                    idGen,
                    db.gardenDao(),
                    db.areaDao(),
                ),
            spatialObjectHistoryRepository = SpatialObjectHistoryRepositoryImpl(db.spatialObjectHistoryDao()),
            plantInstanceRepository = plantInstanceRepo,
            plantInstanceHistoryRepository = PlantInstanceHistoryRepositoryImpl(db.plantInstanceHistoryDao()),
            soilRecordRepository = SoilRecordRepositoryImpl(db.soilRecordDao(), db.gardenDao(), db.areaDao(), db.growingSpaceDao()),
            measurementRepository = measurementRepo,
            observationRepository =
                ObservationRepositoryImpl(
                    db,
                    db.observationDao(),
                    db.activityDao(),
                    db.gardenDao(),
                    db.areaDao(),
                    db.growingSpaceDao(),
                    db.spatialObjectDao(),
                    db.plantInstanceDao(),
                ),
            activityRepository =
                ActivityRepositoryImpl(
                    db.activityDao(),
                    db.gardenDao(),
                    db.areaDao(),
                    db.growingSpaceDao(),
                    db.spatialObjectDao(),
                    db.plantInstanceDao(),
                    db.planDao(),
                ),
            harvestRepository =
                HarvestRepositoryImpl(
                    db,
                    db.harvestDao(),
                    db.activityDao(),
                    db.gardenDao(),
                    db.plantInstanceDao(),
                    db.growingSpaceDao(),
                ),
            harvestLossRepository =
                HarvestLossRepositoryImpl(
                    db.harvestLossDao(),
                    db.gardenDao(),
                    db.activityDao(),
                    db.plantInstanceDao(),
                    db.growingSpaceDao(),
                ),
            problemRepository =
                ProblemRepositoryImpl(
                    db.problemDao(),
                    db.problemObservationDao(),
                    db.gardenDao(),
                    db.areaDao(),
                    db.growingSpaceDao(),
                    db.plantInstanceDao(),
                    db.observationDao(),
                ),
            planRepository =
                PlanRepositoryImpl(
                    db.planDao(),
                    db.planTargetDao(),
                    db.gardenDao(),
                    db.plantDao(),
                    db.cultivarDao(),
                    db.plantInstanceDao(),
                    db.growingSpaceDao(),
                    db.areaDao(),
                    db.spatialObjectDao(),
                ),
            recommendationRepository =
                RecommendationRepositoryImpl(
                    db.recommendationDao(),
                    db.recommendationFactorDao(),
                    db.recommendationEvidenceDao(),
                    db.gardenDao(),
                    db,
                ),
            userDecisionRepository =
                UserDecisionRepositoryImpl(
                    db.userDecisionDao(),
                    db.gardenDao(),
                    db.recommendationDao(),
                    db.planDao(),
                ),
            inboxItemRepository = InboxItemRepositoryImpl(db.inboxItemDao(), db.gardenDao()),
            experimentRepository = ExperimentRepositoryImpl(db.experimentDao(), db.experimentLinkDao(), db.gardenDao()),
            sourceRepository = SourceRepositoryImpl(db.sourceDao()),
            rotationGroupRepository = RotationGroupRepositoryImpl(db.rotationGroupDao(), db.gardenDao()),
            idGenerator = idGen,
            clock = FakeClock(1000L),
            transactionRunner = RoomTransactionRunner(db),
        )
    }
}
