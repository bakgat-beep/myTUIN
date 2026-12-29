package com.mytuin.gardenplanner.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.experimentStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val BULLET_DOT_SIZE = 6.dp

@Composable
internal fun PriorityInboxCard(
    items: List<InboxItem>,
    onOpenInbox: () -> Unit,
    onItemClick: (InboxItem) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_priority_inbox"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.home_inbox_title), style = MaterialTheme.typography.titleMedium)
                }
                TextButton(
                    onClick = onOpenInbox,
                    modifier = Modifier.testTag("home_inbox_view_all_button"),
                ) { Text(stringResource(R.string.home_view_all)) }
            }
            items.forEach { item ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = TouchTarget.minimum)
                            .clickable(role = Role.Button) { onItemClick(item) }
                            .padding(vertical = Spacing.xs)
                            .testTag("home_inbox_row_${item.id}"),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = item.title ?: stringResource(inboxItemTypeLabelRes(item.itemType)),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    item.description?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActivePlansCard(
    plans: List<Plan>,
    targetSummaries: Map<String, String>,
    onOpenPlanner: () -> Unit,
    onPlanClick: (String) -> Unit,
) {
    val locale = DateFormatters.currentLocale()
    val localDateFormatter =
        remember(locale) {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_active_plans"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_plans_title), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onOpenPlanner,
                    modifier = Modifier.testTag("home_plans_view_all_button"),
                ) { Text(stringResource(R.string.home_view_all)) }
            }
            plans.forEach { plan ->
                val title = stringResource(activityTypeLabelRes(plan.planType))
                val statusLabel = stringResource(planningStatusLabelRes(plan.status))
                val primaryText = stringResource(R.string.home_plan_bullet_format, title, statusLabel)
                val metaParts = buildList {
                    plan.priority?.let { add(stringResource(planningPriorityLabelRes(it))) }
                    val dueDate = plan.plannedEnd?.date ?: plan.plannedStart?.date
                    if (dueDate != null) {
                        add(stringResource(R.string.home_plan_due_format, dueDate.format(localDateFormatter)))
                    }
                    targetSummaries[plan.id]?.let { add(it) }
                    plan.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                BulletRow(
                    text = primaryText,
                    subtitle = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                    tag = "home_plan_row_${plan.id}",
                    onClick = { onPlanClick(plan.id) },
                )
            }
        }
    }
}

@Composable
internal fun ActiveExperimentsCard(
    experiments: List<Experiment>,
    onOpenExperiments: () -> Unit,
    onExperimentClick: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_active_experiments"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_experiments_title), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onOpenExperiments,
                    modifier = Modifier.testTag("home_experiments_view_all_button"),
                ) { Text(stringResource(R.string.home_view_all)) }
            }
            experiments.forEach { exp ->
                val statusLabel = stringResource(experimentStatusLabelRes(exp.status))
                BulletRow(
                    text = stringResource(R.string.home_experiment_bullet_format, exp.name, statusLabel),
                    subtitle = null,
                    tag = "home_experiment_row_${exp.id}",
                    onClick = { onExperimentClick(exp.id) },
                )
            }
        }
    }
}

@Composable
private fun BulletRow(
    text: String,
    subtitle: String?,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.xs)
                .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(BULLET_DOT_SIZE)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun RecentActivityCard(
    feed: List<HomeFeedItem>,
    zoneId: ZoneId,
    onFeedItemClick: (HomeFeedItem) -> Unit,
) {
    val locale = DateFormatters.currentLocale()
    val localDateFormatter =
        remember(locale) {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_recent_feed"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            Text(
                stringResource(R.string.home_recent_activity_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
            feed.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val dateText =
                    when (val label = item.label) {
                        is HomeFeedLabel.Harvest -> label.localDate?.format(localDateFormatter)
                        else -> null
                    } ?: DateFormatters.formatMediumDate(item.timestampMillis, zoneId, locale)
                val showTrailingDate = item.hasCustomSubtitle || !item.targetLabel.isNullOrBlank()
                RecentFeedRow(
                    title = feedItemTitle(item),
                    subtitle = feedItemSubtitle(item, dateText),
                    dateText = if (showTrailingDate) dateText else null,
                    onClick = { onFeedItemClick(item) },
                    tag = "home_feed_row_${item.id}",
                )
            }
        }
    }
}

@Composable
private fun RecentFeedRow(
    title: String,
    subtitle: String,
    dateText: String?,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.s)
                .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (dateText != null) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun feedItemTitle(item: HomeFeedItem): String =
    when (val label = item.label) {
        is HomeFeedLabel.Activity -> {
            val base = stringResource(activityTypeLabelRes(label.activityType))
            val qty = item.quantityText
            if (qty.isNullOrBlank()) base else "$base ($qty)"
        }
        is HomeFeedLabel.Observation ->
            stringResource(
                R.string.home_feed_observation_title_format,
                stringResource(observationTypeLabelRes(label.observationType)),
            )
        is HomeFeedLabel.Harvest -> stringResource(R.string.home_feed_harvest_title_format, label.quantityText)
        null -> item.title
    }

@Composable
private fun feedItemSubtitle(
    item: HomeFeedItem,
    fallbackDateText: String,
): String {
    val noteText =
        if (item.hasCustomSubtitle && item.subtitle.isNotBlank()) {
            item.subtitle
        } else {
            null
        }
    val target = item.targetLabel?.takeIf { it.isNotBlank() }
    if (target != null && noteText != null) {
        return stringResource(R.string.home_feed_meta_format, target, noteText)
    }
    if (target != null) return target
    if (noteText != null) return noteText
    return when (item.label) {
        is HomeFeedLabel.Activity -> stringResource(R.string.home_feed_activity_default_subtitle)
        is HomeFeedLabel.Observation -> stringResource(R.string.home_feed_observation_default_subtitle)
        is HomeFeedLabel.Harvest -> fallbackDateText
        null -> item.subtitle
    }
}
