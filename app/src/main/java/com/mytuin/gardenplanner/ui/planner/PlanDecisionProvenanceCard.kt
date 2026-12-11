package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.userDecisionTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun PlanDecisionProvenanceCard(
    decisions: List<UserDecision>,
    originRecommendation: RecommendationSnapshot?,
    zoneId: ZoneId,
    onInspectRecommendation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Card(
        modifier = modifier.fillMaxWidth().testTag("plan_decision_provenance_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.plan_detail_provenance_title),
                style = MaterialTheme.typography.titleMedium,
            )
            decisions.forEach { decision ->
                DecisionProvenanceItem(decision = decision, zoneId = zoneId, dateFormatter = dateFormatter)
            }
            originRecommendation?.let { snapshot ->
                OriginRecommendationSummary(snapshot = snapshot, onInspectRecommendation = onInspectRecommendation)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecisionProvenanceItem(
    decision: UserDecision,
    zoneId: ZoneId,
    dateFormatter: DateTimeFormatter,
) {
    val dateText =
        remember(decision.decidedAt, zoneId) {
            Instant
                .ofEpochMilli(decision.decidedAt)
                .atZone(zoneId)
                .toLocalDate()
                .format(dateFormatter)
        }
    val isOverride = decision.decisionType == UserDecisionType.OVERRIDDEN
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        StatusPill(
            text = stringResource(userDecisionTypeLabelRes(decision.decisionType)),
            containerColor =
                if (isOverride) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            contentColor =
                if (isOverride) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
        Text(
            text = dateText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    decision.reason?.takeIf { it.isNotBlank() }?.let { reason ->
        Text(
            text = stringResource(R.string.plan_detail_override_note_format, reason),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("plan_provenance_reason_${decision.id}"),
        )
    }
}

@Composable
private fun OriginRecommendationSummary(
    snapshot: RecommendationSnapshot,
    onInspectRecommendation: () -> Unit,
) {
    val rec = snapshot.recommendation
    Text(
        text =
            stringResource(
                R.string.plan_detail_recommendation_status_format,
                stringResource(recommendationStatusLabelRes(rec.status)),
                stringResource(confidenceLabelRes(rec.confidence)),
            ),
        style = MaterialTheme.typography.labelMedium,
    )
    rec.overallResult?.takeIf { it.isNotBlank() }?.let { summary ->
        Text(text = summary, style = MaterialTheme.typography.bodySmall)
    }
    OutlinedButton(
        onClick = onInspectRecommendation,
        modifier = Modifier.testTag("plan_detail_inspect_recommendation_button"),
    ) {
        Text(stringResource(R.string.plan_detail_inspect_rec_action))
    }
}
