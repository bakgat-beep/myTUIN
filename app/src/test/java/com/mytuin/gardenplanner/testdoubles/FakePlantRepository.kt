package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

@Suppress("TooManyFunctions")
class FakePlantRepository(
    initialPlants: List<Plant> = emptyList(),
    initialCultivars: List<Cultivar> = emptyList(),
    initialAliases: List<PlantAlias> = emptyList(),
    initialTemporalFacts: List<PlantTemporalFact> = emptyList(),
    initialSources: List<PlantSource> = emptyList(),
    initialMultiValues: List<PlantMultiValue> = emptyList(),
    initialNumericFacts: List<PlantNumericFact> = emptyList(),
    initialRelationships: List<PlantRelationship> = emptyList(),
    initialNotes: List<PlantNote> = emptyList(),
    initialProblemRelationships: List<PlantProblemRelationship> = emptyList(),
) : PlantRepository {
    private val plants = MutableStateFlow(initialPlants)
    private val cultivars = MutableStateFlow(initialCultivars)
    private val aliases = MutableStateFlow(initialAliases)
    private val temporalFacts = MutableStateFlow(initialTemporalFacts)
    private val sources = MutableStateFlow(initialSources)
    private val multiValues = MutableStateFlow(initialMultiValues)
    private val numericFacts = MutableStateFlow(initialNumericFacts)
    private val relationships = MutableStateFlow(initialRelationships)
    private val notes = MutableStateFlow(initialNotes)
    private val problemRelationships = MutableStateFlow(initialProblemRelationships)

    fun setPlants(newPlants: List<Plant>) {
        plants.value = newPlants
    }

    internal fun upsertPlantRecord(plant: Plant) {
        plants.value = plants.value.filterNot { it.id == plant.id } + plant
    }

    internal fun replaceAliasesRecord(
        plantId: String,
        newAliases: List<PlantAlias>,
    ) {
        aliases.value = aliases.value.filterNot { it.plantId == plantId } + newAliases
    }

    internal fun upsertCultivarRecord(cultivar: Cultivar) {
        cultivars.value = cultivars.value.filterNot { it.id == cultivar.id } + cultivar
    }

    internal fun replaceMultiValuesByKindRecord(
        plantId: String,
        kind: PlantMultiValueKind,
        values: List<PlantMultiValue>,
    ) {
        multiValues.value = multiValues.value.filterNot { it.plantId == plantId && multiValueKindOf(it) == kind } + values
    }

    internal fun replaceMultiValuesForPlantRecord(
        plantId: String,
        values: List<PlantMultiValue>,
    ) {
        multiValues.value = multiValues.value.filterNot { it.plantId == plantId } + values
    }

    internal fun upsertMultiValueRecord(value: PlantMultiValue) {
        val kind = multiValueKindOf(value)
        val key = multiValueKeyOf(value)
        multiValues.value =
            multiValues.value.filterNot {
                it.plantId == value.plantId && multiValueKindOf(it) == kind && multiValueKeyOf(it) == key
            } + value
    }

    internal fun upsertNumericFactRecord(fact: PlantNumericFact) {
        numericFacts.value =
            numericFacts.value.filterNot { it.plantId == fact.plantId && it.factKind == fact.factKind } + fact
    }

    internal fun replaceNumericFactsForPlantRecord(
        plantId: String,
        facts: List<PlantNumericFact>,
    ) {
        numericFacts.value = numericFacts.value.filterNot { it.plantId == plantId } + facts
    }

    internal fun deleteNumericFactRecord(
        plantId: String,
        kind: PlantNumericFactKind,
    ) {
        numericFacts.value = numericFacts.value.filterNot { it.plantId == plantId && it.factKind == kind }
    }

    internal fun upsertTemporalFactRecord(fact: PlantTemporalFact) {
        temporalFacts.value =
            temporalFacts.value.filterNot { it.plantId == fact.plantId && it.factKind == fact.factKind } + fact
    }

    internal fun replaceTemporalFactsForPlantRecord(
        plantId: String,
        facts: List<PlantTemporalFact>,
    ) {
        temporalFacts.value = temporalFacts.value.filterNot { it.plantId == plantId } + facts
    }

    internal fun deleteTemporalFactRecord(
        plantId: String,
        kind: PlantTemporalFactKind,
    ) {
        temporalFacts.value = temporalFacts.value.filterNot { it.plantId == plantId && it.factKind == kind }
    }

    internal fun upsertNoteRecord(note: PlantNote) {
        notes.value = notes.value.filterNot { it.plantId == note.plantId && it.noteKind == note.noteKind } + note
    }

    internal fun replaceNotesForPlantRecord(
        plantId: String,
        newNotes: List<PlantNote>,
    ) {
        notes.value = notes.value.filterNot { it.plantId == plantId } + newNotes
    }

    internal fun deleteNoteRecord(
        plantId: String,
        kind: PlantNoteKind,
    ) {
        notes.value = notes.value.filterNot { it.plantId == plantId && it.noteKind == kind }
    }

    internal fun upsertRelationshipRecord(relationship: PlantRelationship) {
        relationships.value =
            relationships.value.filterNot {
                it.plantId == relationship.plantId &&
                    it.relatedPlantId == relationship.relatedPlantId &&
                    it.relationshipType == relationship.relationshipType
            } + relationship
    }

    internal fun replaceRelationshipsRecord(
        plantId: String,
        newRelationships: List<PlantRelationship>,
    ) {
        relationships.value = relationships.value.filterNot { it.plantId == plantId } + newRelationships
    }

    internal fun upsertProblemRelationshipRecord(relationship: PlantProblemRelationship) {
        problemRelationships.value =
            problemRelationships.value.filterNot {
                it.plantId == relationship.plantId &&
                    it.problemId == relationship.problemId &&
                    it.relationshipType == relationship.relationshipType
            } + relationship
    }

    internal fun replaceProblemRelationshipsRecord(
        plantId: String,
        newRelationships: List<PlantProblemRelationship>,
    ) {
        problemRelationships.value = problemRelationships.value.filterNot { it.plantId == plantId } + newRelationships
    }

    internal fun upsertSourceRecord(source: PlantSource) {
        sources.value =
            sources.value.filterNot { it.plantId == source.plantId && it.sourceId == source.sourceId } + source
    }

    internal fun replaceSourcesRecord(
        plantId: String,
        newSources: List<PlantSource>,
    ) {
        sources.value = sources.value.filterNot { it.plantId == plantId } + newSources
    }

    internal fun getAllAliasesSnapshot(): List<PlantAlias> = aliases.value

    internal fun getAllNotesSnapshot(): List<PlantNote> = notes.value

    internal fun getAllSourcesSnapshot(): List<PlantSource> = sources.value

    override fun observePlants(): Flow<List<Plant>> = plants

    override suspend fun getPlant(id: String): Plant? = plants.value.firstOrNull { it.id == id }

    override suspend fun getCultivar(id: String): Cultivar? = cultivars.value.firstOrNull { it.id == id }

    override fun observeAliasesForPlant(plantId: String): Flow<List<PlantAlias>> =
        aliases.map { list -> list.filter { it.plantId == plantId } }

    override fun observeCultivarsForPlant(plantId: String): Flow<List<Cultivar>> =
        cultivars.map { list -> list.filter { it.plantId == plantId } }

    override fun observeAllMultiValuesForPlant(plantId: String): Flow<List<PlantMultiValue>> =
        multiValues.map { list -> list.filter { it.plantId == plantId } }

    override fun observeMultiValuesForPlant(
        plantId: String,
        kind: PlantMultiValueKind,
    ): Flow<List<PlantMultiValue>> = multiValues.map { list -> list.filter { it.plantId == plantId && multiValueKindOf(it) == kind } }

    override fun observeNumericFactsForPlant(plantId: String): Flow<List<PlantNumericFact>> =
        numericFacts.map { list -> list.filter { it.plantId == plantId } }

    override fun observeTemporalFactsForPlant(plantId: String): Flow<List<PlantTemporalFact>> =
        temporalFacts.map { list -> list.filter { it.plantId == plantId } }

    override fun observeNotesForPlant(plantId: String): Flow<List<PlantNote>> = notes.map { list -> list.filter { it.plantId == plantId } }

    override fun observeRelationshipsForPlant(plantId: String): Flow<List<PlantRelationship>> =
        relationships.map { list -> list.filter { it.plantId == plantId } }

    override fun observeProblemRelationshipsForPlant(plantId: String): Flow<List<PlantProblemRelationship>> =
        problemRelationships.map { list -> list.filter { it.plantId == plantId } }

    override fun observeSourcesForPlant(plantId: String): Flow<List<PlantSource>> =
        sources.map { list -> list.filter { it.plantId == plantId } }

    override fun observeAllAliases(): Flow<List<PlantAlias>> = aliases

    override fun observeAllCultivars(): Flow<List<Cultivar>> = cultivars

    override fun observeAllMultiValues(): Flow<List<PlantMultiValue>> = multiValues

    override fun observeAllNumericFacts(): Flow<List<PlantNumericFact>> = numericFacts

    override fun observeAllTemporalFacts(): Flow<List<PlantTemporalFact>> = temporalFacts

    override fun observeAllRelationships(): Flow<List<PlantRelationship>> = relationships

    override fun observeAllProblemRelationships(): Flow<List<PlantProblemRelationship>> = problemRelationships

    override suspend fun getAllCultivars(): List<Cultivar> = cultivars.value

    override suspend fun getAllMultiValues(): List<PlantMultiValue> = multiValues.value

    override suspend fun getAllNumericFacts(): List<PlantNumericFact> = numericFacts.value

    override suspend fun getAllTemporalFacts(): List<PlantTemporalFact> = temporalFacts.value

    override suspend fun getAllRelationships(): List<PlantRelationship> = relationships.value

    override suspend fun getAllProblemRelationships(): List<PlantProblemRelationship> = problemRelationships.value

    private fun multiValueKindOf(value: PlantMultiValue): PlantMultiValueKind = primaryKindOf(value) ?: secondaryKindOf(value)

    private fun primaryKindOf(value: PlantMultiValue): PlantMultiValueKind? =
        when (value) {
            is PlantMultiValue.Role -> PlantMultiValueKind.PLANT_ROLE
            is PlantMultiValue.FoodProduction -> PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY
            is PlantMultiValue.Habit -> PlantMultiValueKind.GROWTH_HABIT
            is PlantMultiValue.Root -> PlantMultiValueKind.ROOT_BEHAVIOUR
            is PlantMultiValue.Growing -> PlantMultiValueKind.GROWING_METHOD
            is PlantMultiValue.Propagation -> PlantMultiValueKind.PROPAGATION_METHOD
            is PlantMultiValue.Stock -> PlantMultiValueKind.PLANTING_STOCK
            else -> null
        }

    private fun secondaryKindOf(value: PlantMultiValue): PlantMultiValueKind =
        when (value) {
            is PlantMultiValue.WaterRequirementLevel -> PlantMultiValueKind.WATER_REQUIREMENT
            is PlantMultiValue.PreferredSoil -> PlantMultiValueKind.PREFERRED_SOIL
            is PlantMultiValue.SoilDrainagePreference -> PlantMultiValueKind.SOIL_DRAINAGE
            is PlantMultiValue.Rotation -> PlantMultiValueKind.ROTATION_GROUP
            is PlantMultiValue.Toxic -> PlantMultiValueKind.TOXIC_PART
            is PlantMultiValue.Preservation -> PlantMultiValueKind.PRESERVATION_METHOD
            is PlantMultiValue.Support -> PlantMultiValueKind.SUPPORT_TYPE
            else -> error("Unhandled PlantMultiValue subtype: $value")
        }

    private fun multiValueKeyOf(value: PlantMultiValue): String = primaryKeyOf(value) ?: secondaryKeyOf(value)

    private fun primaryKeyOf(value: PlantMultiValue): String? =
        when (value) {
            is PlantMultiValue.Role -> value.role.id
            is PlantMultiValue.FoodProduction -> value.category.id
            is PlantMultiValue.Habit -> value.habit.id
            is PlantMultiValue.Root -> value.behaviour.id
            is PlantMultiValue.Growing -> value.method.id
            is PlantMultiValue.Propagation -> value.method.id
            is PlantMultiValue.Stock -> value.stock.id
            else -> null
        }

    private fun secondaryKeyOf(value: PlantMultiValue): String =
        when (value) {
            is PlantMultiValue.WaterRequirementLevel -> value.requirement.id
            is PlantMultiValue.PreferredSoil -> value.texture.id
            is PlantMultiValue.SoilDrainagePreference -> value.drainage.id
            is PlantMultiValue.Rotation -> value.rotationGroupId
            is PlantMultiValue.Toxic -> value.part.id
            is PlantMultiValue.Preservation -> value.method.id
            is PlantMultiValue.Support -> value.supportType.id
            else -> error("Unhandled PlantMultiValue subtype: $value")
        }
}
