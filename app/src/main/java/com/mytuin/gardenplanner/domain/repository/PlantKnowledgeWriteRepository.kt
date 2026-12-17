package com.mytuin.gardenplanner.domain.repository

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
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import kotlinx.coroutines.flow.Flow

/**
 * Write path and cultivar-override queries for custom/imported plant knowledge.
 *
 * Kept separate from [PlantRepository] to preserve single responsibility and keep
 * existing catalog readers unaffected.
 */
@Suppress("TooManyFunctions")
interface PlantKnowledgeWriteRepository {
    fun observeCultivarOverride(cultivarId: String): Flow<CultivarTraitOverride?>

    fun observeCultivarOverridesForPlant(plantId: String): Flow<List<CultivarTraitOverride>>

    fun observeAllCultivarOverrides(): Flow<List<CultivarTraitOverride>>

    suspend fun getCultivarOverride(cultivarId: String): CultivarTraitOverride?

    suspend fun getAllCultivarOverrides(): List<CultivarTraitOverride>

    suspend fun getAllAliases(): List<PlantAlias>

    suspend fun getAllNotes(): List<PlantNote>

    suspend fun getAllSources(): List<PlantSource>

    suspend fun upsertPlant(plant: Plant)

    suspend fun replaceAliasesForPlant(
        plantId: String,
        aliases: List<PlantAlias>,
    )

    suspend fun upsertCultivar(cultivar: Cultivar)

    suspend fun upsertCultivarOverride(override: CultivarTraitOverride)

    suspend fun replaceMultiValuesByKind(
        plantId: String,
        kind: PlantMultiValueKind,
        values: List<PlantMultiValue>,
    )

    suspend fun replaceMultiValuesForPlant(
        plantId: String,
        values: List<PlantMultiValue>,
    )

    suspend fun upsertMultiValue(value: PlantMultiValue)

    suspend fun upsertNumericFact(fact: PlantNumericFact)

    suspend fun replaceNumericFactsForPlant(
        plantId: String,
        facts: List<PlantNumericFact>,
    )

    suspend fun deleteNumericFact(
        plantId: String,
        kind: PlantNumericFactKind,
    )

    suspend fun upsertTemporalFact(fact: PlantTemporalFact)

    suspend fun replaceTemporalFactsForPlant(
        plantId: String,
        facts: List<PlantTemporalFact>,
    )

    suspend fun deleteTemporalFact(
        plantId: String,
        kind: PlantTemporalFactKind,
    )

    suspend fun upsertNote(note: PlantNote)

    suspend fun replaceNotesForPlant(
        plantId: String,
        notes: List<PlantNote>,
    )

    suspend fun deleteNote(
        plantId: String,
        kind: PlantNoteKind,
    )

    suspend fun upsertRelationship(relationship: PlantRelationship)

    suspend fun replaceRelationshipsForPlant(
        plantId: String,
        relationships: List<PlantRelationship>,
    )

    suspend fun upsertProblemRelationship(relationship: PlantProblemRelationship)

    suspend fun replaceProblemRelationshipsForPlant(
        plantId: String,
        relationships: List<PlantProblemRelationship>,
    )

    suspend fun upsertPlantSource(source: PlantSource)

    suspend fun replacePlantSourcesForPlant(
        plantId: String,
        sources: List<PlantSource>,
    )
}
