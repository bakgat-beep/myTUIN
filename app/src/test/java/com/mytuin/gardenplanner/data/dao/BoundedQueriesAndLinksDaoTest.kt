package com.mytuin.gardenplanner.data.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.database.GardenDatabaseFactory
import com.mytuin.gardenplanner.data.entities.ActivityEntity
import com.mytuin.gardenplanner.data.entities.ExperimentEntity
import com.mytuin.gardenplanner.data.entities.ExperimentLinkEntity
import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.data.entities.HarvestEntity
import com.mytuin.gardenplanner.data.entities.MeasurementEntity
import com.mytuin.gardenplanner.data.entities.ObservationEntity
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class BoundedQueriesAndLinksDaoTest {
    private lateinit var db: GardenDatabase

    @Before
    fun setUp() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            db =
                Room
                    .inMemoryDatabaseBuilder(context, GardenDatabase::class.java)
                    .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                    .build()
            db.gardenDao().insert(sampleGarden("g1"))
            db.gardenDao().insert(sampleGarden("g2"))
        }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun activityDao_observeRecentActiveForGarden_boundsOrderAndUpdatesReactively() =
        runBlocking {
            repeat(12) { idx ->
                db.activityDao().insert(
                    ActivityEntity(
                        id = "act_${idx.toString().padStart(2, '0')}",
                        garden_id = "g1",
                        activity_type = ActivityType.WATERING,
                        occurred_at = (idx / 2) * 1_000L,
                        created_at = idx * 100L,
                        status = if (idx == 11) RecordStatus.ARCHIVED else RecordStatus.ACTIVE,
                    ),
                )
            }
            db.activityDao().insert(
                ActivityEntity(
                    id = "act_other_garden",
                    garden_id = "g2",
                    activity_type = ActivityType.WATERING,
                    occurred_at = 999_999L,
                    created_at = 999_999L,
                    status = RecordStatus.ACTIVE,
                ),
            )

            val top5 = db.activityDao().observeRecentActiveForGarden("g1", 5).first()
            assertEquals(listOf("act_10", "act_09", "act_08", "act_07", "act_06"), top5.map { it.id })

            db.activityDao().insert(
                ActivityEntity(
                    id = "act_newest",
                    garden_id = "g1",
                    activity_type = ActivityType.MAINTENANCE,
                    occurred_at = 50_000L,
                    created_at = 50_000L,
                    status = RecordStatus.ACTIVE,
                ),
            )
            val updatedTop5 = db.activityDao().observeRecentActiveForGarden("g1", 5).first()
            assertEquals(listOf("act_newest", "act_10", "act_09", "act_08", "act_07"), updatedTop5.map { it.id })
        }

    @Test
    fun observationDao_observeRecentActiveForGarden_boundsActiveRows() =
        runBlocking {
            repeat(8) { idx ->
                val actId = "act_obs_$idx"
                db.activityDao().insert(
                    ActivityEntity(
                        id = actId,
                        garden_id = "g1",
                        activity_type = ActivityType.OBSERVATION,
                        occurred_at = idx * 1_000L,
                        created_at = idx * 1_000L,
                        status = if (idx == 7) RecordStatus.ARCHIVED else RecordStatus.ACTIVE,
                    ),
                )
                db.observationDao().insert(
                    ObservationEntity(
                        id = "obs_$idx",
                        garden_id = "g1",
                        activity_id = actId,
                        observed_at = idx * 1_000L,
                        observation_type = ObservationType.WATER,
                        confidence = Confidence.MODERATE,
                        created_at = idx * 1_000L,
                    ),
                )
            }

            val top3 = db.observationDao().observeRecentActiveForGarden("g1", 3).first()
            assertEquals(listOf("obs_6", "obs_5", "obs_4"), top3.map { it.id })
        }

    @Test
    fun measurementDao_observeRecentForGarden_respectsLimitOneWithNewestDay() =
        runBlocking {
            db.measurementDao().insert(
                MeasurementEntity(
                    id = "m_old",
                    garden_id = "g1",
                    property = MeasurementProperty.PH,
                    value = 6.2,
                    unit = QuantityUnit.PH,
                    measured_at_epoch_day = 20_000,
                    confidence = Confidence.HIGH,
                    created_at = 1_000L,
                ),
            )
            db.measurementDao().insert(
                MeasurementEntity(
                    id = "m_new_a",
                    garden_id = "g1",
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measured_at_epoch_day = 20_010,
                    confidence = Confidence.HIGH,
                    created_at = 1_000L,
                ),
            )
            db.measurementDao().insert(
                MeasurementEntity(
                    id = "m_new_b",
                    garden_id = "g1",
                    property = MeasurementProperty.PH,
                    value = 6.8,
                    unit = QuantityUnit.PH,
                    measured_at_epoch_day = 20_010,
                    confidence = Confidence.HIGH,
                    created_at = 2_000L,
                ),
            )

            val latest = db.measurementDao().observeRecentForGarden("g1", 1).first()
            assertEquals(listOf("m_new_b"), latest.map { it.id })
        }

    @Test
    fun harvestDao_observeRecentActiveForGarden_ordersByCreatedAtIncludingBackdatedHarvests() =
        runBlocking {
            repeat(6) { idx ->
                val actId = "act_har_$idx"
                db.activityDao().insert(
                    ActivityEntity(
                        id = actId,
                        garden_id = "g1",
                        activity_type = ActivityType.HARVESTING,
                        occurred_at = idx * 1_000L,
                        created_at = idx * 1_000L,
                        status = RecordStatus.ACTIVE,
                    ),
                )
                db.harvestDao().insert(
                    HarvestEntity(
                        id = "har_$idx",
                        garden_id = "g1",
                        activity_id = actId,
                        date_epoch_day = if (idx == 5) 19_000 else 20_000 + idx,
                        quantity = 1.0 + idx,
                        unit = QuantityUnit.KILOGRAM,
                        created_at = (idx + 1) * 1_000L,
                    ),
                )
            }

            val top3 = db.harvestDao().observeRecentActiveForGarden("g1", 3).first()
            assertEquals(listOf("har_5", "har_4", "har_3"), top3.map { it.id })
        }

    @Test
    fun experimentLinkDao_observeForGarden_returnsLinksAcrossGardenExperimentsReactively() =
        runBlocking {
            db.experimentDao().insert(sampleExperiment("exp_g1_a", "g1"))
            db.experimentDao().insert(sampleExperiment("exp_g1_b", "g1"))
            db.experimentDao().insert(sampleExperiment("exp_g2_a", "g2"))

            db.experimentLinkDao().upsert(
                ExperimentLinkEntity("exp_g1_a", ExperimentLinkType.ACTIVITY, "act_1"),
            )
            db.experimentLinkDao().upsert(
                ExperimentLinkEntity("exp_g2_a", ExperimentLinkType.ACTIVITY, "act_other"),
            )

            val initial = db.experimentLinkDao().observeForGarden("g1").first()
            assertEquals(listOf("act_1"), initial.map { it.linked_id })

            db.experimentLinkDao().upsert(
                ExperimentLinkEntity("exp_g1_b", ExperimentLinkType.OBSERVATION, "obs_2"),
            )
            val afterInsert = db.experimentLinkDao().observeForGarden("g1").first()
            assertEquals(setOf("act_1", "obs_2"), afterInsert.map { it.linked_id }.toSet())
        }

    private fun sampleGarden(id: String): GardenEntity =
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

    private fun sampleExperiment(
        id: String,
        gardenId: String,
    ): ExperimentEntity =
        ExperimentEntity(
            id = id,
            garden_id = gardenId,
            name = "Exp $id",
            question = "Does mulch retain water?",
            status = ExperimentStatus.ACTIVE,
            created_at = 1_000L,
            updated_at = 1_000L,
        )
}
