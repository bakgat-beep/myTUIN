package com.mytuin.gardenplanner.ui.inbox

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.inboxEntityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset

private val ACTION_ICON_SIZE = 18.dp

internal data class InboxCardCallbacks(
    val onComplete: () -> Unit,
    val onDismiss: () -> Unit,
    val onRequestMute: () -> Unit,
    val onUnmute: () -> Unit,
    val onReopen: () -> Unit,
    val onMuteCategory: () -> Unit,
    val onMuteSpace: (() -> Unit)?,
    val onOpenTarget: () -> Unit,
)

@Suppress("LongParameterList")
@Composable
internal fun InboxItemCard(
    item: InboxItem,
    uiState: InboxUiState,
    tab: InboxTab,
    spaceName: String?,
    alsoHiddenByFilter: Boolean,
    gardenZoneId: ZoneId,
    nowMillis: Long,
    callbacks: InboxCardCallbacks,
) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val locale = DateFormatters.currentLocale()
    val localized =
        remember(item, uiState, gardenZoneId, nowMillis, locale, context) {
            resolveLocalizedInboxText(context, item, uiState, gardenZoneId, nowMillis, locale)
        }
    val (icon, tint) = itemVisuals(item.itemType, item.priority)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("inbox_item_card_${item.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            InboxItemHeaderRow(
                item = item,
                title = localized.title,
                icon = icon,
                tint = tint,
                expanded = expanded,
                spaceName = spaceName,
                onToggleExpanded = { expanded = !expanded },
                onMuteCategory = callbacks.onMuteCategory,
                onMuteSpace = callbacks.onMuteSpace,
            )
            if (tab == InboxTab.HISTORY) {
                InboxHistoryStatusBadge(item = item, zoneId = gardenZoneId)
            }
            if (tab == InboxTab.MUTED && item.mutedUntil != null) {
                InboxMutedBadge(mutedUntilMillis = item.mutedUntil, nowMillis = nowMillis, zoneId = gardenZoneId)
                if (alsoHiddenByFilter) {
                    Text(
                        text = stringResource(R.string.inbox_muted_also_filtered),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            localized.description?.let { desc ->
                Text(text = desc, style = MaterialTheme.typography.bodyMedium)
            }
            if (expanded) {
                InboxItemDetailsBox(item = item, zoneId = gardenZoneId)
            }
            InboxCardActionsRow(itemId = item.id, tab = tab, callbacks = callbacks)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxItemHeaderRow(
    item: InboxItem,
    title: String,
    icon: ImageVector,
    tint: Color,
    expanded: Boolean,
    spaceName: String?,
    onToggleExpanded: () -> Unit,
    onMuteCategory: () -> Unit,
    onMuteSpace: (() -> Unit)?,
) {
    var showMenu by remember { mutableStateOf(false) }
    val typeLabel = stringResource(inboxItemTypeLabelRes(item.itemType))
    val priorityLabel = stringResource(planningPriorityLabelRes(item.priority))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.inbox_priority_subtitle_format, priorityLabel, typeLabel),
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = onToggleExpanded,
            modifier = Modifier.testTag("inbox_details_${item.id}"),
        ) {
            Text(
                text =
                    if (expanded) {
                        stringResource(R.string.inbox_hide_details)
                    } else {
                        stringResource(R.string.inbox_show_details)
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.testTag("inbox_more_${item.id}"),
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.inbox_more_options_cd))
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.inbox_mute_category_action, typeLabel)) },
                    onClick = {
                        showMenu = false
                        onMuteCategory()
                    },
                )
                if (onMuteSpace != null && spaceName != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.inbox_mute_space_action, spaceName)) },
                        onClick = {
                            showMenu = false
                            onMuteSpace()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxHistoryStatusBadge(
    item: InboxItem,
    zoneId: ZoneId,
) {
    val dateLabel = DateFormatters.rememberMediumDate(item.updatedAt, zoneId)
    val (containerColor, contentColor, labelRes) =
        if (item.status == InboxItemStatus.COMPLETED) {
            Triple(
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
                R.string.inbox_history_status_completed,
            )
        } else {
            Triple(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.onSurfaceVariant,
                R.string.inbox_history_status_dismissed,
            )
        }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.testTag("inbox_history_badge_${item.id}"),
    ) {
        Text(
            text = stringResource(labelRes, dateLabel),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
        )
    }
}

@Composable
private fun InboxMutedBadge(
    mutedUntilMillis: Long,
    nowMillis: Long,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val locale = DateFormatters.currentLocale()
    val text =
        if (mutedUntilMillis - nowMillis > InboxViewModel.PERMANENT_MUTE_THRESHOLD_MILLIS) {
            stringResource(R.string.inbox_muted_permanently)
        } else {
            val formatted = remember(mutedUntilMillis, zoneId, locale) { DateFormatters.formatMediumDate(mutedUntilMillis, zoneId, locale) }
            stringResource(R.string.inbox_muted_until_format, formatted)
        }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
    )
}

@Composable
private fun InboxItemDetailsBox(
    item: InboxItem,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val dateLabel = DateFormatters.rememberMediumDate(item.createdAt, zoneId)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.inbox_why_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        val triggeredSource =
            item.relatedEntityType?.let { stringResource(inboxEntityTypeLabelRes(it)) }
                ?: stringResource(R.string.inbox_triggered_source_rule)
        Text(
            text = stringResource(R.string.inbox_triggered_format, dateLabel, triggeredSource),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        item.dueAt?.let { dueMillis ->
            val dueLabel = DateFormatters.rememberMediumDate(dueMillis, zoneId)
            Text(
                text = stringResource(R.string.inbox_due_date_format, dueLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.inbox_ignored_risk_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(ignoredRiskRes(item)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InboxCardActionsRow(
    itemId: String,
    tab: InboxTab,
    callbacks: InboxCardCallbacks,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedButton(
            onClick = callbacks.onOpenTarget,
            modifier = Modifier.testTag("inbox_open_$itemId"),
        ) {
            Text(stringResource(R.string.inbox_open_action))
        }
        when (tab) {
            InboxTab.ACTIVE -> {
                TextButton(onClick = callbacks.onComplete, modifier = Modifier.testTag("inbox_complete_$itemId")) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(ACTION_ICON_SIZE))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.inbox_complete_action))
                }
                TextButton(onClick = callbacks.onRequestMute, modifier = Modifier.testTag("inbox_mute_$itemId")) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(ACTION_ICON_SIZE))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.inbox_mute_action))
                }
                TextButton(onClick = callbacks.onDismiss, modifier = Modifier.testTag("inbox_dismiss_$itemId")) {
                    Text(stringResource(R.string.inbox_dismiss_action))
                }
            }
            InboxTab.MUTED -> {
                TextButton(onClick = callbacks.onUnmute, modifier = Modifier.testTag("inbox_unmute_$itemId")) {
                    Text(stringResource(R.string.inbox_unmute_action))
                }
                TextButton(onClick = callbacks.onComplete, modifier = Modifier.testTag("inbox_complete_$itemId")) {
                    Text(stringResource(R.string.inbox_complete_action))
                }
                TextButton(onClick = callbacks.onDismiss, modifier = Modifier.testTag("inbox_dismiss_$itemId")) {
                    Text(stringResource(R.string.inbox_dismiss_action))
                }
            }
            InboxTab.HISTORY -> {
                TextButton(onClick = callbacks.onReopen, modifier = Modifier.testTag("inbox_reopen_$itemId")) {
                    Text(stringResource(R.string.inbox_reopen_action))
                }
            }
        }
    }
}

@StringRes
private fun ignoredRiskRes(item: InboxItem): Int =
    ignoredRiskByRuleId(item.relatedEntityId)
        ?: ignoredRiskByEntityType(item.relatedEntityType)
        ?: ignoredRiskByLegacyTitle(item.relatedEntityId, item.title)
        ?: R.string.inbox_ignored_risk_default

private fun ignoredRiskByRuleId(entityId: String?): Int? {
    if (entityId == null) return null
    return when {
        entityId == RefreshInboxItems.RULE_GARDEN_LOCATION -> R.string.inbox_ignored_risk_location
        entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS -> R.string.inbox_ignored_risk_unplaced
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) -> R.string.inbox_ignored_risk_soil
        entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) -> R.string.inbox_ignored_risk_rotation
        entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) -> R.string.inbox_ignored_risk_companion
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) -> R.string.inbox_ignored_risk_opportunity
        entityId.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE) -> R.string.inbox_ignored_risk_overdue
        entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) -> R.string.inbox_ignored_risk_planting_window
        else -> null
    }
}

private fun ignoredRiskByEntityType(type: InboxItemRelatedEntityType?): Int? =
    when (type) {
        InboxItemRelatedEntityType.PROBLEM -> R.string.inbox_ignored_risk_problem
        InboxItemRelatedEntityType.EXPERIMENT -> R.string.inbox_ignored_risk_experiment
        InboxItemRelatedEntityType.PLAN -> R.string.inbox_ignored_risk_plan
        else -> null
    }

private fun ignoredRiskByLegacyTitle(
    entityId: String?,
    title: String?,
): Int? {
    if (entityId != null || title == null) return null
    return when {
        title == RefreshInboxItems.TITLE_SET_LOCATION -> R.string.inbox_ignored_risk_location
        title == RefreshInboxItems.TITLE_UNPLACED_PLANTS -> R.string.inbox_ignored_risk_unplaced
        title.startsWith(RefreshInboxItems.LEGACY_PREFIX_SPACE_CONDITIONS) -> R.string.inbox_ignored_risk_soil
        title.startsWith(RefreshInboxItems.LEGACY_PREFIX_ROTATION) -> R.string.inbox_ignored_risk_rotation
        else -> null
    }
}

@Composable
private fun itemVisuals(
    type: InboxItemType,
    priority: PlanningPriority,
): Pair<ImageVector, Color> =
    when (type) {
        InboxItemType.WARNING ->
            Icons.Filled.Warning to
                if (priority == PlanningPriority.CRITICAL) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
        InboxItemType.INFORMATION_REQUEST -> Icons.Filled.Info to MaterialTheme.colorScheme.secondary
        else ->
            Icons.Filled.CheckCircle to
                if (priority == PlanningPriority.HIGH) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
    }
