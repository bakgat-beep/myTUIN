package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.CultivarDao
import com.mytuin.gardenplanner.data.dao.CultivarOverrideDao
import com.mytuin.gardenplanner.data.dao.PlantAliasDao
import com.mytuin.gardenplanner.data.dao.PlantDao
import com.mytuin.gardenplanner.data.dao.PlantMultiValueDao
import com.mytuin.gardenplanner.data.dao.PlantNoteDao
import com.mytuin.gardenplanner.data.dao.PlantNumericFactDao
import com.mytuin.gardenplanner.data.dao.PlantProblemRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantSourceDao
import com.mytuin.gardenplanner.data.dao.PlantTemporalFactDao
import com.mytuin.gardenplanner.domain.error.ValidationError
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
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlantKnowledgeWriteRepositoryImpl
    @Inject
    constructor(
        private val plantDao: PlantDao,
        private val plantAliasDao: PlantAliasDao,
        private val cultivarDao: CultivarDao,
        private val cultivarOverrideDao: CultivarOverrideDao,
        private val plantMultiValueDao: PlantMultiValueDao,
        private val plantNumericFactDao: PlantNumericFactDao,
        private val plantTemporalFactDao: PlantTemporalFactDao,
        private val plantNoteDao: PlantNoteDao,
        private val plantRelationshipDao: PlantRelationshipDao,
        private val plantProblemRelationshipDao: PlantProblemRelationshipDao,
        private val plantSourceDao: PlantSourceDao,
    ) : PlantKnowledgeWriteRepository {
        override fun observeCultivarOverride(cultivarId: String): Flow<CultivarTraitOverride?> =
            cultivarOverrideDao.observeForCultivar(cultivarId).map { it?.toDomain() }

        override fun observeCultivarOverridesForPlant(plantId: String): Flow<List<CultivarTraitOverride>> =
            cultivarOverrideDao.observeForPlant(plantId).map { rows -> rows.map { it.toDomain() } }

        override fun observeAllCultivarOverrides(): Flow<List<CultivarTraitOverride>> =
            cultivarOverrideDao.observeAll().map { rows -> rows.map { it.toDomain() } }

        override suspend fun getCultivarOverride(cultivarId: String): CultivarTraitOverride? =
            cultivarOverrideDao.getByCultivarId(cultivarId)?.toDomain()

        override suspend fun getAllCultivarOverrides(): List<CultivarTraitOverride> = cultivarOverrideDao.getAll().map { it.toDomain() }

        override suspend fun getAllAliases(): List<PlantAlias> = plantAliasDao.getAll().map { it.toDomain() }

        override suspend fun getAllNotes(): List<PlantNote> = plantNoteDao.getAll().map { it.toDomain() }

        override suspend fun getAllSources(): List<PlantSource> = plantSourceDao.getAll().map { it.toDomain() }

        override suspend fun upsertPlant(plant: Plant) {
            plantDao.upsert(plant.toEntity())
        }

        override suspend fun replaceAliasesForPlant(
            plantId: String,
            aliases: List<PlantAlias>,
        ) {
            requireAllForPlant(plantId, aliases, "plant_alias") { it.plantId }
            val deduplicated =
                aliases
                    .distinctBy { it.alias.trim().lowercase() }
                    .map { it.toEntity() }
            plantAliasDao.replaceForPlant(plantId, deduplicated)
        }

        override suspend fun upsertCultivar(cultivar: Cultivar) {
            plantDao.getById(cultivar.plantId)
                ?: throw ValidationError(
                    field = "plant_id",
                    reason = "Plant does not exist: ${cultivar.plantId}",
                )
            val existingByName =
                cultivarDao.findByPlantAndNameIgnoreCase(
                    plantId = cultivar.plantId,
                    name = cultivar.name,
                    excludeId = cultivar.id,
                )
            if (existingByName != null) {
                throw ValidationError(
                    field = "cultivar_name",
                    reason = "A cultivar named '${cultivar.name}' already exists for this plant",
                )
            }
            try {
                cultivarDao.upsert(cultivar.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "cultivar",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun upsertCultivarOverride(override: CultivarTraitOverride) {
            cultivarOverrideDao.upsert(override.toEntity())
        }

        override suspend fun replaceMultiValuesByKind(
            plantId: String,
            kind: PlantMultiValueKind,
            values: List<PlantMultiValue>,
        ) {
            requireAllForPlant(plantId, values, "plant_multi_value") { it.plantId }
            val entities = values.map { it.toEntity() }
            if (entities.any { it.kind != kind }) {
                throw ValidationError(
                    field = "kind",
                    reason = "All multi-values must have kind ${kind.id}",
                )
            }
            plantMultiValueDao.replaceForPlantByKind(plantId, kind, entities)
        }

        override suspend fun replaceMultiValuesForPlant(
            plantId: String,
            values: List<PlantMultiValue>,
        ) {
            requireAllForPlant(plantId, values, "plant_multi_value") { it.plantId }
            plantMultiValueDao.replaceForPlant(plantId, values.map { it.toEntity() })
        }

        override suspend fun upsertMultiValue(value: PlantMultiValue) {
            plantMultiValueDao.upsert(value.toEntity())
        }

        override suspend fun upsertNumericFact(fact: PlantNumericFact) {
            plantNumericFactDao.upsert(fact.toEntity())
        }

        override suspend fun replaceNumericFactsForPlant(
            plantId: String,
            facts: List<PlantNumericFact>,
        ) {
            requireAllForPlant(plantId, facts, "plant_numeric_fact") { it.plantId }
            plantNumericFactDao.replaceForPlant(plantId, facts.map { it.toEntity() })
        }

        override suspend fun deleteNumericFact(
            plantId: String,
            kind: PlantNumericFactKind,
        ) {
            plantNumericFactDao.deleteForPlantByKind(plantId, kind)
        }

        override suspend fun upsertTemporalFact(fact: PlantTemporalFact) {
            plantTemporalFactDao.upsert(fact.toEntity())
        }

        override suspend fun replaceTemporalFactsForPlant(
            plantId: String,
            facts: List<PlantTemporalFact>,
        ) {
            requireAllForPlant(plantId, facts, "plant_temporal_fact") { it.plantId }
            plantTemporalFactDao.replaceForPlant(plantId, facts.map { it.toEntity() })
        }

        override suspend fun deleteTemporalFact(
            plantId: String,
            kind: PlantTemporalFactKind,
        ) {
            plantTemporalFactDao.deleteForPlantByKind(plantId, kind)
        }

        override suspend fun upsertNote(note: PlantNote) {
            plantNoteDao.upsert(note.toEntity())
        }

        override suspend fun replaceNotesForPlant(
            plantId: String,
            notes: List<PlantNote>,
        ) {
            requireAllForPlant(plantId, notes, "plant_note") { it.plantId }
            plantNoteDao.replaceForPlant(plantId, notes.map { it.toEntity() })
        }

        override suspend fun deleteNote(
            plantId: String,
            kind: PlantNoteKind,
        ) {
            plantNoteDao.deleteNote(plantId, kind)
        }

        override suspend fun upsertRelationship(relationship: PlantRelationship) {
            plantRelationshipDao.upsert(relationship.toEntity())
        }

        override suspend fun replaceRelationshipsForPlant(
            plantId: String,
            relationships: List<PlantRelationship>,
        ) {
            requireAllForPlant(plantId, relationships, "plant_relationship") { it.plantId }
            plantRelationshipDao.replaceForPlant(plantId, relationships.map { it.toEntity() })
        }

        override suspend fun upsertProblemRelationship(relationship: PlantProblemRelationship) {
            relationship.cultivarId?.let { requireCultivarForPlant(it, relationship.plantId) }
            plantProblemRelationshipDao.upsert(relationship.toEntity())
        }

        override suspend fun replaceProblemRelationshipsForPlant(
            plantId: String,
            relationships: List<PlantProblemRelationship>,
        ) {
            requireAllForPlant(plantId, relationships, "plant_problem_relationship") { it.plantId }
            relationships.forEach { rel ->
                rel.cultivarId?.let { requireCultivarForPlant(it, plantId) }
            }
            plantProblemRelationshipDao.replaceForPlant(plantId, relationships.map { it.toEntity() })
        }

        override suspend fun upsertPlantSource(source: PlantSource) {
            plantSourceDao.upsert(source.toEntity())
        }

        override suspend fun replacePlantSourcesForPlant(
            plantId: String,
            sources: List<PlantSource>,
        ) {
            requireAllForPlant(plantId, sources, "plant_source") { it.plantId }
            plantSourceDao.replaceForPlant(plantId, sources.map { it.toEntity() })
        }

        private fun <T> requireAllForPlant(
            plantId: String,
            items: List<T>,
            label: String,
            itemPlantId: (T) -> String,
        ) {
            if (items.any { itemPlantId(it) != plantId }) {
                throw ValidationError(
                    field = "plant_id",
                    reason = "All $label rows must belong to plant $plantId",
                )
            }
        }

        private suspend fun requireCultivarForPlant(
            cultivarId: String,
            plantId: String,
        ) {
            val cultivar =
                cultivarDao.getById(cultivarId)
                    ?: throw ValidationError(
                        field = "cultivar_id",
                        reason = "Cultivar does not exist: $cultivarId",
                    )
            if (cultivar.plant_id != plantId) {
                throw ValidationError(
                    field = "cultivar_id",
                    reason = "Cultivar $cultivarId does not belong to plant $plantId",
                )
            }
        }
    }
