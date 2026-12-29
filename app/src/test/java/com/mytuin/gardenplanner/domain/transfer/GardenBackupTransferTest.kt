package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportGardenBackup
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportGardenBackup
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenBackupTransferTest {
    private val clock = FakeClock(1_700_000_000_000L)

    @Test
    fun complete_export_and_import_into_empty_db_preserves_all_entities_history_links_and_sources() =
        runTest {
            val source = Env(listOf(samplePlant("plant_tomato")))
            seedSourceGarden(source)

            val (bundle, json) = source.exporter("garden-1").getOrThrow()
            assertTrue(bundle.isComplete)
            assertTrue(json.contains(BACKUP_FORMAT))
            assertEquals(1, bundle.sources.size)
            assertEquals(1, bundle.growingSpaceHistory.size)
            assertEquals(1, bundle.spatialObjectHistory.size)
            assertEquals(1, bundle.plantInstanceHistory.size)
            assertEquals(1, bundle.problemObservations.size)
            assertEquals(1, bundle.experimentLinks.size)

            val target = Env(listOf(samplePlant("plant_tomato")))
            val preview = target.importer.inspect(json)
            assertTrue(preview.isValid)
            assertTrue(preview.isCompleteBackup)
            assertTrue(preview.collisions.isEmpty())

            val report = target.importer.apply(preview.bundle!!, ConflictPolicy.SKIP_EXISTING)
            assertEquals("garden-1", report.importedGardenId)
            assertEquals(1, target.growingSpaceRepo.snapshot().size)
            assertEquals(1, target.spaceHistoryRepo.snapshot().size)
            assertEquals(1, target.spatialObjectHistoryRepo.snapshot().size)
            assertEquals(1, target.plantInstanceRepo.snapshot().size)
            assertEquals(1, target.plantInstanceHistoryRepo.snapshot().size)
            assertEquals(1, target.sourceRepo.snapshot().size)
            assertEquals(
                "src-1",
                target.measurementRepo
                    .snapshot()
                    .single()
                    .sourceId,
            )
            assertEquals(1, target.observationRepo.snapshot().size)
            assertEquals(1, target.activityRepo.snapshot().size)
            assertEquals(
                ActivityDetail.Intervention(InterventionType.PEST_CONTROL),
                target.activityRepo
                    .snapshot()
                    .single()
                    .detail,
            )
            assertEquals(1, target.harvestRepo.snapshot().size)
            assertEquals(
                PreservationMethod.CANNING,
                target.harvestRepo
                    .snapshot()
                    .single()
                    .preservationMethod,
            )
            assertEquals(1, target.planRepo.snapshot().size)
            assertEquals(1, target.problemRepo.linksSnapshot().size)
            assertEquals(1, target.experimentRepo.linksSnapshot().size)
            assertEquals(1, target.prefRepo.getPreferences("garden-1").size)
        }

    @Test
    fun selective_export_marks_partial_and_new_copy_remaps_ids_and_links() =
        runTest {
            val source = Env(listOf(samplePlant("plant_tomato")))
            seedSourceGarden(source)

            val (fullBundle, fullJson) = source.exporter("garden-1").getOrThrow()
            assertTrue(fullBundle.isComplete)

            val fullPreview = source.importer.inspect(fullJson)
            val copyReport = source.importer.apply(fullPreview.bundle!!, ConflictPolicy.IMPORT_AS_NEW_COPY)
            assertNotEquals("garden-1", copyReport.importedGardenId)
            assertEquals(2, source.gardenRepo.snapshot().size)
            assertEquals(2, source.growingSpaceRepo.snapshot().size)
            assertEquals(2, source.spaceHistoryRepo.snapshot().size)
            assertEquals(2, source.spatialObjectHistoryRepo.snapshot().size)
            assertEquals(2, source.plantInstanceHistoryRepo.snapshot().size)
            assertEquals(2, source.problemRepo.linksSnapshot().size)
            assertEquals(2, source.experimentRepo.linksSnapshot().size)
            assertEquals(1, source.sourceRepo.snapshot().size)

            val copiedExpLink = source.experimentRepo.linksSnapshot().last()
            assertNotEquals("exp-1", copiedExpLink.experimentId)
            assertNotEquals("obs-1", copiedExpLink.linkedId)

            val (partialBundle, partialJson) =
                source.exporter("garden-1", setOf(BackupSection.SPATIAL_LAYOUT)).getOrThrow()
            assertFalse(partialBundle.isComplete)
            assertTrue(partialBundle.warningNote != null)
            val partialPreview = source.importer.inspect(partialJson)
            assertFalse(partialPreview.collisions.isEmpty())
        }

    @Test
    fun malformed_or_unknown_version_backup_fails_validation_cleanly() =
        runTest {
            val env = Env(emptyList())
            val badJson = """{"format":"wrong_format","formatVersion":99,"garden":{"id":"g1"}}"""
            val preview = env.importer.inspect(badJson)
            assertFalse(preview.isValid)
            assertTrue(preview.issues.isNotEmpty())
        }

    @Test
    fun custom_plants_cultivars_and_overrides_round_trip_with_garden_backup() =
        runTest {
            val customPlant = samplePlant("plant_custom_1", origin = DataOrigin.USER_CREATED)
            val customCultivar =
                Cultivar(
                    id = "cult_custom_1",
                    plantId = "plant_custom_1",
                    name = "Heirloom Gold",
                    description = "Golden fruit",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val source =
                Env(
                    plants = listOf(customPlant),
                    cultivars = listOf(customCultivar),
                    notes = listOf(PlantNote("plant_custom_1", PlantNoteKind.OTHER_MAINTENANCE, "Stake early")),
                    overrides = listOf(CultivarTraitOverride("cult_custom_1", daysToMaturityTypical = 72)),
                )
            seedSourceGarden(source)
            source.plantInstanceRepo.insert(
                PlantInstance(
                    id = "inst-custom",
                    gardenId = "garden-1",
                    plantId = "plant_custom_1",
                    status = RecordStatus.ACTIVE,
                    cultivarId = "cult_custom_1",
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = "Heirloom Gold",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = KnownDate(LocalDate.of(2026, 5, 1)),
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = null,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )

            val (bundle, json) = source.exporter("garden-1").getOrThrow()
            assertEquals(listOf("plant_custom_1"), bundle.customPlants.map { it.id })
            assertEquals(listOf("cult_custom_1"), bundle.customCultivars.map { it.id })
            assertEquals(1, bundle.customCultivarOverrides.size)
            assertEquals(1, bundle.customPlantNotes.size)

            val target = Env(listOf(samplePlant("plant_tomato")))
            val preview = target.importer.inspect(json)
            assertTrue(preview.isValid)
            assertTrue(preview.missingPlantReferences.isEmpty())

            target.importer.apply(preview.bundle!!, ConflictPolicy.SKIP_EXISTING)
            assertEquals("Tomato", target.plantRepo.getPlant("plant_custom_1")?.canonicalName)
            assertEquals(72, target.writeRepo.getCultivarOverride("cult_custom_1")?.daysToMaturityTypical)
            assertEquals(1, target.plantRepo.getAllCultivars().size)
        }

    @Test
    fun missing_plant_reference_supports_placeholder_creation_and_remapping() =
        runTest {
            val source = Env(listOf(samplePlant("plant_rare")))
            seedSourceGarden(source)
            // Make plant_rare only present in source instance by replacing target catalog with Tomato
            val (_, json) = source.exporter("garden-1").getOrThrow()
            val bundleWithMissing =
                GardenBackupParser.parse(json).bundle!!.let { b ->
                    b.copy(
                        plantInstances =
                            b.plantInstances.map { inst ->
                                inst.copy(plantId = "plant_rare_missing", name = "Rare Bean")
                            },
                    )
                }
            val missingJson = GardenBackupSerializer.serialize(bundleWithMissing)

            val targetPlaceholder = Env(listOf(samplePlant("plant_tomato")))
            val preview1 = targetPlaceholder.importer.inspect(missingJson)
            assertEquals(1, preview1.missingPlantReferences.size)
            assertEquals("plant_rare_missing", preview1.missingPlantReferences.single().plantId)

            targetPlaceholder.importer.apply(
                bundle = preview1.bundle!!,
                policy = ConflictPolicy.SKIP_EXISTING,
                missingPlantResolutions =
                    mapOf(
                        "plant_rare_missing" to MissingPlantResolution(MissingPlantAction.CREATE_PLACEHOLDER),
                    ),
            )
            assertEquals("Rare Bean", targetPlaceholder.plantRepo.getPlant("plant_rare_missing")?.canonicalName)
            assertEquals(1, targetPlaceholder.plantInstanceRepo.snapshot().size)

            val targetMap = Env(listOf(samplePlant("plant_tomato")))
            val preview2 = targetMap.importer.inspect(missingJson)
            targetMap.importer.apply(
                bundle = preview2.bundle!!,
                policy = ConflictPolicy.SKIP_EXISTING,
                missingPlantResolutions =
                    mapOf(
                        "plant_rare_missing" to MissingPlantResolution(MissingPlantAction.MAP_TO_EXISTING, "plant_tomato"),
                    ),
            )
            assertEquals(
                "plant_tomato",
                targetMap.plantInstanceRepo
                    .snapshot()
                    .single()
                    .plantId,
            )
        }

    @Test
    fun skip_existing_preserves_custom_plant_children_and_clears_missing_optional_refs_with_warnings() =
        runTest {
            val existingCustom = samplePlant("plant_custom_1", origin = DataOrigin.USER_CREATED)
            val env =
                Env(
                    plants = listOf(existingCustom),
                    notes = listOf(PlantNote("plant_custom_1", PlantNoteKind.OTHER_MAINTENANCE, "Keep existing note")),
                )
            val incomingBundle =
                GardenBackupBundle(
                    isComplete = false,
                    exportedAt = 1000L,
                    includedSections = setOf(BackupSection.PLANTS, BackupSection.RECORDS_AND_SOIL),
                    warningNote = null,
                    garden =
                        Garden(
                            id = "g-partial",
                            name = "Partial Yard",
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
                    growingSpaces = emptyList(),
                    spatialObjects = emptyList(),
                    plantInstances =
                        listOf(
                            PlantInstance(
                                id = "inst-partial",
                                gardenId = "g-partial",
                                plantId = "plant_custom_1",
                                status = RecordStatus.ACTIVE,
                                cultivarId = null,
                                growingSpaceId = "space-missing",
                                spatialObjectId = null,
                                name = "Custom Crop",
                                quantity = 1,
                                plannedDate = null,
                                plantedDate = null,
                                expectedEndDate = null,
                                removedDate = null,
                                plantingStock = null,
                                lifecycle = null,
                                geometry = null,
                                notes = null,
                                createdAt = 1000L,
                                updatedAt = 1000L,
                            ),
                        ),
                    soilRecords = emptyList(),
                    measurements =
                        listOf(
                            Measurement(
                                id = "meas-partial",
                                gardenId = "g-partial",
                                property = MeasurementProperty.PH,
                                value = 6.5,
                                unit = QuantityUnit.PH,
                                measuredAt = KnownDate(LocalDate.of(2026, 5, 1)),
                                confidence = Confidence.HIGH,
                                createdAt = 1000L,
                                areaId = null,
                                growingSpaceId = "space-missing",
                                spatialObjectId = null,
                                plantInstanceId = null,
                                sourceId = "src-missing",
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
                    sources = emptyList(),
                    customPlants = listOf(existingCustom.copy(canonicalName = "Overwritten")),
                    customPlantNotes = listOf(PlantNote("plant_custom_1", PlantNoteKind.OTHER_MAINTENANCE, "Overwritten note")),
                    customCultivarOverrides = listOf(CultivarTraitOverride("cult-missing", daysToMaturityTypical = 60)),
                )

            val report = env.importer.apply(incomingBundle, ConflictPolicy.SKIP_EXISTING)
            assertEquals(1, report.skippedCounts["Custom plants"])
            assertEquals("Tomato", env.plantRepo.getPlant("plant_custom_1")?.canonicalName)
            assertEquals(
                listOf("Keep existing note"),
                env.writeRepo
                    .getAllNotes()
                    .filter { it.plantId == "plant_custom_1" }
                    .map { it.text },
            )
            assertEquals(
                null,
                env.plantInstanceRepo
                    .snapshot()
                    .single()
                    .growingSpaceId,
            )
            assertEquals(
                null,
                env.measurementRepo
                    .snapshot()
                    .single()
                    .sourceId,
            )
            assertTrue(report.warnings.any { it.contains("cult-missing") })
            assertTrue(report.warnings.any { it.contains("space-missing") })
        }

    @Test
    fun malformed_known_date_and_geometry_emit_error_issues_and_fail_preview() =
        runTest {
            val source = Env(listOf(samplePlant("plant_tomato")))
            seedSourceGarden(source)
            val (_, validJson) = source.exporter("garden-1").getOrThrow()

            val badDateJson = validJson.replace("\"2026-05-01\"", "\"2026-13-40\"")
            assertNotEquals(validJson, badDateJson)
            val datePreview = source.importer.inspect(badDateJson)
            assertFalse(datePreview.isValid)
            assertEquals(null, datePreview.bundle)
            assertTrue(datePreview.issues.any { it.severity == IssueSeverity.ERROR })

            val badGeomJson =
                validJson.replace(
                    "\"type\":\"point\"",
                    "\"type\":\"triangle\"",
                )
            assertNotEquals(validJson, badGeomJson)
            val geomPreview = source.importer.inspect(badGeomJson)
            assertFalse(geomPreview.isValid)
            assertEquals(null, geomPreview.bundle)
            assertTrue(geomPreview.issues.any { it.severity == IssueSeverity.ERROR })
        }

    @Test
    fun complete_backup_round_trips_rotation_groups_relationships_problem_links_and_plant_sources() =
        runTest {
            val customPlantA = samplePlant("plant_custom_1", origin = DataOrigin.USER_CREATED)
            val customPlantB = samplePlant("plant_custom_2", origin = DataOrigin.USER_CREATED).copy(canonicalName = "Companion Herb")
            val userGroup =
                RotationGroup(
                    id = "rotgrp-custom-1",
                    name = "Nightshades Custom",
                    groupType = RotationGroupType.USER_DEFINED,
                    status = RecordStatus.ACTIVE,
                    gardenId = "garden-1",
                    description = "Custom rotation group",
                    createdAt = 1000L,
                    updatedAt = 1000L,
                )
            val source =
                Env(
                    plants = listOf(customPlantA, customPlantB),
                    multiValues = listOf(PlantMultiValue.Rotation("plant_custom_1", "rotgrp-custom-1", "Rotate 3 yrs")),
                    relationships =
                        listOf(
                            PlantRelationship(
                                plantId = "plant_custom_1",
                                relatedPlantId = "plant_custom_2",
                                relationshipType = PlantRelationshipType.COMPANION,
                                strength = "strong",
                                reason = "Pest deterrence",
                                sourceId = "src-1",
                                confidence = Confidence.HIGH,
                                notes = null,
                            ),
                        ),
                    problemRelationships =
                        listOf(
                            PlantProblemRelationship(
                                plantId = "plant_custom_1",
                                cultivarId = null,
                                problemId = "prob-1",
                                relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                                responseCharacteristic = null,
                                growthStage = null,
                                severity = null,
                                reason = "Observed curl",
                                sourceId = "src-1",
                                confidence = Confidence.MODERATE,
                                notes = null,
                            ),
                        ),
                    plantSources =
                        listOf(
                            PlantSource(
                                plantId = "plant_custom_1",
                                sourceId = "src-1",
                                sourceRelationship = SourceRelationship.ADAPTED,
                                notes = "Local manual",
                            ),
                        ),
                )
            source.rotationGroupRepo.upsertGroup(userGroup)
            seedSourceGarden(source)
            source.plantInstanceRepo.insert(
                PlantInstance(
                    id = "inst-custom-rot",
                    gardenId = "garden-1",
                    plantId = "plant_custom_1",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = "Custom Tomato",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = KnownDate(LocalDate.of(2026, 5, 1)),
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = null,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )

            val (bundle, json) = source.exporter("garden-1").getOrThrow()
            assertEquals(listOf("rotgrp-custom-1"), bundle.customRotationGroups.map { it.id })
            assertEquals(1, bundle.customPlantRelationships.size)
            assertEquals(1, bundle.customPlantProblemRelationships.size)
            assertEquals(1, bundle.customPlantSources.size)

            val target = Env(plants = listOf(samplePlant("plant_tomato")))
            val preview = target.importer.inspect(json)
            assertTrue(preview.isValid)
            target.importer.apply(preview.bundle!!, ConflictPolicy.SKIP_EXISTING)

            assertEquals(listOf("rotgrp-custom-1"), target.rotationGroupRepo.getAllGroups().map { it.id })
            assertEquals(1, target.plantRepo.getAllRelationships().size)
            assertEquals(
                "plant_custom_2",
                target.plantRepo
                    .getAllRelationships()
                    .single()
                    .relatedPlantId,
            )
            assertEquals(1, target.plantRepo.getAllProblemRelationships().size)
            assertEquals(
                "prob-1",
                target.plantRepo
                    .getAllProblemRelationships()
                    .single()
                    .problemId,
            )
            val plantSources = target.plantRepo.observeSourcesForPlant("plant_custom_1").first()
            assertEquals(1, plantSources.size)
            assertEquals(SourceRelationship.ADAPTED, plantSources.single().sourceRelationship)
        }

    @Test
    fun import_as_new_copy_remaps_rotation_groups_contexts_and_inbox_rule_ids() =
        runTest {
            val customPlant = samplePlant("plant_custom_1", origin = DataOrigin.USER_CREATED)
            val userGroup =
                RotationGroup(
                    id = "rotgrp-custom-1",
                    name = "Nightshades Custom",
                    groupType = RotationGroupType.USER_DEFINED,
                    status = RecordStatus.ACTIVE,
                    gardenId = "garden-1",
                    description = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                )
            val source =
                Env(
                    plants = listOf(samplePlant("plant_tomato"), customPlant),
                    multiValues = listOf(PlantMultiValue.Rotation("plant_custom_1", "rotgrp-custom-1", null)),
                )
            source.rotationGroupRepo.upsertGroup(userGroup)
            seedSourceGarden(source)
            source.plantInstanceRepo.insert(
                PlantInstance(
                    id = "inst-custom-copy",
                    gardenId = "garden-1",
                    plantId = "plant_custom_1",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = "Custom Tomato",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = null,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            source.recRepo.insertRecommendation(
                Recommendation(
                    id = "rec-1",
                    gardenId = "garden-1",
                    createdAt = 1000L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "plant_custom_1",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "recommended",
                    expiresAt = null,
                    context = "growing_space:space-1",
                    notes = null,
                ),
            )
            val ruleIds =
                listOf(
                    RefreshInboxItems.spaceConditionsRuleId("space-1"),
                    RefreshInboxItems.planOverdueRuleId("plan-1"),
                    RefreshInboxItems.rotationRuleId("space-1", "Solanaceae"),
                    RefreshInboxItems.companionConflictRuleId("space-1", "plant_custom_1", "plant_tomato"),
                    RefreshInboxItems.plantingWindowRuleId("plant_custom_1", 6),
                )
            ruleIds.forEachIndexed { idx, ruleId ->
                source.inboxRepo.insert(
                    InboxItem(
                        id = "inbox-$idx",
                        gardenId = "garden-1",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.NORMAL,
                        status = InboxItemStatus.PENDING,
                        createdAt = 1000L,
                        updatedAt = 1000L,
                        title = "Rule $idx",
                        description = null,
                        relatedEntityType = InboxItemRelatedEntityType.RECOMMENDATION,
                        relatedEntityId = ruleId,
                        dueAt = null,
                        mutedUntil = null,
                    ),
                )
            }

            val (_, json) = source.exporter("garden-1").getOrThrow()
            val preview = source.importer.inspect(json)
            val report = source.importer.apply(preview.bundle!!, ConflictPolicy.IMPORT_AS_NEW_COPY)
            val newGardenId = report.importedGardenId!!

            val groups = source.rotationGroupRepo.getAllGroups()
            assertEquals(2, groups.size)
            val copiedGroup = groups.first { it.id != "rotgrp-custom-1" }
            assertEquals(newGardenId, copiedGroup.gardenId)

            val copiedPlant =
                source.plantRepo
                    .observePlants()
                    .first()
                    .first { it.id != "plant_tomato" && it.id != "plant_custom_1" }
            val copiedRotMv =
                source.plantRepo
                    .getAllMultiValues()
                    .filterIsInstance<PlantMultiValue.Rotation>()
                    .first { it.plantId == copiedPlant.id }
            assertEquals(copiedGroup.id, copiedRotMv.rotationGroupId)

            val newSpaceId =
                source.growingSpaceRepo
                    .snapshot()
                    .first { it.gardenId == newGardenId }
                    .id
            val newPlanId =
                source.planRepo
                    .snapshot()
                    .first { it.gardenId == newGardenId }
                    .id
            val copiedRec = source.recRepo.recommendationsSnapshot().first { it.gardenId == newGardenId }
            assertEquals(copiedPlant.id, copiedRec.subjectId)
            assertEquals("growing_space:$newSpaceId", copiedRec.context)

            val copiedInboxRuleIds =
                source.inboxRepo
                    .snapshot()
                    .filter { it.gardenId == newGardenId }
                    .map { it.relatedEntityId }
                    .toSet()
            assertEquals(
                setOf(
                    RefreshInboxItems.spaceConditionsRuleId(newSpaceId),
                    RefreshInboxItems.planOverdueRuleId(newPlanId),
                    RefreshInboxItems.rotationRuleId(newSpaceId, "Solanaceae"),
                    RefreshInboxItems.companionConflictRuleId(newSpaceId, copiedPlant.id, "plant_tomato"),
                    RefreshInboxItems.plantingWindowRuleId(copiedPlant.id, 6),
                ),
                copiedInboxRuleIds,
            )
        }

    @Test
    fun skip_existing_preserves_existing_garden_and_plant_preferences() =
        runTest {
            val env = Env(listOf(samplePlant("plant_tomato")))
            seedSourceGarden(env)
            env.prefRepo.setPreference(
                GardenPreference("garden-1", GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY, GardenPriority.LOW),
            )
            env.prefRepo.addPlantPreference(
                GardenPlantPreference("garden-1", "plant_tomato", GardenPlantPreferenceKind.AVOID),
            )

            val (_, baseJson) = env.exporter("garden-1").getOrThrow()
            val incoming =
                GardenBackupParser.parse(baseJson).bundle!!.copy(
                    preferences =
                        listOf(
                            GardenPreference("garden-1", GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY, GardenPriority.CRITICAL),
                        ),
                    plantPreferences =
                        listOf(
                            GardenPlantPreference("garden-1", "plant_tomato", GardenPlantPreferenceKind.FAVOURITE),
                        ),
                )

            val report = env.importer.apply(incoming, ConflictPolicy.SKIP_EXISTING)
            assertEquals(1, report.skippedCounts["Preferences"])
            assertEquals(1, report.skippedCounts["Plant preferences"])
            assertEquals(
                GardenPriority.LOW,
                env.prefRepo.getPreference("garden-1", GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY)?.priority,
            )
            assertTrue(
                env.prefRepo
                    .getPlantPreferences("garden-1", GardenPlantPreferenceKind.AVOID)
                    .any { it.plantId == "plant_tomato" },
            )
            assertTrue(
                env.prefRepo
                    .getPlantPreferences("garden-1", GardenPlantPreferenceKind.FAVOURITE)
                    .none { it.plantId == "plant_tomato" },
            )
        }

    @Test
    fun import_as_new_copy_disambiguates_cultivar_names_and_warns_on_cleared_cultivar_ref() =
        runTest {
            val env = Env(listOf(samplePlant("plant_tomato")))
            seedSourceGarden(env)
            val customPlant = samplePlant("plant_custom_herb", origin = DataOrigin.USER_CREATED).copy(canonicalName = "Herb")
            val customCultivar =
                Cultivar(
                    id = "cv_herb_1",
                    plantId = customPlant.id,
                    name = "Sweet Leaf",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            env.writeRepo.upsertPlant(customPlant)
            env.writeRepo.upsertCultivar(customCultivar)
            val (_, baseJson) = env.exporter("garden-1").getOrThrow()
            val bundle = GardenBackupParser.parse(baseJson).bundle!!

            // Import into a DB where plant_custom_herb exists with a cultivar of the same name under a different ID
            val targetEnv = Env(listOf(samplePlant("plant_tomato")))
            targetEnv.writeRepo.upsertPlant(samplePlant("plant_tomato_target", origin = DataOrigin.USER_CREATED))
            val existingSameName =
                customCultivar.copy(
                    id = "cv_existing_diff_id",
                    plantId = "plant_tomato",
                    name = "Sweet Leaf",
                )
            targetEnv.writeRepo.upsertCultivar(existingSameName)

            val collidingBundle =
                bundle.copy(
                    customCultivars =
                        listOf(
                            customCultivar.copy(id = "cv_incoming_dup", plantId = "plant_tomato", name = "sweet leaf"),
                        ),
                    plantInstances =
                        bundle.plantInstances +
                            PlantInstance(
                                id = "inst_bad_cv",
                                gardenId = bundle.garden.id,
                                plantId = "plant_tomato",
                                cultivarId = "cv_missing_ref",
                                status = RecordStatus.ACTIVE,
                                growingSpaceId = null,
                                spatialObjectId = null,
                                name = "Mystery Tomato",
                                quantity = 1,
                                plannedDate = null,
                                plantedDate = null,
                                expectedEndDate = null,
                                removedDate = null,
                                plantingStock = null,
                                lifecycle = null,
                                geometry = null,
                                notes = null,
                                createdAt = 1000L,
                                updatedAt = 1000L,
                            ),
                )

            val report = targetEnv.importer.apply(collidingBundle, ConflictPolicy.IMPORT_AS_NEW_COPY)
            val tomatoCultivars = targetEnv.plantRepo.observeCultivarsForPlant("plant_tomato").first()
            assertEquals(2, tomatoCultivars.size)
            assertTrue(tomatoCultivars.any { it.name == "Sweet Leaf" })
            assertTrue(tomatoCultivars.any { it.name == "sweet leaf (2)" })
            assertTrue(report.warnings.any { it.contains("Renamed imported cultivar") })
            assertTrue(report.warnings.any { it.contains("cv_missing_ref") && it.contains("Mystery Tomato") })
        }

    private suspend fun seedSourceGarden(env: Env) {
        env.gardenRepo.insert(
            Garden(
                id = "garden-1",
                name = "Sunny Yard",
                description = "Main plot",
                countryCode = "NL",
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
        )
        env.sourceRepo.insert(
            Source(
                id = "src-1",
                sourceType = SourceType.EXTENSION_SERVICE,
                status = SourceStatus.VERIFIED,
                createdAt = 900L,
                title = "Soil Lab Guide",
                authorOrOrganisation = "Wageningen",
                publicationDate = null,
                accessDate = null,
                url = null,
                geographicScope = null,
                hemisphere = null,
                context = null,
                notes = null,
            ),
        )
        env.growingSpaceRepo.insert(
            GrowingSpace(
                id = "space-1",
                gardenId = "garden-1",
                name = "Bed A",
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
        )
        env.spaceHistoryRepo.seed(
            listOf(
                GrowingSpaceHistory(
                    id = "spaceh-1",
                    growingSpaceId = "space-1",
                    geometry = null,
                    lengthMetres = 1.5,
                    widthMetres = 1.0,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = 1.5,
                    volumeCubicMetres = null,
                    validFrom = 1000L,
                    validTo = 1500L,
                    recordedAt = 1500L,
                    reason = "Expanded",
                ),
            ),
        )
        env.spatialObjectRepo.insert(
            SpatialObject(
                id = "obj-1",
                gardenId = "garden-1",
                objectType = InfrastructureType.SHED,
                geometry = Geometry.Point(Coordinate(1.0, 2.0)),
                status = RecordStatus.ACTIVE,
                name = "Shed",
                description = null,
                areaId = null,
                notes = null,
                createdAt = 1000L,
                updatedAt = 1000L,
            ),
        )
        env.spatialObjectHistoryRepo.seed(
            listOf(
                SpatialObjectHistory(
                    id = "objh-1",
                    spatialObjectId = "obj-1",
                    geometry = Geometry.Point(Coordinate(0.0, 0.0)),
                    validFrom = 1000L,
                    validTo = 1500L,
                    recordedAt = 1500L,
                    reason = "Moved",
                ),
            ),
        )
        env.plantInstanceRepo.insert(
            PlantInstance(
                id = "inst-1",
                gardenId = "garden-1",
                plantId = "plant_tomato",
                status = RecordStatus.ACTIVE,
                cultivarId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                name = "Roma",
                quantity = 2,
                plannedDate = null,
                plantedDate = KnownDate(LocalDate.of(2026, 5, 1)),
                expectedEndDate = null,
                removedDate = null,
                plantingStock = null,
                lifecycle = null,
                geometry = null,
                notes = null,
                createdAt = 1000L,
                updatedAt = 1000L,
            ),
        )
        env.plantInstanceHistoryRepo.seed(
            listOf(
                PlantInstanceHistory(
                    id = "insth-1",
                    plantInstanceId = "inst-1",
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    geometry = Geometry.Point(Coordinate(2.0, 3.0)),
                    validFrom = 1000L,
                    validTo = 2000L,
                    recordedAt = 2000L,
                    reason = "Transplanted",
                ),
            ),
        )
        env.measurementRepo.insert(
            Measurement(
                id = "meas-1",
                gardenId = "garden-1",
                property = MeasurementProperty.PH,
                value = 6.5,
                unit = QuantityUnit.PH,
                measuredAt = KnownDate(LocalDate.of(2026, 5, 2)),
                confidence = Confidence.HIGH,
                createdAt = 1000L,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = "src-1",
                notes = null,
            ),
        )
        env.observationRepo.insert(
            Observation(
                id = "obs-1",
                activityId = "act-obs-1",
                gardenId = "garden-1",
                observedAt = 2000L,
                observationType = ObservationType.SOIL,
                confidence = Confidence.MODERATE,
                createdAt = 2000L,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                structuredValues = null,
                notes = "Loamy crumb",
            ),
        )
        env.problemRepo.insert(
            Problem(
                id = "prob-1",
                gardenId = "garden-1",
                name = "Leaf curl",
                problemType = ProblemCategory.PEST,
                status = ProblemStatus.ACTIVE,
                createdAt = 2100L,
                updatedAt = 2100L,
                severity = null,
                confidence = null,
                recordStatus = RecordStatus.ACTIVE,
                description = null,
                areaId = null,
                growingSpaceId = "space-1",
                plantInstanceId = "inst-1",
                notes = null,
                priority = null,
            ),
        )
        env.problemRepo.linkObservation("prob-1", "obs-1", ProblemEvidenceDirection.SUPPORTS, "Visible on leaves")
        env.experimentRepo.insert(
            Experiment(
                id = "exp-1",
                gardenId = "garden-1",
                name = "Mulch trial",
                question = "Does straw reduce wilt?",
                status = ExperimentStatus.ACTIVE,
                createdAt = 2200L,
                updatedAt = 2200L,
                hypothesis = null,
                startDate = null,
                endDate = null,
                notes = null,
            ),
        )
        env.experimentRepo.addLink(
            ExperimentLink(
                experimentId = "exp-1",
                linkedType = ExperimentLinkType.OBSERVATION,
                linkedId = "obs-1",
                notes = "Test row",
            ),
        )
        env.activityRepo.insert(
            Activity(
                id = "act-1",
                gardenId = "garden-1",
                activityType = ActivityType.INTERVENTION,
                occurredAt = 2500L,
                createdAt = 2500L,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = "inst-1",
                planId = null,
                quantity = null,
                unit = null,
                detail = ActivityDetail.Intervention(InterventionType.PEST_CONTROL),
                dataOrigin = DataOrigin.USER_OBSERVED,
                status = RecordStatus.ACTIVE,
                notes = "Hand-picked caterpillars",
            ),
        )
        env.harvestRepo.insert(
            Harvest(
                id = "har-1",
                activityId = "act-har-1",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 7, 1)),
                quantity = 1.5,
                unit = QuantityUnit.KILOGRAM,
                createdAt = 3000L,
                sizeCategory = null,
                preservationMethod = PreservationMethod.CANNING,
                plantInstanceId = "inst-1",
                growingSpaceId = "space-1",
                notes = null,
            ),
        )
        env.planRepo.insert(
            Plan(
                id = "plan-1",
                gardenId = "garden-1",
                planType = ActivityType.SOIL_WORK,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 1000L,
                updatedAt = 1000L,
                plannedStart = KnownDate(LocalDate.of(2026, 5, 10)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                notes = "Mulch bed",
            ),
        )
        env.prefRepo.setPreference(
            GardenPreference("garden-1", GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY, GardenPriority.HIGH),
        )
    }

    private fun samplePlant(
        id: String,
        origin: DataOrigin = DataOrigin.BUILT_IN,
    ): Plant =
        Plant(
            id = id,
            canonicalName = "Tomato",
            scientificName = null,
            genus = null,
            species = null,
            family = "Solanaceae",
            lifecycle = null,
            description = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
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

    private inner class Env(
        plants: List<Plant>,
        cultivars: List<Cultivar> = emptyList(),
        notes: List<PlantNote> = emptyList(),
        overrides: List<CultivarTraitOverride> = emptyList(),
        multiValues: List<PlantMultiValue> = emptyList(),
        relationships: List<PlantRelationship> = emptyList(),
        problemRelationships: List<PlantProblemRelationship> = emptyList(),
        plantSources: List<PlantSource> = emptyList(),
    ) {
        val gardenRepo = FakeGardenRepository()
        val plantRepo =
            FakePlantRepository(
                initialPlants = plants,
                initialCultivars = cultivars,
                initialMultiValues = multiValues,
                initialRelationships = relationships,
                initialProblemRelationships = problemRelationships,
                initialSources = plantSources,
                initialNotes = notes,
            )
        val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo, initialOverrides = overrides)
        val prefRepo = FakeGardenPreferenceRepository()
        val areaRepo = FakeAreaRepository()
        val growingSpaceRepo = FakeGrowingSpaceRepository()
        val spaceHistoryRepo = FakeGrowingSpaceHistoryRepository()
        val spatialObjectRepo = FakeSpatialObjectRepository()
        val spatialObjectHistoryRepo = FakeSpatialObjectHistoryRepository()
        val plantInstanceRepo = FakePlantInstanceRepository()
        val plantInstanceHistoryRepo = FakePlantInstanceHistoryRepository()
        val soilRecordRepo = FakeSoilRecordRepository()
        val measurementRepo = FakeMeasurementRepository()
        val observationRepo = FakeObservationRepository()
        val activityRepo = FakeActivityRepository()
        val harvestRepo = FakeHarvestRepository()
        val harvestLossRepo = FakeHarvestLossRepository()
        val problemRepo = FakeProblemRepository()
        val planRepo = FakePlanRepository()
        val recRepo = FakeRecommendationRepository()
        val decisionRepo = FakeUserDecisionRepository()
        val inboxRepo = FakeInboxItemRepository()
        val experimentRepo = FakeExperimentRepository()
        val sourceRepo = FakeSourceRepository()
        val rotationGroupRepo = FakeRotationGroupRepository()
        private val txRunner =
            object : TransactionRunner {
                override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
            }
        private val seq = AtomicInteger(100)
        private val idGen =
            object : IdGenerator {
                private fun next(prefix: String) = "${prefix}_${seq.incrementAndGet()}"

                override fun newGardenId() = next("garden")

                override fun newGrowingSpaceId() = next("space")

                override fun newGrowingSpaceHistoryId() = next("spaceh")

                override fun newAreaId() = next("area")

                override fun newSpatialObjectId() = next("obj")

                override fun newSpatialObjectHistoryId() = next("objh")

                override fun newPlantInstanceId() = next("inst")

                override fun newPlantInstanceHistoryId() = next("insth")

                override fun newActivityId() = next("act")

                override fun newObservationId() = next("obs")

                override fun newMeasurementId() = next("meas")

                override fun newHarvestId() = next("har")

                override fun newHarvestLossId() = next("loss")

                override fun newProblemId() = next("prob")

                override fun newPlanId() = next("plan")

                override fun newSourceId() = next("src")

                override fun newSoilRecordId() = next("soil")

                override fun newRecommendationId() = next("rec")

                override fun newRecommendationFactorId() = next("recf")

                override fun newRecommendationEvidenceId() = next("rece")

                override fun newUserDecisionId() = next("dec")

                override fun newExperimentId() = next("exp")

                override fun newInboxItemId() = next("inbox")

                override fun newPlantId() = next("plant")

                override fun newPlantAliasId() = next("alias")

                override fun newCultivarId() = next("cult")

                override fun newRotationGroupId() = next("rotgrp")
            }

        val exporter =
            ExportGardenBackup(
                gardenRepo,
                prefRepo,
                areaRepo,
                growingSpaceRepo,
                spaceHistoryRepo,
                spatialObjectRepo,
                spatialObjectHistoryRepo,
                plantInstanceRepo,
                plantInstanceHistoryRepo,
                plantRepo,
                writeRepo,
                soilRecordRepo,
                measurementRepo,
                observationRepo,
                activityRepo,
                harvestRepo,
                harvestLossRepo,
                problemRepo,
                planRepo,
                recRepo,
                decisionRepo,
                inboxRepo,
                experimentRepo,
                sourceRepo,
                rotationGroupRepo,
                clock,
                txRunner,
            )

        val importer =
            ImportGardenBackup(
                gardenRepo,
                plantRepo,
                writeRepo,
                prefRepo,
                areaRepo,
                growingSpaceRepo,
                spaceHistoryRepo,
                spatialObjectRepo,
                spatialObjectHistoryRepo,
                plantInstanceRepo,
                plantInstanceHistoryRepo,
                soilRecordRepo,
                measurementRepo,
                observationRepo,
                activityRepo,
                harvestRepo,
                harvestLossRepo,
                problemRepo,
                planRepo,
                recRepo,
                decisionRepo,
                inboxRepo,
                experimentRepo,
                sourceRepo,
                rotationGroupRepo,
                idGen,
                clock,
                txRunner,
            )
    }
}
