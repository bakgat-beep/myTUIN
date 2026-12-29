package com.mytuin.gardenplanner.domain.plant

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.DeleteCultivar
import com.mytuin.gardenplanner.domain.usecases.plant.DeletePlant
import com.mytuin.gardenplanner.domain.usecases.plant.NumericRangeDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantProblemLinkDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantRelationshipDraft
import com.mytuin.gardenplanner.domain.usecases.plant.PlantSourceDraft
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomPlant
import com.mytuin.gardenplanner.domain.usecases.plant.TemporalWindowDraft
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RootBehaviour
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SaveCustomPlantAndCultivarTest {
    private val txRunner =
        object : TransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }

    @Test
    fun `creating and updating custom plant saves aliases facts notes and provenance`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    problemRepo,
                    sourceRepo,
                    FakeIdGenerator(),
                    FakeClock(10_000L),
                    txRunner,
                )

            val saved =
                savePlant(
                    PlantDraft(
                        canonicalName = "French Tarragon",
                        scientificName = "Artemisia dracunculus",
                        family = "Asteraceae",
                        lifecycle = PlantLifecycle.PERENNIAL,
                        aliases = listOf("Estragon", "Estragon"),
                        lightRequirement = LightRequirement.FULL_SUN,
                        frostSensitivity = FrostSensitivity.MODERATELY_SENSITIVE,
                        containerSuitable = true,
                        growthHabits = listOf(GrowthHabit.BUSHY),
                        propagationMethods = listOf(PropagationMethod.DIVISION, PropagationMethod.CUTTING),
                        preservationMethods = listOf(PreservationMethod.DRYING, PreservationMethod.FREEZING),
                        toxicity = Toxicity.MILDLY_TOXIC,
                        spacingCm = NumericRangeDraft(minValue = 30.0, maxValue = 45.0, typicalValue = 35.0),
                        preferredPh = NumericRangeDraft(minValue = 6.0, maxValue = 7.5),
                        temperatureRangeC = NumericRangeDraft(minValue = -5.0, maxValue = 30.0),
                        sowingWindow = TemporalWindowDraft(startMonth = 3, endMonth = 5),
                        notes = mapOf(PlantNoteKind.OTHER_MAINTENANCE to "Divide clumps every 3 years"),
                        relationships =
                            listOf(
                                PlantRelationshipDraft(
                                    relatedPlantId = "plant_tomato",
                                    relationshipType = PlantRelationshipType.COMPANION,
                                    reason = "Draws hoverflies",
                                ),
                            ),
                        problemLinks =
                            listOf(
                                PlantProblemLinkDraft(
                                    title = "Root Rot",
                                    category = ProblemCategory.DISEASE,
                                    relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                    severity = ProblemSeverity.MODERATE,
                                    preventionNotes = "Keep gritty drainage",
                                ),
                            ),
                        sourceAttributions =
                            listOf(
                                PlantSourceDraft(
                                    title = "Herb Society Handbook",
                                    authorOrOrganisation = "RHS",
                                    sourceType = SourceType.INSTITUTION,
                                    sourceRelationship = SourceRelationship.ADAPTED,
                                ),
                            ),
                        activeGardenId = "g_main",
                    ),
                ).getOrThrow()

            assertEquals(DataOrigin.USER_CREATED, saved.dataOrigin)
            assertEquals("French Tarragon", saved.canonicalName)
            assertEquals(listOf("Estragon"), plantRepo.observeAliasesForPlant(saved.id).first().map { it.alias })
            val numFacts = plantRepo.observeNumericFactsForPlant(saved.id).first()
            assertEquals(35.0, numFacts.single { it.factKind == PlantNumericFactKind.SPACING }.typicalValue)
            assertEquals(6.0, numFacts.single { it.factKind == PlantNumericFactKind.PREFERRED_PH }.minValue)
            assertEquals(-5.0, numFacts.single { it.factKind == PlantNumericFactKind.MINIMUM_TEMPERATURE }.minValue)
            assertEquals(30.0, numFacts.single { it.factKind == PlantNumericFactKind.MAXIMUM_TEMPERATURE }.maxValue)
            assertEquals(1, plantRepo.observeNotesForPlant(saved.id).first().size)
            assertEquals(1, plantRepo.observeRelationshipsForPlant(saved.id).first().size)
            assertEquals(1, plantRepo.observeProblemRelationshipsForPlant(saved.id).first().size)
            assertEquals(1, plantRepo.observeSourcesForPlant(saved.id).first().size)
            val savedMulti = plantRepo.observeAllMultiValuesForPlant(saved.id).first()
            assertEquals(
                setOf(PropagationMethod.DIVISION, PropagationMethod.CUTTING),
                savedMulti.filterIsInstance<PlantMultiValue.Propagation>().map { it.method }.toSet(),
            )
            assertEquals(
                setOf(PreservationMethod.DRYING, PreservationMethod.FREEZING),
                savedMulti.filterIsInstance<PlantMultiValue.Preservation>().map { it.method }.toSet(),
            )

            val updated =
                savePlant(
                    PlantDraft(
                        plantId = saved.id,
                        canonicalName = "French Tarragon Revised",
                        spacingCm = null,
                        sowingWindow = null,
                        notes = mapOf(PlantNoteKind.OTHER_MAINTENANCE to ""),
                    ),
                ).getOrThrow()
            assertEquals(saved.id, updated.id)
            assertEquals("French Tarragon Revised", updated.canonicalName)
            assertTrue(plantRepo.observeNotesForPlant(saved.id).first().isEmpty())
            assertTrue(plantRepo.observeNumericFactsForPlant(saved.id).first().isEmpty())
            assertTrue(plantRepo.observeTemporalFactsForPlant(saved.id).first().isEmpty())
            assertTrue(plantRepo.observeRelationshipsForPlant(saved.id).first().isEmpty())
            assertTrue(plantRepo.observeAllMultiValuesForPlant(saved.id).first().isEmpty())
        }

    @Test
    fun `editing built-in plant clones in clone mode and preserves canonical entity in personal overlay mode`() =
        runTest {
            val builtInPlant =
                Plant(
                    id = "plant_tomato",
                    canonicalName = "Tomato",
                    scientificName = "Solanum lycopersicum",
                    genus = "Solanum",
                    species = "lycopersicum",
                    family = "Solanaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.SENSITIVE,
                    heatTolerance = null,
                    droughtTolerance = null,
                    salinityTolerance = null,
                    waterloggingTolerance = null,
                    maturity = null,
                    maintenanceDemand = null,
                    pollinationRequirement = null,
                    containerSuitable = false,
                    fertilityRequirement = null,
                    toxicity = null,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val builtInCultivar =
                Cultivar(
                    id = "cult_roma",
                    plantId = "plant_tomato",
                    name = "Roma",
                    description = "Paste tomato",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(builtInPlant), initialCultivars = listOf(builtInCultivar))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val idGen = FakeIdGenerator()
            val clock = FakeClock(20_000L)
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    idGen,
                    clock,
                    txRunner,
                )
            val saveCultivar = SaveCustomCultivar(plantRepo, writeRepo, idGen, clock, txRunner)

            val overlaidPlant =
                savePlant(
                    PlantDraft(
                        plantId = "plant_tomato",
                        builtInSaveMode = BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY,
                        canonicalName = "Should Not Overwrite BuiltIn Name",
                        preferredPh = NumericRangeDraft(minValue = 6.2, maxValue = 6.8),
                        notes = mapOf(PlantNoteKind.OTHER_MAINTENANCE to "Personal stake tip"),
                        relationships =
                            listOf(
                                PlantRelationshipDraft("plant_basil", PlantRelationshipType.COMPANION, "Boosts vigour"),
                            ),
                    ),
                ).getOrThrow()

            assertEquals("plant_tomato", overlaidPlant.id)
            assertEquals("Tomato", plantRepo.getPlant("plant_tomato")?.canonicalName)
            assertEquals(1, plantRepo.observeNotesForPlant("plant_tomato").first().size)
            assertEquals(1, plantRepo.observeRelationshipsForPlant("plant_tomato").first().size)
            assertEquals(
                6.2,
                plantRepo
                    .observeNumericFactsForPlant("plant_tomato")
                    .first()
                    .single()
                    .minValue,
            )

            val clonedPlant =
                savePlant(
                    PlantDraft(
                        plantId = "plant_tomato",
                        builtInSaveMode = BuiltInSaveMode.CLONE_AS_CUSTOM,
                        canonicalName = "My Patio Tomato",
                        containerSuitable = true,
                    ),
                ).getOrThrow()

            assertNotEquals("plant_tomato", clonedPlant.id)
            assertEquals(DataOrigin.USER_CREATED, clonedPlant.dataOrigin)
            assertEquals("Tomato", plantRepo.getPlant("plant_tomato")?.canonicalName)
            assertEquals(false, plantRepo.getPlant("plant_tomato")?.containerSuitable)

            val editedCultivar =
                saveCultivar(
                    CultivarDraft(
                        cultivarId = "cult_roma",
                        plantId = "plant_tomato",
                        name = "Roma Compact",
                        containerSuitable = true,
                        daysToMaturityTypical = 70,
                    ),
                ).getOrThrow()

            assertEquals("cult_roma", editedCultivar.id)
            assertEquals("plant_tomato", editedCultivar.plantId)
            assertEquals(DataOrigin.BUILT_IN, editedCultivar.dataOrigin)
            assertEquals(70, writeRepo.getCultivarOverride("cult_roma")?.daysToMaturityTypical)
            assertEquals("Roma Compact", plantRepo.getCultivar("cult_roma")?.name)
        }

    @Test
    fun `editing built-in plant in place preserves untouched taxonomy and metadata`() =
        runTest {
            val builtInPlant =
                Plant(
                    id = "plant_tomato",
                    canonicalName = "Tomato",
                    scientificName = "Solanum lycopersicum",
                    genus = "Solanum",
                    species = "lycopersicum",
                    family = "Solanaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = "Classic summer crop",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 0L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.SENSITIVE,
                    heatTolerance = null,
                    droughtTolerance = null,
                    salinityTolerance = null,
                    waterloggingTolerance = null,
                    maturity = MaturityClassification.MID_SEASON,
                    maintenanceDemand = MaintenanceDemand.MODERATE,
                    pollinationRequirement = PollinationRequirement.SELF_FERTILE,
                    containerSuitable = false,
                    fertilityRequirement = null,
                    toxicity = null,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(builtInPlant))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val clock = FakeClock(30_000L)
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    FakeIdGenerator(),
                    clock,
                    txRunner,
                )

            val saved =
                savePlant(
                    PlantDraft(
                        plantId = "plant_tomato",
                        canonicalName = "Heirloom Tomato",
                        family = "Solanaceae",
                        lifecycle = PlantLifecycle.ANNUAL,
                        containerSuitable = true,
                    ),
                ).getOrThrow()

            assertEquals("plant_tomato", saved.id)
            assertEquals(DataOrigin.BUILT_IN, saved.dataOrigin)
            assertEquals("Heirloom Tomato", saved.canonicalName)
            assertEquals(true, saved.containerSuitable)
            assertEquals(30_000L, saved.updatedAt)
            assertEquals("Solanum", saved.genus)
            assertEquals("lycopersicum", saved.species)
            assertEquals(MaturityClassification.MID_SEASON, saved.maturity)
            assertEquals(MaintenanceDemand.MODERATE, saved.maintenanceDemand)
            assertEquals(PollinationRequirement.SELF_FERTILE, saved.pollinationRequirement)
        }

    @Test
    fun `delete plant and cultivar soft-delete custom and built-in records idempotently`() =
        runTest {
            val builtInPlant =
                Plant(
                    id = "plant_tomato",
                    canonicalName = "Tomato",
                    scientificName = "Solanum lycopersicum",
                    genus = "Solanum",
                    species = "lycopersicum",
                    family = "Solanaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 0L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.SENSITIVE,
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
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val customPlant = builtInPlant.copy(id = "plant_custom", canonicalName = "Borage", dataOrigin = DataOrigin.USER_CREATED)
            val builtInCultivar =
                Cultivar(
                    id = "cult_roma",
                    plantId = "plant_tomato",
                    name = "Roma",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 0L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val customCultivar =
                Cultivar(
                    id = "cult_custom",
                    plantId = "plant_custom",
                    name = "White Borage",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 0L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(builtInPlant, customPlant),
                    initialCultivars = listOf(builtInCultivar, customCultivar),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val clock = FakeClock(40_000L)
            val deletePlant = DeletePlant(plantRepo, writeRepo, clock)
            val deleteCultivar = DeleteCultivar(plantRepo, writeRepo, clock)

            assertTrue(deleteCultivar("cult_roma").isSuccess)
            assertTrue(deleteCultivar("cult_roma").isSuccess)
            assertTrue(deleteCultivar("cult_custom").isSuccess)
            val archivedRoma = plantRepo.getCultivar("cult_roma")!!
            assertEquals(RecordStatus.ARCHIVED, archivedRoma.status)
            assertEquals(40_000L, archivedRoma.updatedAt)
            assertFalse(archivedRoma.isCatalogVisible())
            assertEquals("Roma", archivedRoma.name)
            assertFalse(plantRepo.getCultivar("cult_custom")!!.isCatalogVisible())

            assertTrue(deletePlant("plant_tomato").isSuccess)
            assertTrue(deletePlant("plant_tomato").isSuccess)
            assertTrue(deletePlant("plant_custom").isSuccess)
            val archivedTomato = plantRepo.getPlant("plant_tomato")!!
            assertEquals(RecordStatus.ARCHIVED, archivedTomato.status)
            assertEquals(40_000L, archivedTomato.updatedAt)
            assertFalse(archivedTomato.isCatalogVisible())
            assertEquals("Tomato", archivedTomato.canonicalName)
            assertFalse(plantRepo.getPlant("plant_custom")!!.isCatalogVisible())
            assertTrue(deletePlant("missing_plant").isFailure)
            assertTrue(deleteCultivar("missing_cultivar").isFailure)
        }

    @Test
    fun `rejects invalid range bounds and resolves cultivar overrides vs parent facts`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    FakeIdGenerator(),
                    FakeClock(1_000L),
                    txRunner,
                )

            val invalid =
                savePlant(
                    PlantDraft(
                        canonicalName = "Broken Bean",
                        spacingCm = NumericRangeDraft(minValue = 50.0, maxValue = 20.0),
                    ),
                )
            assertTrue(invalid.isFailure)
            assertTrue(invalid.exceptionOrNull() is ValidationError)

            val invalidPh =
                savePlant(
                    PlantDraft(
                        canonicalName = "Extreme Acid Plant",
                        preferredPh = NumericRangeDraft(minValue = 15.0),
                    ),
                )
            assertTrue(invalidPh.isFailure)
            assertTrue(invalidPh.exceptionOrNull() is ValidationError)

            val parentPlant =
                Plant(
                    id = "p1",
                    canonicalName = "Pepper",
                    scientificName = null,
                    genus = null,
                    species = null,
                    family = "Solanaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.SENSITIVE,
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
                )
            val cultivar = Cultivar("c1", "p1", "Shishito", null, null, RecordStatus.ACTIVE, 1L, 1L, DataOrigin.USER_CREATED)
            val resolved =
                CultivarTraitResolver.resolve(
                    cultivar = cultivar,
                    parentPlant = parentPlant,
                    override = CultivarTraitOverride("c1", daysToMaturityMin = 60, daysToMaturityTypical = 65),
                    numericFacts =
                        listOf(
                            PlantNumericFact("p1", PlantNumericFactKind.SPACING, 30.0, 40.0, 35.0, QuantityUnit.CENTIMETRE, null),
                        ),
                    multiValues = listOf(PlantMultiValue.Habit("p1", GrowthHabit.BUSHY, notes = null)),
                )
            assertTrue(resolved.daysToMaturity.isOverridden)
            assertEquals(65, resolved.daysToMaturity.value?.typical)
            assertFalse(resolved.spacingCm.isOverridden)
            assertEquals(35.0, resolved.spacingCm.value)
            assertFalse(resolved.growthHabit.isOverridden)
            assertEquals(GrowthHabit.BUSHY, resolved.growthHabit.value)
        }

    @Test
    fun `CultivarTraitResolver falls back to parent maturity when override maturity fields are null`() {
        val parentPlant =
            Plant(
                id = "p1",
                canonicalName = "Pepper",
                scientificName = "Capsicum annuum",
                genus = null,
                species = null,
                family = "Solanaceae",
                lifecycle = PlantLifecycle.ANNUAL,
                description = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
                growthRate = null,
                supportRequirement = null,
                lightRequirement = LightRequirement.FULL_SUN,
                shadeTolerance = null,
                temperatureClass = null,
                frostSensitivity = FrostSensitivity.SENSITIVE,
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
            )
        val cultivar = Cultivar("c1", "p1", "Shishito", null, null, RecordStatus.ACTIVE, 1L, 1L, DataOrigin.USER_CREATED)
        val resolved =
            CultivarTraitResolver.resolve(
                cultivar = cultivar,
                parentPlant = parentPlant,
                override = CultivarTraitOverride("c1", spacingCm = 45.0),
                numericFacts =
                    listOf(
                        PlantNumericFact("p1", PlantNumericFactKind.DAYS_TO_MATURITY, 70.0, 90.0, 80.0, QuantityUnit.DAY, null),
                    ),
                multiValues = emptyList(),
            )
        assertFalse(resolved.daysToMaturity.isOverridden)
        assertEquals(70, resolved.daysToMaturity.value?.min)
        assertEquals(80, resolved.daysToMaturity.value?.typical)
        assertEquals(90, resolved.daysToMaturity.value?.max)
        assertTrue(resolved.spacingCm.isOverridden)
        assertEquals(45.0, resolved.spacingCm.value)
    }

    @Test
    fun `editing plant preserves metadata notes unedited facts and archives catalog problem records`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    problemRepo,
                    FakeSourceRepository(),
                    FakeIdGenerator(),
                    FakeClock(50_000L),
                    txRunner,
                )

            val saved =
                savePlant(
                    PlantDraft(
                        canonicalName = "Cape Gooseberry",
                        waterRequirement = WaterRequirement.MODERATE,
                        rotationGroupId = "rot_solanaceae",
                        spacingCm =
                            NumericRangeDraft(
                                minValue = 40.0,
                                maxValue = 60.0,
                                typicalValue = 50.0,
                                notes = "Space widely for airflow",
                            ),
                        sowingWindow =
                            TemporalWindowDraft(
                                startMonth = 8,
                                endMonth = 10,
                                startDay = 15,
                                endDay = 25,
                                season = Season.SPRING,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = GeographicScope.COUNTRY,
                                notes = "Sow in warm seedbed",
                            ),
                        notes = mapOf(PlantNoteKind.FEEDING to "Light compost feed"),
                        problemLinks =
                            listOf(
                                PlantProblemLinkDraft(
                                    title = "Red Spider Mite",
                                    category = ProblemCategory.PEST,
                                    relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                    severity = ProblemSeverity.MODERATE,
                                    preventionNotes = "Mist foliage in dry spells",
                                ),
                            ),
                        activeGardenId = "g_main",
                        preservedMultiValueNotes =
                            mapOf(
                                (PlantMultiValueKind.WATER_REQUIREMENT to WaterRequirement.MODERATE.id) to
                                    "Consistent moisture",
                            ),
                        preservedMultiValues =
                            listOf(
                                PlantMultiValue.Root("temp", RootBehaviour.SHALLOW, notes = "Shallow feeders"),
                                PlantMultiValue.PreferredSoil("temp", SoilTexture.LOAM, notes = null),
                            ),
                        preservedNumericFacts =
                            listOf(
                                PlantNumericFact(
                                    "temp",
                                    PlantNumericFactKind.ROOT_DEPTH,
                                    20.0,
                                    35.0,
                                    28.0,
                                    QuantityUnit.CENTIMETRE,
                                    "Raised beds ok",
                                ),
                            ),
                        preservedTemporalFacts =
                            listOf(
                                PlantTemporalFact(
                                    plantId = "temp",
                                    factKind = PlantTemporalFactKind.FLOWERING_PERIOD,
                                    startMonth = 11,
                                    startDay = 1,
                                    endMonth = 2,
                                    endDay = 28,
                                    season = Season.SUMMER,
                                    hemisphere = Hemisphere.SOUTHERN,
                                    geographicScope = GeographicScope.COUNTRY,
                                    notes = "Warm bloom",
                                ),
                            ),
                    ),
                ).getOrThrow()

            val catalogProblem = problemRepo.snapshot().single()
            assertEquals(RecordStatus.ARCHIVED, catalogProblem.recordStatus)
            val savedSpacing =
                plantRepo
                    .observeNumericFactsForPlant(saved.id)
                    .first()
                    .single { it.factKind == PlantNumericFactKind.SPACING }
            assertEquals(50.0, savedSpacing.typicalValue)
            assertEquals("Space widely for airflow", savedSpacing.notes)
            val savedSowing =
                plantRepo
                    .observeTemporalFactsForPlant(saved.id)
                    .first()
                    .single { it.factKind == PlantTemporalFactKind.SOWING_PERIOD }
            assertEquals(15, savedSowing.startDay)
            assertEquals(25, savedSowing.endDay)
            assertEquals(Season.SPRING, savedSowing.season)
            assertEquals(Hemisphere.SOUTHERN, savedSowing.hemisphere)
            assertEquals(GeographicScope.COUNTRY, savedSowing.geographicScope)
            assertEquals("Sow in warm seedbed", savedSowing.notes)
            val savedMulti = plantRepo.observeAllMultiValuesForPlant(saved.id).first()
            assertTrue(
                savedMulti.any {
                    it is PlantMultiValue.Root &&
                        it.behaviour == RootBehaviour.SHALLOW &&
                        it.notes == "Shallow feeders"
                },
            )
            assertTrue(savedMulti.any { it is PlantMultiValue.PreferredSoil && it.texture == SoilTexture.LOAM })
            assertTrue(
                savedMulti.any {
                    it is PlantMultiValue.WaterRequirementLevel && it.notes == "Consistent moisture"
                },
            )
            val savedRootDepth =
                plantRepo
                    .observeNumericFactsForPlant(saved.id)
                    .first()
                    .single { it.factKind == PlantNumericFactKind.ROOT_DEPTH }
            assertEquals(28.0, savedRootDepth.typicalValue)
            val savedFlowering =
                plantRepo
                    .observeTemporalFactsForPlant(saved.id)
                    .first()
                    .single { it.factKind == PlantTemporalFactKind.FLOWERING_PERIOD }
            assertEquals(11, savedFlowering.startMonth)
            assertEquals(
                "Light compost feed",
                plantRepo
                    .observeNotesForPlant(saved.id)
                    .first()
                    .single()
                    .text,
            )
        }

    @Test
    fun `rejects updating archived plant and clones active cultivars with overrides on clone_as_custom`() =
        runTest {
            val archivedPlant =
                Plant(
                    id = "plant_archived",
                    canonicalName = "Old Parsley",
                    scientificName = null,
                    genus = null,
                    species = null,
                    family = null,
                    lifecycle = PlantLifecycle.BIENNIAL,
                    description = null,
                    status = RecordStatus.ARCHIVED,
                    createdAt = 1L,
                    updatedAt = 2L,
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
                )
            val builtIn =
                archivedPlant.copy(
                    id = "plant_pepper",
                    canonicalName = "Pepper",
                    status = RecordStatus.ACTIVE,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val activeCultivar =
                Cultivar(
                    id = "cult_active",
                    plantId = "plant_pepper",
                    name = "Bell",
                    description = "Sweet block pepper",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val archivedCultivar =
                Cultivar(
                    id = "cult_archived",
                    plantId = "plant_pepper",
                    name = "Retired",
                    description = null,
                    notes = null,
                    status = RecordStatus.ARCHIVED,
                    createdAt = 1L,
                    updatedAt = 2L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(archivedPlant, builtIn),
                    initialCultivars = listOf(activeCultivar, archivedCultivar),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride(cultivarId = "cult_active", spacingCm = 35.0, containerSuitable = true),
                            CultivarTraitOverride(cultivarId = "cult_archived", spacingCm = 50.0),
                        ),
                )
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    FakeIdGenerator(),
                    FakeClock(10_000L),
                    txRunner,
                )

            val archivedAttempt =
                savePlant(
                    PlantDraft(
                        plantId = "plant_archived",
                        canonicalName = "Updated Parsley",
                    ),
                )
            assertTrue(archivedAttempt.isFailure)
            assertTrue(archivedAttempt.exceptionOrNull() is ValidationError)

            val cloned =
                savePlant(
                    PlantDraft(
                        plantId = "plant_pepper",
                        builtInSaveMode = BuiltInSaveMode.CLONE_AS_CUSTOM,
                        canonicalName = "Patio Pepper Clone",
                    ),
                ).getOrThrow()

            val clonedCultivars = plantRepo.observeCultivarsForPlant(cloned.id).first()
            assertEquals(1, clonedCultivars.size)
            val clonedCv = clonedCultivars.single()
            assertEquals("Bell", clonedCv.name)
            assertNotEquals("cult_active", clonedCv.id)
            assertEquals(35.0, writeRepo.getCultivarOverride(clonedCv.id)?.spacingCm)
            assertEquals(true, writeRepo.getCultivarOverride(clonedCv.id)?.containerSuitable)
        }

    @Test
    fun `persists cultivar iconKey and plant tolerances and fertility requirement`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val idGen = FakeIdGenerator()
            val clock = FakeClock(15_000L)
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    idGen,
                    clock,
                    txRunner,
                )
            val saveCultivar = SaveCustomCultivar(plantRepo, writeRepo, idGen, clock, txRunner)

            val savedPlant =
                savePlant(
                    PlantDraft(
                        canonicalName = "Sea Kale",
                        genus = "Crambe",
                        species = "maritima",
                        shadeTolerance = ShadeTolerance.MODERATE,
                        heatTolerance = HeatTolerance.SENSITIVE,
                        droughtTolerance = DroughtTolerance.HIGH,
                        salinityTolerance = SalinityTolerance.TOLERANT,
                        waterloggingTolerance = WaterloggingTolerance.LOW,
                        fertilityRequirement = FertilityRequirement.MODERATE,
                    ),
                ).getOrThrow()

            assertEquals("Crambe", savedPlant.genus)
            assertEquals("maritima", savedPlant.species)
            assertEquals(ShadeTolerance.MODERATE, savedPlant.shadeTolerance)
            assertEquals(HeatTolerance.SENSITIVE, savedPlant.heatTolerance)
            assertEquals(DroughtTolerance.HIGH, savedPlant.droughtTolerance)
            assertEquals(SalinityTolerance.TOLERANT, savedPlant.salinityTolerance)
            assertEquals(WaterloggingTolerance.LOW, savedPlant.waterloggingTolerance)
            assertEquals(FertilityRequirement.MODERATE, savedPlant.fertilityRequirement)

            val createdCultivar =
                saveCultivar(
                    CultivarDraft(
                        plantId = savedPlant.id,
                        name = "Lilywhite",
                        iconKey = "  KALE  ",
                        daysToMaturityTypical = 90,
                        matureWidthCm = 60.0,
                        containerSuitable = false,
                    ),
                ).getOrThrow()

            assertEquals("KALE", createdCultivar.iconKey)
            assertEquals("KALE", plantRepo.getCultivar(createdCultivar.id)?.iconKey)
            assertEquals(90, writeRepo.getCultivarOverride(createdCultivar.id)?.daysToMaturityTypical)
            assertEquals(60.0, writeRepo.getCultivarOverride(createdCultivar.id)?.matureWidthCm)
            assertEquals(false, writeRepo.getCultivarOverride(createdCultivar.id)?.containerSuitable)

            val clearedCultivar =
                saveCultivar(
                    CultivarDraft(
                        cultivarId = createdCultivar.id,
                        plantId = savedPlant.id,
                        name = "Lilywhite",
                        iconKey = "   ",
                    ),
                ).getOrThrow()
            assertEquals(null, clearedCultivar.iconKey)
        }

    @Test
    fun `creating cultivar restores archived match and rejects active duplicate`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val idGen = FakeIdGenerator()
            val clock = FakeClock(25_000L)
            val savePlant =
                SaveCustomPlant(
                    plantRepo,
                    writeRepo,
                    FakeProblemRepository(),
                    FakeSourceRepository(),
                    idGen,
                    clock,
                    txRunner,
                )
            val saveCultivar = SaveCustomCultivar(plantRepo, writeRepo, idGen, clock, txRunner)
            val deleteCultivar = DeleteCultivar(plantRepo, writeRepo, clock)

            val plant = savePlant(PlantDraft(canonicalName = "Heritage Tomato")).getOrThrow()
            val created =
                saveCultivar(
                    CultivarDraft(
                        plantId = plant.id,
                        name = "Brandywine",
                        description = "Original",
                        iconKey = "tomato",
                    ),
                ).getOrThrow()

            // Active duplicate (case-insensitive) is rejected with ValidationError("cultivar_name")
            val dupResult = saveCultivar(CultivarDraft(plantId = plant.id, name = "brandywine"))
            assertTrue(dupResult.isFailure)
            val dupError = dupResult.exceptionOrNull() as ValidationError
            assertEquals("cultivar_name", dupError.field)

            // Archive and recreate with same name: restores existing row preserving id and createdAt
            assertTrue(deleteCultivar(created.id).isSuccess)
            assertEquals(RecordStatus.ARCHIVED, plantRepo.getCultivar(created.id)?.status)

            val restored =
                saveCultivar(
                    CultivarDraft(
                        plantId = plant.id,
                        name = "BRANDYWINE",
                        description = "Restored pink heirloom",
                        iconKey = "tomato_heirloom",
                    ),
                ).getOrThrow()

            assertEquals(created.id, restored.id)
            assertEquals(created.createdAt, restored.createdAt)
            assertEquals(RecordStatus.ACTIVE, restored.status)
            assertEquals("BRANDYWINE", restored.name)
            assertEquals("Restored pink heirloom", restored.description)
            assertEquals("tomato_heirloom", restored.iconKey)
        }
}
