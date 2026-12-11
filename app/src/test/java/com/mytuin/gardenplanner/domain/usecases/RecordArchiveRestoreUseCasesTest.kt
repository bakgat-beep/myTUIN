package com.mytuin.gardenplanner.domain.usecases

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.usecases.activity.ArchiveActivity
import com.mytuin.gardenplanner.domain.usecases.activity.RestoreActivity
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveSpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreSpatialObject
import com.mytuin.gardenplanner.domain.usecases.harvest.ArchiveHarvest
import com.mytuin.gardenplanner.domain.usecases.observation.ArchiveObservation
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.RestorePlan
import com.mytuin.gardenplanner.domain.usecases.plant.ArchivePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.RestorePlantInstance
import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.RestoreProblem
import com.mytuin.gardenplanner.domain.usecases.soil.ArchiveSoilRecord
import com.mytuin.gardenplanner.domain.usecases.soil.RestoreSoilRecord
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordArchiveRestoreUseCasesTest {
    private val archiveAt = 1_700_000_500_000L
    private val restoreAt = 1_700_001_000_000L
    private val archiveClock = FakeClock(nowMillisValue = archiveAt)
    private val restoreClock = FakeClock(nowMillisValue = restoreAt)

    @Test
    fun garden_archiveAndRestore_updatesStatusTimestampsAndPromotesToActive() =
        runBlocking {
            val repo = FakeGardenRepository()
            repo.insert(
                Garden(
                    id = "g1",
                    name = "Back Garden",
                    description = null,
                    countryCode = null,
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = null,
                    hemisphere = Hemisphere.UNKNOWN,
                    status = RecordStatus.DRAFT,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            ArchiveGarden(repo, archiveClock)("g1")
            assertEquals(RecordStatus.ARCHIVED, repo.snapshot().single().status)
            assertEquals(archiveAt, repo.snapshot().single().updatedAt)

            RestoreGarden(repo, restoreClock)("g1")
            assertEquals(RecordStatus.ACTIVE, repo.snapshot().single().status)
            assertEquals(restoreAt, repo.snapshot().single().updatedAt)
        }

    @Test
    fun area_archiveAndRestore_preservesMetadataAndPromotesNullStatus() =
        runBlocking {
            val repo = FakeAreaRepository()
            repo.insert(
                Area(
                    id = "a1",
                    gardenId = "g1",
                    name = "Vegetable Garden",
                    areaType = AreaType.ZONE,
                    description = null,
                    geometry = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            repo.insert(
                Area(
                    id = "a2",
                    gardenId = "g1",
                    name = "Null Status",
                    areaType = AreaType.SECTION,
                    description = null,
                    geometry = null,
                    status = null,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )

            ArchiveArea(repo, archiveClock)("a1")
            val archived = repo.snapshot().first { it.id == "a1" }
            assertEquals(RecordStatus.ARCHIVED, archived.status)
            assertEquals(archiveAt, archived.updatedAt)
            assertEquals("Vegetable Garden", archived.name)
            assertEquals(1_000L, archived.createdAt)
            assertEquals(archiveAt, repo.statusChangeCalls().single().at)

            RestoreArea(repo, restoreClock)("a1")
            val restored = repo.snapshot().first { it.id == "a1" }
            assertEquals(RecordStatus.ACTIVE, restored.status)
            assertEquals(restoreAt, restored.updatedAt)

            repo.archive("a2", archiveAt)
            RestoreArea(repo, restoreClock)("a2")
            assertEquals(RecordStatus.ACTIVE, repo.snapshot().first { it.id == "a2" }.status)
        }

    @Test
    fun growingSpaceAndSpatialObject_archiveAndRestore_updatesStatusAndPreservesGeometry() =
        runBlocking {
            val spaceRepo = FakeGrowingSpaceRepository()
            spaceRepo.insert(
                GrowingSpace(
                    id = "gs1",
                    gardenId = "g1",
                    name = "Bed 2",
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
                    areaId = null,
                    notes = null,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            ArchiveGrowingSpace(spaceRepo, archiveClock)("gs1")
            assertEquals(RecordStatus.ARCHIVED, spaceRepo.snapshot().single().status)
            assertEquals(archiveAt, spaceRepo.snapshot().single().updatedAt)
            RestoreGrowingSpace(spaceRepo, restoreClock)("gs1")
            assertEquals(RecordStatus.ACTIVE, spaceRepo.snapshot().single().status)

            val point = Geometry.Point(Coordinate(0.0, 0.0))
            val objRepo = FakeSpatialObjectRepository()
            objRepo.insert(
                SpatialObject(
                    id = "so1",
                    gardenId = "g1",
                    objectType = InfrastructureType.PATH,
                    geometry = point,
                    status = RecordStatus.ACTIVE,
                    name = "North path",
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            ArchiveSpatialObject(objRepo, archiveClock)("so1")
            assertEquals(RecordStatus.ARCHIVED, objRepo.snapshot().single().status)
            assertEquals(point, objRepo.snapshot().single().geometry)
            assertEquals(archiveAt, objRepo.statusChangeCalls().single().at)
            RestoreSpatialObject(objRepo, restoreClock)("so1")
            assertEquals(RecordStatus.ACTIVE, objRepo.snapshot().single().status)
            assertEquals(restoreAt, objRepo.snapshot().single().updatedAt)
        }

    @Test
    fun plantInstanceAndSoilRecord_archiveAndRestore_preservesDomainFields() =
        runBlocking {
            val plantRepo = FakePlantInstanceRepository()
            plantRepo.insert(
                PlantInstance(
                    id = "pi1",
                    gardenId = "g1",
                    plantId = "plant_tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    name = "Tomato in Bed 2",
                    quantity = null,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.HARVESTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            ArchivePlantInstance(plantRepo, archiveClock)("pi1")
            assertEquals(RecordStatus.ARCHIVED, plantRepo.snapshot().single().status)
            assertEquals(archiveAt, plantRepo.statusChangeCalls().single().at)
            RestorePlantInstance(plantRepo, restoreClock)("pi1")
            assertEquals(RecordStatus.ACTIVE, plantRepo.snapshot().single().status)
            assertEquals(PlantInstanceLifecycle.HARVESTED, plantRepo.snapshot().single().lifecycle)
            assertEquals(restoreAt, plantRepo.snapshot().single().updatedAt)

            val soilRepo = FakeSoilRecordRepository()
            soilRepo.insert(
                SoilRecord(
                    id = "sr1",
                    gardenId = "g1",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    areaId = null,
                    growingSpaceId = null,
                    name = "Bed soil",
                    notes = null,
                ),
            )
            ArchiveSoilRecord(soilRepo, archiveClock)("sr1")
            assertEquals(RecordStatus.ARCHIVED, soilRepo.snapshot().single().status)
            assertEquals(archiveAt, soilRepo.statusChangeCalls().single().at)
            RestoreSoilRecord(soilRepo, restoreClock)("sr1")
            assertEquals(RecordStatus.ACTIVE, soilRepo.snapshot().single().status)
            assertEquals(restoreAt, soilRepo.snapshot().single().updatedAt)
        }

    @Test
    fun planAndProblem_archiveAndRestore_preservesSemanticStatus() =
        runBlocking {
            val planRepo = FakePlanRepository()
            planRepo.insert(
                Plan(
                    id = "pl1",
                    gardenId = "g1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = null,
                    notes = null,
                ),
            )
            ArchivePlan(planRepo, archiveClock)("pl1")
            assertEquals(RecordStatus.ARCHIVED, planRepo.snapshot().single().recordStatus)
            assertEquals(PlanningStatus.PLANNED, planRepo.snapshot().single().status)
            RestorePlan(planRepo, restoreClock)("pl1")
            assertEquals(RecordStatus.ACTIVE, planRepo.snapshot().single().recordStatus)
            assertEquals(PlanningStatus.PLANNED, planRepo.snapshot().single().status)

            val problemRepo = FakeProblemRepository()
            problemRepo.insert(
                Problem(
                    id = "pr1",
                    gardenId = "g1",
                    name = "Aphids on tomatoes",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    severity = null,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = null,
                    priority = null,
                ),
            )
            ArchiveProblem(problemRepo, archiveClock)("pr1")
            assertEquals(RecordStatus.ARCHIVED, problemRepo.snapshot().single().recordStatus)
            assertEquals(ProblemStatus.ACTIVE, problemRepo.snapshot().single().status)
            RestoreProblem(problemRepo, restoreClock)("pr1")
            assertEquals(RecordStatus.ACTIVE, problemRepo.snapshot().single().recordStatus)
            assertEquals(ProblemStatus.ACTIVE, problemRepo.snapshot().single().status)
        }

    @Test
    fun activityHarvestAndObservation_archiveAndRestore_preservesEventTimestamps() =
        runBlocking {
            val activityRepo = FakeActivityRepository()
            activityRepo.insert(
                Activity(
                    id = "act1",
                    gardenId = "g1",
                    activityType = ActivityType.WATERING,
                    occurredAt = 1_500L,
                    createdAt = 1_000L,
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
                ),
            )
            ArchiveActivity(activityRepo, archiveClock)("act1")
            assertEquals(RecordStatus.ARCHIVED, activityRepo.snapshot().single().status)
            assertEquals(1_500L, activityRepo.snapshot().single().occurredAt)
            assertEquals(archiveAt, activityRepo.statusChangeCalls().single().at)
            RestoreActivity(activityRepo, restoreClock)("act1")
            assertEquals(RecordStatus.ACTIVE, activityRepo.snapshot().single().status)
            assertEquals(restoreAt, activityRepo.statusChangeCalls().last().at)

            val harvestRepo = FakeHarvestRepository()
            harvestRepo.insert(
                Harvest(
                    id = "har1",
                    activityId = "act1",
                    gardenId = "g1",
                    date = KnownDate(LocalDate.of(2026, 9, 15)),
                    quantity = 5.0,
                    unit = QuantityUnit.COUNT,
                    createdAt = 1_000L,
                    sizeCategory = null,
                    plantInstanceId = null,
                    growingSpaceId = null,
                    notes = null,
                ),
            )
            ArchiveHarvest(harvestRepo, archiveClock)("har1")
            assertEquals(setOf("har1"), harvestRepo.archivedIds())
            assertEquals(archiveAt, harvestRepo.archiveCalls().single().at)

            val obsRepo = FakeObservationRepository()
            obsRepo.insert(
                Observation(
                    id = "obs1",
                    activityId = "act1",
                    gardenId = "g1",
                    observedAt = 1_500L,
                    observationType = ObservationType.PLANT,
                    confidence = Confidence.MODERATE,
                    createdAt = 1_000L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = null,
                ),
            )
            ArchiveObservation(obsRepo, archiveClock)("obs1")
            assertEquals(setOf("obs1"), obsRepo.archivedIds())
            assertEquals(archiveAt, obsRepo.archiveCalls().single().at)
        }
}
