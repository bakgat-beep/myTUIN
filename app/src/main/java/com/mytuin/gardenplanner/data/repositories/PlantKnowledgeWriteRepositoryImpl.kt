package com.mytuin.gardenplanner.data.repositories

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
            plantAliasDao.deleteForPlant(plantId)
            aliases.forEach { plantAliasDao.upsert(it.toEntity()) }
        }

        override suspend fun upsertCultivar(cultivar: Cultivar) {
            cultivarDao.upsert(cultivar.toEntity())
        }

        override suspend fun upsertCultivarOverride(override: CultivarTraitOverride) {
            cultivarOverrideDao.upsert(override.toEntity())
        }

        override suspend fun replaceMultiValuesByKind(
            plantId: String,
            kind: PlantMultiValueKind,
            values: List<PlantMultiValue>,
        ) {
            plantMultiValueDao.deleteForPlantByKind(plantId, kind)
            values.forEach { plantMultiValueDao.upsert(it.toEntity()) }
        }

        override suspend fun upsertMultiValue(value: PlantMultiValue) {
            plantMultiValueDao.upsert(value.toEntity())
        }

        override suspend fun upsertNumericFact(fact: PlantNumericFact) {
            plantNumericFactDao.upsert(fact.toEntity())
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

        override suspend fun deleteTemporalFact(
            plantId: String,
            kind: PlantTemporalFactKind,
        ) {
            plantTemporalFactDao.deleteForPlantByKind(plantId, kind)
        }

        override suspend fun upsertNote(note: PlantNote) {
            plantNoteDao.upsert(note.toEntity())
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
            plantRelationshipDao.deleteForPlant(plantId)
            relationships.forEach { plantRelationshipDao.upsert(it.toEntity()) }
        }

        override suspend fun upsertProblemRelationship(relationship: PlantProblemRelationship) {
            plantProblemRelationshipDao.upsert(relationship.toEntity())
        }

        override suspend fun replaceProblemRelationshipsForPlant(
            plantId: String,
            relationships: List<PlantProblemRelationship>,
        ) {
            plantProblemRelationshipDao.deleteForPlant(plantId)
            relationships.forEach { plantProblemRelationshipDao.upsert(it.toEntity()) }
        }

        override suspend fun upsertPlantSource(source: PlantSource) {
            plantSourceDao.upsert(source.toEntity())
        }

        override suspend fun replacePlantSourcesForPlant(
            plantId: String,
            sources: List<PlantSource>,
        ) {
            plantSourceDao.deleteForPlant(plantId)
            sources.forEach { plantSourceDao.upsert(it.toEntity()) }
        }
    }
