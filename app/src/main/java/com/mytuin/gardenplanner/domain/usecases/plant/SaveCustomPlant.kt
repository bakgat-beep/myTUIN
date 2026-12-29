package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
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
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import javax.inject.Inject
import kotlinx.coroutines.flow.first

enum class BuiltInSaveMode {
    EDIT_IN_PLACE,
    CLONE_AS_CUSTOM,
    ATTACH_PERSONAL_OVERLAY,
}

data class TemporalWindowDraft(
    val startMonth: Int?,
    val endMonth: Int?,
    val startDay: Int? = null,
    val endDay: Int? = null,
    val season: Season? = null,
    val hemisphere: Hemisphere? = null,
    val geographicScope: GeographicScope? = null,
    val notes: String? = null,
)

data class NumericRangeDraft(
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val typicalValue: Double? = null,
    val notes: String? = null,
)

data class PlantRelationshipDraft(
    val relatedPlantId: String,
    val relationshipType: PlantRelationshipType,
    val reason: String? = null,
    val sourceId: String? = null,
)

data class PlantProblemLinkDraft(
    val existingProblemId: String? = null,
    val title: String,
    val category: ProblemCategory = ProblemCategory.PEST,
    val relationshipType: PlantProblemRelationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
    val severity: ProblemSeverity = ProblemSeverity.MODERATE,
    val preventionNotes: String? = null,
    val sourceId: String? = null,
)

data class PlantSourceDraft(
    val existingSourceId: String? = null,
    val title: String,
    val authorOrOrganisation: String? = null,
    val sourceType: SourceType = SourceType.USER,
    val sourceRelationship: SourceRelationship = SourceRelationship.DIRECT,
    val url: String? = null,
    val status: SourceStatus = SourceStatus.UNVERIFIED,
    val geographicScope: GeographicScope? = null,
    val notes: String? = null,
)

data class PlantDraft(
    val plantId: String? = null,
    val builtInSaveMode: BuiltInSaveMode = BuiltInSaveMode.EDIT_IN_PLACE,
    val canonicalName: String,
    val scientificName: String? = null,
    val genus: String? = null,
    val species: String? = null,
    val family: String? = null,
    val lifecycle: PlantLifecycle? = null,
    val description: String? = null,
    val aliases: List<String> = emptyList(),
    val lightRequirement: LightRequirement? = null,
    val temperatureClass: TemperatureClass? = null,
    val frostSensitivity: FrostSensitivity? = null,
    val containerSuitable: Boolean? = null,
    val growthRate: GrowthRate? = null,
    val supportRequirement: SupportRequirement? = null,
    val maturity: MaturityClassification? = null,
    val maintenanceDemand: MaintenanceDemand? = null,
    val pollinationRequirement: PollinationRequirement? = null,
    val waterRequirement: WaterRequirement? = null,
    val toxicity: Toxicity? = null,
    val toxicParts: List<ToxicPart> = emptyList(),
    val growthHabits: List<GrowthHabit> = emptyList(),
    val roles: List<PlantRole> = emptyList(),
    val foodProductionCategories: List<FoodProductionCategory> = emptyList(),
    val propagationMethods: List<PropagationMethod> = emptyList(),
    val preservationMethods: List<PreservationMethod> = emptyList(),
    val rotationGroupId: String? = null,
    val spacingCm: NumericRangeDraft? = null,
    val matureHeightCm: NumericRangeDraft? = null,
    val daysToMaturity: NumericRangeDraft? = null,
    val preferredPh: NumericRangeDraft? = null,
    val temperatureRangeC: NumericRangeDraft? = null,
    val sowingWindow: TemporalWindowDraft? = null,
    val harvestWindow: TemporalWindowDraft? = null,
    val transplantingWindow: TemporalWindowDraft? = null,
    val notes: Map<PlantNoteKind, String> = emptyMap(),
    val relationships: List<PlantRelationshipDraft> = emptyList(),
    val problemLinks: List<PlantProblemLinkDraft> = emptyList(),
    val sourceAttributions: List<PlantSourceDraft> = emptyList(),
    val activeGardenId: String? = null,
    val minTemperatureTypical: Double? = null,
    val maxTemperatureTypical: Double? = null,
    val minTemperatureNotes: String? = null,
    val maxTemperatureNotes: String? = null,
    val preservedMultiValueNotes: Map<Pair<PlantMultiValueKind, String>, String> = emptyMap(),
    val preservedMultiValues: List<PlantMultiValue> = emptyList(),
    val preservedNumericFacts: List<PlantNumericFact> = emptyList(),
    val preservedTemporalFacts: List<PlantTemporalFact> = emptyList(),
    val iconKey: String? = null,
    val shadeTolerance: ShadeTolerance? = null,
    val heatTolerance: HeatTolerance? = null,
    val droughtTolerance: DroughtTolerance? = null,
    val salinityTolerance: SalinityTolerance? = null,
    val waterloggingTolerance: WaterloggingTolerance? = null,
    val fertilityRequirement: FertilityRequirement? = null,
    val inlineCultivars: List<CultivarDraft>? = null,
    val removedCultivarIds: List<String> = emptyList(),
)

/**
 * Validates and persists a user-authored or cloned custom [Plant] together with
 * its aliases, traits, facts, notes, relationships, problem associations, and sources
 * inside a single database transaction.
 *
 * System-seeded ([DataOrigin.BUILT_IN]) records can be edited directly in place
 * ([BuiltInSaveMode.EDIT_IN_PLACE]), cloned into a new [DataOrigin.USER_CREATED]
 * copy ([BuiltInSaveMode.CLONE_AS_CUSTOM]), or annotated with personal notes and
 * links ([BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY]).
 */
@Suppress("TooManyFunctions")
class SaveCustomPlant
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val problemRepository: ProblemRepository,
        private val sourceRepository: SourceRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) {
        suspend operator fun invoke(draft: PlantDraft): Result<Plant> =
            runSuspendCatching {
                validatePlantDraft(draft)
                val now = clock.nowMillis()
                val existing = draft.plantId?.let { plantRepository.getPlant(it) }
                if (existing?.status == RecordStatus.ARCHIVED) {
                    throw ValidationError("plantId", "Archived plants cannot be edited or annotated.")
                }
                if (existing?.dataOrigin == DataOrigin.BUILT_IN && draft.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY) {
                    return@runSuspendCatching applyPersonalOverlay(existing, draft, now)
                }
                val isCloningBuiltIn =
                    existing?.dataOrigin == DataOrigin.BUILT_IN && draft.builtInSaveMode == BuiltInSaveMode.CLONE_AS_CUSTOM
                val targetId = resolveTargetPlantId(existing, isCloningBuiltIn)
                val origin = if (existing == null || isCloningBuiltIn) DataOrigin.USER_CREATED else existing.dataOrigin
                val plant = buildPlantEntity(draft, targetId, existing, isCloningBuiltIn, origin, now)
                val inlineChanges =
                    draft.inlineCultivars?.let { inlineDrafts ->
                        prepareInlineCultivarChanges(
                            targetPlantId = targetId,
                            drafts = inlineDrafts,
                            removedCultivarIds = draft.removedCultivarIds,
                            isCloningBuiltIn = isCloningBuiltIn,
                            plantRepository = plantRepository,
                            idGenerator = idGenerator,
                            now = now,
                        )
                    }
                val clonedCultivarsAndOverrides =
                    if (inlineChanges == null) {
                        prepareClonedCultivars(existing, targetId, isCloningBuiltIn, now)
                    } else {
                        emptyList()
                    }
                persistAllPlantRecords(plant, targetId, draft, clonedCultivarsAndOverrides, inlineChanges, now)
                plant
            }

        private fun resolveTargetPlantId(
            existing: Plant?,
            isCloningBuiltIn: Boolean,
        ): String =
            if (existing == null || isCloningBuiltIn) {
                idGenerator.newPlantId()
            } else {
                existing.id
            }

        private suspend fun prepareClonedCultivars(
            existing: Plant?,
            targetPlantId: String,
            isCloningBuiltIn: Boolean,
            now: Long,
        ): List<Pair<Cultivar, CultivarTraitOverride?>> {
            if (!isCloningBuiltIn || existing == null) return emptyList()
            return plantRepository
                .observeCultivarsForPlant(existing.id)
                .first()
                .filter { it.isCatalogVisible() }
                .map { cv ->
                    val newCid = idGenerator.newCultivarId()
                    val clonedCv =
                        cv.copy(
                            id = newCid,
                            plantId = targetPlantId,
                            createdAt = now,
                            updatedAt = now,
                            dataOrigin = DataOrigin.USER_CREATED,
                            packId = null,
                        )
                    val clonedOverride = writeRepository.getCultivarOverride(cv.id)?.copy(cultivarId = newCid)
                    clonedCv to clonedOverride
                }
        }

        private suspend fun persistAllPlantRecords(
            plant: Plant,
            targetId: String,
            draft: PlantDraft,
            clonedCultivarsAndOverrides: List<Pair<Cultivar, CultivarTraitOverride?>>,
            inlineChanges: PreparedInlineCultivarChanges?,
            now: Long,
        ) {
            transactionRunner.runInTransaction {
                writeRepository.upsertPlant(plant)
                persistAliases(targetId, draft.aliases)
                persistMultiValues(targetId, draft)
                persistNumericFacts(targetId, draft)
                persistTemporalFacts(targetId, draft)
                persistNotes(targetId, draft.notes, preserveExistingOnBlank = false)
                persistRelationships(targetId, draft.relationships, replaceExisting = true)
                persistProblemLinks(targetId, draft.problemLinks, draft.activeGardenId, now, replaceExisting = true)
                persistSources(targetId, draft.sourceAttributions, now, replaceExisting = true)
                clonedCultivarsAndOverrides.forEach { (clonedCv, clonedOverride) ->
                    writeRepository.upsertCultivar(clonedCv)
                    if (clonedOverride != null) {
                        writeRepository.upsertCultivarOverride(clonedOverride)
                    }
                }
                inlineChanges?.let { changes ->
                    changes.toArchive.forEach { writeRepository.upsertCultivar(it) }
                    changes.toUpsert.forEach { (cultivar, override) ->
                        writeRepository.upsertCultivar(cultivar)
                        writeRepository.upsertCultivarOverride(override)
                    }
                }
            }
        }

        private suspend fun applyPersonalOverlay(
            existing: Plant,
            draft: PlantDraft,
            now: Long,
        ): Plant {
            transactionRunner.runInTransaction {
                upsertOptionalNumericBounds(existing.id, draft)
                persistNotes(existing.id, draft.notes, preserveExistingOnBlank = true)
                persistRelationships(existing.id, draft.relationships, replaceExisting = false)
                persistProblemLinks(existing.id, draft.problemLinks, draft.activeGardenId, now, replaceExisting = false)
                persistSources(existing.id, draft.sourceAttributions, now, replaceExisting = false)
            }
            return existing
        }

        private suspend fun persistAliases(
            plantId: String,
            aliases: List<String>,
        ) {
            val cleaned = aliases.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val entities =
                cleaned.map { alias ->
                    PlantAlias(
                        id = idGenerator.newPlantAliasId(),
                        plantId = plantId,
                        alias = alias,
                        aliasType = PlantAliasType.COMMON_NAME,
                        language = null,
                    )
                }
            writeRepository.replaceAliasesForPlant(plantId, entities)
        }

        private suspend fun persistMultiValues(
            plantId: String,
            draft: PlantDraft,
        ) {
            persistTraitMultiValues(plantId, draft)
            persistSelectionAndPreservedMultiValues(plantId, draft)
        }

        private suspend fun persistTraitMultiValues(
            plantId: String,
            draft: PlantDraft,
        ) {
            val notesMap = draft.preservedMultiValueNotes
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.TOXIC_PART,
                draft.toxicParts.distinct().map {
                    PlantMultiValue.Toxic(plantId, it, notes = notesMap[PlantMultiValueKind.TOXIC_PART to it.id])
                },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.GROWTH_HABIT,
                draft.growthHabits.distinct().map {
                    PlantMultiValue.Habit(plantId, it, notes = notesMap[PlantMultiValueKind.GROWTH_HABIT to it.id])
                },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PLANT_ROLE,
                draft.roles.distinct().map {
                    PlantMultiValue.Role(plantId, it, notes = notesMap[PlantMultiValueKind.PLANT_ROLE to it.id])
                },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY,
                draft.foodProductionCategories.distinct().map {
                    PlantMultiValue.FoodProduction(
                        plantId,
                        it,
                        notes = notesMap[PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY to it.id],
                    )
                },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PROPAGATION_METHOD,
                draft.propagationMethods.distinct().map {
                    PlantMultiValue.Propagation(plantId, it, notes = notesMap[PlantMultiValueKind.PROPAGATION_METHOD to it.id])
                },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PRESERVATION_METHOD,
                draft.preservationMethods.distinct().map {
                    PlantMultiValue.Preservation(plantId, it, notes = notesMap[PlantMultiValueKind.PRESERVATION_METHOD to it.id])
                },
            )
        }

        private suspend fun persistSelectionAndPreservedMultiValues(
            plantId: String,
            draft: PlantDraft,
        ) {
            val notesMap = draft.preservedMultiValueNotes
            val extraWater =
                draft.preservedMultiValues
                    .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
                    .filter { it.requirement != draft.waterRequirement }
                    .map { it.copy(plantId = plantId) }
            val primaryWater =
                listOfNotNull(draft.waterRequirement).map {
                    PlantMultiValue.WaterRequirementLevel(
                        plantId,
                        it,
                        notes = notesMap[PlantMultiValueKind.WATER_REQUIREMENT to it.id],
                    )
                }
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.WATER_REQUIREMENT,
                (primaryWater + extraWater).distinctBy { it.requirement },
            )
            val primaryGroupId = draft.rotationGroupId?.takeIf { it.isNotBlank() }
            val extraRotation =
                draft.preservedMultiValues
                    .filterIsInstance<PlantMultiValue.Rotation>()
                    .filter { it.rotationGroupId != primaryGroupId }
                    .map { it.copy(plantId = plantId) }
            val primaryRotation =
                listOfNotNull(primaryGroupId).map {
                    PlantMultiValue.Rotation(plantId, it, notes = notesMap[PlantMultiValueKind.ROTATION_GROUP to it])
                }
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.ROTATION_GROUP,
                (primaryRotation + extraRotation).distinctBy { it.rotationGroupId },
            )
            draft.preservedMultiValues
                .filterNot { it.isFormManagedMultiValue() }
                .map { it.withUpdatedPlantId(plantId) }
                .groupBy { it.multiValueKind() }
                .forEach { (kind, values) ->
                    writeRepository.replaceMultiValuesByKind(plantId, kind, values)
                }
        }

        private suspend fun persistNumericFacts(
            plantId: String,
            draft: PlantDraft,
        ) {
            upsertNumeric(plantId, PlantNumericFactKind.SPACING, draft.spacingCm, QuantityUnit.CENTIMETRE)
            upsertNumeric(plantId, PlantNumericFactKind.MATURE_HEIGHT, draft.matureHeightCm, QuantityUnit.CENTIMETRE)
            upsertNumeric(plantId, PlantNumericFactKind.DAYS_TO_MATURITY, draft.daysToMaturity, QuantityUnit.DAY)
            upsertNumeric(plantId, PlantNumericFactKind.PREFERRED_PH, draft.preferredPh, QuantityUnit.PH)
            val minTemp =
                draft.temperatureRangeC?.minValue?.let {
                    NumericRangeDraft(
                        minValue = it,
                        typicalValue = draft.minTemperatureTypical ?: it,
                        notes = draft.minTemperatureNotes,
                    )
                }
            val maxTemp =
                draft.temperatureRangeC?.maxValue?.let {
                    NumericRangeDraft(
                        maxValue = it,
                        typicalValue = draft.maxTemperatureTypical ?: it,
                        notes = draft.maxTemperatureNotes,
                    )
                }
            upsertNumeric(plantId, PlantNumericFactKind.MINIMUM_TEMPERATURE, minTemp, QuantityUnit.CELSIUS)
            upsertNumeric(plantId, PlantNumericFactKind.MAXIMUM_TEMPERATURE, maxTemp, QuantityUnit.CELSIUS)
            draft.preservedNumericFacts.forEach { fact ->
                writeRepository.upsertNumericFact(fact.copy(plantId = plantId))
            }
        }

        private suspend fun upsertOptionalNumericBounds(
            plantId: String,
            draft: PlantDraft,
        ) {
            if (draft.preferredPh?.hasAnyValue() == true) {
                upsertNumeric(plantId, PlantNumericFactKind.PREFERRED_PH, draft.preferredPh, QuantityUnit.PH)
            }
            draft.temperatureRangeC?.minValue?.let { min ->
                upsertNumeric(
                    plantId,
                    PlantNumericFactKind.MINIMUM_TEMPERATURE,
                    NumericRangeDraft(
                        minValue = min,
                        typicalValue = draft.minTemperatureTypical ?: min,
                        notes = draft.minTemperatureNotes,
                    ),
                    QuantityUnit.CELSIUS,
                )
            }
            draft.temperatureRangeC?.maxValue?.let { max ->
                upsertNumeric(
                    plantId,
                    PlantNumericFactKind.MAXIMUM_TEMPERATURE,
                    NumericRangeDraft(
                        maxValue = max,
                        typicalValue = draft.maxTemperatureTypical ?: max,
                        notes = draft.maxTemperatureNotes,
                    ),
                    QuantityUnit.CELSIUS,
                )
            }
        }

        private suspend fun upsertNumeric(
            plantId: String,
            kind: PlantNumericFactKind,
            draft: NumericRangeDraft?,
            unit: QuantityUnit,
        ) {
            if (draft == null || !draft.hasAnyValue()) {
                writeRepository.deleteNumericFact(plantId, kind)
                return
            }
            writeRepository.upsertNumericFact(
                PlantNumericFact(
                    plantId = plantId,
                    factKind = kind,
                    minValue = draft.minValue,
                    maxValue = draft.maxValue,
                    typicalValue = draft.typicalValue,
                    unit = unit,
                    notes = draft.notes,
                ),
            )
        }

        private fun NumericRangeDraft.hasAnyValue(): Boolean = minValue != null || maxValue != null || typicalValue != null

        private suspend fun persistTemporalFacts(
            plantId: String,
            draft: PlantDraft,
        ) {
            upsertTemporal(plantId, PlantTemporalFactKind.SOWING_PERIOD, draft.sowingWindow)
            upsertTemporal(plantId, PlantTemporalFactKind.HARVEST_PERIOD, draft.harvestWindow)
            upsertTemporal(plantId, PlantTemporalFactKind.TRANSPLANTING_PERIOD, draft.transplantingWindow)
            draft.preservedTemporalFacts.forEach { fact ->
                writeRepository.upsertTemporalFact(fact.copy(plantId = plantId))
            }
        }

        private suspend fun upsertTemporal(
            plantId: String,
            kind: PlantTemporalFactKind,
            window: TemporalWindowDraft?,
        ) {
            if (window == null || (window.startMonth == null && window.endMonth == null)) {
                writeRepository.deleteTemporalFact(plantId, kind)
                return
            }
            writeRepository.upsertTemporalFact(
                PlantTemporalFact(
                    plantId = plantId,
                    factKind = kind,
                    startMonth = window.startMonth,
                    startDay = window.startDay,
                    endMonth = window.endMonth,
                    endDay = window.endDay,
                    season = window.season,
                    hemisphere = window.hemisphere,
                    geographicScope = window.geographicScope,
                    notes = window.notes,
                ),
            )
        }

        private suspend fun persistNotes(
            plantId: String,
            notes: Map<PlantNoteKind, String>,
            preserveExistingOnBlank: Boolean,
        ) {
            notes.forEach { (kind, text) ->
                val trimmed = text.trim()
                if (trimmed.isEmpty()) {
                    if (!preserveExistingOnBlank) {
                        writeRepository.deleteNote(plantId, kind)
                    }
                } else {
                    writeRepository.upsertNote(PlantNote(plantId = plantId, noteKind = kind, text = trimmed))
                }
            }
        }

        private suspend fun persistRelationships(
            plantId: String,
            drafts: List<PlantRelationshipDraft>,
            replaceExisting: Boolean,
        ) {
            val models =
                drafts
                    .filter { it.relatedPlantId.isNotBlank() && it.relatedPlantId != plantId }
                    .distinctBy { it.relatedPlantId to it.relationshipType }
                    .map { rel ->
                        PlantRelationship(
                            plantId = plantId,
                            relatedPlantId = rel.relatedPlantId,
                            relationshipType = rel.relationshipType,
                            strength = null,
                            reason = rel.reason?.trim()?.takeIf { it.isNotEmpty() },
                            sourceId = rel.sourceId,
                            confidence = Confidence.MODERATE,
                            notes = null,
                        )
                    }
            if (replaceExisting) {
                writeRepository.replaceRelationshipsForPlant(plantId, models)
            } else {
                models.forEach { writeRepository.upsertRelationship(it) }
            }
        }

        private suspend fun persistProblemLinks(
            plantId: String,
            drafts: List<PlantProblemLinkDraft>,
            activeGardenId: String?,
            now: Long,
            replaceExisting: Boolean,
        ) {
            val models =
                drafts
                    .mapNotNull { item ->
                        val resolvedProblemId = resolveOrInsertProblemId(item, activeGardenId, now) ?: return@mapNotNull null
                        PlantProblemRelationship(
                            plantId = plantId,
                            problemId = resolvedProblemId,
                            relationshipType = item.relationshipType,
                            cultivarId = null,
                            responseCharacteristic = null,
                            growthStage = null,
                            severity = item.severity,
                            reason = null,
                            sourceId = item.sourceId,
                            confidence = Confidence.MODERATE,
                            notes = item.preventionNotes?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    }.distinctBy { it.problemId to it.relationshipType }
            if (replaceExisting) {
                writeRepository.replaceProblemRelationshipsForPlant(plantId, models)
            } else {
                models.forEach { writeRepository.upsertProblemRelationship(it) }
            }
        }

        private suspend fun resolveOrInsertProblemId(
            item: PlantProblemLinkDraft,
            activeGardenId: String?,
            now: Long,
        ): String? {
            if (!item.existingProblemId.isNullOrBlank()) {
                return item.existingProblemId
            }
            val gardenId = activeGardenId ?: return null
            val problemId = idGenerator.newProblemId()
            problemRepository.insert(
                Problem(
                    id = problemId,
                    gardenId = gardenId,
                    name = item.title.trim(),
                    problemType = item.category,
                    status = ProblemStatus.SUSPECTED,
                    createdAt = now,
                    updatedAt = now,
                    severity = item.severity,
                    confidence = Confidence.MODERATE,
                    // Catalog-only susceptibility/resistance records must not show as active garden outbreaks.
                    recordStatus = RecordStatus.ARCHIVED,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = item.preventionNotes?.trim()?.takeIf { it.isNotEmpty() },
                    priority = ProblemPriority.MODERATE,
                ),
            )
            return problemId
        }

        private suspend fun persistSources(
            plantId: String,
            drafts: List<PlantSourceDraft>,
            now: Long,
            replaceExisting: Boolean,
        ) {
            val models =
                drafts
                    .map { item ->
                        val sourceId = resolveOrInsertSourceId(item, now)
                        PlantSource(
                            plantId = plantId,
                            sourceId = sourceId,
                            sourceRelationship = item.sourceRelationship,
                            notes = null,
                        )
                    }.distinctBy { it.sourceId }
            if (replaceExisting) {
                writeRepository.replacePlantSourcesForPlant(plantId, models)
            } else {
                models.forEach { writeRepository.upsertPlantSource(it) }
            }
        }

        private suspend fun resolveOrInsertSourceId(
            item: PlantSourceDraft,
            now: Long,
        ): String {
            if (!item.existingSourceId.isNullOrBlank()) {
                return item.existingSourceId
            }
            val sourceId = idGenerator.newSourceId()
            sourceRepository.insert(
                Source(
                    id = sourceId,
                    sourceType = item.sourceType,
                    status = item.status,
                    createdAt = now,
                    title = item.title.trim().takeIf { it.isNotEmpty() },
                    authorOrOrganisation = item.authorOrOrganisation?.trim()?.takeIf { it.isNotEmpty() },
                    publicationDate = null,
                    accessDate = null,
                    url = item.url?.trim()?.takeIf { it.isNotEmpty() },
                    geographicScope = item.geographicScope,
                    hemisphere = null,
                    context = null,
                    notes = item.notes?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            return sourceId
        }
    }

private const val MIN_MONTH = 1
private const val MAX_MONTH = 12
private const val MIN_PH = 0.0
private const val MAX_PH = 14.0

private fun validatePlantDraft(draft: PlantDraft) {
    if (draft.canonicalName.isBlank()) {
        throw ValidationError("canonicalName", "Plant name must not be empty.")
    }
    validateNumericRange("spacingCm", draft.spacingCm)
    validateNumericRange("matureHeightCm", draft.matureHeightCm)
    validateNumericRange("daysToMaturity", draft.daysToMaturity)
    validatePhRange(draft.preferredPh)
    validateNumericRange("temperatureRangeC", draft.temperatureRangeC, allowNegative = true)
    validateWindow("sowingWindow", draft.sowingWindow)
    validateWindow("harvestWindow", draft.harvestWindow)
    validateWindow("transplantingWindow", draft.transplantingWindow)
    validateProblemLinks(draft)
    validateSourceAttributions(draft)
}

private fun validateProblemLinks(draft: PlantDraft) {
    draft.problemLinks.forEach { link ->
        if (link.title.isBlank()) {
            throw ValidationError("problemLinks", "Problem title must not be empty.")
        }
        if (link.existingProblemId == null && draft.activeGardenId == null) {
            throw ValidationError("problemLinks", "Select or create a garden before linking new custom problems.")
        }
    }
}

private fun validateSourceAttributions(draft: PlantDraft) {
    draft.sourceAttributions.forEach { src ->
        if (src.title.isBlank() && src.authorOrOrganisation.isNullOrBlank()) {
            throw ValidationError("sourceAttributions", "Source attribution requires a title or author.")
        }
    }
}

private fun validateNumericRange(
    field: String,
    range: NumericRangeDraft?,
    allowNegative: Boolean = false,
) {
    if (range == null) return
    val values = listOfNotNull(range.minValue, range.maxValue, range.typicalValue)
    if (values.isEmpty()) return
    if (values.any { !it.isFinite() || (!allowNegative && it < 0.0) }) {
        val msg = if (allowNegative) "Values must be finite numbers." else "Values must be non-negative finite numbers."
        throw ValidationError(field, msg)
    }
    if (range.minValue != null && range.maxValue != null && range.minValue > range.maxValue) {
        throw ValidationError(field, "Minimum value cannot exceed maximum value.")
    }
}

private fun validatePhRange(range: NumericRangeDraft?) {
    if (range == null) return
    validateNumericRange("preferredPh", range)
    val values = listOfNotNull(range.minValue, range.maxValue, range.typicalValue)
    if (values.any { it < MIN_PH || it > MAX_PH }) {
        throw ValidationError("preferredPh", "Soil pH must be between 0 and 14.")
    }
}

private fun validateWindow(
    field: String,
    window: TemporalWindowDraft?,
) {
    if (window == null) return
    window.startMonth?.let { month ->
        if (month !in MIN_MONTH..MAX_MONTH) {
            throw ValidationError(field, "Start month $month must be between 1 and 12.")
        }
    }
    window.endMonth?.let { month ->
        if (month !in MIN_MONTH..MAX_MONTH) {
            throw ValidationError(field, "End month $month must be between 1 and 12.")
        }
    }
}

private fun buildPlantEntity(
    draft: PlantDraft,
    targetId: String,
    existing: Plant?,
    isCloningBuiltIn: Boolean,
    origin: DataOrigin,
    now: Long,
): Plant =
    Plant(
        id = targetId,
        canonicalName = draft.canonicalName.trim(),
        scientificName = draft.scientificName?.trim()?.takeIf { it.isNotEmpty() },
        genus = draft.genus?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.genus,
        species = draft.species?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.species,
        family = draft.family?.trim()?.takeIf { it.isNotEmpty() },
        lifecycle = draft.lifecycle,
        description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
        status = existing?.status ?: RecordStatus.ACTIVE,
        createdAt = if (existing == null || isCloningBuiltIn) now else existing.createdAt,
        updatedAt = now,
        growthRate = draft.growthRate,
        supportRequirement = draft.supportRequirement,
        lightRequirement = draft.lightRequirement,
        shadeTolerance = draft.shadeTolerance ?: existing?.shadeTolerance,
        temperatureClass = draft.temperatureClass,
        frostSensitivity = draft.frostSensitivity,
        heatTolerance = draft.heatTolerance ?: existing?.heatTolerance,
        droughtTolerance = draft.droughtTolerance ?: existing?.droughtTolerance,
        salinityTolerance = draft.salinityTolerance ?: existing?.salinityTolerance,
        waterloggingTolerance = draft.waterloggingTolerance ?: existing?.waterloggingTolerance,
        maturity = draft.maturity ?: existing?.maturity,
        maintenanceDemand = draft.maintenanceDemand ?: existing?.maintenanceDemand,
        pollinationRequirement = draft.pollinationRequirement ?: existing?.pollinationRequirement,
        containerSuitable = draft.containerSuitable,
        fertilityRequirement = draft.fertilityRequirement ?: existing?.fertilityRequirement,
        toxicity = draft.toxicity,
        dataOrigin = origin,
        packId = if (isCloningBuiltIn) null else existing?.packId,
        packVersion = if (isCloningBuiltIn) null else existing?.packVersion,
        iconKey = draft.iconKey?.trim()?.takeIf { it.isNotEmpty() },
    )

private fun PlantMultiValue.isFormManagedMultiValue(): Boolean =
    this is PlantMultiValue.Toxic ||
        this is PlantMultiValue.Habit ||
        this is PlantMultiValue.Role ||
        this is PlantMultiValue.FoodProduction ||
        this is PlantMultiValue.Propagation ||
        this is PlantMultiValue.Preservation ||
        this is PlantMultiValue.WaterRequirementLevel ||
        this is PlantMultiValue.Rotation

private fun PlantMultiValue.withUpdatedPlantId(targetId: String): PlantMultiValue =
    withPrimaryPlantId(targetId) ?: withSecondaryPlantId(targetId)

private fun PlantMultiValue.withPrimaryPlantId(targetId: String): PlantMultiValue? =
    when (this) {
        is PlantMultiValue.Role -> copy(plantId = targetId)
        is PlantMultiValue.FoodProduction -> copy(plantId = targetId)
        is PlantMultiValue.Habit -> copy(plantId = targetId)
        is PlantMultiValue.Root -> copy(plantId = targetId)
        is PlantMultiValue.Growing -> copy(plantId = targetId)
        is PlantMultiValue.Propagation -> copy(plantId = targetId)
        is PlantMultiValue.Stock -> copy(plantId = targetId)
        else -> null
    }

private fun PlantMultiValue.withSecondaryPlantId(targetId: String): PlantMultiValue =
    when (this) {
        is PlantMultiValue.WaterRequirementLevel -> copy(plantId = targetId)
        is PlantMultiValue.PreferredSoil -> copy(plantId = targetId)
        is PlantMultiValue.SoilDrainagePreference -> copy(plantId = targetId)
        is PlantMultiValue.Rotation -> copy(plantId = targetId)
        is PlantMultiValue.Toxic -> copy(plantId = targetId)
        is PlantMultiValue.Preservation -> copy(plantId = targetId)
        is PlantMultiValue.Support -> copy(plantId = targetId)
        else -> error("Unhandled PlantMultiValue subtype: $this")
    }

private fun PlantMultiValue.multiValueKind(): PlantMultiValueKind = primaryMultiValueKind() ?: secondaryMultiValueKind()

private fun PlantMultiValue.primaryMultiValueKind(): PlantMultiValueKind? =
    when (this) {
        is PlantMultiValue.Role -> PlantMultiValueKind.PLANT_ROLE
        is PlantMultiValue.FoodProduction -> PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY
        is PlantMultiValue.Habit -> PlantMultiValueKind.GROWTH_HABIT
        is PlantMultiValue.Root -> PlantMultiValueKind.ROOT_BEHAVIOUR
        is PlantMultiValue.Growing -> PlantMultiValueKind.GROWING_METHOD
        is PlantMultiValue.Propagation -> PlantMultiValueKind.PROPAGATION_METHOD
        is PlantMultiValue.Stock -> PlantMultiValueKind.PLANTING_STOCK
        else -> null
    }

private fun PlantMultiValue.secondaryMultiValueKind(): PlantMultiValueKind =
    when (this) {
        is PlantMultiValue.WaterRequirementLevel -> PlantMultiValueKind.WATER_REQUIREMENT
        is PlantMultiValue.PreferredSoil -> PlantMultiValueKind.PREFERRED_SOIL
        is PlantMultiValue.SoilDrainagePreference -> PlantMultiValueKind.SOIL_DRAINAGE
        is PlantMultiValue.Rotation -> PlantMultiValueKind.ROTATION_GROUP
        is PlantMultiValue.Toxic -> PlantMultiValueKind.TOXIC_PART
        is PlantMultiValue.Preservation -> PlantMultiValueKind.PRESERVATION_METHOD
        is PlantMultiValue.Support -> PlantMultiValueKind.SUPPORT_TYPE
        else -> error("Unhandled PlantMultiValue subtype: $this")
    }
