package com.mytuin.gardenplanner.ui.plants

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.DeleteCultivar
import com.mytuin.gardenplanner.domain.usecases.plant.DeletePlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObserveCultivarsForPlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlantDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildEvaluator(
        gardenRepo: FakeGardenRepository,
        spaceRepo: FakeGrowingSpaceRepository,
        plantRepo: FakePlantRepository,
        writeRepo: FakePlantKnowledgeWriteRepository,
        piRepo: FakePlantInstanceRepository,
        problemRepo: FakeProblemRepository,
        clock: FakeClock,
        measurementRepo: com.mytuin.gardenplanner.domain.repository.MeasurementRepository = FakeMeasurementRepository(),
    ): EvaluateSpaceRecommendations =
        EvaluateSpaceRecommendations(
            gardenRepository = gardenRepo,
            areaRepository =
                com.mytuin.gardenplanner.testdoubles
                    .FakeAreaRepository(),
            growingSpaceRepository = spaceRepo,
            plantRepository = plantRepo,
            plantKnowledgeWriteRepository = writeRepo,
            plantInstanceRepository = piRepo,
            plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
            measurementRepository = measurementRepo,
            observationRepository = FakeObservationRepository(),
            soilRecordRepository = FakeSoilRecordRepository(),
            harvestRepository = FakeHarvestRepository(),
            harvestLossRepository = FakeHarvestLossRepository(),
            problemRepository = problemRepo,
            spatialObjectRepository = FakeSpatialObjectRepository(),
            gardenPreferenceRepository = FakeGardenPreferenceRepository(),
            rotationGroupRepository = FakeRotationGroupRepository(),
            activityRepository = FakeActivityRepository(),
            experimentRepository = FakeExperimentRepository(),
            recommendationRepository = FakeRecommendationRepository(),
            userDecisionRepository = FakeUserDecisionRepository(),
            displayPreferencesRepository = FakeDisplayPreferencesRepository(),
            engine = RecommendationEngine(SoilProfileEstimator()),
            clock = clock,
            computeDispatcher = dispatcher,
        )

    @Test
    fun `loads plant aliases sources and hemisphere-adapted seasonal guidance`() =
        runTest(dispatcher) {
            val aprilMillis =
                LocalDate
                    .of(2025, 4, 15)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            val clock = FakeClock(aprilMillis)
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Southern Plot",
                            description = null,
                            countryCode = "NZ",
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
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p_tom", "Tomato"), samplePlant("p_basil", "Basil")),
                    initialAliases = listOf(PlantAlias("a1", "p_tom", "Love Apple", PlantAliasType.COMMON_NAME, "en")),
                    initialRelationships =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.PlantRelationship(
                                plantId = "p_tom",
                                relatedPlantId = "p_basil",
                                relationshipType = com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType.COMPANION,
                                strength = null,
                                reason = "Repels whitefly",
                                sourceId = null,
                                confidence = null,
                                notes = null,
                            ),
                        ),
                    initialProblemRelationships =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship(
                                plantId = "p_tom",
                                problemId = "prob_ref",
                                relationshipType = com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                cultivarId = null,
                                responseCharacteristic = null,
                                growthStage = null,
                                severity = ProblemSeverity.MODERATE,
                                reason = null,
                                sourceId = null,
                                confidence = null,
                                notes = "Prune lower foliage",
                            ),
                        ),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "p_tom",
                                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 3,
                                startDay = null,
                                endMonth = 5,
                                endDay = null,
                                season = Season.SPRING,
                                hemisphere = Hemisphere.NORTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                    initialSources =
                        listOf(
                            PlantSource("p_tom", "src_1", SourceRelationship.DERIVED, null),
                        ),
                )
            val sourceRepo =
                FakeSourceRepository().apply {
                    insert(
                        Source(
                            id = "src_1",
                            sourceType = SourceType.EXTENSION_SERVICE,
                            status = SourceStatus.VERIFIED,
                            createdAt = 1L,
                            title = "University Extension Growing Guide",
                            authorOrOrganisation = "State Extension",
                            publicationDate = KnownDate(LocalDate.of(2022, 1, 1)),
                            accessDate = null,
                            url = "https://example.org/tomato",
                            geographicScope = null,
                            hemisphere = null,
                            context = null,
                            notes = null,
                        ),
                    )
                }
            val spaceRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val problemRepo =
                FakeProblemRepository().apply {
                    insert(
                        Problem(
                            id = "prob_ref",
                            gardenId = "g1",
                            name = "Reference Blossom Spot",
                            problemType = ProblemCategory.DISEASE,
                            status = ProblemStatus.SUSPECTED,
                            createdAt = 1L,
                            updatedAt = 1L,
                            severity = ProblemSeverity.MODERATE,
                            confidence = null,
                            recordStatus = RecordStatus.ACTIVE,
                            description = "Foliar spotting",
                            areaId = null,
                            growingSpaceId = null,
                            plantInstanceId = null,
                            notes = null,
                            priority = ProblemPriority.MODERATE,
                        ),
                    )
                }

            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "p_tom")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = sourceRepo,
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("Tomato", state.plant?.canonicalName)
            assertEquals(listOf("Love Apple"), state.aliases.map { it.alias })
            assertEquals(1, state.relationships.size)
            assertEquals("p_basil", state.relationships.single().relatedPlantId)
            assertTrue(state.relationships.single().isNavigable)
            assertTrue(state.commonProblems.any { it.title == "Reference Blossom Spot" && !it.isReportedInGarden })
            assertEquals(1, state.sources.size)
            assertEquals("University Extension Growing Guide", state.sources.single().title)
            assertNotNull(state.seasonalGuidance)
            assertTrue(state.seasonalGuidance?.currentSeasonLabel?.contains("Apr") == true)
            assertTrue(state.seasonalGuidance?.currentSeasonLabel?.contains("Autumn") == true)
        }

    @Test
    fun `reactively updates userInstances and loads cross-space suitability and common problems`() =
        runTest(dispatcher) {
            val clock = FakeClock(1_000L)
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Home Plot",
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
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "space_1",
                            gardenId = "g1",
                            name = "Sunny Bed",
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
                        ),
                    )
                }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_tomato", "Tomato")))
            val piRepo = FakePlantInstanceRepository()
            val problemRepo = FakeProblemRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()
            assertTrue(
                vm.uiState.value.userInstances
                    .isEmpty(),
            )
            assertEquals(1, vm.uiState.value.spaceSuitabilities.size)
            assertEquals(
                "Sunny Bed",
                vm.uiState.value.spaceSuitabilities
                    .single()
                    .spaceName,
            )
            assertTrue(
                vm.uiState.value.commonProblems
                    .any { it.title == "Late Blight" && !it.isReportedInGarden },
            )

            piRepo.insert(
                PlantInstance(
                    id = "pi_new",
                    gardenId = "g1",
                    plantId = "plant_tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    name = "Patio Cherry",
                    quantity = 2,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 2L,
                    updatedAt = 2L,
                ),
            )
            problemRepo.insert(
                Problem(
                    id = "prob_1",
                    gardenId = "g1",
                    name = "Custom Leaf Curl",
                    problemType = ProblemCategory.DISEASE,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 2L,
                    updatedAt = 2L,
                    severity = ProblemSeverity.MODERATE,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = "Observed on young leaves",
                    areaId = null,
                    growingSpaceId = "space_1",
                    plantInstanceId = "pi_new",
                    notes = "Prune affected shoots",
                    priority = ProblemPriority.HIGH,
                ),
            )
            testScheduler.advanceUntilIdle()

            assertEquals(
                listOf("pi_new"),
                vm.uiState.value.userInstances
                    .map { it.instance.id },
            )
            assertTrue(
                vm.uiState.value.commonProblems
                    .any { it.title == "Custom Leaf Curl" && it.isReportedInGarden },
            )
        }

    @Test
    fun `resolves cultivar overrides against parent traits and persists custom cultivars`() =
        runTest(dispatcher) {
            val clock = FakeClock(5_000L)
            val gardenRepo = FakeGardenRepository()
            val spaceRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val problemRepo = FakeProblemRepository()
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("plant_tomato", "Tomato").copy(lightRequirement = LightRequirement.FULL_SUN),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar(
                                id = "cv_roma",
                                plantId = "plant_tomato",
                                name = "Roma",
                                description = "Paste tomato",
                                notes = null,
                                status = RecordStatus.ACTIVE,
                                createdAt = 1L,
                                updatedAt = 1L,
                                dataOrigin = DataOrigin.BUILT_IN,
                            ),
                        ),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                plantId = "plant_tomato",
                                factKind = PlantNumericFactKind.DAYS_TO_MATURITY,
                                minValue = 70.0,
                                maxValue = 85.0,
                                typicalValue = 78.0,
                                unit = QuantityUnit.DAY,
                                notes = null,
                            ),
                        ),
                    initialNotes = listOf(PlantNote("plant_tomato", PlantNoteKind.OTHER_MAINTENANCE, "Mulch well")),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride(cultivarId = "cv_roma", daysToMaturityTypical = 75, spacingCm = 45.0),
                        ),
                )
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.PLANT_DETAIL_ARG_PLANT_ID to "plant_tomato",
                                Routes.PLANT_DETAIL_ARG_CULTIVAR_ID to "cv_roma",
                            ),
                        ),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("cv_roma", state.initialCultivarId)
            assertEquals(1, state.notes.size)
            val romaDetails = state.cultivarDetails.single { it.cultivar.id == "cv_roma" }
            assertTrue(romaDetails.daysToMaturity.isOverridden)
            assertEquals(75, romaDetails.daysToMaturity.value?.typical)
            assertEquals(false, romaDetails.lightRequirement.isOverridden)
            assertEquals(LightRequirement.FULL_SUN, romaDetails.lightRequirement.value)

            vm.saveCultivar(
                CultivarDraft(
                    plantId = "plant_tomato",
                    name = "Sungold",
                    daysToMaturityTypical = 57,
                ),
                onSaved = {},
            )
            testScheduler.advanceUntilIdle()
            assertEquals(2, vm.uiState.value.cultivars.size)
            assertTrue(
                vm.uiState.value.cultivarDetails
                    .any { it.cultivar.name == "Sungold" && it.daysToMaturity.value?.typical == 57 },
            )
        }

    @Test
    fun `selectCultivarForSpace updates space suitability evaluation dynamically`() =
        runTest(dispatcher) {
            val clock = FakeClock(5_000L)
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Balcony",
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
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "pot_1",
                            gardenId = "g1",
                            name = "Balcony Pot",
                            spaceType = GrowingSpaceType.POT,
                            status = RecordStatus.ACTIVE,
                            geometry = null,
                            lengthMetres = null,
                            widthMetres = null,
                            heightMetres = null,
                            diameterMetres = 0.4,
                            areaSquareMetres = null,
                            volumeCubicMetres = null,
                            description = null,
                            areaId = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("plant_tomato", "Tomato").copy(containerSuitable = false)),
                    initialCultivars =
                        listOf(
                            Cultivar("cv_giant", "plant_tomato", "Oxheart", "Large vine", null, RecordStatus.ACTIVE, 1L, 1L),
                            Cultivar("cv_patio", "plant_tomato", "Tiny Tim", "Dwarf pot cherry", null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride(cultivarId = "cv_giant", containerSuitable = false),
                            CultivarTraitOverride(cultivarId = "cv_patio", containerSuitable = true),
                        ),
                )
            val piRepo = FakePlantInstanceRepository()
            val problemRepo = FakeProblemRepository()
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            val initialSpot =
                vm.uiState.value.spaceSuitabilities
                    .single()
            assertNotNull(initialSpot.evaluation)
            assertEquals("cv_patio", initialSpot.evaluation?.matchedCultivar?.id)

            vm.selectCultivarForSpace("pot_1", "cv_giant")
            testScheduler.advanceUntilIdle()
            val afterGiant =
                vm.uiState.value.spaceSuitabilities
                    .single()
            assertEquals("cv_giant", afterGiant.evaluation?.matchedCultivar?.id)
        }

    @Test
    fun `changing unitSystem updates uiState without re-running space evaluations`() =
        runTest(dispatcher) {
            val clock = FakeClock(5_000L)
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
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
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "space_1",
                            gardenId = "g1",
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
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val delegateMeasRepo = FakeMeasurementRepository()
            var measurementLookupCount = 0
            val countingMeasRepo =
                object : com.mytuin.gardenplanner.domain.repository.MeasurementRepository by delegateMeasRepo {
                    override fun observeMeasurementsInGarden(
                        gardenId: String,
                    ): kotlinx.coroutines.flow.Flow<List<com.mytuin.gardenplanner.domain.model.garden.Measurement>> {
                        measurementLookupCount++
                        return delegateMeasRepo.observeMeasurementsInGarden(gardenId)
                    }
                }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_tomato", "Tomato")))
            val piRepo = FakePlantInstanceRepository()
            val problemRepo = FakeProblemRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val prefsRepo = FakeDisplayPreferencesRepository()
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations =
                        buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock, countingMeasRepo),
                    displayPreferencesRepository = prefsRepo,
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            val initialLookups = measurementLookupCount
            assertTrue(initialLookups > 0)
            assertEquals(UnitSystem.METRIC, vm.uiState.value.unitSystem)

            prefsRepo.setUnitSystem(UnitSystem.IMPERIAL)
            testScheduler.advanceUntilIdle()

            assertEquals(UnitSystem.IMPERIAL, vm.uiState.value.unitSystem)
            assertEquals(initialLookups, measurementLookupCount)
        }

    @Test
    fun `deleting built-in cultivar and plant archives them from detail view while preserving lookups`() =
        runTest(dispatcher) {
            val clock = FakeClock(7_000L)
            val gardenRepo = FakeGardenRepository()
            val spaceRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val problemRepo = FakeProblemRepository()
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("plant_tomato", "Tomato").copy(dataOrigin = DataOrigin.BUILT_IN)),
                    initialCultivars =
                        listOf(
                            Cultivar("cv_roma", "plant_tomato", "Roma", "Paste", null, RecordStatus.ACTIVE, 1L, 0L, DataOrigin.BUILT_IN),
                            Cultivar(
                                "cv_sungold",
                                "plant_tomato",
                                "Sungold",
                                "Cherry",
                                null,
                                RecordStatus.ACTIVE,
                                1L,
                                0L,
                                DataOrigin.BUILT_IN,
                            ),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "plant_tomato")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()
            assertEquals(
                listOf("cv_roma", "cv_sungold"),
                vm.uiState.value.cultivars
                    .map { it.id },
            )

            var cultivarDeleted = false
            vm.deleteCultivar("cv_roma") { cultivarDeleted = true }
            testScheduler.advanceUntilIdle()
            assertTrue(cultivarDeleted)
            assertEquals(
                listOf("cv_sungold"),
                vm.uiState.value.cultivars
                    .map { it.id },
            )
            assertEquals("Roma", plantRepo.getCultivar("cv_roma")?.name)
            assertEquals(RecordStatus.ARCHIVED, plantRepo.getCultivar("cv_roma")?.status)

            var plantDeleted = false
            vm.deletePlant { plantDeleted = true }
            testScheduler.advanceUntilIdle()
            assertTrue(plantDeleted)
            assertTrue(vm.uiState.value.loadError)
            assertEquals("Tomato", plantRepo.getPlant("plant_tomato")?.canonicalName)
            assertEquals(RecordStatus.ARCHIVED, plantRepo.getPlant("plant_tomato")?.status)
        }

    private fun samplePlant(
        id: String,
        name: String,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = "Solanum lycopersicum",
        genus = "Solanum",
        species = "lycopersicum",
        family = "Solanaceae",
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
        containerSuitable = true,
        fertilityRequirement = null,
        toxicity = null,
    )

    @Test
    fun `defaults seasonal guidance to southern hemisphere without active garden and retains cultivar selection across reactive updates`() =
        runTest(dispatcher) {
            val julyMillis =
                LocalDate
                    .of(2025, 7, 15)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            val clock = FakeClock(julyMillis)
            val emptyGardenRepo = FakeGardenRepository()
            val plantRepoNoGarden =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p_tom", "Tomato")),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "p_tom",
                                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 3,
                                startDay = null,
                                endMonth = 5,
                                endDay = null,
                                season = Season.SPRING,
                                hemisphere = Hemisphere.NORTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                )
            val writeNoGarden = FakePlantKnowledgeWriteRepository(plantRepoNoGarden)
            val txRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
                }
            val vmNoGarden =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "p_tom")),
                    plantRepository = plantRepoNoGarden,
                    writeRepository = writeNoGarden,
                    saveCustomCultivar = SaveCustomCultivar(plantRepoNoGarden, writeNoGarden, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepoNoGarden, writeNoGarden, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepoNoGarden, writeNoGarden, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = FakeProblemRepository(),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepoNoGarden),
                    observeActiveGarden = ObserveActiveGarden(emptyGardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(FakeGrowingSpaceRepository()),
                    evaluateSpaceRecommendations =
                        buildEvaluator(
                            emptyGardenRepo,
                            FakeGrowingSpaceRepository(),
                            plantRepoNoGarden,
                            writeNoGarden,
                            FakePlantInstanceRepository(),
                            FakeProblemRepository(),
                            clock,
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            assertEquals(
                Hemisphere.SOUTHERN,
                vmNoGarden.uiState.value.seasonalGuidance
                    ?.adaptationTargetHemisphere,
            )
            assertEquals(
                Hemisphere.NORTHERN,
                vmNoGarden.uiState.value.seasonalGuidance
                    ?.adaptationSourceHemisphere,
            )
            assertTrue(
                vmNoGarden.uiState.value.seasonalGuidance
                    ?.currentSeasonLabel
                    ?.contains("Winter") == true,
            )

            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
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
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "pot_1",
                            gardenId = "g1",
                            name = "Sunny Pot",
                            spaceType = GrowingSpaceType.CONTAINER,
                            status = RecordStatus.ACTIVE,
                            geometry = null,
                            lengthMetres = null,
                            widthMetres = null,
                            heightMetres = null,
                            diameterMetres = 0.4,
                            areaSquareMetres = null,
                            volumeCubicMetres = null,
                            description = null,
                            areaId = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p_tom", "Tomato").copy(containerSuitable = false)),
                    initialCultivars =
                        listOf(
                            Cultivar("cv_patio", "p_tom", "Patio", null, null, RecordStatus.ACTIVE, 1L, 1L),
                            Cultivar("cv_giant", "p_tom", "Giant", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                    initialProblemRelationships =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship(
                                plantId = "p_tom",
                                problemId = "prob_ref_aphid",
                                relationshipType = com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                cultivarId = null,
                                responseCharacteristic = null,
                                growthStage = null,
                                severity = ProblemSeverity.MODERATE,
                                reason = null,
                                sourceId = null,
                                confidence = null,
                                notes = "Use insecticidal soap",
                            ),
                        ),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride("cv_patio", containerSuitable = true),
                            CultivarTraitOverride("cv_giant", containerSuitable = false),
                        ),
                )
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(
                        PlantInstance(
                            id = "pi_active",
                            gardenId = "g1",
                            plantId = "p_tom",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = "pot_1",
                            spatialObjectId = null,
                            name = null,
                            quantity = 1,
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
                    insert(
                        PlantInstance(
                            id = "pi_arch",
                            gardenId = "g1",
                            plantId = "p_tom",
                            status = RecordStatus.ARCHIVED,
                            cultivarId = null,
                            growingSpaceId = "pot_1",
                            spatialObjectId = null,
                            name = null,
                            quantity = 1,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = PlantInstanceLifecycle.REMOVED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 2L,
                        ),
                    )
                }
            val problemRepo =
                FakeProblemRepository().apply {
                    insert(
                        Problem(
                            id = "prob_ref_aphid",
                            gardenId = "g1",
                            name = "Aphids",
                            problemType = ProblemCategory.PEST,
                            status = ProblemStatus.SUSPECTED,
                            createdAt = 1L,
                            updatedAt = 1L,
                            severity = ProblemSeverity.MODERATE,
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
                    insert(
                        Problem(
                            id = "prob_active_aphid",
                            gardenId = "g1",
                            name = "Aphids",
                            problemType = ProblemCategory.PEST,
                            status = ProblemStatus.ACTIVE,
                            createdAt = 2L,
                            updatedAt = 2L,
                            severity = ProblemSeverity.MODERATE,
                            confidence = null,
                            recordStatus = RecordStatus.ACTIVE,
                            description = "Curled new shoots",
                            areaId = null,
                            growingSpaceId = "pot_1",
                            plantInstanceId = "pi_active",
                            notes = null,
                            priority = null,
                        ),
                    )
                    insert(
                        Problem(
                            id = "prob_arch_mite",
                            gardenId = "g1",
                            name = "Archived Mite",
                            problemType = ProblemCategory.PEST,
                            status = ProblemStatus.ACTIVE,
                            createdAt = 3L,
                            updatedAt = 3L,
                            severity = ProblemSeverity.MINOR,
                            confidence = null,
                            recordStatus = RecordStatus.ACTIVE,
                            description = "Should be ignored because instance is archived",
                            areaId = null,
                            growingSpaceId = "pot_1",
                            plantInstanceId = "pi_arch",
                            notes = null,
                            priority = null,
                        ),
                    )
                }
            val vm =
                PlantDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_DETAIL_ARG_PLANT_ID to "p_tom")),
                    plantRepository = plantRepo,
                    writeRepository = writeRepo,
                    saveCustomCultivar = SaveCustomCultivar(plantRepo, writeRepo, FakeIdGenerator(), clock, txRunner),
                    deletePlantUseCase = DeletePlant(plantRepo, writeRepo, clock),
                    deleteCultivarUseCase = DeleteCultivar(plantRepo, writeRepo, clock),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = problemRepo,
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, writeRepo, piRepo, problemRepo, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            val aphidProblems =
                vm.uiState.value.commonProblems
                    .filter { it.title == "Aphids" }
            assertEquals(1, aphidProblems.size)
            assertTrue(aphidProblems.single().isReportedInGarden)
            assertEquals("Curled new shoots", aphidProblems.single().description)
            assertEquals("Use insecticidal soap", aphidProblems.single().prevention)
            assertTrue(
                vm.uiState.value.commonProblems
                    .none { it.title == "Archived Mite" },
            )

            vm.selectCultivarForSpace("pot_1", "cv_giant")
            testScheduler.advanceUntilIdle()
            assertEquals(
                "cv_giant",
                vm.uiState.value.spaceSuitabilities
                    .single()
                    .evaluation
                    ?.matchedCultivar
                    ?.id,
            )

            // Trigger a space update; selected cultivar must remain cv_giant.
            spaceRepo.updateFields(
                id = "pot_1",
                fields =
                    com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields(
                        name = "Sunny Pot Renamed",
                        spaceType = GrowingSpaceType.CONTAINER,
                        description = null,
                        lengthMetres = null,
                        widthMetres = null,
                        heightMetres = null,
                        diameterMetres = 0.5,
                        areaSquareMetres = null,
                        volumeCubicMetres = null,
                        notes = null,
                    ),
                updatedAt = 2L,
            )
            testScheduler.advanceUntilIdle()
            assertEquals(
                "Sunny Pot Renamed",
                vm.uiState.value.spaceSuitabilities
                    .single()
                    .spaceName,
            )
            assertEquals(
                "cv_giant",
                vm.uiState.value.spaceSuitabilities
                    .single()
                    .evaluation
                    ?.matchedCultivar
                    ?.id,
            )
        }
}
