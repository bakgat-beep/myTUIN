package com.mytuin.gardenplanner.testdoubles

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePlantKnowledgeWriteRepository(
    private val plantRepository: FakePlantRepository = FakePlantRepository(),
    initialOverrides: List<CultivarTraitOverride> = emptyList(),
) : PlantKnowledgeWriteRepository {
    private val overrides = MutableStateFlow(initialOverrides)

    override fun observeCultivarOverride(cultivarId: String): Flow<CultivarTraitOverride?> =
        overrides.map { list -> list.firstOrNull { it.cultivarId == cultivarId } }

    override fun observeCultivarOverridesForPlant(plantId: String): Flow<List<CultivarTraitOverride>> =
        overrides.map { list ->
            val cultivarIds = plantRepository.getAllCultivars().filter { it.plantId == plantId }.mapTo(HashSet()) { it.id }
            list.filter { it.cultivarId in cultivarIds }
        }

    override fun observeAllCultivarOverrides(): Flow<List<CultivarTraitOverride>> = overrides

    override suspend fun getCultivarOverride(cultivarId: String): CultivarTraitOverride? =
        overrides.value.firstOrNull { it.cultivarId == cultivarId }

    override suspend fun getAllCultivarOverrides(): List<CultivarTraitOverride> = overrides.value

    override suspend fun getAllAliases(): List<PlantAlias> = plantRepository.getAllAliasesSnapshot()

    override suspend fun getAllNotes(): List<PlantNote> = plantRepository.getAllNotesSnapshot()

    override suspend fun getAllSources(): List<PlantSource> = plantRepository.getAllSourcesSnapshot()

    override suspend fun upsertPlant(plant: Plant) {
        plantRepository.upsertPlantRecord(plant)
    }

    override suspend fun replaceAliasesForPlant(
        plantId: String,
        aliases: List<PlantAlias>,
    ) {
        plantRepository.replaceAliasesRecord(plantId, aliases)
    }

    override suspend fun upsertCultivar(cultivar: Cultivar) {
        plantRepository.upsertCultivarRecord(cultivar)
    }

    override suspend fun upsertCultivarOverride(override: CultivarTraitOverride) {
        overrides.value = overrides.value.filterNot { it.cultivarId == override.cultivarId } + override
    }

    override suspend fun replaceMultiValuesByKind(
        plantId: String,
        kind: PlantMultiValueKind,
        values: List<PlantMultiValue>,
    ) {
        plantRepository.replaceMultiValuesByKindRecord(plantId, kind, values)
    }

    override suspend fun replaceMultiValuesForPlant(
        plantId: String,
        values: List<PlantMultiValue>,
    ) {
        plantRepository.replaceMultiValuesForPlantRecord(plantId, values)
    }

    override suspend fun upsertMultiValue(value: PlantMultiValue) {
        plantRepository.upsertMultiValueRecord(value)
    }

    override suspend fun upsertNumericFact(fact: PlantNumericFact) {
        plantRepository.upsertNumericFactRecord(fact)
    }

    override suspend fun replaceNumericFactsForPlant(
        plantId: String,
        facts: List<PlantNumericFact>,
    ) {
        plantRepository.replaceNumericFactsForPlantRecord(plantId, facts)
    }

    override suspend fun deleteNumericFact(
        plantId: String,
        kind: PlantNumericFactKind,
    ) {
        plantRepository.deleteNumericFactRecord(plantId, kind)
    }

    override suspend fun upsertTemporalFact(fact: PlantTemporalFact) {
        plantRepository.upsertTemporalFactRecord(fact)
    }

    override suspend fun replaceTemporalFactsForPlant(
        plantId: String,
        facts: List<PlantTemporalFact>,
    ) {
        plantRepository.replaceTemporalFactsForPlantRecord(plantId, facts)
    }

    override suspend fun deleteTemporalFact(
        plantId: String,
        kind: PlantTemporalFactKind,
    ) {
        plantRepository.deleteTemporalFactRecord(plantId, kind)
    }

    override suspend fun upsertNote(note: PlantNote) {
        plantRepository.upsertNoteRecord(note)
    }

    override suspend fun replaceNotesForPlant(
        plantId: String,
        notes: List<PlantNote>,
    ) {
        plantRepository.replaceNotesForPlantRecord(plantId, notes)
    }

    override suspend fun deleteNote(
        plantId: String,
        kind: PlantNoteKind,
    ) {
        plantRepository.deleteNoteRecord(plantId, kind)
    }

    override suspend fun upsertRelationship(relationship: PlantRelationship) {
        plantRepository.upsertRelationshipRecord(relationship)
    }

    override suspend fun replaceRelationshipsForPlant(
        plantId: String,
        relationships: List<PlantRelationship>,
    ) {
        plantRepository.replaceRelationshipsRecord(plantId, relationships)
    }

    override suspend fun upsertProblemRelationship(relationship: PlantProblemRelationship) {
        plantRepository.upsertProblemRelationshipRecord(relationship)
    }

    override suspend fun replaceProblemRelationshipsForPlant(
        plantId: String,
        relationships: List<PlantProblemRelationship>,
    ) {
        plantRepository.replaceProblemRelationshipsRecord(plantId, relationships)
    }

    override suspend fun upsertPlantSource(source: PlantSource) {
        plantRepository.upsertSourceRecord(source)
    }

    override suspend fun replacePlantSourcesForPlant(
        plantId: String,
        sources: List<PlantSource>,
    ) {
        plantRepository.replaceSourcesRecord(plantId, sources)
    }
}
