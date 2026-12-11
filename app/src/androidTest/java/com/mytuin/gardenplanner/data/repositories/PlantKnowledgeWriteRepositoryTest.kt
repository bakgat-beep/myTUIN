package com.mytuin.gardenplanner.data.repositories

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.database.GardenDatabaseFactory
import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.data.entities.ProblemEntity
import com.mytuin.gardenplanner.data.entities.SourceEntity
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemResponse
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented repository tests for [PlantKnowledgeWriteRepositoryImpl]
 * against a real Room database with foreign keys enforced.
 */
@RunWith(AndroidJUnit4::class)
class PlantKnowledgeWriteRepositoryTest {
    private lateinit var db: GardenDatabase
    private lateinit var readRepository: PlantRepository
    private lateinit var writeRepository: PlantKnowledgeWriteRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, GardenDatabase::class.java)
                .addCallback(GardenDatabaseFactory.foreignKeysCallback)
                .build()
        readRepository =
            PlantRepositoryImpl(
                plantDao = db.plantDao(),
                plantAliasDao = db.plantAliasDao(),
                cultivarDao = db.cultivarDao(),
                plantMultiValueDao = db.plantMultiValueDao(),
                plantNumericFactDao = db.plantNumericFactDao(),
                plantTemporalFactDao = db.plantTemporalFactDao(),
                plantNoteDao = db.plantNoteDao(),
                plantRelationshipDao = db.plantRelationshipDao(),
                plantProblemRelationshipDao = db.plantProblemRelationshipDao(),
                plantSourceDao = db.plantSourceDao(),
            )
        writeRepository =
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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun upsertPlant_inserts_and_updates_provenance_and_traits() =
        runBlocking {
            val initial =
                samplePlant(
                    id = PLANT_ID,
                    canonicalName = "Borage",
                    origin = DataOrigin.USER_IMPORTED,
                    packId = "herb_pack",
                    packVersion = "1.0.0",
                )
            writeRepository.upsertPlant(initial)

            val inserted = readRepository.getPlant(PLANT_ID)
            assertEquals("Borage", inserted?.canonicalName)
            assertEquals(DataOrigin.USER_IMPORTED, inserted?.dataOrigin)
            assertEquals("herb_pack", inserted?.packId)
            assertEquals("1.0.0", inserted?.packVersion)

            val updated =
                initial.copy(
                    canonicalName = "Common Borage",
                    lightRequirement = LightRequirement.PARTIAL_SHADE,
                    updatedAt = 2_000L,
                    packVersion = "1.1.0",
                )
            writeRepository.upsertPlant(updated)

            val reloaded = readRepository.getPlant(PLANT_ID)
            assertEquals("Common Borage", reloaded?.canonicalName)
            assertEquals(LightRequirement.PARTIAL_SHADE, reloaded?.lightRequirement)
            assertEquals("1.1.0", reloaded?.packVersion)
        }

    @Test
    fun replaceAliasesForPlant_replaces_existing_aliases_for_target_plant_only() =
        runBlocking {
            writeRepository.upsertPlant(samplePlant(id = PLANT_ID, canonicalName = "Borage"))
            writeRepository.upsertPlant(samplePlant(id = OTHER_PLANT_ID, canonicalName = "Basil"))

            writeRepository.replaceAliasesForPlant(
                plantId = PLANT_ID,
                aliases =
                    listOf(
                        PlantAlias("alias_1", PLANT_ID, "Starflower", PlantAliasType.COMMON_NAME, "en"),
                        PlantAlias("alias_2", PLANT_ID, "Komkommerkruid", PlantAliasType.REGIONAL_NAME, "nl"),
                    ),
            )
            writeRepository.replaceAliasesForPlant(
                plantId = OTHER_PLANT_ID,
                aliases =
                    listOf(
                        PlantAlias("alias_other", OTHER_PLANT_ID, "Sweet Basil", PlantAliasType.COMMON_NAME, "en"),
                    ),
            )

            writeRepository.replaceAliasesForPlant(
                plantId = PLANT_ID,
                aliases =
                    listOf(
                        PlantAlias("alias_3", PLANT_ID, "Bee Bread", PlantAliasType.COMMON_NAME, "en"),
                    ),
            )

            val allAliases = writeRepository.getAllAliases()
            val targetAliases = allAliases.filter { it.plantId == PLANT_ID }
            val otherAliases = allAliases.filter { it.plantId == OTHER_PLANT_ID }
            assertEquals(listOf("Bee Bread"), targetAliases.map { it.alias })
            assertEquals(listOf("Sweet Basil"), otherAliases.map { it.alias })
        }

    @Test
    fun upsertCultivar_and_override_round_trip_and_observe() =
        runBlocking {
            writeRepository.upsertPlant(samplePlant(id = PLANT_ID, canonicalName = "Tomato"))
            writeRepository.upsertPlant(samplePlant(id = OTHER_PLANT_ID, canonicalName = "Pepper"))

            val cultivar =
                Cultivar(
                    id = CULTIVAR_ID,
                    plantId = PLANT_ID,
                    name = "Sungold",
                    description = "Sweet cherry cultivar",
                    notes = "Cordon",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    dataOrigin = DataOrigin.USER_CREATED,
                    packId = "user_pack",
                )
            writeRepository.upsertCultivar(cultivar)

            val override =
                CultivarTraitOverride(
                    cultivarId = CULTIVAR_ID,
                    daysToMaturityMin = 55,
                    daysToMaturityMax = 65,
                    daysToMaturityTypical = 60,
                    spacingCm = 45.0,
                    matureHeightCm = 180.0,
                    matureWidthCm = 50.0,
                    frostSensitivity = FrostSensitivity.VERY_SENSITIVE,
                    lightRequirement = LightRequirement.FULL_SUN,
                    growthHabit = GrowthHabit.VINING,
                    containerSuitable = false,
                    diseaseResistanceNotes = "Good crack resistance",
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            writeRepository.upsertCultivarOverride(override)

            assertNull(writeRepository.getCultivarOverride("cultivar_does_not_exist"))
            assertEquals(override, writeRepository.getCultivarOverride(CULTIVAR_ID))
            assertEquals(listOf(override), writeRepository.getAllCultivarOverrides())
            assertEquals(override, writeRepository.observeCultivarOverride(CULTIVAR_ID).first())
            assertEquals(listOf(override), writeRepository.observeCultivarOverridesForPlant(PLANT_ID).first())
            assertTrue(writeRepository.observeCultivarOverridesForPlant(OTHER_PLANT_ID).first().isEmpty())

            val updatedOverride = override.copy(daysToMaturityTypical = 58, containerSuitable = true)
            writeRepository.upsertCultivarOverride(updatedOverride)
            assertEquals(58, writeRepository.getCultivarOverride(CULTIVAR_ID)?.daysToMaturityTypical)
            assertEquals(true, writeRepository.getCultivarOverride(CULTIVAR_ID)?.containerSuitable)
        }

    @Test
    fun replaceMultiValuesByKind_replaces_only_selected_kind_and_upsertMultiValue_adds() =
        runBlocking {
            writeRepository.upsertPlant(samplePlant(id = PLANT_ID, canonicalName = "Borage"))

            writeRepository.replaceMultiValuesByKind(
                plantId = PLANT_ID,
                kind = PlantMultiValueKind.PLANT_ROLE,
                values =
                    listOf(
                        PlantMultiValue.Role(PLANT_ID, PlantRole.POLLINATOR_SUPPORT, null),
                        PlantMultiValue.Role(PLANT_ID, PlantRole.COMPANION, "Draws bees"),
                    ),
            )
            writeRepository.upsertMultiValue(
                PlantMultiValue.WaterRequirementLevel(PLANT_ID, WaterRequirement.MODERATE, null),
            )

            writeRepository.replaceMultiValuesByKind(
                plantId = PLANT_ID,
                kind = PlantMultiValueKind.PLANT_ROLE,
                values = listOf(PlantMultiValue.Role(PLANT_ID, PlantRole.HERB, null)),
            )

            val allMultiValues = readRepository.observeAllMultiValuesForPlant(PLANT_ID).first()
            val roles = allMultiValues.filterIsInstance<PlantMultiValue.Role>()
            val water = allMultiValues.filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
            assertEquals(listOf(PlantRole.HERB), roles.map { it.role })
            assertEquals(listOf(WaterRequirement.MODERATE), water.map { it.requirement })
        }

    @Test
    fun upsert_and_delete_numeric_temporal_and_note_facts() =
        runBlocking {
            writeRepository.upsertPlant(samplePlant(id = PLANT_ID, canonicalName = "Borage"))

            val numericFact =
                PlantNumericFact(
                    plantId = PLANT_ID,
                    factKind = PlantNumericFactKind.SPACING,
                    minValue = 25.0,
                    maxValue = 35.0,
                    typicalValue = 30.0,
                    unit = QuantityUnit.CENTIMETRE,
                    notes = "Thin seedlings",
                )
            writeRepository.upsertNumericFact(numericFact)
            assertEquals(listOf(numericFact), readRepository.observeNumericFactsForPlant(PLANT_ID).first())
            writeRepository.deleteNumericFact(PLANT_ID, PlantNumericFactKind.SPACING)
            assertTrue(readRepository.observeNumericFactsForPlant(PLANT_ID).first().isEmpty())

            val temporalFact =
                PlantTemporalFact(
                    plantId = PLANT_ID,
                    factKind = PlantTemporalFactKind.SOWING_PERIOD,
                    startMonth = 3,
                    startDay = 15,
                    endMonth = 5,
                    endDay = 30,
                    season = Season.SPRING,
                    hemisphere = Hemisphere.NORTHERN,
                    geographicScope = null,
                    notes = "Direct sow",
                )
            writeRepository.upsertTemporalFact(temporalFact)
            assertEquals(listOf(temporalFact), readRepository.observeTemporalFactsForPlant(PLANT_ID).first())
            writeRepository.deleteTemporalFact(PLANT_ID, PlantTemporalFactKind.SOWING_PERIOD)
            assertTrue(readRepository.observeTemporalFactsForPlant(PLANT_ID).first().isEmpty())

            val note = PlantNote(PLANT_ID, PlantNoteKind.CULINARY_USES, "Flowers taste like cucumber.")
            writeRepository.upsertNote(note)
            assertEquals(listOf(note), writeRepository.getAllNotes())
            assertEquals(listOf(note), readRepository.observeNotesForPlant(PLANT_ID).first())
            writeRepository.deleteNote(PLANT_ID, PlantNoteKind.CULINARY_USES)
            assertTrue(writeRepository.getAllNotes().isEmpty())
        }

    @Test
    fun relationships_problemRelationships_and_sources_replace_and_upsert() =
        runBlocking {
            writeRepository.upsertPlant(samplePlant(id = PLANT_ID, canonicalName = "Tomato"))
            writeRepository.upsertPlant(samplePlant(id = OTHER_PLANT_ID, canonicalName = "Basil"))
            writeRepository.upsertCultivar(
                Cultivar(
                    id = CULTIVAR_ID,
                    plantId = PLANT_ID,
                    name = "Roma",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            )
            seedGardenProblemAndSource()

            writeRepository.replaceRelationshipsForPlant(
                plantId = PLANT_ID,
                relationships =
                    listOf(
                        PlantRelationship(
                            plantId = PLANT_ID,
                            relatedPlantId = OTHER_PLANT_ID,
                            relationshipType = PlantRelationshipType.COMPANION,
                            strength = "moderate",
                            reason = "Good bed pairing",
                            sourceId = SOURCE_ID,
                            confidence = Confidence.MODERATE,
                            notes = null,
                        ),
                    ),
            )
            assertEquals(1, readRepository.observeRelationshipsForPlant(PLANT_ID).first().size)

            writeRepository.replaceRelationshipsForPlant(plantId = PLANT_ID, relationships = emptyList())
            assertTrue(readRepository.observeRelationshipsForPlant(PLANT_ID).first().isEmpty())

            writeRepository.upsertRelationship(
                PlantRelationship(
                    plantId = PLANT_ID,
                    relatedPlantId = OTHER_PLANT_ID,
                    relationshipType = PlantRelationshipType.AVOID,
                    strength = "weak",
                    reason = "Test replacement",
                    sourceId = SOURCE_ID,
                    confidence = Confidence.LOW,
                    notes = null,
                ),
            )
            assertEquals(
                listOf(PlantRelationshipType.AVOID),
                readRepository.observeRelationshipsForPlant(PLANT_ID).first().map { it.relationshipType },
            )

            writeRepository.replaceProblemRelationshipsForPlant(
                plantId = PLANT_ID,
                relationships =
                    listOf(
                        PlantProblemRelationship(
                            plantId = PLANT_ID,
                            problemId = PROBLEM_ID,
                            relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                            cultivarId = CULTIVAR_ID,
                            responseCharacteristic = ProblemResponse.SUSCEPTIBLE,
                            growthStage = GrowthStage.FRUITING,
                            severity = ProblemSeverity.MODERATE,
                            reason = "Humid weather risk",
                            sourceId = SOURCE_ID,
                            confidence = Confidence.HIGH,
                            notes = null,
                        ),
                    ),
            )
            assertEquals(1, readRepository.observeProblemRelationshipsForPlant(PLANT_ID).first().size)

            val plantSource =
                PlantSource(
                    plantId = PLANT_ID,
                    sourceId = SOURCE_ID,
                    sourceRelationship = SourceRelationship.ADAPTED,
                    notes = "Imported pack notes",
                )
            writeRepository.replacePlantSourcesForPlant(PLANT_ID, listOf(plantSource))
            assertEquals(listOf(plantSource), writeRepository.getAllSources())
            assertEquals(listOf(plantSource), readRepository.observeSourcesForPlant(PLANT_ID).first())
        }

    private suspend fun seedGardenProblemAndSource() {
        db.gardenDao().insert(
            GardenEntity(
                id = GARDEN_ID,
                name = "Test Garden",
                created_at = 1_000L,
                updated_at = 1_000L,
                status = RecordStatus.ACTIVE,
                hemisphere = Hemisphere.NORTHERN,
            ),
        )
        db.problemDao().insert(
            ProblemEntity(
                id = PROBLEM_ID,
                garden_id = GARDEN_ID,
                name = "Early blight",
                problem_type = ProblemCategory.DISEASE,
                status = ProblemStatus.CONFIRMED,
                created_at = 1_000L,
                updated_at = 1_000L,
            ),
        )
        db.sourceDao().insert(
            SourceEntity(
                id = SOURCE_ID,
                source_type = SourceType.EXTENSION_SERVICE,
                status = SourceStatus.VERIFIED,
                created_at = 1_000L,
                title = "Extension Guide",
            ),
        )
    }

    private fun samplePlant(
        id: String,
        canonicalName: String,
        origin: DataOrigin = DataOrigin.USER_CREATED,
        packId: String? = null,
        packVersion: String? = null,
    ): Plant =
        Plant(
            id = id,
            canonicalName = canonicalName,
            scientificName = "Borago officinalis",
            genus = "Borago",
            species = "officinalis",
            family = "Boraginaceae",
            lifecycle = PlantLifecycle.ANNUAL,
            description = "Sample plant for write repository test.",
            status = RecordStatus.ACTIVE,
            createdAt = 1_000L,
            updatedAt = 1_000L,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = LightRequirement.FULL_SUN,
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
            containerSuitable = true,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = origin,
            packId = packId,
            packVersion = packVersion,
        )

    private companion object {
        const val PLANT_ID = "plant_write_test_1"
        const val OTHER_PLANT_ID = "plant_write_test_2"
        const val CULTIVAR_ID = "cultivar_write_test_1"
        const val GARDEN_ID = "garden_write_test_1"
        const val PROBLEM_ID = "problem_write_test_1"
        const val SOURCE_ID = "source_write_test_1"
    }
}
