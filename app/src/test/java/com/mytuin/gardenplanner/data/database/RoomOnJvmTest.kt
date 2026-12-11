package com.mytuin.gardenplanner.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.data.entities.ActivityEntity
import com.mytuin.gardenplanner.data.entities.CultivarEntity
import com.mytuin.gardenplanner.data.entities.CultivarOverrideEntity
import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.data.entities.HarvestEntity
import com.mytuin.gardenplanner.data.entities.PlantEntity
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric proof (A141, A142=a).
 *
 * Runs an in-memory Room database on the JVM, without an emulator or
 * device. This proves Robolectric is on the classpath and Room works
 * under it, which is the prerequisite for potentially moving
 * repository tests from androidTest to test in a future step.
 *
 * A142=a: JUnit 4 with RobolectricTestRunner, running under the
 * vintage engine. Robolectric's JUnit 5 integration is newer and this
 * test does not need it.
 *
 * @Config(sdk = 30): pins the emulated SDK level to one Robolectric
 * 4.14.1 supports unambiguously. Compile SDK is 36, which may exceed
 * the version's supported range. minSdk is 26; 30 is comfortably
 * within both bounds.
 *
 * This file uses JUnit 4 imports deliberately. It is the one
 * deliberate JUnit 4 file inside src/test after A139=a and A142=a.
 * All other src/test tests use JUnit 5.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class RoomOnJvmTest {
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
    fun insert_and_read_garden_on_jvm() =
        runBlocking {
            val entity = sampleGarden()
            db.gardenDao().insert(entity)

            val retrieved = db.gardenDao().getById(entity.id)

            assertEquals(entity, retrieved)
        }

    @Test
    fun get_by_id_returns_null_for_missing_on_jvm() =
        runBlocking {
            assertNull(db.gardenDao().getById("garden_does_not_exist"))
        }

    @Test
    fun upsert_and_observe_cultivar_override_for_plant_on_jvm() =
        runBlocking {
            val plant =
                PlantEntity(
                    id = "plant_jvm_test",
                    canonical_name = "Test Tomato",
                    scientific_name = null,
                    genus = null,
                    species = null,
                    family = "Solanaceae",
                    lifecycle = null,
                    description = null,
                    status = RecordStatus.ACTIVE,
                    created_at = 1_000L,
                    updated_at = 1_000L,
                    growth_rate = null,
                    support_requirement = null,
                    light_requirement = LightRequirement.FULL_SUN,
                    shade_tolerance = null,
                    temperature_class = null,
                    frost_sensitivity = FrostSensitivity.SENSITIVE,
                    heat_tolerance = null,
                    drought_tolerance = null,
                    salinity_tolerance = null,
                    waterlogging_tolerance = null,
                    maturity = null,
                    maintenance_demand = null,
                    pollination_requirement = null,
                    container_suitable = true,
                    fertility_requirement = null,
                    toxicity = null,
                    data_origin = DataOrigin.USER_CREATED,
                )
            val cultivar =
                CultivarEntity(
                    id = "cult_jvm_test",
                    plant_id = plant.id,
                    name = "Gold Cherry",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    created_at = 1_000L,
                    updated_at = 1_000L,
                    data_origin = DataOrigin.USER_CREATED,
                )
            val overrideEntity =
                CultivarOverrideEntity(
                    cultivar_id = cultivar.id,
                    days_to_maturity_typical = 62,
                    spacing_cm = 40.0,
                    container_suitable = true,
                    disease_resistance_notes = "Early blight tolerant",
                    data_origin = DataOrigin.USER_CREATED,
                )

            db.plantDao().upsert(plant)
            db.cultivarDao().upsert(cultivar)
            db.cultivarOverrideDao().upsert(overrideEntity)

            val byId = db.cultivarOverrideDao().getByCultivarId(cultivar.id)
            assertEquals(62, byId?.days_to_maturity_typical)
            assertEquals(40.0, byId?.spacing_cm)

            val listForPlant = db.cultivarOverrideDao().observeForPlant(plant.id).first()
            assertEquals(listOf(overrideEntity), listForPlant)
        }

    @Test
    fun insert_and_read_activity_intervention_type_and_harvest_preservation_method_on_jvm() =
        runBlocking {
            val garden = sampleGarden()
            db.gardenDao().insert(garden)

            val activity =
                ActivityEntity(
                    id = "activity_v31_test",
                    garden_id = garden.id,
                    activity_type = ActivityType.INTERVENTION,
                    occurred_at = 2_000L,
                    created_at = 2_000L,
                    intervention_type = InterventionType.SHADE_OR_FROST_COVER,
                    status = RecordStatus.ACTIVE,
                )
            db.activityDao().insert(activity)
            val retrievedActivity = db.activityDao().getById(activity.id)
            assertEquals(InterventionType.SHADE_OR_FROST_COVER, retrievedActivity?.intervention_type)

            val harvest =
                HarvestEntity(
                    id = "harvest_v31_test",
                    garden_id = garden.id,
                    activity_id = activity.id,
                    date_epoch_day = 20_600,
                    quantity = 3.5,
                    unit = QuantityUnit.KILOGRAM,
                    created_at = 2_000L,
                    size_category = HarvestSizeCategory.LARGE,
                    preservation_method = PreservationMethod.PICKLING,
                )
            db.harvestDao().insert(harvest)
            val retrievedHarvest = db.harvestDao().getById(harvest.id)
            assertEquals(PreservationMethod.PICKLING, retrievedHarvest?.preservation_method)
            assertEquals(HarvestSizeCategory.LARGE, retrievedHarvest?.size_category)
        }

    private fun sampleGarden(): GardenEntity =
        GardenEntity(
            id = "garden_robolectric_0001",
            name = "Robolectric Garden",
            description = null,
            country_code = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.UNKNOWN,
            status = RecordStatus.DRAFT,
            created_at = 1_700_000_000_000L,
            updated_at = 1_700_000_000_000L,
        )
}
