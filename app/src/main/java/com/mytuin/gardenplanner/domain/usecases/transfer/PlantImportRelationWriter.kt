package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.transfer.PlantPackEntry
import kotlinx.coroutines.flow.first

internal data class DeferredPlantLinks(
    val entry: PlantPackEntry,
    val targetPlantId: String,
    val preserveExisting: Boolean,
    val cultivarMap: Map<String, String>,
)

internal data class LinkImportCounts(
    val sources: Int = 0,
    val plantSources: Int = 0,
    val relationships: Int = 0,
    val problemRelationships: Int = 0,
)

/**
 * Persists facts, notes, sources, and deferred knowledge relationships for
 * [ImportPlantKnowledge], guarding built-in plant records from silent overwrite
 * and skipping dangling foreign-key references with clear warnings.
 */
internal class PlantImportRelationWriter(
    private val plantRepository: PlantRepository,
    private val writeRepository: PlantKnowledgeWriteRepository,
    private val sourceRepository: SourceRepository,
    private val problemRepository: ProblemRepository,
) {
    suspend fun insertMissingSources(
        sources: List<Source>,
        now: Long,
        knownSourceIds: MutableSet<String>,
    ): Int {
        var added = 0
        sources.forEach { src ->
            if (src.id !in knownSourceIds) {
                val created = if (src.createdAt > 0L) src else src.copy(createdAt = now)
                sourceRepository.insert(created)
                knownSourceIds += src.id
                added++
            }
        }
        return added
    }

    suspend fun writeFactsAndNotes(
        entry: PlantPackEntry,
        targetPlantId: String,
        preserveExisting: Boolean,
    ) {
        if (!preserveExisting) {
            entry.multiValues.forEach { writeRepository.upsertMultiValue(retargetMultiValue(it, targetPlantId)) }
            entry.numericFacts.forEach { writeRepository.upsertNumericFact(it.copy(plantId = targetPlantId)) }
            entry.temporalFacts.forEach { writeRepository.upsertTemporalFact(it.copy(plantId = targetPlantId)) }
            entry.notes.forEach { writeRepository.upsertNote(it.copy(plantId = targetPlantId)) }
            return
        }
        val existingMulti =
            plantRepository
                .observeAllMultiValuesForPlant(targetPlantId)
                .first()
                .mapTo(HashSet()) { multiValueKey(it) }
        entry.multiValues.forEach { mv ->
            if (multiValueKey(mv) !in existingMulti) {
                writeRepository.upsertMultiValue(retargetMultiValue(mv, targetPlantId))
            }
        }
        val existingNumericKinds =
            plantRepository
                .observeNumericFactsForPlant(targetPlantId)
                .first()
                .mapTo(HashSet()) { it.factKind }
        entry.numericFacts.forEach { nf ->
            if (nf.factKind !in existingNumericKinds) writeRepository.upsertNumericFact(nf.copy(plantId = targetPlantId))
        }
        val existingTemporalKinds =
            plantRepository
                .observeTemporalFactsForPlant(targetPlantId)
                .first()
                .mapTo(HashSet()) { it.factKind }
        entry.temporalFacts.forEach { tf ->
            if (tf.factKind !in existingTemporalKinds) writeRepository.upsertTemporalFact(tf.copy(plantId = targetPlantId))
        }
        val existingNoteKinds =
            plantRepository
                .observeNotesForPlant(targetPlantId)
                .first()
                .mapTo(HashSet()) { it.noteKind }
        entry.notes.forEach { n ->
            if (n.noteKind !in existingNoteKinds) writeRepository.upsertNote(n.copy(plantId = targetPlantId))
        }
    }

    @Suppress("LongParameterList")
    suspend fun writeDeferredLinks(
        deferred: List<DeferredPlantLinks>,
        knownPlantIds: Set<String>,
        plantIdRemap: Map<String, String>,
        knownSourceIds: Set<String>,
        knownCultivarIds: Set<String>,
        warnings: MutableList<String>,
    ): LinkImportCounts {
        var plantSources = 0
        var relationships = 0
        var problemRelationships = 0
        deferred.forEach { item ->
            plantSources += writePlantSources(item, knownSourceIds, warnings)
            relationships += writeRelationships(item, knownPlantIds, plantIdRemap, knownSourceIds, warnings)
            problemRelationships += writeProblemRelationships(item, knownCultivarIds, knownSourceIds, warnings)
        }
        return LinkImportCounts(
            plantSources = plantSources,
            relationships = relationships,
            problemRelationships = problemRelationships,
        )
    }

    private suspend fun writePlantSources(
        item: DeferredPlantLinks,
        knownSourceIds: Set<String>,
        warnings: MutableList<String>,
    ): Int {
        if (item.entry.plantSources.isEmpty()) return 0
        val existing =
            if (item.preserveExisting) {
                plantRepository.observeSourcesForPlant(item.targetPlantId).first().mapTo(HashSet()) { it.sourceId }
            } else {
                emptySet()
            }
        var added = 0
        item.entry.plantSources.forEach { ps ->
            if (ps.sourceId !in knownSourceIds) {
                warnings += "Skipped plant source link for missing source '${ps.sourceId}'."
            } else if (ps.sourceId !in existing) {
                writeRepository.upsertPlantSource(ps.copy(plantId = item.targetPlantId))
                added++
            }
        }
        return added
    }

    @Suppress("LongParameterList")
    private suspend fun writeRelationships(
        item: DeferredPlantLinks,
        knownPlantIds: Set<String>,
        plantIdRemap: Map<String, String>,
        knownSourceIds: Set<String>,
        warnings: MutableList<String>,
    ): Int {
        if (item.entry.relationships.isEmpty()) return 0
        val existingKeys =
            if (item.preserveExisting) {
                plantRepository
                    .observeRelationshipsForPlant(item.targetPlantId)
                    .first()
                    .mapTo(HashSet()) { it.relatedPlantId to it.relationshipType }
            } else {
                emptySet()
            }
        var added = 0
        item.entry.relationships.forEach { rel ->
            val relatedId = plantIdRemap[rel.relatedPlantId] ?: rel.relatedPlantId
            when {
                relatedId == item.targetPlantId ->
                    warnings += "Skipped self-referential relationship on '${item.targetPlantId}'."
                relatedId !in knownPlantIds ->
                    warnings += "Skipped relationship to missing plant '${rel.relatedPlantId}'."
                rel.sourceId != null && rel.sourceId !in knownSourceIds ->
                    warnings += "Skipped relationship for '${item.targetPlantId}' referencing missing source '${rel.sourceId}'."
                (relatedId to rel.relationshipType) !in existingKeys -> {
                    writeRepository.upsertRelationship(rel.copy(plantId = item.targetPlantId, relatedPlantId = relatedId))
                    added++
                }
            }
        }
        return added
    }

    private suspend fun writeProblemRelationships(
        item: DeferredPlantLinks,
        knownCultivarIds: Set<String>,
        knownSourceIds: Set<String>,
        warnings: MutableList<String>,
    ): Int {
        if (item.entry.problemRelationships.isEmpty()) return 0
        val existingKeys =
            if (item.preserveExisting) {
                plantRepository
                    .observeProblemRelationshipsForPlant(item.targetPlantId)
                    .first()
                    .mapTo(HashSet()) { it.problemId to it.relationshipType }
            } else {
                emptySet()
            }
        var added = 0
        item.entry.problemRelationships.forEach { rel ->
            val mappedCultivarId = rel.cultivarId?.let { item.cultivarMap[it] ?: it }
            val problemExists = problemRepository.getProblem(rel.problemId) != null
            when {
                !problemExists ->
                    warnings += "Skipped problem relationship referencing missing problem '${rel.problemId}'."
                mappedCultivarId != null && mappedCultivarId !in knownCultivarIds ->
                    warnings += "Skipped problem relationship referencing missing cultivar '${rel.cultivarId}'."
                rel.sourceId != null && rel.sourceId !in knownSourceIds ->
                    warnings += "Skipped problem relationship referencing missing source '${rel.sourceId}'."
                (rel.problemId to rel.relationshipType) !in existingKeys -> {
                    writeRepository.upsertProblemRelationship(
                        rel.copy(plantId = item.targetPlantId, cultivarId = mappedCultivarId),
                    )
                    added++
                }
            }
        }
        return added
    }

    private fun multiValueKey(mv: PlantMultiValue): Pair<String, String> = primaryMultiValueKey(mv) ?: secondaryMultiValueKey(mv)

    private fun primaryMultiValueKey(mv: PlantMultiValue): Pair<String, String>? =
        when (mv) {
            is PlantMultiValue.Role -> "plant_role" to mv.role.id
            is PlantMultiValue.FoodProduction -> "food_production_category" to mv.category.id
            is PlantMultiValue.Habit -> "growth_habit" to mv.habit.id
            is PlantMultiValue.Root -> "root_behaviour" to mv.behaviour.id
            is PlantMultiValue.Growing -> "growing_method" to mv.method.id
            is PlantMultiValue.Propagation -> "propagation_method" to mv.method.id
            is PlantMultiValue.Stock -> "planting_stock" to mv.stock.id
            else -> null
        }

    private fun secondaryMultiValueKey(mv: PlantMultiValue): Pair<String, String> =
        when (mv) {
            is PlantMultiValue.WaterRequirementLevel -> "water_requirement" to mv.requirement.id
            is PlantMultiValue.PreferredSoil -> "preferred_soil" to mv.texture.id
            is PlantMultiValue.SoilDrainagePreference -> "soil_drainage" to mv.drainage.id
            is PlantMultiValue.Rotation -> "rotation_group" to mv.rotationGroupId
            is PlantMultiValue.Toxic -> "toxic_part" to mv.part.id
            is PlantMultiValue.Preservation -> "preservation_method" to mv.method.id
            is PlantMultiValue.Support -> "support_type" to mv.supportType.id
            else -> error("Unhandled PlantMultiValue subtype: $mv")
        }

    private fun retargetMultiValue(
        mv: PlantMultiValue,
        plantId: String,
    ): PlantMultiValue = retargetGrowthMultiValue(mv, plantId) ?: retargetEnvironmentMultiValue(mv, plantId)

    private fun retargetGrowthMultiValue(
        mv: PlantMultiValue,
        plantId: String,
    ): PlantMultiValue? =
        when (mv) {
            is PlantMultiValue.Role -> mv.copy(plantId = plantId)
            is PlantMultiValue.FoodProduction -> mv.copy(plantId = plantId)
            is PlantMultiValue.Habit -> mv.copy(plantId = plantId)
            is PlantMultiValue.Root -> mv.copy(plantId = plantId)
            is PlantMultiValue.Growing -> mv.copy(plantId = plantId)
            is PlantMultiValue.Propagation -> mv.copy(plantId = plantId)
            is PlantMultiValue.Stock -> mv.copy(plantId = plantId)
            else -> null
        }

    private fun retargetEnvironmentMultiValue(
        mv: PlantMultiValue,
        plantId: String,
    ): PlantMultiValue =
        when (mv) {
            is PlantMultiValue.WaterRequirementLevel -> mv.copy(plantId = plantId)
            is PlantMultiValue.PreferredSoil -> mv.copy(plantId = plantId)
            is PlantMultiValue.SoilDrainagePreference -> mv.copy(plantId = plantId)
            is PlantMultiValue.Rotation -> mv.copy(plantId = plantId)
            is PlantMultiValue.Toxic -> mv.copy(plantId = plantId)
            is PlantMultiValue.Preservation -> mv.copy(plantId = plantId)
            is PlantMultiValue.Support -> mv.copy(plantId = plantId)
            else -> mv
        }
}
