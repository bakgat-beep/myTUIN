package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority

sealed interface ReminderRouteTarget {
    data class GardenDetail(
        val gardenId: String,
    ) : ReminderRouteTarget

    data class SpaceDetail(
        val spaceId: String,
    ) : ReminderRouteTarget

    data class SoilDialog(
        val spaceId: String?,
    ) : ReminderRouteTarget

    data object Plants : ReminderRouteTarget

    data object Planner : ReminderRouteTarget

    data object Experiments : ReminderRouteTarget

    data object Inbox : ReminderRouteTarget
}

data class ReminderCandidate(
    val inboxItemId: String,
    val signature: String,
    val itemType: InboxItemType,
    val priority: PlanningPriority,
    val title: String,
    val body: String,
    val routeTarget: ReminderRouteTarget,
    val score: Int,
)

data class ReminderPlan(
    val candidates: List<ReminderCandidate>,
    val totalEligibleCount: Int,
    val overflowCount: Int,
    val updatedNotifiedSignatures: Set<String>,
)

sealed interface ReminderPostResult {
    data class Posted(
        val deliveredCount: Int,
    ) : ReminderPostResult

    data object SkippedPermissionDenied : ReminderPostResult

    data object SkippedNoCandidates : ReminderPostResult

    data class Failed(
        val reason: String? = null,
    ) : ReminderPostResult
}

enum class ReminderRunOutcome {
    DELIVERED,
    SKIPPED_DISABLED,
    SKIPPED_NO_GARDEN,
    SKIPPED_QUIET_HOURS,
    SKIPPED_COOLDOWN,
    SKIPPED_NO_PERMISSION,
    SKIPPED_NO_CANDIDATES,
    FAILED,
}

data class ReminderRunResult(
    val outcome: ReminderRunOutcome,
    val sentCount: Int = 0,
    val overflowCount: Int = 0,
)
