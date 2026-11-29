package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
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
)

/**
 * Validates and persists a user-created or customized [Cultivar] and its sparse
 * [CultivarTraitOverride] inside a single transaction.
 *
 * Adding custom cultivars to a built-in species preserves the species record.
 * Editing a built-in cultivar saves as a new custom variety copy.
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
            runCatching {
                validateDraft(draft)
                val parentPlant =
                    plantRepository.getPlant(draft.plantId)
                        ?: throw NotFoundError("Plant", draft.plantId)
                val now = clock.nowMillis()
                val existing = draft.cultivarId?.let { id -> plantRepository.getCultivar(id) }
                val isCloningBuiltIn = existing?.dataOrigin == DataOrigin.BUILT_IN
                val targetId =
                    when {
                        existing == null -> idGenerator.newCultivarId()
                        isCloningBuiltIn -> idGenerator.newCultivarId()
                        else -> existing.id
                    }
                val origin =
                    when {
                        existing == null || isCloningBuiltIn -> DataOrigin.USER_CREATED
                        else -> existing.dataOrigin
                    }
                val cultivar =
                    Cultivar(
                        id = targetId,
                        plantId = parentPlant.id,
                        name = draft.name.trim(),
                        description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
                        notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                        status = existing?.status ?: RecordStatus.ACTIVE,
                        createdAt = if (existing == null || isCloningBuiltIn) now else existing.createdAt,
                        updatedAt = now,
                        dataOrigin = origin,
                        packId = if (isCloningBuiltIn) null else existing?.packId,
                    )
                val override = buildOverride(targetId, origin, draft)
                transactionRunner.runInTransaction {
                    writeRepository.upsertCultivar(cultivar)
                    writeRepository.upsertCultivarOverride(override)
                }
                cultivar
            }

        private fun validateDraft(draft: CultivarDraft) {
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

        private fun buildOverride(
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
    }
