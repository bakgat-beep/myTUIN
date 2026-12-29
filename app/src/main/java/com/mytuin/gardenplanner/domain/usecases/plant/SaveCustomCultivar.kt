package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class CultivarDraft(
    val cultivarId: String? = null,
    val plantId: String,
    val name: String,
    val description: String? = null,
    val notes: String? = null,
    val daysToMaturityMin: Int? = null,
    val daysToMaturityMax: Int? = null,
    val daysToMaturityTypical: Int? = null,
    val spacingCm: Double? = null,
    val matureHeightCm: Double? = null,
    val matureWidthCm: Double? = null,
    val frostSensitivity: FrostSensitivity? = null,
    val lightRequirement: LightRequirement? = null,
    val growthHabit: GrowthHabit? = null,
    val containerSuitable: Boolean? = null,
    val diseaseResistanceNotes: String? = null,
    val iconKey: String? = null,
)

/**
 * Validates and persists a user-created or edited [Cultivar] (including pre-packaged
 * cultivars) and its sparse [CultivarTraitOverride] inside a single transaction.
 */
class SaveCustomCultivar
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) {
        suspend operator fun invoke(draft: CultivarDraft): Result<Cultivar> =
            runSuspendCatching {
                CultivarDraftRules.validateDraft(draft)
                val parentPlant =
                    plantRepository.getPlant(draft.plantId)
                        ?: throw NotFoundError("Plant", draft.plantId)
                val now = clock.nowMillis()
                val trimmedName = draft.name.trim()
                val existingById = draft.cultivarId?.let { id -> plantRepository.getCultivar(id) }
                val existing =
                    if (existingById != null) {
                        existingById
                    } else if (draft.cultivarId == null) {
                        val nameMatch =
                            plantRepository
                                .observeCultivarsForPlant(parentPlant.id)
                                .first()
                                .firstOrNull { it.name.trim().equals(trimmedName, ignoreCase = true) }
                        if (nameMatch != null && nameMatch.status != RecordStatus.ARCHIVED) {
                            throw ValidationError(
                                "cultivar_name",
                                "A cultivar named '$trimmedName' already exists for this plant.",
                            )
                        }
                        nameMatch
                    } else {
                        null
                    }
                val targetId = existing?.id ?: idGenerator.newCultivarId()
                val origin = existing?.dataOrigin ?: DataOrigin.USER_CREATED
                val restoredStatus =
                    if (draft.cultivarId == null && existing?.status == RecordStatus.ARCHIVED) {
                        RecordStatus.ACTIVE
                    } else {
                        existing?.status ?: RecordStatus.ACTIVE
                    }
                val cultivar =
                    Cultivar(
                        id = targetId,
                        plantId = parentPlant.id,
                        name = trimmedName,
                        description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
                        notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                        status = restoredStatus,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now,
                        dataOrigin = origin,
                        packId = existing?.packId,
                        iconKey = draft.iconKey?.trim()?.takeIf { it.isNotEmpty() },
                    )
                val override = CultivarDraftRules.buildOverride(targetId, origin, draft)
                transactionRunner.runInTransaction {
                    writeRepository.upsertCultivar(cultivar)
                    writeRepository.upsertCultivarOverride(override)
                }
                cultivar
            }
    }

internal object CultivarDraftRules {
    fun validateDraft(draft: CultivarDraft) {
        if (draft.name.isBlank()) {
            throw ValidationError("name", "Cultivar name must not be empty.")
        }
        val min = draft.daysToMaturityMin
        val max = draft.daysToMaturityMax
        validatePositiveInt("daysToMaturityMin", min, "Minimum days to maturity must be positive.")
        validatePositiveInt("daysToMaturityMax", max, "Maximum days to maturity must be positive.")
        if (min != null && max != null && min > max) {
            throw ValidationError("daysToMaturity", "Minimum days to maturity cannot exceed maximum.")
        }
        validatePositiveInt("daysToMaturityTypical", draft.daysToMaturityTypical, "Days to maturity must be positive.")
        validatePositive("spacingCm", draft.spacingCm)
        validatePositive("matureHeightCm", draft.matureHeightCm)
        validatePositive("matureWidthCm", draft.matureWidthCm)
    }

    private fun validatePositiveInt(
        field: String,
        value: Int?,
        message: String,
    ) {
        if (value != null && value <= 0) {
            throw ValidationError(field, message)
        }
    }

    private fun validatePositive(
        field: String,
        value: Double?,
    ) {
        if (value != null && (!value.isFinite() || value <= 0.0)) {
            throw ValidationError(field, "Measurement must be greater than zero.")
        }
    }

    fun buildOverride(
        cultivarId: String,
        origin: DataOrigin,
        draft: CultivarDraft,
    ): CultivarTraitOverride =
        CultivarTraitOverride(
            cultivarId = cultivarId,
            daysToMaturityMin = draft.daysToMaturityMin,
            daysToMaturityMax = draft.daysToMaturityMax,
            daysToMaturityTypical = draft.daysToMaturityTypical,
            spacingCm = draft.spacingCm,
            matureHeightCm = draft.matureHeightCm,
            matureWidthCm = draft.matureWidthCm,
            frostSensitivity = draft.frostSensitivity,
            lightRequirement = draft.lightRequirement,
            growthHabit = draft.growthHabit,
            containerSuitable = draft.containerSuitable,
            diseaseResistanceNotes = draft.diseaseResistanceNotes?.trim()?.takeIf { it.isNotEmpty() },
            dataOrigin = origin,
        )

    fun buildCultivar(
        id: String,
        plantId: String,
        draft: CultivarDraft,
        existing: Cultivar?,
        origin: DataOrigin,
        status: RecordStatus,
        now: Long,
    ): Cultivar =
        Cultivar(
            id = id,
            plantId = plantId,
            name = draft.name.trim(),
            description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
            notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
            status = status,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            dataOrigin = origin,
            packId = existing?.packId,
            iconKey = draft.iconKey?.trim()?.takeIf { it.isNotEmpty() },
        )
}

internal data class PreparedInlineCultivarChanges(
    val toArchive: List<Cultivar>,
    val toUpsert: List<Pair<Cultivar, CultivarTraitOverride>>,
)

internal suspend fun prepareInlineCultivarChanges(
    targetPlantId: String,
    drafts: List<CultivarDraft>,
    removedCultivarIds: List<String>,
    isCloningBuiltIn: Boolean,
    plantRepository: PlantRepository,
    idGenerator: IdGenerator,
    now: Long,
): PreparedInlineCultivarChanges {
    drafts.forEach { CultivarDraftRules.validateDraft(it) }
    val seenNames = mutableSetOf<String>()
    drafts.forEach { cvDraft ->
        val normalized = cvDraft.name.trim().lowercase()
        if (!seenNames.add(normalized)) {
            throw ValidationError(
                "cultivar_name",
                "A cultivar named '${cvDraft.name.trim()}' already exists for this plant.",
            )
        }
    }

    if (isCloningBuiltIn) {
        val upserts =
            drafts.map { cvDraft ->
                val newId = idGenerator.newCultivarId()
                val cultivar =
                    CultivarDraftRules.buildCultivar(
                        id = newId,
                        plantId = targetPlantId,
                        draft = cvDraft,
                        existing = null,
                        origin = DataOrigin.USER_CREATED,
                        status = RecordStatus.ACTIVE,
                        now = now,
                    )
                cultivar to CultivarDraftRules.buildOverride(newId, DataOrigin.USER_CREATED, cvDraft)
            }
        return PreparedInlineCultivarChanges(toArchive = emptyList(), toUpsert = upserts)
    }

    val existingForPlant = plantRepository.observeCultivarsForPlant(targetPlantId).first()
    val existingById = existingForPlant.associateBy { it.id }
    val removedSet = removedCultivarIds.toSet()
    val toArchive =
        removedSet.mapNotNull { id ->
            val existing = existingById[id] ?: plantRepository.getCultivar(id)
            if (existing != null && existing.plantId == targetPlantId && existing.status != RecordStatus.ARCHIVED) {
                existing.copy(status = RecordStatus.ARCHIVED, updatedAt = now)
            } else {
                null
            }
        }

    // Track active cultivars after removals and planned edits so removing/renaming and
    // re-adding a cultivar with the same name in a single session succeeds cleanly.
    val remainingActiveNames =
        existingForPlant
            .filter { it.id !in removedSet && it.status != RecordStatus.ARCHIVED }
            .associate { it.id to it.name.trim().lowercase() }
            .toMutableMap()

    val upserts =
        drafts.map { cvDraft ->
            val trimmedName = cvDraft.name.trim()
            val normalizedName = trimmedName.lowercase()
            val existingByDraftId = cvDraft.cultivarId?.let { id -> existingById[id] ?: plantRepository.getCultivar(id) }
            val existing =
                when {
                    existingByDraftId != null -> existingByDraftId
                    cvDraft.cultivarId == null ->
                        existingForPlant.firstOrNull {
                            it.name.trim().lowercase() == normalizedName &&
                                (it.id in removedSet || it.status == RecordStatus.ARCHIVED)
                        }
                    else -> null
                }
            val targetId = existing?.id ?: idGenerator.newCultivarId()
            remainingActiveNames.remove(targetId)
            val origin = existing?.dataOrigin ?: DataOrigin.USER_CREATED
            val restoredStatus =
                if (cvDraft.cultivarId == null && (existing?.status == RecordStatus.ARCHIVED || existing?.id in removedSet)) {
                    RecordStatus.ACTIVE
                } else {
                    existing?.status ?: RecordStatus.ACTIVE
                }
            val cultivar =
                CultivarDraftRules.buildCultivar(
                    id = targetId,
                    plantId = targetPlantId,
                    draft = cvDraft,
                    existing = existing,
                    origin = origin,
                    status = restoredStatus,
                    now = now,
                )
            targetId to (cultivar to CultivarDraftRules.buildOverride(targetId, origin, cvDraft))
        }

    // Check planned edits/additions against untouched active cultivars.
    val updatedIds = upserts.map { it.first }.toSet()
    val untouchedActiveNames = remainingActiveNames.filterKeys { it !in updatedIds }.values.toSet()
    upserts.forEach { (_, pair) ->
        val cv = pair.first
        if (cv.name.trim().lowercase() in untouchedActiveNames) {
            throw ValidationError(
                "cultivar_name",
                "A cultivar named '${cv.name.trim()}' already exists for this plant.",
            )
        }
    }

    return PreparedInlineCultivarChanges(
        toArchive = toArchive.filter { it.id !in updatedIds },
        toUpsert = upserts.map { it.second },
    )
}

