package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.PlantExportScope
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemResponse
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlantTransferAuditRegressionTest {
    private val txRunner =
        object : TransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }

    private fun brassicaRotationRepo() =
        FakeRotationGroupRepository(
            listOf(
                RotationGroup(
                    id = "rotationgroup_brassicaceae",
                    name = "Brassicas",
                    groupType = RotationGroupType.SYSTEM,
                    status = RecordStatus.ACTIVE,
                    createdAt = 0L,
                    updatedAt = 0L,
                    gardenId = null,
                    description = null,
                ),
            ),
        )

    private fun makeImporter(
        plantRepo: FakePlantRepository,
        writeRepo: FakePlantKnowledgeWriteRepository,
        rotationRepo: FakeRotationGroupRepository = brassicaRotationRepo(),
        sourceRepo: FakeSourceRepository = FakeSourceRepository(),
        problemRepo: FakeProblemRepository = FakeProblemRepository(),
    ) = ImportPlantKnowledge(
        plantRepository = plantRepo,
        writeRepository = writeRepo,
        idGenerator = FakeIdGenerator(),
        clock = FakeClock(5_000L),
        transactionRunner = txRunner,
        rotationGroupRepository = rotationRepo,
        sourceRepository = sourceRepo,
        problemRepository = problemRepo,
    )

    @Test
    fun `starter json and csv templates validate cleanly with zero errors or warnings and southern hemisphere tags`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer = makeImporter(plantRepo, writeRepo)

            val jsonPreview = importer.inspect(PlantPackSerializer.starterTemplateJson(), PlantImportFormat.JSON_PACK)
            assertTrue(jsonPreview.isValid) { "Starter JSON issues: ${jsonPreview.issues}" }
            assertTrue(jsonPreview.issues.isEmpty()) { "Unexpected starter JSON warnings: ${jsonPreview.issues}" }
            val jsonEntry = jsonPreview.candidates.single().entry
            assertTrue(jsonEntry.aliases.any { it.language == "af" })
            assertTrue(jsonEntry.temporalFacts.all { it.hemisphere == Hemisphere.SOUTHERN })
            assertTrue(
                jsonEntry.multiValues.any {
                    it is PlantMultiValue.Rotation && it.rotationGroupId == "rotationgroup_brassicaceae"
                },
            )
            assertEquals(1, jsonPreview.sources.size)

            val csvPreview = importer.inspect(PlantCsvCodec.starterTemplateCsv(), PlantImportFormat.CSV_SPREADSHEET)
            assertTrue(csvPreview.isValid) { "Starter CSV issues: ${csvPreview.issues}" }
            assertTrue(csvPreview.issues.isEmpty()) { "Unexpected starter CSV warnings: ${csvPreview.issues}" }
            val csvEntry = csvPreview.candidates.single().entry
            assertTrue(csvEntry.aliases.any { it.language == "af" && it.alias == "Wilde Roeket" })
            assertTrue(csvEntry.temporalFacts.all { it.hemisphere == Hemisphere.SOUTHERN && it.season != null })
            assertTrue(
                csvEntry.multiValues.any {
                    it is PlantMultiValue.Rotation && it.rotationGroupId == "rotationgroup_brassicaceae"
                },
            )
        }

    @Test
    fun `merge custom plant preserves all six tolerance and fertility fields and avoids duplicating cultivars`() =
        runTest {
            val existing = blankPlant("plant_borage", "Borage", DataOrigin.USER_CREATED)
            val existingCv =
                Cultivar(
                    id = "cv_alba",
                    plantId = "plant_borage",
                    name = "Alba",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(existing), initialCultivars = listOf(existingCv))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer = makeImporter(plantRepo, writeRepo)

            val incoming =
                existing.copy(
                    shadeTolerance = ShadeTolerance.HIGH,
                    heatTolerance = HeatTolerance.TOLERANT,
                    droughtTolerance = DroughtTolerance.HIGH,
                    salinityTolerance = SalinityTolerance.SENSITIVE,
                    waterloggingTolerance = WaterloggingTolerance.VERY_LOW,
                    fertilityRequirement = FertilityRequirement.LOW,
                )
            val incomingCv = existingCv.copy(id = "cv_alba_alt", name = "alba", description = "White blossoms")
            val json = PlantPackSerializer.serialize(PlantPack(entries = listOf(PlantPackEntry(incoming, cultivars = listOf(incomingCv)))))
            val preview = importer.inspect(json, PlantImportFormat.JSON_PACK)
            val report = importer.apply(preview, mapOf(preview.candidates.single().key to ImportConflictChoice.MERGE))

            val merged = plantRepo.getPlant("plant_borage")!!
            assertEquals(ShadeTolerance.HIGH, merged.shadeTolerance)
            assertEquals(HeatTolerance.TOLERANT, merged.heatTolerance)
            assertEquals(DroughtTolerance.HIGH, merged.droughtTolerance)
            assertEquals(SalinityTolerance.SENSITIVE, merged.salinityTolerance)
            assertEquals(WaterloggingTolerance.VERY_LOW, merged.waterloggingTolerance)
            assertEquals(FertilityRequirement.LOW, merged.fertilityRequirement)
            assertEquals(1, plantRepo.getAllCultivars().size)
            assertEquals(0, report.importedCultivars)
            assertEquals("White blossoms", plantRepo.getCultivar("cv_alba")?.description)
        }

    @Test
    fun `built-in merge protects existing facts and notes while adding missing ones`() =
        runTest {
            val builtIn = blankPlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)
            val origNote = PlantNote("plant_tomato", PlantNoteKind.WATERING, "Built-in watering")
            val origFact =
                PlantNumericFact("plant_tomato", PlantNumericFactKind.SPACING, 45.0, 60.0, 50.0, QuantityUnit.CENTIMETRE, null)
            val origTemp =
                PlantTemporalFact(
                    "plant_tomato",
                    PlantTemporalFactKind.SOWING_PERIOD,
                    8,
                    null,
                    11,
                    null,
                    Season.SPRING,
                    Hemisphere.SOUTHERN,
                    GeographicScope.HEMISPHERE,
                    null,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(builtIn),
                    initialNotes = listOf(origNote),
                    initialNumericFacts = listOf(origFact),
                    initialTemporalFacts = listOf(origTemp),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer = makeImporter(plantRepo, writeRepo)

            val incomingEntry =
                PlantPackEntry(
                    plant = builtIn.copy(dataOrigin = DataOrigin.USER_IMPORTED),
                    notes =
                        listOf(
                            PlantNote("plant_tomato", PlantNoteKind.WATERING, "Overwrite attempt"),
                            PlantNote("plant_tomato", PlantNoteKind.CULINARY_USES, "Fresh salads"),
                        ),
                    numericFacts =
                        listOf(
                            PlantNumericFact("plant_tomato", PlantNumericFactKind.SPACING, 10.0, 10.0, 10.0, QuantityUnit.CENTIMETRE, null),
                        ),
                    temporalFacts =
                        listOf(
                            PlantTemporalFact(
                                "plant_tomato",
                                PlantTemporalFactKind.SOWING_PERIOD,
                                1,
                                null,
                                2,
                                null,
                                Season.SUMMER,
                                Hemisphere.NORTHERN,
                                null,
                                null,
                            ),
                        ),
                )
            val preview = importer.inspect(PlantPackSerializer.serialize(PlantPack(entries = listOf(incomingEntry))))
            importer.apply(preview, mapOf(preview.candidates.single().key to ImportConflictChoice.MERGE))

            val notes = plantRepo.observeNotesForPlant("plant_tomato").first()
            assertEquals("Built-in watering", notes.first { it.noteKind == PlantNoteKind.WATERING }.text)
            assertEquals("Fresh salads", notes.first { it.noteKind == PlantNoteKind.CULINARY_USES }.text)
            assertEquals(
                50.0,
                plantRepo
                    .observeNumericFactsForPlant("plant_tomato")
                    .first()
                    .single()
                    .typicalValue,
            )
            assertEquals(
                Hemisphere.SOUTHERN,
                plantRepo
                    .observeTemporalFactsForPlant("plant_tomato")
                    .first()
                    .single()
                    .hemisphere,
            )
        }

    @Test
    fun `json decoder rejects negative override metrics and warns on csv plant disease_resistance_notes and cultivar-only db lookup`() =
        runTest {
            val badJson =
                """
                {
                  "format": "mytuin_plant_pack",
                  "version": 1,
                  "origin": "user_created",
                  "plants": [
                    {
                      "plant": { "id": "plant_x", "canonicalName": "Test" },
                      "cultivars": [{ "id": "cv_x", "name": "Compact" }],
                      "cultivarOverrides": [{ "cultivarId": "cv_x", "daysToMaturityTypical": -5, "spacingCm": -10 }]
                    }
                  ]
                }
                """.trimIndent()
            val badResult = PlantPackParser.parse(badJson)
            assertNull(badResult.pack)
            assertTrue(badResult.issues.any { it.path.contains("daysToMaturityTypical") })
            assertTrue(badResult.issues.any { it.path.contains("spacingCm") })

            val plantRepo = FakePlantRepository(initialPlants = listOf(blankPlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer = makeImporter(plantRepo, writeRepo)

            val warnCsv =
                """
                row_type,parent_plant,canonical_name,disease_resistance_notes,days_to_maturity_typical,mature_width_cm,rotation_group
                plant,,Mystery Herb,Blight tolerant,,,brassicas
                cultivar,plant_tomato,Moneymaker,Verticillium tolerant,75,60,
                """.trimIndent()
            val preview = importer.inspect(warnCsv, PlantImportFormat.CSV_SPREADSHEET)
            assertTrue(preview.isValid)
            assertTrue(preview.issues.any { it.severity == IssueSeverity.WARNING && it.path.contains("disease_resistance_notes") })
            assertTrue(preview.issues.any { it.severity == IssueSeverity.WARNING && it.path.contains("rotation_group") })
            val tomatoCandidate = preview.candidates.first { it.existingPlant?.id == "plant_tomato" }
            assertEquals(
                "Moneymaker",
                tomatoCandidate.entry.cultivars
                    .single()
                    .name,
            )
            assertEquals(
                75,
                tomatoCandidate.entry.cultivarOverrides
                    .single()
                    .daysToMaturityTypical,
            )
            assertEquals(
                60.0,
                tomatoCandidate.entry.cultivarOverrides
                    .single()
                    .matureWidthCm,
            )
        }

    @Test
    fun `v2 plant pack round-trips sources plantSources relationships and problemRelationships and warns on missing refs`() =
        runTest {
            val src =
                Source(
                    id = "src_arc",
                    sourceType = SourceType.RESEARCH,
                    status = SourceStatus.VERIFIED,
                    createdAt = 100L,
                    title = "Vegetable Handbook",
                    authorOrOrganisation = "ARC",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = GeographicScope.COUNTRY,
                    hemisphere = Hemisphere.SOUTHERN,
                    context = "za",
                    notes = null,
                )
            val p1 = blankPlant("plant_a", "Basil", DataOrigin.USER_CREATED)
            val p2 = blankPlant("plant_b", "Tomato", DataOrigin.USER_CREATED)
            val prob =
                Problem(
                    id = "prob_aphids",
                    gardenId = "g1",
                    name = "Aphids",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    severity = ProblemSeverity.MINOR,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = null,
                    priority = null,
                )
            val sourcePlantRepo =
                FakePlantRepository(
                    initialPlants = listOf(p1, p2),
                    initialSources = listOf(PlantSource("plant_a", "src_arc", SourceRelationship.SUMMARISED, "Spacing")),
                    initialRelationships =
                        listOf(
                            PlantRelationship(
                                "plant_a",
                                "plant_b",
                                PlantRelationshipType.COMPANION,
                                "moderate",
                                "Aroma",
                                "src_arc",
                                Confidence.LOW,
                                null,
                            ),
                            PlantRelationship("plant_a", "plant_missing", PlantRelationshipType.AVOID, null, null, null, null, null),
                        ),
                    initialProblemRelationships =
                        listOf(
                            PlantProblemRelationship(
                                "plant_a",
                                "prob_aphids",
                                PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                null,
                                ProblemResponse.MODERATELY_SUSCEPTIBLE,
                                GrowthStage.VEGETATIVE,
                                ProblemSeverity.MINOR,
                                null,
                                "src_arc",
                                Confidence.LOW,
                                null,
                            ),
                        ),
                )
            val sourceWriteRepo = FakePlantKnowledgeWriteRepository(sourcePlantRepo)
            val srcRepo = FakeSourceRepository().also { it.insert(src) }
            val json =
                ExportPlantKnowledge(sourcePlantRepo, sourceWriteRepo, srcRepo)
                    .invoke(PlantExportScope.CUSTOM_ONLY, PlantImportFormat.JSON_PACK)
                    .getOrThrow()
                    .second

            val targetPlantRepo = FakePlantRepository()
            val targetWriteRepo = FakePlantKnowledgeWriteRepository(targetPlantRepo)
            val targetSrcRepo = FakeSourceRepository()
            val targetProbRepo = FakeProblemRepository().also { it.insert(prob) }
            val importer = makeImporter(targetPlantRepo, targetWriteRepo, sourceRepo = targetSrcRepo, problemRepo = targetProbRepo)

            val preview = importer.inspect(json, PlantImportFormat.JSON_PACK)
            assertTrue(preview.isValid)
            val report = importer.apply(preview, emptyMap())
            assertEquals(1, report.importedSources)
            assertEquals(1, report.importedPlantSources)
            assertEquals(1, report.importedRelationships)
            assertEquals(1, report.importedProblemRelationships)
            assertTrue(report.warnings.any { it.contains("plant_missing") })
            assertNotNull(targetSrcRepo.getSource("src_arc"))
            assertFalse(PlantSchemaGuide.generateMarkdown(listOf("rotationgroup_brassicaceae")).isBlank())
        }

    private fun blankPlant(
        id: String,
        name: String,
        origin: DataOrigin,
    ): Plant =
        Plant(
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
            containerSuitable = null,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = origin,
        )

    @Test
    fun `export and import exclude archived records and allocate fresh ids when archived ids collide`() =
        runTest {
            val activePlant = blankPlant("plant_custom_active", "Lemon Verbena", DataOrigin.USER_CREATED)
            val archivedPlant =
                blankPlant("plant_custom_archived", "Retired Mint", DataOrigin.USER_CREATED)
                    .copy(status = RecordStatus.ARCHIVED)
            val activeCv =
                Cultivar(
                    id = "cv_verbena_1",
                    plantId = "plant_custom_active",
                    name = "Standard",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val archivedCv =
                activeCv.copy(
                    id = "cv_verbena_arch",
                    name = "Archived Strain",
                    status = RecordStatus.ARCHIVED,
                )
            val sourceRepo =
                FakePlantRepository(
                    initialPlants = listOf(activePlant, archivedPlant),
                    initialCultivars = listOf(activeCv, archivedCv),
                )
            val sourceWrite = FakePlantKnowledgeWriteRepository(sourceRepo)
            val (_, json) =
                ExportPlantKnowledge(sourceRepo, sourceWrite, FakeSourceRepository())
                    .invoke(PlantExportScope.CUSTOM_ONLY, PlantImportFormat.JSON_PACK)
                    .getOrThrow()

            val exportedPack = PlantPackParser.parse(json).pack!!
            assertEquals(listOf("plant_custom_active"), exportedPack.entries.map { it.plant.id })
            assertEquals(
                listOf("cv_verbena_1"),
                exportedPack.entries
                    .single()
                    .cultivars
                    .map { it.id },
            )

            val targetRepo =
                FakePlantRepository(
                    initialPlants = listOf(activePlant.copy(status = RecordStatus.ARCHIVED)),
                    initialCultivars = listOf(activeCv.copy(status = RecordStatus.ARCHIVED)),
                )
            val targetWrite = FakePlantKnowledgeWriteRepository(targetRepo)
            val importer = makeImporter(targetRepo, targetWrite)

            val preview = importer.inspect(json, PlantImportFormat.JSON_PACK)
            assertTrue(preview.isValid)
            assertTrue(preview.candidates.all { it.existingPlant == null })

            val report = importer.apply(preview, emptyMap())
            assertEquals(1, report.importedPlants)
            assertEquals(1, report.importedCultivars)
            assertEquals(RecordStatus.ARCHIVED, targetRepo.getPlant("plant_custom_active")?.status)
            assertEquals(RecordStatus.ARCHIVED, targetRepo.getCultivar("cv_verbena_1")?.status)

            val insertedPlant = targetRepo.observePlants().first().single { it.status == RecordStatus.ACTIVE }
            assertFalse(insertedPlant.id == "plant_custom_active")
            val insertedCultivar = targetRepo.observeCultivarsForPlant(insertedPlant.id).first().single()
            assertFalse(insertedCultivar.id == "cv_verbena_1")
            assertEquals("Standard", insertedCultivar.name)
        }

    @Test
    fun `plant pack import preserves cultivar iconKey on write and merge and deduplicates duplicate names`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer = makeImporter(plantRepo, writeRepo)

            val newPlant = blankPlant("plant_chili", "Chili Pepper", DataOrigin.USER_IMPORTED)
            val cv1 =
                Cultivar(
                    id = "cv_jal_1",
                    plantId = newPlant.id,
                    name = "Jalapeno",
                    description = "First",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    dataOrigin = DataOrigin.USER_IMPORTED,
                    iconKey = "chili",
                )
            val cv2 = cv1.copy(id = "cv_jal_2", name = "jalapeno", description = "Second", iconKey = "pepper")
            val json = PlantPackSerializer.serialize(PlantPack(entries = listOf(PlantPackEntry(newPlant, cultivars = listOf(cv1, cv2)))))
            val preview = importer.inspect(json, PlantImportFormat.JSON_PACK)
            val report = importer.apply(preview, emptyMap())

            assertEquals(2, report.importedCultivars)
            assertTrue(report.warnings.any { it.contains("Renamed duplicate cultivar") })
            val stored = plantRepo.observeCultivarsForPlant(newPlant.id).first()
            assertEquals(2, stored.size)
            assertEquals("chili", stored.first { it.id == "cv_jal_1" }.iconKey)
            assertEquals("pepper", stored.first { it.id == "cv_jal_2" }.iconKey)
            assertEquals("jalapeno (2)", stored.first { it.id == "cv_jal_2" }.name)

            // Merge with null iconKey preserves existing iconKey; non-null iconKey updates it
            val mergeCv1 = cv1.copy(iconKey = null, description = "Updated desc")
            val mergeCv2 = cv2.copy(name = "Jalapeno", iconKey = "hot_pepper")
            val mergeJson =
                PlantPackSerializer.serialize(
                    PlantPack(entries = listOf(PlantPackEntry(newPlant, cultivars = listOf(mergeCv1, mergeCv2)))),
                )
            val mergePreview = importer.inspect(mergeJson, PlantImportFormat.JSON_PACK)
            val mergeReport = importer.apply(mergePreview, mapOf(mergePreview.candidates.single().key to ImportConflictChoice.MERGE))

            assertTrue(mergeReport.warnings.any { it.contains("Renamed merged cultivar") })
            assertEquals("chili", plantRepo.getCultivar("cv_jal_1")?.iconKey)
            assertEquals("Updated desc", plantRepo.getCultivar("cv_jal_1")?.description)
            assertEquals("hot_pepper", plantRepo.getCultivar("cv_jal_2")?.iconKey)
            assertEquals("Jalapeno (2)", plantRepo.getCultivar("cv_jal_2")?.name)
        }
}
