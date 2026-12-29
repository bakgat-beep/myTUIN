package com.mytuin.gardenplanner.ui.inbox

import android.content.Context
import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planRecurrenceLabelRes
import java.time.Instant
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

internal data class InboxLocalizedText(
    val title: String,
    val description: String?,
)

private val UNPLACED_COUNT_REGEX = Regex("""^(\d+)\s+plant\(s\)""")
private val WINDOW_DESC_REGEX = Regex("""^Upcoming\s+(sowing|transplanting|planting)\s+window\s+\(([^)]+)\)\s+for\s+planned\s+(.+)\.$""")
private val MONTH_RANGE_REGEX = Regex("""^([A-Za-z]+)(?:[–-]([A-Za-z]+))?$""")

internal fun resolveLocalizedInboxText(
    context: Context,
    item: InboxItem,
    uiState: InboxUiState,
    zoneId: ZoneId,
    nowMillis: Long,
    locale: Locale,
): InboxLocalizedText {
    val fallbackTitle = item.title ?: context.getString(inboxItemTypeLabelRes(item.itemType))
    val entityId = item.relatedEntityId
    return resolveByRuleId(context, item, entityId, uiState, zoneId, nowMillis, locale)
        ?: resolveByEntityType(context, item, entityId, uiState)
        ?: InboxLocalizedText(title = fallbackTitle, description = item.description)
}

@Suppress("LongParameterList")
private fun resolveByRuleId(
    context: Context,
    item: InboxItem,
    entityId: String?,
    uiState: InboxUiState,
    zoneId: ZoneId,
    nowMillis: Long,
    locale: Locale,
): InboxLocalizedText? {
    if (entityId == null) return null
    val fallbackBed = context.getString(R.string.inbox_gen_fallback_bed)
    return when {
        entityId == RefreshInboxItems.RULE_GARDEN_LOCATION ->
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_location_title),
                description = context.getString(R.string.inbox_gen_location_desc),
            )
        entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS -> {
            val count =
                uiState.unplacedPlantCount.takeIf { it > 0 }
                    ?: item.description?.let { UNPLACED_COUNT_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                    ?: 0
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_unplaced_title),
                description = context.getString(R.string.inbox_gen_unplaced_desc, count),
            )
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) -> {
            val spaceName = spaceLabel(entityId.removePrefix(RefreshInboxItems.PREFIX_SPACE_CONDITIONS), uiState, fallbackBed)
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_space_conditions_title, spaceName),
                description = context.getString(R.string.inbox_gen_space_conditions_desc, spaceName),
            )
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) -> resolveRotationText(context, entityId, uiState, fallbackBed)
        entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) ->
            resolveCompanionText(context, item, entityId, uiState, fallbackBed)
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) -> {
            val spaceName = spaceLabel(entityId.removePrefix(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY), uiState, fallbackBed)
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_opportunity_title, spaceName),
                description = context.getString(R.string.inbox_gen_opportunity_desc, spaceName),
            )
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE) -> {
            val planId = entityId.removePrefix(RefreshInboxItems.PREFIX_PLAN_OVERDUE)
            resolveOverduePlanText(context, item, uiState.plansById[planId], zoneId, nowMillis)
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) ->
            resolveWindowText(context, item, entityId, uiState, locale)
        else -> null
    }
}

private fun resolveRotationText(
    context: Context,
    entityId: String,
    uiState: InboxUiState,
    fallbackBed: String,
): InboxLocalizedText {
    val rest = entityId.removePrefix(RefreshInboxItems.PREFIX_ROTATION)
    val spaceId = rest.substringBefore(':')
    val rawKey = rest.substringAfter(':', "")
    val displayLabel = rawKey.removePrefix("rot_").replace('_', ' ').ifBlank { rawKey }
    val spaceName = spaceLabel(spaceId, uiState, fallbackBed)
    return InboxLocalizedText(
        title = context.getString(R.string.inbox_gen_rotation_title, spaceName, displayLabel),
        description = context.getString(R.string.inbox_gen_rotation_desc, displayLabel, spaceName),
    )
}

private fun resolveCompanionText(
    context: Context,
    item: InboxItem,
    entityId: String,
    uiState: InboxUiState,
    fallbackBed: String,
): InboxLocalizedText {
    val parts = entityId.removePrefix(RefreshInboxItems.PREFIX_COMPANION_CONFLICT).split(':')
    val spaceId = parts.getOrNull(0).orEmpty()
    val plantAId = parts.getOrNull(1).orEmpty()
    val plantBId = parts.getOrNull(2).orEmpty()
    val spaceName = spaceLabel(spaceId, uiState, fallbackBed)
    val nameA = uiState.plantNamesById[plantAId] ?: plantAId
    val nameB = uiState.plantNamesById[plantBId] ?: plantBId
    val isDefaultEnglishDesc =
        item.description == null || item.description.endsWith("have an antagonistic relationship; consider separating.")
    val description =
        if (isDefaultEnglishDesc) {
            context.getString(R.string.inbox_gen_companion_desc, nameA, nameB)
        } else {
            item.description
        }
    return InboxLocalizedText(
        title = context.getString(R.string.inbox_gen_companion_title, spaceName, nameA, nameB),
        description = description,
    )
}

private fun resolveOverduePlanText(
    context: Context,
    item: InboxItem,
    plan: Plan?,
    zoneId: ZoneId,
    nowMillis: Long,
): InboxLocalizedText? {
    plan ?: return null
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val plannedDate = plan.plannedStart?.date
    val overdueDays =
        if (plannedDate != null) {
            ChronoUnit.DAYS.between(plannedDate, today).coerceAtLeast(1L)
        } else {
            1L
        }
    val action = context.getString(activityTypeLabelRes(plan.planType))
    val description =
        plan.notes?.takeIf { it.isNotBlank() }
            ?: plan.recurrence?.let { rec ->
                context.getString(
                    R.string.inbox_gen_plan_overdue_recurrence_desc,
                    context.getString(planRecurrenceLabelRes(rec)),
                )
            }
            ?: context.getString(R.string.inbox_gen_plan_overdue_desc)
    return InboxLocalizedText(
        title = context.getString(R.string.inbox_gen_plan_overdue_title, overdueDays.toInt(), action),
        description = description.ifBlank { item.description.orEmpty() },
    )
}

private fun resolveWindowText(
    context: Context,
    item: InboxItem,
    entityId: String,
    uiState: InboxUiState,
    locale: Locale,
): InboxLocalizedText? {
    val rest = entityId.removePrefix(RefreshInboxItems.PREFIX_PLANTING_WINDOW)
    val plantId = rest.substringBefore(':')
    val monthNumber = rest.substringAfter(':', "").toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    val plantName = uiState.plantNamesById[plantId] ?: plantId
    val monthLabel = Month.of(monthNumber).getDisplayName(TextStyle.FULL, locale)
    val match = item.description?.let { WINDOW_DESC_REGEX.matchEntire(it) }
    val description =
        if (match != null) {
            val kindLabel = context.getString(windowKindRes(match.groupValues[1]))
            val localizedRange = localizeMonthRange(match.groupValues[2], locale)
            context.getString(R.string.inbox_gen_window_desc, kindLabel, localizedRange, plantName)
        } else {
            item.description
        }
    return InboxLocalizedText(
        title = context.getString(R.string.inbox_gen_window_title, monthLabel, plantName),
        description = description,
    )
}

@StringRes
private fun windowKindRes(raw: String): Int =
    when (raw) {
        "sowing" -> R.string.inbox_gen_window_kind_sowing
        "transplanting" -> R.string.inbox_gen_window_kind_transplanting
        else -> R.string.inbox_gen_window_kind_planting
    }

private fun localizeMonthRange(
    rawRange: String,
    locale: Locale,
): String {
    val match = MONTH_RANGE_REGEX.matchEntire(rawRange.trim()) ?: return rawRange
    val start = englishMonthShortToLocalized(match.groupValues[1], locale) ?: return rawRange
    val endRaw = match.groupValues.getOrNull(2).orEmpty()
    if (endRaw.isBlank()) return start
    val end = englishMonthShortToLocalized(endRaw, locale) ?: return rawRange
    return "$start–$end"
}

private fun englishMonthShortToLocalized(
    raw: String,
    locale: Locale,
): String? {
    val normalized = raw.trim().lowercase(Locale.ROOT).take(3)
    val month =
        Month.entries.firstOrNull {
            it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).lowercase(Locale.ROOT).take(3) == normalized
        } ?: return null
    return month.getDisplayName(TextStyle.SHORT, locale)
}

private fun resolveByEntityType(
    context: Context,
    item: InboxItem,
    entityId: String?,
    uiState: InboxUiState,
): InboxLocalizedText? =
    when (item.relatedEntityType) {
        InboxItemRelatedEntityType.PLAN -> {
            val plan = entityId?.let { uiState.plansById[it] } ?: return null
            val action = context.getString(activityTypeLabelRes(plan.planType))
            val description = plan.notes?.takeIf { it.isNotBlank() } ?: context.getString(R.string.inbox_gen_plan_upcoming_desc)
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_plan_upcoming_title, action),
                description = description,
            )
        }
        InboxItemRelatedEntityType.PROBLEM -> {
            val problem: Problem = entityId?.let { uiState.problemsById[it] } ?: return null
            val description =
                problem.description?.takeIf { it.isNotBlank() }
                    ?: problem.notes?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.inbox_gen_problem_desc)
            InboxLocalizedText(
                title = context.getString(R.string.inbox_gen_problem_title, problem.name),
                description = description,
            )
        }
        InboxItemRelatedEntityType.EXPERIMENT -> {
            val exp: Experiment = entityId?.let { uiState.experimentsById[it] } ?: return null
            val isStalled = exp.status == ExperimentStatus.ACTIVE || item.title?.startsWith("Check experiment:") == true
            if (isStalled) {
                InboxLocalizedText(
                    title = context.getString(R.string.inbox_gen_exp_stalled_title, exp.name),
                    description = context.getString(R.string.inbox_gen_exp_stalled_desc),
                )
            } else {
                InboxLocalizedText(
                    title = context.getString(R.string.inbox_gen_exp_ready_title, exp.name),
                    description = context.getString(R.string.inbox_gen_exp_ready_desc, exp.question),
                )
            }
        }
        else -> null
    }

private fun spaceLabel(
    spaceId: String,
    uiState: InboxUiState,
    fallbackBed: String,
): String = uiState.spaceNamesById[spaceId] ?: fallbackBed
