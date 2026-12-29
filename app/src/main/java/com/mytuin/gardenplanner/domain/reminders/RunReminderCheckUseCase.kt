package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Coordinates refreshing the active garden's inbox and delivering
 * anti-fatigued local notifications when preferences and timing permit.
 */
@Suppress("LongParameterList")
class RunReminderCheckUseCase
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val refreshInboxItems: RefreshInboxItems,
        private val inboxItemRepository: InboxItemRepository,
        private val problemRepository: ProblemRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val evaluator: EvaluateReminderCandidates,
        private val notifier: ReminderNotifier,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(): ReminderRunResult {
            val prefs = displayPreferencesRepository.preferences.first()
            val garden = observeActiveGarden().first()
            val nowMillis = clock.nowMillis()
            val gateOutcome =
                when {
                    !prefs.remindersEnabled -> ReminderRunOutcome.SKIPPED_DISABLED
                    !notifier.canPostNotifications() -> ReminderRunOutcome.SKIPPED_NO_PERMISSION
                    garden == null -> ReminderRunOutcome.SKIPPED_NO_GARDEN
                    evaluator.isWithinQuietHours(nowMillis, garden.resolvedZoneId(), prefs) ->
                        ReminderRunOutcome.SKIPPED_QUIET_HOURS
                    evaluator.isCooldownActive(nowMillis, prefs) -> ReminderRunOutcome.SKIPPED_COOLDOWN
                    else -> null
                }
            return if (gateOutcome != null || garden == null) {
                ReminderRunResult(outcome = gateOutcome ?: ReminderRunOutcome.SKIPPED_NO_GARDEN)
            } else {
                evaluateAndDispatch(
                    garden = garden,
                    prefs = prefs,
                    nowMillis = nowMillis,
                )
            }
        }

        private suspend fun evaluateAndDispatch(
            garden: Garden,
            prefs: DisplayPreferences,
            nowMillis: Long,
        ): ReminderRunResult {
            refreshInboxItems(garden.id)
            val pendingItems = inboxItemRepository.observeInboxItemsInGarden(garden.id, includeClosed = false).first()
            val problemsById =
                problemRepository
                    .observeProblemsInGarden(garden.id, includeArchived = false)
                    .first()
                    .associateBy { it.id }
            val spaceIdByItemId =
                pendingItems.associate { item ->
                    val resolved =
                        RefreshInboxItems.extractSpaceId(item)
                            ?: if (item.relatedEntityType == InboxItemRelatedEntityType.PROBLEM) {
                                problemsById[item.relatedEntityId]?.growingSpaceId
                            } else {
                                null
                            }
                    item.id to resolved
                }

            val plan =
                evaluator.evaluate(
                    garden = garden,
                    items = pendingItems,
                    spaceIdByItemId = spaceIdByItemId,
                    preferences = prefs,
                    nowMillis = nowMillis,
                )
            if (plan.candidates.isEmpty()) {
                return ReminderRunResult(outcome = ReminderRunOutcome.SKIPPED_NO_CANDIDATES)
            }
            return when (val postResult = notifier.notify(gardenName = garden.name, plan = plan)) {
                is ReminderPostResult.Posted -> {
                    if (postResult.deliveredCount > 0) {
                        displayPreferencesRepository.recordReminderDelivery(
                            sentAtMillis = nowMillis,
                            notifiedSignatures = plan.updatedNotifiedSignatures,
                        )
                        ReminderRunResult(
                            outcome = ReminderRunOutcome.DELIVERED,
                            sentCount = postResult.deliveredCount,
                            overflowCount = plan.overflowCount,
                        )
                    } else {
                        ReminderRunResult(outcome = ReminderRunOutcome.SKIPPED_NO_CANDIDATES)
                    }
                }
                ReminderPostResult.SkippedPermissionDenied ->
                    ReminderRunResult(outcome = ReminderRunOutcome.SKIPPED_NO_PERMISSION)
                ReminderPostResult.SkippedNoCandidates ->
                    ReminderRunResult(outcome = ReminderRunOutcome.SKIPPED_NO_CANDIDATES)
                is ReminderPostResult.Failed ->
                    ReminderRunResult(outcome = ReminderRunOutcome.FAILED)
            }
        }
    }
