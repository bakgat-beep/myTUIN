package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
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
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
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
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import javax.inject.Inject

enum class BuiltInSaveMode {
    EDIT_IN_PLACE,
    CLONE_AS_CUSTOM,
    ATTACH_PERSONAL_OVERLAY,
}

data class TemporalWindowDraft(
    val startMonth: Int?,
    val endMonth: Int?,
)

data class NumericRangeDraft(
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val typicalValue: Double? = null,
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
            runCatching {
                validateDraft(draft)
                val now = clock.nowMillis()
                val existing = draft.plantId?.let { plantRepository.getPlant(it) }
                if (existing?.dataOrigin == DataOrigin.BUILT_IN && draft.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY) {
                    return@runCatching applyPersonalOverlay(existing, draft, now)
                }
                val isCloningBuiltIn =
                    existing?.dataOrigin == DataOrigin.BUILT_IN && draft.builtInSaveMode == BuiltInSaveMode.CLONE_AS_CUSTOM
                val targetId =
                    when {
                        existing == null -> idGenerator.newPlantId()
                        isCloningBuiltIn -> idGenerator.newPlantId()
                        else -> existing.id
                    }
                val origin =
                    when {
                        existing == null || isCloningBuiltIn -> DataOrigin.USER_CREATED
                        else -> existing.dataOrigin
                    }
                val plant = buildPlantEntity(draft, targetId, existing, isCloningBuiltIn, origin, now)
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
                }
                plant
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

        private fun validateDraft(draft: PlantDraft) {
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
                shadeTolerance = existing?.shadeTolerance,
                temperatureClass = draft.temperatureClass,
                frostSensitivity = draft.frostSensitivity,
                heatTolerance = existing?.heatTolerance,
                droughtTolerance = existing?.droughtTolerance,
                salinityTolerance = existing?.salinityTolerance,
                waterloggingTolerance = existing?.waterloggingTolerance,
                maturity = draft.maturity ?: existing?.maturity,
                maintenanceDemand = draft.maintenanceDemand ?: existing?.maintenanceDemand,
                pollinationRequirement = draft.pollinationRequirement ?: existing?.pollinationRequirement,
                containerSuitable = draft.containerSuitable,
                fertilityRequirement = existing?.fertilityRequirement,
                toxicity = draft.toxicity,
                dataOrigin = origin,
                packId = if (isCloningBuiltIn) null else existing?.packId,
                packVersion = if (isCloningBuiltIn) null else existing?.packVersion,
            )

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
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.TOXIC_PART,
                draft.toxicParts.distinct().map { PlantMultiValue.Toxic(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.GROWTH_HABIT,
                draft.growthHabits.distinct().map { PlantMultiValue.Habit(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PLANT_ROLE,
                draft.roles.distinct().map { PlantMultiValue.Role(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY,
                draft.foodProductionCategories.distinct().map { PlantMultiValue.FoodProduction(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PROPAGATION_METHOD,
                draft.propagationMethods.distinct().map { PlantMultiValue.Propagation(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.PRESERVATION_METHOD,
                draft.preservationMethods.distinct().map { PlantMultiValue.Preservation(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.WATER_REQUIREMENT,
                listOfNotNull(draft.waterRequirement).map { PlantMultiValue.WaterRequirementLevel(plantId, it, notes = null) },
            )
            writeRepository.replaceMultiValuesByKind(
                plantId,
                PlantMultiValueKind.ROTATION_GROUP,
                listOfNotNull(draft.rotationGroupId?.takeIf { it.isNotBlank() })
                    .map { PlantMultiValue.Rotation(plantId, it, notes = null) },
            )
        }

        private suspend fun persistNumericFacts(
            plantId: String,
            draft: PlantDraft,
        ) {
            upsertNumeric(plantId, PlantNumericFactKind.SPACING, draft.spacingCm, QuantityUnit.CENTIMETRE)
            upsertNumeric(plantId, PlantNumericFactKind.MATURE_HEIGHT, draft.matureHeightCm, QuantityUnit.CENTIMETRE)
            upsertNumeric(plantId, PlantNumericFactKind.DAYS_TO_MATURITY, draft.daysToMaturity, QuantityUnit.DAY)
            upsertNumeric(plantId, PlantNumericFactKind.PREFERRED_PH, draft.preferredPh, QuantityUnit.PH)
            val minTemp = draft.temperatureRangeC?.minValue?.let { NumericRangeDraft(minValue = it, typicalValue = it) }
            val maxTemp = draft.temperatureRangeC?.maxValue?.let { NumericRangeDraft(maxValue = it, typicalValue = it) }
            upsertNumeric(plantId, PlantNumericFactKind.MINIMUM_TEMPERATURE, minTemp, QuantityUnit.CELSIUS)
            upsertNumeric(plantId, PlantNumericFactKind.MAXIMUM_TEMPERATURE, maxTemp, QuantityUnit.CELSIUS)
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
                    NumericRangeDraft(minValue = min, typicalValue = min),
                    QuantityUnit.CELSIUS,
                )
            }
            draft.temperatureRangeC?.maxValue?.let { max ->
                upsertNumeric(
                    plantId,
                    PlantNumericFactKind.MAXIMUM_TEMPERATURE,
                    NumericRangeDraft(maxValue = max, typicalValue = max),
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
                    notes = null,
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
                    startDay = null,
                    endMonth = window.endMonth,
                    endDay = null,
                    season = null,
                    hemisphere = null,
                    geographicScope = null,
                    notes = null,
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
                    recordStatus = RecordStatus.ACTIVE,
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

        private companion object {
            const val MIN_MONTH = 1
            const val MAX_MONTH = 12
            const val MIN_PH = 0.0
            const val MAX_PH = 14.0
        }
    }
