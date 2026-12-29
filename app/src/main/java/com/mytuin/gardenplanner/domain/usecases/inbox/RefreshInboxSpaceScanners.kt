package com.mytuin.gardenplanner.domain.usecases.inbox

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.NewInboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus

internal data class InboxSnapshot(
    val existingAll: List<InboxItem>,
    val spaces: List<GrowingSpace>,
    val instances: List<PlantInstance>,
    val observedSpaceIds: Set<String>,
    val measuredSpaceIds: Set<String>,
    val soilRecordSpaceIds: Set<String> = emptySet(),
    val plans: List<Plan>,
    val plannedSpaceIds: Set<String>,
    val plantsById: Map<String, Plant>,
    val temporalFactsByPlantId: Map<String, List<PlantTemporalFact>>,
    val multiValuesByPlantId: Map<String, List<PlantMultiValue>>,
    val relationshipsByPlantId: Map<String, List<PlantRelationship>>,
    val problems: List<Problem>,
    val experiments: List<Experiment>,
    val historyBySpaceId: Map<String, List<PlantInstanceHistory>> = emptyMap(),
)

@Suppress("TooManyFunctions")
internal object RefreshInboxSpaceScanners {
    private const val MAX_PLAN_ITEMS = 5
    private const val MAX_OPPORTUNITY_ITEMS = 2
    private const val MONTHS_IN_YEAR = 12
    private val CONFLICT_RELATIONSHIP_TYPES = setOf(PlantRelationshipType.AVOID, PlantRelationshipType.COMPETITIVE)
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.FAILED,
        )
    private val PLANTING_FACT_KINDS =
        setOf(
            PlantTemporalFactKind.SOWING_PERIOD,
            PlantTemporalFactKind.PLANTING_PERIOD,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
        )

    suspend fun checkRotationWarnings(
        gardenId: String,
        snapshot: InboxSnapshot,
        insertRule: suspend (List<InboxItem>, String, String?, Long, NewInboxItem) -> Unit,
        autoCompletePrefix: suspend (List<InboxItem>, String, Set<String>) -> Unit,
    ) {
        val instancesById = snapshot.instances.associateBy { it.id }
        val instancesBySpace = snapshot.instances.filter { it.growingSpaceId != null }.groupBy { it.growingSpaceId }
        val activeRuleIds = mutableSetOf<String>()
        snapshot.spaces.forEach { space ->
            val inSpace = instancesBySpace[space.id].orEmpty()
            val activeInst = inSpace.filter { it.status == RecordStatus.ACTIVE && it.lifecycle !in PAST_LIFECYCLES }
            val activeIds = activeInst.map { it.id }.toSet()
            val historicalInSpace =
                snapshot.historyBySpaceId[space.id]
                    .orEmpty()
                    .mapNotNull { instancesById[it.plantInstanceId] }
                    .filter { it.id !in activeIds }
            val pastInst = (inSpace.filter { it.lifecycle in PAST_LIFECYCLES } + historicalInSpace).distinctBy { it.id }

            val overlap = rotationKeysFor(activeInst, snapshot).intersect(rotationKeysFor(pastInst, snapshot))
            overlap.sorted().forEach { key ->
                val displayLabel = key.removePrefix("rot_").replace('_', ' ')
                val ruleId = RefreshInboxItems.rotationRuleId(space.id, key)
                val legacyTitle = "${RefreshInboxItems.LEGACY_PREFIX_ROTATION} check in ${space.name}: $displayLabel"
                activeRuleIds.add(ruleId)
                insertRule(
                    snapshot.existingAll,
                    ruleId,
                    legacyTitle,
                    inSpace.maxOfOrNull { it.updatedAt } ?: space.updatedAt,
                    NewInboxItem(
                        gardenId = gardenId,
                        itemType = InboxItemType.WARNING,
                        priority = PlanningPriority.HIGH,
                        title = legacyTitle,
                        description =
                            "A $displayLabel crop is growing in ${space.name} where another $displayLabel crop grew earlier. " +
                                "Monitor soil health or rotate next planting.",
                        relatedEntityType = InboxItemRelatedEntityType.RECOMMENDATION,
                        relatedEntityId = ruleId,
                    ),
                )
            }
        }
        autoCompletePrefix(snapshot.existingAll, RefreshInboxItems.PREFIX_ROTATION, activeRuleIds)
    }

    private fun rotationKeysFor(
        instances: List<PlantInstance>,
        snapshot: InboxSnapshot,
    ): Set<String> =
        buildSet {
            instances.forEach { inst ->
                snapshot.plantsById[inst.plantId]
                    ?.family
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::add)
                snapshot.multiValuesByPlantId[inst.plantId]
                    .orEmpty()
                    .filterIsInstance<PlantMultiValue.Rotation>()
                    .forEach { rot -> add(rot.rotationGroupId) }
            }
        }

    suspend fun checkCompanionConflicts(
        gardenId: String,
        snapshot: InboxSnapshot,
        insertRule: suspend (List<InboxItem>, String, String?, Long, NewInboxItem) -> Unit,
        autoCompletePrefix: suspend (List<InboxItem>, String, Set<String>) -> Unit,
    ) {
        val activeBySpace =
            snapshot.instances
                .filter { it.growingSpaceId != null && it.status == RecordStatus.ACTIVE && it.lifecycle !in PAST_LIFECYCLES }
                .groupBy { it.growingSpaceId }
        val activeRuleIds = mutableSetOf<String>()

        snapshot.spaces.forEach { space ->
            scanSpaceCompanionConflicts(
                gardenId = gardenId,
                space = space,
                activeInSpace = activeBySpace[space.id].orEmpty(),
                snapshot = snapshot,
                activeRuleIds = activeRuleIds,
                insertRule = insertRule,
            )
        }
        autoCompletePrefix(snapshot.existingAll, RefreshInboxItems.PREFIX_COMPANION_CONFLICT, activeRuleIds)
    }

    @Suppress("LongParameterList")
    private suspend fun scanSpaceCompanionConflicts(
        gardenId: String,
        space: GrowingSpace,
        activeInSpace: List<PlantInstance>,
        snapshot: InboxSnapshot,
        activeRuleIds: MutableSet<String>,
        insertRule: suspend (List<InboxItem>, String, String?, Long, NewInboxItem) -> Unit,
    ) {
        val plantIds = activeInSpace.map { it.plantId }.distinct()
        val updatedAt = activeInSpace.maxOfOrNull { it.updatedAt } ?: space.updatedAt
        for (i in plantIds.indices) {
            val firstId = plantIds[i]
            val rels = snapshot.relationshipsByPlantId[firstId].orEmpty()
            for (j in (i + 1) until plantIds.size) {
                val secondId = plantIds[j]
                val reverseRels = snapshot.relationshipsByPlantId[secondId].orEmpty()
                val rel =
                    rels.firstOrNull { it.relatedPlantId == secondId && it.relationshipType in CONFLICT_RELATIONSHIP_TYPES }
                        ?: reverseRels.firstOrNull { it.relatedPlantId == firstId && it.relationshipType in CONFLICT_RELATIONSHIP_TYPES }
                        ?: continue
                val pair = listOf(firstId, secondId).sorted()
                val ruleId = RefreshInboxItems.companionConflictRuleId(space.id, pair[0], pair[1])
                val nameA = snapshot.plantsById[firstId]?.canonicalName ?: firstId
                val nameB = snapshot.plantsById[secondId]?.canonicalName ?: secondId
                activeRuleIds.add(ruleId)
                insertRule(
                    snapshot.existingAll,
                    ruleId,
                    null,
                    updatedAt,
                    NewInboxItem(
                        gardenId = gardenId,
                        itemType = InboxItemType.WARNING,
                        priority = PlanningPriority.HIGH,
                        title = "Antagonist bedmates in ${space.name}: $nameA & $nameB",
                        description =
                            rel.reason
                                ?: "$nameA and $nameB have an antagonistic relationship; consider separating.",
                        relatedEntityType = InboxItemRelatedEntityType.RECOMMENDATION,
                        relatedEntityId = ruleId,
                    ),
                )
            }
        }
    }

    suspend fun checkReadySpaceOpportunities(
        gardenId: String,
        snapshot: InboxSnapshot,
        insertRule: suspend (List<InboxItem>, String, String?, Long, NewInboxItem) -> Unit,
        autoCompletePrefix: suspend (List<InboxItem>, String, Set<String>) -> Unit,
    ) {
        val activeSpaceIdsWithPlants =
            snapshot.instances
                .filter { it.growingSpaceId != null && it.status == RecordStatus.ACTIVE && it.lifecycle !in PAST_LIFECYCLES }
                .mapNotNull { it.growingSpaceId }
                .toSet()
        val candidates =
            snapshot.spaces
                .filter { space ->
                    val hasConditions =
                        space.id in snapshot.observedSpaceIds ||
                            space.id in snapshot.measuredSpaceIds ||
                            space.id in snapshot.soilRecordSpaceIds
                    hasConditions && space.id !in activeSpaceIdsWithPlants && space.id !in snapshot.plannedSpaceIds
                }.sortedBy { it.name.lowercase() }
        val activeRuleIds = candidates.map { RefreshInboxItems.spaceOpportunityRuleId(it.id) }.toSet()
        candidates.take(MAX_OPPORTUNITY_ITEMS).forEach { space ->
            val ruleId = RefreshInboxItems.spaceOpportunityRuleId(space.id)
            insertRule(
                snapshot.existingAll,
                ruleId,
                null,
                space.updatedAt,
                NewInboxItem(
                    gardenId = gardenId,
                    itemType = InboxItemType.ACTION,
                    priority = PlanningPriority.NORMAL,
                    title = "Ready to plant: ${space.name}",
                    description = "${space.name} is empty with site conditions recorded. Open Planner for tailored matches.",
                    relatedEntityType = InboxItemRelatedEntityType.RECOMMENDATION,
                    relatedEntityId = ruleId,
                ),
            )
        }
        autoCompletePrefix(snapshot.existingAll, RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY, activeRuleIds)
    }

    suspend fun checkApproachingPlantingWindows(
        garden: Garden,
        snapshot: InboxSnapshot,
        now: Long,
        insertRule: suspend (List<InboxItem>, String, String?, Long, NewInboxItem) -> Unit,
        autoCompletePrefix: suspend (List<InboxItem>, String, Set<String>) -> Unit,
    ) {
        val currentMonth = SeasonResolver.currentMonth(now, garden.resolvedZoneId())
        val nextMonth = (currentMonth % MONTHS_IN_YEAR) + 1
        val plannedPlantIds =
            snapshot.instances
                .filter {
                    it.status == RecordStatus.ACTIVE &&
                        (it.lifecycle == null || it.lifecycle == PlantInstanceLifecycle.PLANNED)
                }.map { it.plantId }
                .distinct()
        val approachingMatches =
            plannedPlantIds
                .mapNotNull { plantId ->
                    val facts = snapshot.temporalFactsByPlantId[plantId].orEmpty()
                    findApproachingFact(facts, garden, currentMonth, nextMonth)?.let { plantId to it }
                }.sortedBy { (plantId, _) -> (snapshot.plantsById[plantId]?.canonicalName ?: plantId).lowercase() }
        val activeRuleIds =
            approachingMatches.map { (plantId, _) -> RefreshInboxItems.plantingWindowRuleId(plantId, nextMonth) }.toSet()
        approachingMatches.take(MAX_PLAN_ITEMS).forEach { (plantId, approaching) ->
            val (fact, start, end) = approaching
            val ruleId = RefreshInboxItems.plantingWindowRuleId(plantId, nextMonth)
            val plantName = snapshot.plantsById[plantId]?.canonicalName ?: plantId
            val kindLabel = factKindSummaryLabel(fact.factKind)
            val updatedAt =
                snapshot.instances
                    .filter { it.plantId == plantId && it.status == RecordStatus.ACTIVE }
                    .maxOfOrNull { it.updatedAt } ?: now
            insertRule(
                snapshot.existingAll,
                ruleId,
                null,
                updatedAt,
                NewInboxItem(
                    gardenId = garden.id,
                    itemType = InboxItemType.ACTION,
                    priority = PlanningPriority.NORMAL,
                    title = "Window starts ${SeasonResolver.monthName(nextMonth)}: $plantName",
                    description =
                        "Upcoming $kindLabel window (${SeasonResolver.monthRangeLabel(start, end)}) " +
                            "for planned $plantName.",
                    relatedEntityType = InboxItemRelatedEntityType.RECOMMENDATION,
                    relatedEntityId = ruleId,
                ),
            )
        }
        autoCompletePrefix(snapshot.existingAll, RefreshInboxItems.PREFIX_PLANTING_WINDOW, activeRuleIds)
    }

    private fun findApproachingFact(
        facts: List<PlantTemporalFact>,
        garden: Garden,
        currentMonth: Int,
        nextMonth: Int,
    ): Triple<PlantTemporalFact, Int, Int>? =
        facts
            .filter { it.factKind in PLANTING_FACT_KINDS }
            .firstNotNullOfOrNull { fact ->
                val adapted = SeasonResolver.adaptWindow(fact, garden.effectiveHemisphere())
                val start = adapted.startMonth ?: return@firstNotNullOfOrNull null
                val end = adapted.endMonth ?: return@firstNotNullOfOrNull null
                val startsNextMonth =
                    !SeasonResolver.isMonthInWindow(currentMonth, start, end) &&
                        SeasonResolver.isMonthInWindow(nextMonth, start, end)
                if (startsNextMonth) Triple(fact, start, end) else null
            }

    private fun factKindSummaryLabel(kind: PlantTemporalFactKind): String =
        when (kind) {
            PlantTemporalFactKind.SOWING_PERIOD -> "sowing"
            PlantTemporalFactKind.TRANSPLANTING_PERIOD -> "transplanting"
            PlantTemporalFactKind.PLANTING_PERIOD -> "planting"
            PlantTemporalFactKind.FLOWERING_PERIOD -> "flowering"
            PlantTemporalFactKind.FRUITING_PERIOD -> "fruiting"
            PlantTemporalFactKind.HARVEST_PERIOD -> "harvest"
        }
}
