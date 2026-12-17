package com.mytuin.gardenplanner.domain.usecases.inbox

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.NewInboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/**
 * Deterministic Inbox scanner generating non-duplicating actionable notifications
 * keyed by canonical rule / entity IDs rather than UI titles.
 */
@Suppress("LongParameterList", "TooManyFunctions")
class RefreshInboxItems
    @Inject
    constructor(
        private val gardenRepository: GardenRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        private val plantRepository: PlantRepository,
        private val observationRepository: ObservationRepository,
        private val measurementRepository: MeasurementRepository,
        private val planRepository: PlanRepository,
        private val problemRepository: ProblemRepository,
        private val experimentRepository: ExperimentRepository,
        private val inboxItemRepository: InboxItemRepository,
        private val createInboxItem: CreateInboxItem,
        private val updateInboxItemStatus: UpdateInboxItemStatus,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(gardenId: String) {
            val garden = gardenRepository.getGarden(gardenId) ?: return
            val snapshot = loadSnapshot(gardenId)
            val now = clock.nowMillis()
            val today = Instant.ofEpochMilli(now).atZone(garden.resolvedZoneId()).toLocalDate()

            checkGardenLocation(garden, snapshot.existingAll)
            checkMissingSpaceConditions(gardenId, snapshot)
            checkUnplacedPlants(gardenId, snapshot.instances.filter { it.status == RecordStatus.ACTIVE }, snapshot.existingAll)
            RefreshInboxSpaceScanners.checkRotationWarnings(gardenId, snapshot, ::insertIfAbsentByRule, ::autoCompleteOrphansByPrefix)
            RefreshInboxSpaceScanners.checkCompanionConflicts(gardenId, snapshot, ::insertIfAbsentByRule, ::autoCompleteOrphansByPrefix)
            RefreshInboxSpaceScanners.checkReadySpaceOpportunities(
                gardenId = gardenId,
                snapshot = snapshot,
                insertRule = ::insertIfAbsentByRule,
                autoCompletePrefix = ::autoCompleteOrphansByPrefix,
            )
            checkPendingAndOverduePlans(gardenId, snapshot.plans, snapshot.existingAll, now, today)
            RefreshInboxSpaceScanners.checkApproachingPlantingWindows(
                garden = garden,
                snapshot = snapshot,
                now = now,
                insertRule = ::insertIfAbsentByRule,
                autoCompletePrefix = ::autoCompleteOrphansByPrefix,
            )
            checkSevereProblems(gardenId, snapshot.problems, snapshot.existingAll)
            checkExperiments(gardenId, snapshot.experiments, snapshot.existingAll, now, today)
        }

        private suspend fun loadSnapshot(gardenId: String): InboxSnapshot =
            coroutineScope {
                val existingDeferred = async { inboxItemRepository.observeInboxItemsInGarden(gardenId, includeClosed = true).first() }
                val spacesDeferred =
                    async {
                        growingSpaceRepository.observeGrowingSpacesInGarden(gardenId).first().filter {
                            it.status == RecordStatus.ACTIVE
                        }
                    }
                val instancesDeferred =
                    async { plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true).first() }
                val obsDeferred =
                    async {
                        observationRepository
                            .observeObservationsInGarden(gardenId)
                            .first()
                            .mapNotNull { it.growingSpaceId }
                            .toSet()
                    }
                val measDeferred =
                    async {
                        measurementRepository
                            .observeMeasurementsInGarden(gardenId)
                            .first()
                            .mapNotNull { it.growingSpaceId }
                            .toSet()
                    }
                val plansDeferred = async { planRepository.observePlansInGarden(gardenId).first() }
                val plantsDeferred = async { plantRepository.observePlants().first().associateBy { it.id } }
                val temporalDeferred = async { plantRepository.getAllTemporalFacts().groupBy { it.plantId } }
                val multiDeferred = async { plantRepository.getAllMultiValues().groupBy { it.plantId } }
                val relDeferred = async { plantRepository.getAllRelationships().groupBy { it.plantId } }
                val problemsDeferred = async { problemRepository.observeProblemsInGarden(gardenId, includeArchived = false).first() }
                val experimentsDeferred = async { experimentRepository.observeExperimentsInGarden(gardenId).first() }
                val spaces = spacesDeferred.await()
                val historyBySpaceId =
                    spaces
                        .map { space -> async { space.id to plantInstanceHistoryRepository.getHistoryForSpace(space.id) } }
                        .awaitAll()
                        .toMap()
                val plans = plansDeferred.await()
                InboxSnapshot(
                    existingAll = existingDeferred.await(),
                    spaces = spaces,
                    instances = instancesDeferred.await(),
                    observedSpaceIds = obsDeferred.await(),
                    measuredSpaceIds = measDeferred.await(),
                    plans = plans,
                    plannedSpaceIds = loadPlannedSpaceIds(plans),
                    plantsById = plantsDeferred.await(),
                    temporalFactsByPlantId = temporalDeferred.await(),
                    multiValuesByPlantId = multiDeferred.await(),
                    relationshipsByPlantId = relDeferred.await(),
                    problems = problemsDeferred.await(),
                    experiments = experimentsDeferred.await(),
                    historyBySpaceId = historyBySpaceId,
                )
            }

        private suspend fun loadPlannedSpaceIds(plans: List<com.mytuin.gardenplanner.domain.model.garden.Plan>): Set<String> =
            coroutineScope {
                plans
                    .filter { it.status in ACTIONABLE_PLAN_STATUSES && it.recordStatus != RecordStatus.ARCHIVED }
                    .map { plan -> async { planRepository.observeTargetsForPlan(plan.id).first() } }
                    .awaitAll()
                    .flatten()
                    .filter { it.targetType == PlanTargetType.GROWING_SPACE }
                    .map { it.targetId }
                    .toSet()
            }

        private suspend fun checkGardenLocation(
            garden: Garden,
            existingAll: List<InboxItem>,
        ) {
            val missing = !garden.evaluateLocationCompleteness().isSetupComplete
            if (missing) {
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = RULE_GARDEN_LOCATION,
                    legacyTitle = TITLE_SET_LOCATION,
                    contextUpdatedAt = garden.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = garden.id,
                            itemType = InboxItemType.INFORMATION_REQUEST,
                            priority = PlanningPriority.HIGH,
                            title = TITLE_SET_LOCATION,
                            description =
                                "Add your country or hemisphere so seasonal sowing and planting windows match your local climate.",
                            relatedEntityId = RULE_GARDEN_LOCATION,
                        ),
                )
            } else {
                autoCompletePendingByRule(existingAll, RULE_GARDEN_LOCATION, TITLE_SET_LOCATION)
            }
        }

        private suspend fun checkMissingSpaceConditions(
            gardenId: String,
            snapshot: InboxSnapshot,
        ) {
            val activeRuleIds = mutableSetOf<String>()
            snapshot.spaces.forEach { space ->
                val ruleId = spaceConditionsRuleId(space.id)
                val legacyTitle = "Record light & soil for ${space.name}"
                val hasData = space.id in snapshot.observedSpaceIds || space.id in snapshot.measuredSpaceIds
                if (!hasData) {
                    activeRuleIds.add(ruleId)
                    insertIfAbsentByRule(
                        existingAll = snapshot.existingAll,
                        ruleId = ruleId,
                        legacyTitle = legacyTitle,
                        contextUpdatedAt = space.updatedAt,
                        item =
                            NewInboxItem(
                                gardenId = gardenId,
                                itemType = InboxItemType.INFORMATION_REQUEST,
                                priority = PlanningPriority.NORMAL,
                                title = legacyTitle,
                                description =
                                    "Recording soil texture, drainage, or sunlight hours improves " +
                                        "recommendation confidence for ${space.name}.",
                                relatedEntityType = InboxItemRelatedEntityType.OBSERVATION,
                                relatedEntityId = ruleId,
                            ),
                    )
                } else {
                    autoCompletePendingByRule(snapshot.existingAll, ruleId, legacyTitle)
                }
            }
            autoCompleteOrphansByPrefix(snapshot.existingAll, PREFIX_SPACE_CONDITIONS, activeRuleIds)
        }

        private suspend fun checkUnplacedPlants(
            gardenId: String,
            activeInstances: List<PlantInstance>,
            existingAll: List<InboxItem>,
        ) {
            val unplaced = activeInstances.filter { it.growingSpaceId == null }
            val unplacedCount = unplaced.size
            if (unplacedCount > 0) {
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = RULE_UNPLACED_PLANTS,
                    legacyTitle = TITLE_UNPLACED_PLANTS,
                    contextUpdatedAt = unplaced.maxOfOrNull { it.updatedAt } ?: 0L,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.ACTION,
                            priority = PlanningPriority.NORMAL,
                            title = TITLE_UNPLACED_PLANTS,
                            description =
                                "$unplacedCount plant(s) are not yet assigned to a growing space. " +
                                    "Assign them to enable bed-level guidance.",
                            relatedEntityId = RULE_UNPLACED_PLANTS,
                        ),
                )
            } else {
                autoCompletePendingByRule(existingAll, RULE_UNPLACED_PLANTS, TITLE_UNPLACED_PLANTS)
            }
        }

        private suspend fun checkPendingAndOverduePlans(
            gardenId: String,
            plans: List<Plan>,
            existingAll: List<InboxItem>,
            now: Long,
            today: LocalDate,
        ) {
            val actionable = plans.filter { it.status in ACTIONABLE_PLAN_STATUSES && it.recordStatus != RecordStatus.ARCHIVED }
            val (overduePlans, upcomingPlans) = actionable.partition { it.plannedStart?.date?.isBefore(today) == true }
            syncOverduePlans(gardenId, overduePlans, existingAll, now, today)
            syncUpcomingPlans(gardenId, upcomingPlans, existingAll, now)
        }

        private suspend fun syncOverduePlans(
            gardenId: String,
            overduePlans: List<Plan>,
            existingAll: List<InboxItem>,
            now: Long,
            today: LocalDate,
        ) {
            val overdueRuleIds = overduePlans.map { planOverdueRuleId(it.id) }.toSet()
            overduePlans.take(MAX_PLAN_ITEMS).forEach { plan ->
                val overdueDays = ChronoUnit.DAYS.between(plan.plannedStart!!.date, today).coerceAtLeast(1L)
                val ruleId = planOverdueRuleId(plan.id)
                val priority = if (overdueDays >= CRITICAL_OVERDUE_DAYS) PlanningPriority.CRITICAL else PlanningPriority.HIGH
                val cadenceNote =
                    plan.recurrence
                        ?.let { " (${it.id} schedule)" }
                        .orEmpty()
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = ruleId,
                    legacyTitle = null,
                    contextUpdatedAt = plan.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.WARNING,
                            priority = priority,
                            title = "Overdue ($overdueDays d): ${humanizePlanAction(plan)}",
                            description = plan.notes ?: "Scheduled task$cadenceNote is past its planned date.",
                            relatedEntityType = InboxItemRelatedEntityType.PLAN,
                            relatedEntityId = ruleId,
                            dueAt = now,
                        ),
                )
            }
            autoCompleteOrphansByPrefix(existingAll, PREFIX_PLAN_OVERDUE, overdueRuleIds)
        }

        private suspend fun syncUpcomingPlans(
            gardenId: String,
            upcomingPlans: List<Plan>,
            existingAll: List<InboxItem>,
            now: Long,
        ) {
            val upcomingPlanIds = upcomingPlans.map { it.id }.toSet()
            upcomingPlans.take(MAX_PLAN_ITEMS).forEach { plan ->
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = plan.id,
                    legacyTitle = null,
                    contextUpdatedAt = plan.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.ACTION,
                            priority = plan.priority ?: PlanningPriority.NORMAL,
                            title = "Planned: ${humanizePlanAction(plan)}",
                            description = plan.notes ?: "Open Planner to track targets or log completion when carried out.",
                            relatedEntityType = InboxItemRelatedEntityType.PLAN,
                            relatedEntityId = plan.id,
                            dueAt = now + ONE_WEEK_MILLIS,
                        ),
                )
            }
            existingAll
                .filter {
                    it.relatedEntityType == InboxItemRelatedEntityType.PLAN &&
                        it.relatedEntityId?.startsWith(PREFIX_PLAN_OVERDUE) == false &&
                        it.relatedEntityId !in upcomingPlanIds &&
                        it.status == InboxItemStatus.PENDING
                }.forEach { item -> updateInboxItemStatus(item.id, InboxItemStatus.COMPLETED) }
        }

        private suspend fun checkSevereProblems(
            gardenId: String,
            problems: List<Problem>,
            existingAll: List<InboxItem>,
        ) {
            val qualifying =
                problems.filter { problem ->
                    problem.status != ProblemStatus.RESOLVED &&
                        problem.recordStatus != RecordStatus.ARCHIVED &&
                        (problem.severity in SEVERE_PROBLEM_LEVELS || problem.priority in URGENT_PROBLEM_PRIORITIES)
                }
            val qualifyingIds = qualifying.map { it.id }.toSet()
            qualifying.take(MAX_PLAN_ITEMS).forEach { problem ->
                val isCritical =
                    problem.severity == ProblemSeverity.CRITICAL || problem.priority == ProblemPriority.URGENT
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = problem.id,
                    legacyTitle = null,
                    contextUpdatedAt = problem.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.WARNING,
                            priority = if (isCritical) PlanningPriority.CRITICAL else PlanningPriority.HIGH,
                            title = "Unresolved issue: ${problem.name}",
                            description =
                                problem.description
                                    ?: problem.notes
                                    ?: "High-severity garden issue remains open. Inspect and record status or resolution.",
                            relatedEntityType = InboxItemRelatedEntityType.PROBLEM,
                            relatedEntityId = problem.id,
                        ),
                )
            }
            existingAll
                .filter {
                    it.relatedEntityType == InboxItemRelatedEntityType.PROBLEM &&
                        it.relatedEntityId !in qualifyingIds &&
                        it.status == InboxItemStatus.PENDING
                }.forEach { item -> updateInboxItemStatus(item.id, InboxItemStatus.COMPLETED) }
        }

        private suspend fun checkExperiments(
            gardenId: String,
            experiments: List<Experiment>,
            existingAll: List<InboxItem>,
            now: Long,
            today: LocalDate,
        ) {
            val stalledActive =
                experiments.filter {
                    it.status == ExperimentStatus.ACTIVE && (now - it.updatedAt) >= STALLED_EXPERIMENT_MILLIS
                }
            val readyPlanned =
                experiments.filter {
                    it.status == ExperimentStatus.PLANNED && (it.startDate == null || !it.startDate.date.isAfter(today))
                }
            val qualifyingIds = (stalledActive + readyPlanned).map { it.id }.toSet()

            stalledActive.take(MAX_EXPERIMENT_ITEMS).forEach { exp ->
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = exp.id,
                    legacyTitle = null,
                    contextUpdatedAt = exp.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.EXPERIMENT,
                            priority = PlanningPriority.NORMAL,
                            title = "Check experiment: ${exp.name}",
                            description = "No updates logged for 14+ days. Record an observation or conclude this trial.",
                            relatedEntityType = InboxItemRelatedEntityType.EXPERIMENT,
                            relatedEntityId = exp.id,
                        ),
                )
            }
            readyPlanned.take(MAX_EXPERIMENT_ITEMS).forEach { exp ->
                insertIfAbsentByRule(
                    existingAll = existingAll,
                    ruleId = exp.id,
                    legacyTitle = null,
                    contextUpdatedAt = exp.updatedAt,
                    item =
                        NewInboxItem(
                            gardenId = gardenId,
                            itemType = InboxItemType.EXPERIMENT,
                            priority = PlanningPriority.NORMAL,
                            title = "Ready to start trial: ${exp.name}",
                            description = "Planned experiment (${exp.question}) is ready to begin.",
                            relatedEntityType = InboxItemRelatedEntityType.EXPERIMENT,
                            relatedEntityId = exp.id,
                        ),
                )
            }
            existingAll
                .filter {
                    it.relatedEntityType == InboxItemRelatedEntityType.EXPERIMENT &&
                        it.relatedEntityId !in qualifyingIds &&
                        it.status == InboxItemStatus.PENDING
                }.forEach { item -> updateInboxItemStatus(item.id, InboxItemStatus.COMPLETED) }
        }

        private suspend fun insertIfAbsentByRule(
            existingAll: List<InboxItem>,
            ruleId: String,
            legacyTitle: String?,
            contextUpdatedAt: Long,
            item: NewInboxItem,
        ) {
            val matching =
                existingAll.filter {
                    it.relatedEntityId == ruleId ||
                        (it.relatedEntityId == null && legacyTitle != null && it.title == legacyTitle)
                }
            if (matching.any { it.status == InboxItemStatus.PENDING }) return
            val latestClosed = matching.maxByOrNull { it.updatedAt }
            val shouldCreate =
                latestClosed == null ||
                    latestClosed.description != item.description ||
                    contextUpdatedAt > latestClosed.updatedAt
            if (shouldCreate) {
                createInboxItem(item)
            }
        }

        private suspend fun autoCompletePendingByRule(
            existingAll: List<InboxItem>,
            ruleId: String,
            legacyTitle: String?,
        ) {
            existingAll
                .filter {
                    it.status == InboxItemStatus.PENDING &&
                        (
                            it.relatedEntityId == ruleId ||
                                (it.relatedEntityId == null && legacyTitle != null && it.title == legacyTitle)
                        )
                }.forEach { item -> updateInboxItemStatus(item.id, InboxItemStatus.COMPLETED) }
        }

        private suspend fun autoCompleteOrphansByPrefix(
            existingAll: List<InboxItem>,
            prefix: String,
            activeRuleIds: Set<String>,
        ) {
            existingAll
                .filter {
                    it.status == InboxItemStatus.PENDING &&
                        it.relatedEntityId?.startsWith(prefix) == true &&
                        it.relatedEntityId !in activeRuleIds
                }.forEach { item -> updateInboxItemStatus(item.id, InboxItemStatus.COMPLETED) }
        }

        private fun humanizePlanAction(plan: Plan): String =
            plan.planType.id
                .replace('_', ' ')
                .replaceFirstChar { it.uppercase() }

        companion object {
            const val TITLE_SET_LOCATION = "Set your garden location"
            const val TITLE_UNPLACED_PLANTS = "Place unassigned plants in a bed"
            const val RULE_GARDEN_LOCATION = "rule:garden_location"
            const val RULE_UNPLACED_PLANTS = "rule:unplaced_plants"
            const val PREFIX_SPACE_CONDITIONS = "rule:space_conditions:"
            const val PREFIX_ROTATION = "rule:rotation:"
            const val PREFIX_COMPANION_CONFLICT = "rule:companion_conflict:"
            const val PREFIX_SPACE_OPPORTUNITY = "rule:space_opportunity:"
            const val PREFIX_PLAN_OVERDUE = "rule:plan_overdue:"
            const val PREFIX_PLANTING_WINDOW = "rule:planting_window:"

            private const val MAX_PLAN_ITEMS = 5
            private const val MAX_EXPERIMENT_ITEMS = 3
            private const val CRITICAL_OVERDUE_DAYS = 7L
            private const val ONE_WEEK_MILLIS = 7L * 24L * 60L * 60L * 1000L
            private const val STALLED_EXPERIMENT_MILLIS = 14L * 24L * 60L * 60L * 1000L

            private val ACTIONABLE_PLAN_STATUSES =
                setOf(PlanningStatus.PLANNED, PlanningStatus.SCHEDULED, PlanningStatus.IN_PROGRESS)
            private val SEVERE_PROBLEM_LEVELS = setOf(ProblemSeverity.MAJOR, ProblemSeverity.CRITICAL)
            private val URGENT_PROBLEM_PRIORITIES = setOf(ProblemPriority.HIGH, ProblemPriority.URGENT)

            fun spaceConditionsRuleId(spaceId: String): String = "$PREFIX_SPACE_CONDITIONS$spaceId"

            fun rotationRuleId(
                spaceId: String,
                family: String,
            ): String = "$PREFIX_ROTATION$spaceId:$family"

            fun companionConflictRuleId(
                spaceId: String,
                plantAId: String,
                plantBId: String,
            ): String = "$PREFIX_COMPANION_CONFLICT$spaceId:$plantAId:$plantBId"

            fun spaceOpportunityRuleId(spaceId: String): String = "$PREFIX_SPACE_OPPORTUNITY$spaceId"

            fun planOverdueRuleId(planId: String): String = "$PREFIX_PLAN_OVERDUE$planId"

            fun plantingWindowRuleId(
                plantId: String,
                month: Int,
            ): String = "$PREFIX_PLANTING_WINDOW$plantId:$month"

            fun extractSpaceId(item: InboxItem): String? {
                val id = item.relatedEntityId ?: return null
                val raw =
                    when {
                        id.startsWith(PREFIX_SPACE_CONDITIONS) -> id.removePrefix(PREFIX_SPACE_CONDITIONS)
                        id.startsWith(PREFIX_ROTATION) -> id.removePrefix(PREFIX_ROTATION).substringBefore(':')
                        id.startsWith(PREFIX_COMPANION_CONFLICT) -> id.removePrefix(PREFIX_COMPANION_CONFLICT).substringBefore(':')
                        id.startsWith(PREFIX_SPACE_OPPORTUNITY) -> id.removePrefix(PREFIX_SPACE_OPPORTUNITY)
                        else -> null
                    }
                return raw?.takeIf { it.isNotBlank() }
            }
        }
    }
