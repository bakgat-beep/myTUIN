package com.mytuin.gardenplanner.data.repositories

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.database.GardenDatabaseFactory
import com.mytuin.gardenplanner.data.entities.ActivityEntity
import com.mytuin.gardenplanner.data.entities.AreaEntity
import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.data.entities.GrowingSpaceEntity
import com.mytuin.gardenplanner.data.entities.ObservationEntity
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ProblemRepositoryImplTest {
    private lateinit var db: GardenDatabase
    private lateinit var repo: ProblemRepositoryImpl

    @Before
    fun setUp() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            db =
                Room
                    .inMemoryDatabaseBuilder(context, GardenDatabase::class.java)
                    .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                    .build()
            db.gardenDao().insert(sampleGarden("g1"))
            db.gardenDao().insert(sampleGarden("g2"))
            db.areaDao().insert(
                AreaEntity(
                    id = "area_g2",
                    garden_id = "g2",
                    name = "Other Area",
                    area_type = AreaType.ZONE,
                    status = RecordStatus.ACTIVE,
                    created_at = 1_000L,
                    updated_at = 1_000L,
                ),
            )
            db.growingSpaceDao().insert(
                GrowingSpaceEntity(
                    id = "space_g2",
                    garden_id = "g2",
                    name = "Other Bed",
                    space_type = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    created_at = 1_000L,
                    updated_at = 1_000L,
                ),
            )
            db.activityDao().insert(
                ActivityEntity(
                    id = "act_g2",
                    garden_id = "g2",
                    activity_type = ActivityType.OBSERVATION,
                    occurred_at = 1_000L,
                    created_at = 1_000L,
                    status = RecordStatus.ACTIVE,
                ),
            )
            db.observationDao().insert(
                ObservationEntity(
                    id = "obs_g2",
                    garden_id = "g2",
                    activity_id = "act_g2",
                    observed_at = 1_000L,
                    observation_type = ObservationType.PEST,
                    confidence = Confidence.HIGH,
                    created_at = 1_000L,
                ),
            )
            repo =
                ProblemRepositoryImpl(
                    problemDao = db.problemDao(),
                    problemObservationDao = db.problemObservationDao(),
                    gardenDao = db.gardenDao(),
                    areaDao = db.areaDao(),
                    growingSpaceDao = db.growingSpaceDao(),
                    plantInstanceDao = db.plantInstanceDao(),
                    observationDao = db.observationDao(),
                )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun rejects_cross_garden_area_space_and_observation_links() {
        runBlocking {
            val crossAreaProblem = sampleProblem("p_bad_area", "g1", areaId = "area_g2")
            assertThrows(ValidationError::class.java) {
                runBlocking { repo.insert(crossAreaProblem) }
            }

            val crossSpaceProblem = sampleProblem("p_bad_space", "g1", spaceId = "space_g2")
            assertThrows(ValidationError::class.java) {
                runBlocking { repo.insert(crossSpaceProblem) }
            }

            val validProblem = sampleProblem("p_ok", "g1")
            repo.insert(validProblem)

            assertThrows(ValidationError::class.java) {
                runBlocking { repo.update(validProblem.copy(growingSpaceId = "space_g2")) }
            }
            assertThrows(ValidationError::class.java) {
                runBlocking {
                    repo.linkObservation("p_ok", "obs_g2", ProblemEvidenceDirection.SUPPORTS, null)
                }
            }
        }
    }

    @Test
    fun updateStatus_atomically_sets_and_clears_resolved_at_and_throws_when_missing() {
        runBlocking {
            repo.insert(sampleProblem("p_status", "g1"))

            repo.updateStatus("p_status", ProblemStatus.RESOLVED, updatedAt = 5_000L)
            val resolvedRow = db.problemDao().getById("p_status")!!
            assertEquals(ProblemStatus.RESOLVED, resolvedRow.status)
            assertEquals(5_000L, resolvedRow.resolved_at)

            repo.updateStatus("p_status", ProblemStatus.RESOLVED, updatedAt = 6_000L)
            assertEquals(5_000L, db.problemDao().getById("p_status")!!.resolved_at)

            repo.updateStatus("p_status", ProblemStatus.CONFIRMED, updatedAt = 7_000L)
            assertNull(db.problemDao().getById("p_status")!!.resolved_at)
            assertNotNull(db.problemDao().getById("p_status"))

            assertThrows(NotFoundError::class.java) {
                runBlocking { repo.updateStatus("p_missing", ProblemStatus.RESOLVED, updatedAt = 8_000L) }
            }
        }
    }

    private fun sampleGarden(id: String) =
        GardenEntity(
            id = id,
            name = "Garden $id",
            description = null,
            country_code = "ZA",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = "UTC",
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            created_at = 1_000L,
            updated_at = 1_000L,
        )

    private fun sampleProblem(
        id: String,
        gardenId: String,
        areaId: String? = null,
        spaceId: String? = null,
    ) = Problem(
        id = id,
        gardenId = gardenId,
        name = "Slugs",
        problemType = ProblemCategory.PEST,
        status = ProblemStatus.ACTIVE,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        severity = null,
        confidence = Confidence.MODERATE,
        recordStatus = RecordStatus.ACTIVE,
        description = null,
        areaId = areaId,
        growingSpaceId = spaceId,
        plantInstanceId = null,
        notes = null,
        priority = null,
    )
}
