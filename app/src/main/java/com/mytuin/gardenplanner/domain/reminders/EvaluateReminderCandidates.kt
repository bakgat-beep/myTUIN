package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * Pure, deterministic anti-fatigue evaluator that turns pending InboxItems
 * into a bounded batch of notification candidates.
 */
class EvaluateReminderCandidates
    @Inject
    constructor() {
        fun isWithinQuietHours(
            nowMillis: Long,
            zoneId: ZoneId,
            preferences: DisplayPreferences,
        ): Boolean {
            if (!preferences.quietHoursEnabled) return false
            val start = preferences.quietHoursStartHour
            val end = preferences.quietHoursEndHour
            if (start == end) return false
            val currentHour = Instant.ofEpochMilli(nowMillis).atZone(zoneId).hour
            return if (start < end) {
                currentHour in start until end
            } else {
                currentHour >= start || currentHour < end
            }
        }

        fun isCooldownActive(
            nowMillis: Long,
            preferences: DisplayPreferences,
        ): Boolean {
            val lastSent = preferences.lastReminderSentAtMillis ?: return false
            val requiredMillis =
                (preferences.reminderFrequency.intervalDays * MILLIS_IN_DAY - SCHEDULE_TOLERANCE_MILLIS)
                    .coerceAtLeast(0L)
            return (nowMillis - lastSent) < requiredMillis
        }

        fun evaluate(
            garden: Garden,
            items: List<InboxItem>,
            spaceIdByItemId: Map<String, String?>,
            preferences: DisplayPreferences,
            nowMillis: Long,
        ): ReminderPlan {
            val unmutedPending =
                items.filter { item ->
                    item.status == InboxItemStatus.PENDING &&
                        (item.mutedUntil == null || item.mutedUntil <= nowMillis) &&
                        item.itemType.id !in preferences.mutedInboxCategories &&
                        item.itemType.id !in preferences.disabledReminderCategories &&
                        spaceIdByItemId[item.id] !in preferences.mutedInboxSpaceIds
                }

            val activeSignatures = unmutedPending.map { signatureFor(it) }.toSet()
            val prunedSignatures =
                preferences.notifiedItemSignatures
                    .filter { it in activeSignatures }
                    .toSet()

            val scored =
                unmutedPending
                    .filter { signatureFor(it) !in prunedSignatures }
                    .map { item ->
                        toCandidate(
                            item = item,
                            garden = garden,
                            spaceId = spaceIdByItemId[item.id],
                            nowMillis = nowMillis,
                        ) to item
                    }.sortedWith(
                        compareByDescending<Pair<ReminderCandidate, InboxItem>> { it.first.score }
                            .thenByDescending { it.second.createdAt }
                            .thenBy { it.first.inboxItemId },
                    ).map { it.first }

            val selected = scored.take(MAX_NOTIFICATIONS_PER_RUN)
            val overflowCount = (scored.size - selected.size).coerceAtLeast(0)
            val updatedSignatures =
                (prunedSignatures.toList() + selected.map { it.signature })
                    .distinct()
                    .takeLast(MAX_STORED_SIGNATURES)
                    .toSet()

            return ReminderPlan(
                candidates = selected,
                totalEligibleCount = scored.size,
                overflowCount = overflowCount,
                updatedNotifiedSignatures = updatedSignatures,
            )
        }

        private fun toCandidate(
            item: InboxItem,
            garden: Garden,
            spaceId: String?,
            nowMillis: Long,
        ): ReminderCandidate {
            val title = item.title?.takeIf { it.isNotBlank() } ?: defaultTitle(item.itemType)
            val body = item.description?.takeIf { it.isNotBlank() } ?: title
            return ReminderCandidate(
                inboxItemId = item.id,
                signature = signatureFor(item),
                itemType = item.itemType,
                priority = item.priority,
                title = title,
                body = body,
                routeTarget = resolveRouteTarget(item = item, gardenId = garden.id, spaceId = spaceId),
                score = scoreItem(item = item, nowMillis = nowMillis),
            )
        }

        private fun scoreItem(
            item: InboxItem,
            nowMillis: Long,
        ): Int {
            val priorityScore =
                when (item.priority) {
                    PlanningPriority.CRITICAL -> SCORE_CRITICAL
                    PlanningPriority.HIGH -> SCORE_HIGH
                    PlanningPriority.NORMAL -> SCORE_NORMAL
                    PlanningPriority.LOW -> SCORE_LOW
                }
            val typeBonus =
                when (item.itemType) {
                    InboxItemType.WARNING -> BONUS_WARNING
                    InboxItemType.ACTION -> BONUS_ACTION
                    InboxItemType.INFORMATION_REQUEST,
                    InboxItemType.OBSERVATION_REQUEST,
                    -> BONUS_REQUEST
                    InboxItemType.EXPERIMENT -> BONUS_EXPERIMENT
                    InboxItemType.KNOWLEDGE -> BONUS_KNOWLEDGE
                }
            val dueBonus =
                if (item.dueAt != null && item.dueAt <= nowMillis + DUE_SOON_WINDOW_MILLIS) {
                    BONUS_DUE_SOON
                } else {
                    0
                }
            return priorityScore + typeBonus + dueBonus
        }

        private fun resolveRouteTarget(
            item: InboxItem,
            gardenId: String,
            spaceId: String?,
        ): ReminderRouteTarget =
            resolveRuleRoute(item = item, gardenId = gardenId)
                ?: resolveEntityTypeRoute(item = item, spaceId = spaceId)

        private fun resolveRuleRoute(
            item: InboxItem,
            gardenId: String,
        ): ReminderRouteTarget? {
            val entityId = item.relatedEntityId ?: return null
            return when {
                entityId == RefreshInboxItems.RULE_GARDEN_LOCATION -> ReminderRouteTarget.GardenDetail(gardenId)
                isPlantRule(entityId) -> ReminderRouteTarget.Plants
                entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) ->
                    ReminderRouteTarget.SoilDialog(RefreshInboxItems.extractSpaceId(item))
                isPlannerRule(entityId) -> ReminderRouteTarget.Planner
                else -> null
            }
        }

        private fun isPlantRule(entityId: String): Boolean =
            entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS ||
                entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW)

        private fun isPlannerRule(entityId: String): Boolean =
            entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) ||
                entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) ||
                entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY)

        private fun resolveEntityTypeRoute(
            item: InboxItem,
            spaceId: String?,
        ): ReminderRouteTarget =
            when (item.relatedEntityType) {
                InboxItemRelatedEntityType.EXPERIMENT -> ReminderRouteTarget.Experiments
                InboxItemRelatedEntityType.PROBLEM ->
                    if (spaceId != null) ReminderRouteTarget.SpaceDetail(spaceId) else ReminderRouteTarget.Planner
                InboxItemRelatedEntityType.PLAN -> ReminderRouteTarget.Planner
                else -> ReminderRouteTarget.Inbox
            }

        private fun defaultTitle(type: InboxItemType): String =
            when (type) {
                InboxItemType.ACTION -> "Garden action"
                InboxItemType.WARNING -> "Garden warning"
                InboxItemType.OBSERVATION_REQUEST -> "Observation needed"
                InboxItemType.INFORMATION_REQUEST -> "Garden details needed"
                InboxItemType.EXPERIMENT -> "Experiment update"
                InboxItemType.KNOWLEDGE -> "Garden note"
            }

        private fun signatureFor(item: InboxItem): String = "${item.id}|${item.priority.id}|${item.updatedAt}"

        companion object {
            const val MAX_NOTIFICATIONS_PER_RUN = 3
            const val MAX_STORED_SIGNATURES = 100
            private const val MILLIS_IN_DAY = 24L * 60L * 60L * 1000L
            private const val SCHEDULE_TOLERANCE_MILLIS = 2L * 60L * 60L * 1000L
            private const val DUE_SOON_WINDOW_MILLIS = 48L * 60L * 60L * 1000L
            private const val SCORE_CRITICAL = 400
            private const val SCORE_HIGH = 300
            private const val SCORE_NORMAL = 200
            private const val SCORE_LOW = 100
            private const val BONUS_WARNING = 50
            private const val BONUS_ACTION = 30
            private const val BONUS_REQUEST = 20
            private const val BONUS_EXPERIMENT = 15
            private const val BONUS_KNOWLEDGE = 10
            private const val BONUS_DUE_SOON = 25
        }
    }
