package com.mytuin.gardenplanner.ui.inbox

import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType

@Suppress("LongParameterList")
internal fun routeInboxItem(
    item: InboxItem,
    gardenId: String?,
    spaceId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlannerForSpace: (String) -> Unit,
    onNavigateToPlanDetail: (String) -> Unit,
    onNavigateToProblemDetail: (String) -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
    onNavigateToExperiments: (String?) -> Unit,
    onNavigateToSpaceDetail: (String) -> Unit,
) {
    val handledByRule =
        routeByRuleId(
            item = item,
            gardenId = gardenId,
            onNavigateToGardenDetail = onNavigateToGardenDetail,
            onNavigateToPlanner = onNavigateToPlanner,
            onNavigateToPlannerForSpace = onNavigateToPlannerForSpace,
            onNavigateToPlanDetail = onNavigateToPlanDetail,
            onNavigateToPlants = onNavigateToPlants,
            onNavigateToSoil = onNavigateToSoil,
        )
    if (handledByRule) return
    val entityId = item.relatedEntityId
    when (item.relatedEntityType) {
        InboxItemRelatedEntityType.EXPERIMENT -> onNavigateToExperiments(entityId)
        InboxItemRelatedEntityType.PROBLEM ->
            when {
                entityId != null -> onNavigateToProblemDetail(entityId)
                spaceId != null -> onNavigateToSpaceDetail(spaceId)
                else -> onNavigateToPlanner()
            }
        InboxItemRelatedEntityType.PLAN ->
            if (entityId != null) onNavigateToPlanDetail(entityId) else onNavigateToPlanner()
        InboxItemRelatedEntityType.OBSERVATION -> onNavigateToSoil(spaceId)
        else ->
            routeByLegacyTitle(
                title = item.title,
                gardenId = gardenId,
                onNavigateToGardenDetail = onNavigateToGardenDetail,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToPlants = onNavigateToPlants,
                onNavigateToSoil = onNavigateToSoil,
            )
    }
}

@Suppress("LongParameterList")
private fun routeByRuleId(
    item: InboxItem,
    gardenId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlannerForSpace: (String) -> Unit,
    onNavigateToPlanDetail: (String) -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
): Boolean {
    val entityId = item.relatedEntityId ?: return false
    return when {
        entityId == RefreshInboxItems.RULE_GARDEN_LOCATION && gardenId != null -> {
            onNavigateToGardenDetail(gardenId)
            true
        }
        entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS ||
            entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) -> {
            onNavigateToPlants()
            true
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) -> {
            onNavigateToSoil(RefreshInboxItems.extractSpaceId(item))
            true
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE) -> {
            val planId = entityId.removePrefix(RefreshInboxItems.PREFIX_PLAN_OVERDUE)
            if (planId.isNotBlank()) onNavigateToPlanDetail(planId) else onNavigateToPlanner()
            true
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) ||
            entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) ||
            entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) -> {
            val targetSpaceId = RefreshInboxItems.extractSpaceId(item)
            if (targetSpaceId != null) onNavigateToPlannerForSpace(targetSpaceId) else onNavigateToPlanner()
            true
        }
        else -> false
    }
}

@Suppress("LongParameterList")
private fun routeByLegacyTitle(
    title: String?,
    gardenId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
) {
    when {
        title == RefreshInboxItems.TITLE_SET_LOCATION && gardenId != null -> onNavigateToGardenDetail(gardenId)
        title == RefreshInboxItems.TITLE_UNPLACED_PLANTS -> onNavigateToPlants()
        title?.startsWith(RefreshInboxItems.LEGACY_PREFIX_SPACE_CONDITIONS) == true -> onNavigateToSoil(null)
        else -> onNavigateToPlanner()
    }
}
