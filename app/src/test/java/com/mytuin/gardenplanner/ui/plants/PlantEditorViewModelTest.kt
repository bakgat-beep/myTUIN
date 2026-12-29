package com.mytuin.gardenplanner.ui.plants

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.DeletePlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomPlant
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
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
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlantEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private val txRunner =
        object : TransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `creates new plant with pH temp relationships problem and source attributions`() =
        runTest(dispatcher) {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Kitchen Garden",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val companionPlant = samplePlant("plant_basil", "Basil", DataOrigin.BUILT_IN)
            val plantRepo = FakePlantRepository(initialPlants = listOf(companionPlant))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )

            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            assertEquals("g1", vm.uiState.value.activeGardenId)
            assertEquals(
                listOf("plant_basil"),
                vm.uiState.value.availableRelatedPlants
                    .map { it.id },
            )

            vm.updateTextFields {
                it.copy(
                    canonicalName = "Borage",
                    preferredPhMin = "6.0",
                    preferredPhMax = "7.0",
                    temperatureMinC = "-2",
                    temperatureMaxC = "28",
                )
            }
            vm.addRelationship(companionPlant, PlantRelationshipType.COMPANION, "Attracts bees near basil")
            vm.addProblemLink(
                title = "Powdery Mildew",
                category = ProblemCategory.DISEASE,
                relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                severity = ProblemSeverity.MINOR,
                preventionNotes = "Keep sunny spacing",
            )
            vm.addSourceAttribution(
                title = "Organic Companion Handbook",
                authorOrOrganisation = "Garden Guild",
                sourceType = SourceType.COMMUNITY,
                sourceRelationship = SourceRelationship.DIRECT,
                url = "https://example.org/borage",
            )
            vm.togglePropagationMethod(PropagationMethod.SEED)
            vm.togglePropagationMethod(PropagationMethod.RUNNER)
            vm.togglePreservationMethod(PreservationMethod.STORING)
            vm.togglePreservationMethod(PreservationMethod.DRYING)

            var savedPlant: Plant? = null
            vm.save { savedPlant = it }
            testScheduler.advanceUntilIdle()

            val created = savedPlant
            assertNotNull(created)
            assertEquals("Borage", created?.canonicalName)
            val savedId = created!!.id
            assertEquals(1, plantRepo.observeRelationshipsForPlant(savedId).first().size)
            assertEquals(1, plantRepo.observeProblemRelationshipsForPlant(savedId).first().size)
            assertEquals(1, plantRepo.observeSourcesForPlant(savedId).first().size)
            val multiValues = plantRepo.observeAllMultiValuesForPlant(savedId).first()
            assertEquals(
                setOf(PropagationMethod.SEED, PropagationMethod.RUNNER),
                multiValues.filterIsInstance<PlantMultiValue.Propagation>().map { it.method }.toSet(),
            )
            assertEquals(
                setOf(PreservationMethod.STORING, PreservationMethod.DRYING),
                multiValues.filterIsInstance<PlantMultiValue.Preservation>().map { it.method }.toSet(),
            )
            val facts = plantRepo.observeNumericFactsForPlant(savedId).first()
            assertEquals(6.0, facts.single { it.factKind == PlantNumericFactKind.PREFERRED_PH }.minValue)
            assertEquals(-2.0, facts.single { it.factKind == PlantNumericFactKind.MINIMUM_TEMPERATURE }.minValue)
            assertEquals(28.0, facts.single { it.factKind == PlantNumericFactKind.MAXIMUM_TEMPERATURE }.maxValue)
        }

    @Test
    fun `rejects invalid numeric input and supports built-in overlay vs clone toggle`() =
        runTest(dispatcher) {
            val builtIn = samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(builtIn, samplePlant("plant_basil", "Basil", DataOrigin.BUILT_IN)),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                plantId = "plant_tomato",
                                factKind = PlantNumericFactKind.PREFERRED_PH,
                                minValue = 6.0,
                                maxValue = 6.8,
                                typicalValue = 6.5,
                                unit = QuantityUnit.PH,
                                notes = null,
                            ),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )

            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.isBuiltInCopy)
            assertEquals(BuiltInSaveMode.EDIT_IN_PLACE, vm.uiState.value.builtInSaveMode)
            assertEquals("6", vm.uiState.value.preferredPhMin)
            assertEquals("6.8", vm.uiState.value.preferredPhMax)

            vm.setBuiltInSaveMode(BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY)
            vm.updateTextFields { it.copy(temperatureMinC = "not-a-number") }
            var saved = false
            vm.save { saved = true }
            testScheduler.advanceUntilIdle()
            assertFalse(saved)
            assertNotNull(vm.uiState.value.errorMessage)

            vm.updateTextFields { it.copy(temperatureMinC = "10", careNotes = "Pinch side shoots weekly") }
            var overlaySavedId: String? = null
            vm.save { overlaySavedId = it.id }
            testScheduler.advanceUntilIdle()
            assertEquals("plant_tomato", overlaySavedId)
            assertEquals(1, plantRepo.observeNotesForPlant("plant_tomato").first().size)

            vm.setBuiltInSaveMode(BuiltInSaveMode.CLONE_AS_CUSTOM)
            vm.updateTextFields { it.copy(canonicalName = "My Custom Tomato") }
            var cloneSavedId: String? = null
            vm.save { cloneSavedId = it.id }
            testScheduler.advanceUntilIdle()
            assertNotNull(cloneSavedId)
            assertTrue(cloneSavedId != "plant_tomato")
            assertEquals("Tomato", plantRepo.getPlant("plant_tomato")?.canonicalName)
        }

    @Test
    fun `direct built-in edit preserves roles categories transplanting window and supports delete with active count`() =
        runTest(dispatcher) {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Kitchen Garden",
                            description = null,
                            countryCode = "ZA",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.SOUTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(
                        PlantInstance(
                            id = "pi_1",
                            gardenId = "g1",
                            plantId = "plant_tomato",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = null,
                            spatialObjectId = null,
                            name = null,
                            quantity = 2,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = PlantInstanceLifecycle.PLANTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val builtIn = samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(builtIn),
                    initialMultiValues =
                        listOf(
                            PlantMultiValue.Role("plant_tomato", PlantRole.FOOD_CROP, notes = null),
                            PlantMultiValue.FoodProduction("plant_tomato", FoodProductionCategory.FRUIT, notes = null),
                        ),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "plant_tomato",
                                factKind = PlantTemporalFactKind.TRANSPLANTING_PERIOD,
                                startMonth = 9,
                                startDay = null,
                                endMonth = 11,
                                endDay = null,
                                season = null,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val clock = FakeClock(9_000L)
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = clock,
                    transactionRunner = txRunner,
                )
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            assertEquals(1, vm.uiState.value.activeInstanceCount)
            vm.updateTextFields { it.copy(canonicalName = "Garden Tomato") }
            var savedId: String? = null
            vm.save { savedId = it.id }
            testScheduler.advanceUntilIdle()

            assertEquals("plant_tomato", savedId)
            assertEquals("Garden Tomato", plantRepo.getPlant("plant_tomato")?.canonicalName)
            val multiValues = plantRepo.observeAllMultiValuesForPlant("plant_tomato").first()
            assertTrue(multiValues.any { it is PlantMultiValue.Role && it.role == PlantRole.FOOD_CROP })
            assertTrue(multiValues.any { it is PlantMultiValue.FoodProduction && it.category == FoodProductionCategory.FRUIT })
            val temporalFacts = plantRepo.observeTemporalFactsForPlant("plant_tomato").first()
            assertTrue(temporalFacts.any { it.factKind == PlantTemporalFactKind.TRANSPLANTING_PERIOD && it.startMonth == 9 })

            var deleted = false
            vm.delete { deleted = true }
            testScheduler.advanceUntilIdle()
            assertTrue(deleted)
            assertEquals(RecordStatus.ARCHIVED, plantRepo.getPlant("plant_tomato")?.status)
        }

    @Test
    fun `links existing library sources updates relationship and persists sourceId on companion and problem links`() =
        runTest(dispatcher) {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Kitchen Garden",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val companion = samplePlant("plant_marigold", "Marigold", DataOrigin.BUILT_IN)
            val plantRepo = FakePlantRepository(initialPlants = listOf(companion))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val existingSource =
                Source(
                    id = "src_lib_1",
                    sourceType = SourceType.EXTENSION_SERVICE,
                    status = SourceStatus.VERIFIED,
                    createdAt = 1_000L,
                    title = "Extension Companion Matrix",
                    authorOrOrganisation = "Agri Extension",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                )
            val sourceRepo = FakeSourceRepository().apply { insert(existingSource) }
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )

            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.updateTextFields { it.copy(canonicalName = "Kale") }
            vm.addExistingSourceAttribution(existingSource, SourceRelationship.DIRECT)
            vm.updateSourceAttributionRelationship(0, SourceRelationship.ADAPTED)
            assertEquals(
                SourceRelationship.ADAPTED,
                vm.uiState.value.sourceAttributions
                    .single()
                    .sourceRelationship,
            )

            var createdLibSource: Source? = null
            vm.createLibrarySource(
                NewSource(sourceType = SourceType.EXPERT, title = "Brassica Handbook"),
            ) { createdLibSource = it }
            testScheduler.advanceUntilIdle()
            assertNotNull(createdLibSource)

            vm.addRelationship(
                target = companion,
                type = PlantRelationshipType.COMPANION,
                reason = "Deters aphids",
                sourceId = createdLibSource!!.id,
            )
            vm.addProblemLink(
                title = "Cabbage White",
                category = ProblemCategory.PEST,
                relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                severity = ProblemSeverity.MODERATE,
                preventionNotes = "Fine mesh net",
                sourceId = "src_lib_1",
            )

            var savedPlant: Plant? = null
            vm.save { savedPlant = it }
            testScheduler.advanceUntilIdle()

            val savedId = savedPlant!!.id
            val plantSources = plantRepo.observeSourcesForPlant(savedId).first()
            assertEquals(1, plantSources.size)
            assertEquals("src_lib_1", plantSources.single().sourceId)
            assertEquals(SourceRelationship.ADAPTED, plantSources.single().sourceRelationship)

            val rels = plantRepo.observeRelationshipsForPlant(savedId).first()
            assertEquals(createdLibSource!!.id, rels.single().sourceId)

            val probRels = plantRepo.observeProblemRelationshipsForPlant(savedId).first()
            assertEquals("src_lib_1", probRels.single().sourceId)
        }

    @Test
    fun `round-trip edit preserves hidden typicalValue notes temporal metadata and non-UI facts and notes`() =
        runTest(dispatcher) {
            val existing = samplePlant("plant_custom_rt", "Spekboom", DataOrigin.USER_CREATED)
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(existing),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                "plant_custom_rt",
                                PlantNumericFactKind.SPACING,
                                40.0,
                                80.0,
                                60.0,
                                QuantityUnit.CENTIMETRE,
                                "Keep airy",
                            ),
                            PlantNumericFact(
                                "plant_custom_rt",
                                PlantNumericFactKind.DAYS_TO_MATURITY,
                                90.0,
                                120.0,
                                105.0,
                                QuantityUnit.DAY,
                                "Varies by pruning",
                            ),
                            PlantNumericFact(
                                "plant_custom_rt",
                                PlantNumericFactKind.ROOT_DEPTH,
                                25.0,
                                45.0,
                                35.0,
                                QuantityUnit.CENTIMETRE,
                                null,
                            ),
                        ),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "plant_custom_rt",
                                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 9,
                                startDay = 10,
                                endMonth = 11,
                                endDay = 20,
                                season = Season.SPRING,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = GeographicScope.LOCALITY,
                                notes = "Cuttings root quickly in spring",
                            ),
                            PlantTemporalFact(
                                plantId = "plant_custom_rt",
                                factKind = PlantTemporalFactKind.FLOWERING_PERIOD,
                                startMonth = 8,
                                startDay = null,
                                endMonth = 10,
                                endDay = null,
                                season = Season.SPRING,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = GeographicScope.COUNTRY,
                                notes = null,
                            ),
                        ),
                    initialMultiValues =
                        listOf(
                            PlantMultiValue.Root("plant_custom_rt", RootBehaviour.SHALLOW, "Good for slopes"),
                            PlantMultiValue.PreferredSoil("plant_custom_rt", SoilTexture.SAND, null),
                        ),
                    initialNotes =
                        listOf(
                            PlantNote("plant_custom_rt", PlantNoteKind.OTHER_MAINTENANCE, "Waterwise hedging shrub"),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )

            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_custom_rt")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.updateTextFields { it.copy(canonicalName = "Elephant Food (Spekboom)") }
            var saved: Plant? = null
            vm.save { saved = it }
            testScheduler.advanceUntilIdle()

            assertNotNull(saved)
            val facts = plantRepo.observeNumericFactsForPlant("plant_custom_rt").first().associateBy { it.factKind }
            assertEquals(60.0, facts[PlantNumericFactKind.SPACING]?.typicalValue)
            assertEquals(40.0, facts[PlantNumericFactKind.SPACING]?.minValue)
            assertEquals("Keep airy", facts[PlantNumericFactKind.SPACING]?.notes)
            assertEquals(105.0, facts[PlantNumericFactKind.DAYS_TO_MATURITY]?.typicalValue)
            assertEquals(35.0, facts[PlantNumericFactKind.ROOT_DEPTH]?.typicalValue)

            val temporals = plantRepo.observeTemporalFactsForPlant("plant_custom_rt").first().associateBy { it.factKind }
            assertEquals(10, temporals[PlantTemporalFactKind.SOWING_PERIOD]?.startDay)
            assertEquals(20, temporals[PlantTemporalFactKind.SOWING_PERIOD]?.endDay)
            assertEquals(Season.SPRING, temporals[PlantTemporalFactKind.SOWING_PERIOD]?.season)
            assertEquals(GeographicScope.LOCALITY, temporals[PlantTemporalFactKind.SOWING_PERIOD]?.geographicScope)
            assertEquals("Cuttings root quickly in spring", temporals[PlantTemporalFactKind.SOWING_PERIOD]?.notes)
            assertEquals(8, temporals[PlantTemporalFactKind.FLOWERING_PERIOD]?.startMonth)

            val multi = plantRepo.observeAllMultiValuesForPlant("plant_custom_rt").first()
            assertTrue(multi.any { it is PlantMultiValue.Root && it.behaviour == RootBehaviour.SHALLOW })
            assertTrue(multi.any { it is PlantMultiValue.PreferredSoil && it.texture == SoilTexture.SAND })
            assertEquals(
                "Waterwise hedging shrub",
                plantRepo
                    .observeNotesForPlant("plant_custom_rt")
                    .first()
                    .single { it.noteKind == PlantNoteKind.OTHER_MAINTENANCE }
                    .text,
            )
        }

    @Test
    fun `createLibrarySource catches validation failure cleanly and sets errorMessage`() =
        runTest(dispatcher) {
            val failingSourceRepo =
                object : com.mytuin.gardenplanner.domain.repository.SourceRepository by FakeSourceRepository() {
                    override suspend fun insert(source: Source): Unit = throw IllegalArgumentException("Source store unavailable")
                }
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = failingSourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = failingSourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(failingSourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            var callbackCalled = false
            vm.createLibrarySource(NewSource(sourceType = SourceType.USER, title = "Book")) { callbackCalled = true }
            testScheduler.advanceUntilIdle()

            assertFalse(callbackCalled)
            assertEquals("Source store unavailable", vm.uiState.value.errorMessage)
        }

    private fun samplePlant(
        id: String,
        name: String,
        origin: DataOrigin,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = null,
        lifecycle = PlantLifecycle.ANNUAL,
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
        containerSuitable = true,
        fertilityRequirement = null,
        toxicity = null,
        dataOrigin = origin,
    )

    @Test
    fun `rejects archived plant and incomplete temporal windows while preserving untouched range bounds`() =
        runTest(dispatcher) {
            val archived =
                samplePlant("plant_archived", "Retired Sage", DataOrigin.USER_CREATED)
                    .copy(status = RecordStatus.ARCHIVED)
            val editable =
                samplePlant("plant_custom_range", "Artichoke", DataOrigin.USER_CREATED)
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(archived, editable),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                "plant_custom_range",
                                PlantNumericFactKind.SPACING,
                                minValue = 40.0,
                                maxValue = 80.0,
                                typicalValue = 60.0,
                                unit = QuantityUnit.CENTIMETRE,
                                notes = null,
                            ),
                            PlantNumericFact(
                                "plant_custom_range",
                                PlantNumericFactKind.DAYS_TO_MATURITY,
                                minValue = 90.0,
                                maxValue = 120.0,
                                typicalValue = 105.0,
                                unit = QuantityUnit.DAY,
                                notes = null,
                            ),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = FakeIdGenerator(),
                    clock = FakeClock(5_000L),
                    transactionRunner = txRunner,
                )

            val archivedVm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_archived")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()
            assertEquals(
                R.string.plant_editor_error_not_found,
                archivedVm.uiState.value.errorMessageLocalized
                    ?.resId,
            )

            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_custom_range")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, FakeClock(5_000L)),
                    createSource = CreateSource(sourceRepo, FakeIdGenerator(), FakeClock(5_000L)),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.updateTextFields { it.copy(sowingStartMonth = "3", sowingEndMonth = "") }
            var savedIncomplete = false
            vm.save { savedIncomplete = true }
            testScheduler.advanceUntilIdle()
            assertFalse(savedIncomplete)
            assertEquals(
                R.string.plant_editor_error_sow_window_incomplete,
                vm.uiState.value.errorMessageLocalized
                    ?.resId,
            )

            vm.updateTextFields {
                it.copy(
                    sowingStartMonth = "",
                    spacingCm = "55",
                    daysToMaturityMin = "95",
                )
            }
            var savedPlant: Plant? = null
            vm.save { savedPlant = it }
            testScheduler.advanceUntilIdle()
            assertNotNull(savedPlant)

            val facts = plantRepo.observeNumericFactsForPlant("plant_custom_range").first().associateBy { it.factKind }
            val spacing = facts[PlantNumericFactKind.SPACING]!!
            assertEquals(40.0, spacing.minValue)
            assertEquals(80.0, spacing.maxValue)
            assertEquals(55.0, spacing.typicalValue)

            val dtm = facts[PlantNumericFactKind.DAYS_TO_MATURITY]!!
            assertEquals(95.0, dtm.minValue)
            assertEquals(120.0, dtm.maxValue)
            assertEquals(105.0, dtm.typicalValue)
        }

    @Test
    fun `saves full plant traits roles food categories tolerances transplant window and inline cultivars`() =
        runTest(dispatcher) {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock(20_000L)
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = idGen,
                    clock = clock,
                    transactionRunner = txRunner,
                )
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, idGen, clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.updateTextFields {
                it.copy(
                    canonicalName = "Cape Gooseberry",
                    genus = "Physalis",
                    species = "peruviana",
                    iconKey = "STRAWBERRY",
                    transplantStartMonth = "9",
                    transplantEndMonth = "",
                )
            }
            var savedIncomplete = false
            vm.save { savedIncomplete = true }
            testScheduler.advanceUntilIdle()
            assertFalse(savedIncomplete)
            assertEquals(
                R.string.plant_editor_error_transplant_window_incomplete,
                vm.uiState.value.errorMessageLocalized
                    ?.resId,
            )

            vm.updateTextFields { it.copy(transplantEndMonth = "11") }
            vm.toggleMaturity(MaturityClassification.MID_SEASON)
            vm.toggleMaintenanceDemand(MaintenanceDemand.LOW)
            vm.togglePollination(PollinationRequirement.SELF_FERTILE)
            vm.toggleFertility(FertilityRequirement.MODERATE)
            vm.toggleShadeTolerance(ShadeTolerance.LOW)
            vm.toggleHeatTolerance(HeatTolerance.TOLERANT)
            vm.toggleDroughtTolerance(DroughtTolerance.MODERATE)
            vm.toggleSalinityTolerance(SalinityTolerance.SENSITIVE)
            vm.toggleWaterloggingTolerance(WaterloggingTolerance.LOW)
            vm.toggleRole(PlantRole.FOOD_CROP)
            vm.toggleFoodCategory(FoodProductionCategory.FRUIT)
            vm.upsertInlineCultivar(
                localId = null,
                draft =
                    CultivarDraft(
                        plantId = "",
                        name = "Goldie",
                        iconKey = "TOMATO",
                        daysToMaturityTypical = 75,
                        matureWidthCm = 90.0,
                        containerSuitable = true,
                    ),
            )
            vm.upsertInlineCultivar(
                localId = null,
                draft = CultivarDraft(plantId = "", name = "Discard Me"),
            )
            val tempLocalId = vm.uiState.value.cultivars.last().localId
            vm.removeInlineCultivar(tempLocalId)
            val goldieLocalId = vm.uiState.value.cultivars.single().localId
            vm.upsertInlineCultivar(
                localId = goldieLocalId,
                draft =
                    CultivarDraft(
                        plantId = "",
                        name = "Goldie Improved",
                        iconKey = "STRAWBERRY",
                        daysToMaturityTypical = 70,
                        matureWidthCm = 85.0,
                        containerSuitable = true,
                    ),
            )

            var savedPlant: Plant? = null
            vm.save { savedPlant = it }
            testScheduler.advanceUntilIdle()

            val created = savedPlant!!
            assertEquals("Physalis", created.genus)
            assertEquals("peruviana", created.species)
            assertEquals("STRAWBERRY", created.iconKey)
            assertEquals(MaturityClassification.MID_SEASON, created.maturity)
            assertEquals(MaintenanceDemand.LOW, created.maintenanceDemand)
            assertEquals(PollinationRequirement.SELF_FERTILE, created.pollinationRequirement)
            assertEquals(FertilityRequirement.MODERATE, created.fertilityRequirement)
            assertEquals(ShadeTolerance.LOW, created.shadeTolerance)
            assertEquals(HeatTolerance.TOLERANT, created.heatTolerance)
            assertEquals(DroughtTolerance.MODERATE, created.droughtTolerance)
            assertEquals(SalinityTolerance.SENSITIVE, created.salinityTolerance)
            assertEquals(WaterloggingTolerance.LOW, created.waterloggingTolerance)

            val multi = plantRepo.observeAllMultiValuesForPlant(created.id).first()
            assertTrue(multi.any { it is PlantMultiValue.Role && it.role == PlantRole.FOOD_CROP })
            assertTrue(multi.any { it is PlantMultiValue.FoodProduction && it.category == FoodProductionCategory.FRUIT })
            val transplant =
                plantRepo
                    .observeTemporalFactsForPlant(created.id)
                    .first()
                    .single { it.factKind == PlantTemporalFactKind.TRANSPLANTING_PERIOD }
            assertEquals(9, transplant.startMonth)
            assertEquals(11, transplant.endMonth)

            val savedCultivars = plantRepo.observeCultivarsForPlant(created.id).first()
            assertEquals(1, savedCultivars.size)
            val savedGoldie = savedCultivars.single()
            assertEquals("Goldie Improved", savedGoldie.name)
            assertEquals("STRAWBERRY", savedGoldie.iconKey)
            assertEquals(70, writeRepo.getCultivarOverride(savedGoldie.id)?.daysToMaturityTypical)
            assertEquals(85.0, writeRepo.getCultivarOverride(savedGoldie.id)?.matureWidthCm)
            assertEquals(true, writeRepo.getCultivarOverride(savedGoldie.id)?.containerSuitable)
        }

    @Test
    fun `cloning built-in plant does not duplicate unmodified cultivars and persists newly added inline cultivar`() =
        runTest(dispatcher) {
            val builtIn = samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)
            val existingCv =
                Cultivar(
                    id = "cult_roma",
                    plantId = "plant_tomato",
                    name = "Roma",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(builtIn),
                    initialCultivars = listOf(existingCv),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock(30_000L)
            val saveCustomPlant =
                SaveCustomPlant(
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    idGenerator = idGen,
                    clock = clock,
                    transactionRunner = txRunner,
                )
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = saveCustomPlant,
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, idGen, clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            assertEquals(1, vm.uiState.value.cultivars.size)
            vm.setBuiltInSaveMode(BuiltInSaveMode.CLONE_AS_CUSTOM)
            vm.updateTextFields { it.copy(canonicalName = "My Tomato Clone") }
            vm.upsertInlineCultivar(
                localId = null,
                draft = CultivarDraft(plantId = "plant_tomato", name = "Black Krim", iconKey = "TOMATO"),
            )

            var clonedPlant: Plant? = null
            vm.save { clonedPlant = it }
            testScheduler.advanceUntilIdle()

            val clonedId = clonedPlant!!.id
            assertTrue(clonedId != "plant_tomato")
            val clonedNames = plantRepo.observeCultivarsForPlant(clonedId).first().map { it.name }.sorted()
            assertEquals(listOf("Black Krim", "Roma"), clonedNames)
            assertEquals(listOf("Roma"), plantRepo.observeCultivarsForPlant("plant_tomato").first().map { it.name })
        }

    @Test
    fun `removing and re-adding cultivar with same name in one edit session keeps active cultivar`() =
        runTest(dispatcher) {
            val plant = samplePlant("plant_tomato", "Tomato", DataOrigin.USER_CREATED)
            val existingCv =
                Cultivar(
                    id = "cult_roma",
                    plantId = "plant_tomato",
                    name = "Roma",
                    description = "Old description",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(plant), initialCultivars = listOf(existingCv))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock(40_000L)
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = SaveCustomPlant(plantRepo, writeRepo, problemRepo, sourceRepo, idGen, clock, txRunner),
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, idGen, clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.removeInlineCultivar("cult_roma")
            vm.upsertInlineCultivar(
                localId = null,
                draft = CultivarDraft(plantId = "plant_tomato", name = "Roma", description = "Replacement", iconKey = "TOMATO"),
            )

            var savedPlant: Plant? = null
            vm.save { savedPlant = it }
            testScheduler.advanceUntilIdle()

            assertNotNull(savedPlant)
            val active = plantRepo.observeCultivarsForPlant("plant_tomato").first().filter { it.status == RecordStatus.ACTIVE }
            assertEquals(1, active.size)
            assertEquals("Roma", active.single().name)
            assertEquals("Replacement", active.single().description)
            assertEquals("TOMATO", active.single().iconKey)
        }

    @Test
    fun `cloning built-in plant preserves edits and removals made to existing inline cultivars`() =
        runTest(dispatcher) {
            val builtIn = samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)
            val roma =
                Cultivar(
                    id = "cult_roma",
                    plantId = "plant_tomato",
                    name = "Roma",
                    description = "Original",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val cherry =
                Cultivar(
                    id = "cult_cherry",
                    plantId = "plant_tomato",
                    name = "Cherry",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(builtIn), initialCultivars = listOf(roma, cherry))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock(41_000L)
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_EDITOR_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = SaveCustomPlant(plantRepo, writeRepo, problemRepo, sourceRepo, idGen, clock, txRunner),
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, idGen, clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.setBuiltInSaveMode(BuiltInSaveMode.CLONE_AS_CUSTOM)
            vm.updateTextFields { it.copy(canonicalName = "My Custom Tomato") }
            vm.upsertInlineCultivar(
                localId = "cult_roma",
                draft = CultivarDraft(cultivarId = "cult_roma", plantId = "plant_tomato", name = "Roma Paste", description = "Edited"),
            )
            vm.removeInlineCultivar("cult_cherry")

            var clonedPlant: Plant? = null
            vm.save { clonedPlant = it }
            testScheduler.advanceUntilIdle()

            val clonedId = clonedPlant!!.id
            val clonedCultivars = plantRepo.observeCultivarsForPlant(clonedId).first()
            assertEquals(listOf("Roma Paste"), clonedCultivars.map { it.name })
            assertEquals("Edited", clonedCultivars.single().description)
            // Original built-in plant remains untouched.
            assertEquals(listOf("Cherry", "Roma"), plantRepo.observeCultivarsForPlant("plant_tomato").first().map { it.name }.sorted())
        }

    @Test
    fun `failing inline cultivar validation aborts save and keeps unsaved state`() =
        runTest(dispatcher) {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val problemRepo = FakeProblemRepository()
            val sourceRepo = FakeSourceRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock(42_000L)
            val vm =
                PlantEditorViewModel(
                    savedStateHandle = SavedStateHandle(),
                    plantRepository = plantRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    problemRepository = problemRepo,
                    sourceRepository = sourceRepo,
                    observeActiveGarden = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    saveCustomPlant = SaveCustomPlant(plantRepo, writeRepo, problemRepo, sourceRepo, idGen, clock, txRunner),
                    deletePlant = DeletePlant(plantRepo, writeRepo, clock),
                    createSource = CreateSource(sourceRepo, idGen, clock),
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )
            testScheduler.advanceUntilIdle()

            vm.updateTextFields { it.copy(canonicalName = "Atomic Test Plant") }
            vm.upsertInlineCultivar(
                localId = null,
                draft = CultivarDraft(plantId = "", name = "Duplicate"),
            )
            vm.upsertInlineCultivar(
                localId = null,
                draft = CultivarDraft(plantId = "", name = "duplicate"),
            )

            var callbackInvoked = false
            vm.save { callbackInvoked = true }
            testScheduler.advanceUntilIdle()

            assertFalse(callbackInvoked)
            assertTrue(vm.uiState.value.hasUnsavedChanges)
            assertNotNull(vm.uiState.value.errorMessage)
            assertTrue(plantRepo.observePlants().first().isEmpty())
        }
}
