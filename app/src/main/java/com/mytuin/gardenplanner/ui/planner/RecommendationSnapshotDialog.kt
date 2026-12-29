package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.usecases.recommendation.ResolvedRecommendationEvidence
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.platform.time.SystemClock
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.evidenceSourceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationEvidenceRoleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationFactorResultLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationReasonTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationSubjectTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.suitabilityDimensionLabelRes
import com.mytuin.gardenplanner.ui.components.labels.userDecisionTypeLabelRes
import com.mytuin.gardenplanner.ui.sources.SourceStatusPill
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset

private val SNAPSHOT_DIALOG_MAX_HEIGHT = 480.dp

@Suppress("LongParameterList")
@Composable
fun RecommendationSnapshotDialog(
    snapshot: RecommendationSnapshot,
    zoneId: ZoneId = ZoneOffset.UTC,
    nowMillis: Long = 0L,
    onDismiss: () -> Unit,
    onOpenSpace: ((String) -> Unit)? = null,
    onOpenPlan: ((String) -> Unit)? = null,
    onOpenSource: ((String) -> Unit)? = null,
) {
    val rec = snapshot.recommendation
    val effectiveNowMillis = if (nowMillis > 0L) nowMillis else remember { SystemClock().nowMillis() }
    val isExpired = rec.status == RecommendationStatus.EXPIRED || (rec.expiresAt != null && rec.expiresAt <= effectiveNowMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rec_snapshot_dialog"),
        title = { SnapshotDialogTitle(snapshot = snapshot) },
        text = {
            SnapshotDialogBody(
                snapshot = snapshot,
                isExpired = isExpired,
                zoneId = zoneId,
                onOpenPlan = onOpenPlan,
                onOpenSource = onOpenSource,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("rec_snapshot_close_button")) {
                Text(stringResource(R.string.rec_snapshot_close_action))
            }
        },
        dismissButton = {
            val spaceId = snapshot.spaceId
            if (spaceId != null && onOpenSpace != null) {
                TextButton(
                    onClick = { onOpenSpace(spaceId) },
                    modifier = Modifier.testTag("rec_snapshot_open_space_button"),
                ) {
                    Text(stringResource(R.string.rec_snapshot_open_space_action))
                }
            }
        },
    )
}

@Composable
private fun SnapshotDialogTitle(snapshot: RecommendationSnapshot) {
    val rec = snapshot.recommendation
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = snapshot.subjectLabel ?: stringResource(recommendationSubjectTypeLabelRes(rec.subjectType)),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text =
                listOfNotNull(
                    stringResource(activityTypeLabelRes(rec.recommendationType)),
                    snapshot.spaceName,
                ).joinToString(stringResource(R.string.common_dot_separator)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SnapshotDialogBody(
    snapshot: RecommendationSnapshot,
    isExpired: Boolean,
    zoneId: ZoneId,
    onOpenPlan: ((String) -> Unit)?,
    onOpenSource: ((String) -> Unit)?,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = SNAPSHOT_DIALOG_MAX_HEIGHT)
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        SnapshotMetadataHeader(
            rec = snapshot.recommendation,
            isExpired = isExpired,
            zoneId = zoneId,
        )
        SnapshotFactorsSection(factors = snapshot.factors)
        if (snapshot.resolvedEvidence.isNotEmpty() || snapshot.evidence.isNotEmpty()) {
            SnapshotEvidenceSection(
                resolvedEvidence = snapshot.resolvedEvidence,
                rawEvidence = snapshot.evidence,
                onOpenSource = onOpenSource,
            )
        }
        if (snapshot.decisions.isNotEmpty()) {
            SnapshotDecisionsSection(
                decisions = snapshot.decisions,
                zoneId = zoneId,
                onOpenPlan = onOpenPlan,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnapshotMetadataHeader(
    rec: com.mytuin.gardenplanner.domain.model.recommendation.Recommendation,
    isExpired: Boolean,
    zoneId: ZoneId,
) {
    val createdText = DateFormatters.rememberMediumDate(rec.createdAt, zoneId)
    val expiresText = rec.expiresAt?.let { DateFormatters.rememberMediumDate(it, zoneId) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SuitabilityStatusBadge(rec.status)
        StatusPill(text = stringResource(confidenceLabelRes(rec.confidence)))
        if (isExpired) {
            StatusPill(
                text = stringResource(R.string.decision_history_expired_badge),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Text(
        text =
            listOfNotNull(
                stringResource(R.string.rec_snapshot_created_format, createdText),
                expiresText?.let { stringResource(R.string.rec_snapshot_expires_format, it) },
            ).joinToString(stringResource(R.string.common_dot_separator)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    rec.overallResult?.takeIf { it.isNotBlank() }?.let { summary ->
        Text(text = summary, style = MaterialTheme.typography.bodyMedium)
    }
    rec.notes?.takeIf { it.isNotBlank() }?.let { notes ->
        Text(
            text = notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SnapshotFactorsSection(factors: List<RecommendationFactor>) {
    HorizontalDivider()
    Text(text = stringResource(R.string.rec_snapshot_factors_title), style = MaterialTheme.typography.titleSmall)
    if (factors.isEmpty()) {
        Text(
            text = stringResource(R.string.rec_snapshot_factors_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            factors.forEach { factor ->
                val dimLabel = stringResource(suitabilityDimensionLabelRes(factor.dimension))
                val resLabel = stringResource(recommendationFactorResultLabelRes(factor.result))
                val reasonLabel = factor.reasonType?.let { stringResource(recommendationReasonTypeLabelRes(it)) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(
                            text =
                                listOfNotNull(
                                    stringResource(R.string.common_label_value_format, dimLabel, resLabel),
                                    reasonLabel,
                                ).joinToString(stringResource(R.string.common_dot_separator)),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        factor.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotEvidenceSection(
    resolvedEvidence: List<ResolvedRecommendationEvidence>,
    rawEvidence: List<RecommendationEvidence>,
    onOpenSource: ((String) -> Unit)?,
) {
    val unnamedSource = stringResource(R.string.rec_evidence_unnamed_source)
    val items =
        resolvedEvidence.ifEmpty {
            rawEvidence.map { item ->
                ResolvedRecommendationEvidence(
                    evidence = item,
                    title = item.notes?.takeIf { it.isNotBlank() } ?: unnamedSource,
                )
            }
        }
    HorizontalDivider()
    Text(text = stringResource(R.string.rec_snapshot_evidence_title), style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items.forEach { entry ->
            SnapshotEvidenceEntryCard(entry = entry, onOpenSource = onOpenSource)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnapshotEvidenceEntryCard(
    entry: ResolvedRecommendationEvidence,
    onOpenSource: ((String) -> Unit)?,
) {
    val item = entry.evidence
    val srcLabel = stringResource(evidenceSourceTypeLabelRes(item.sourceType))
    val roleLabel = item.role?.let { stringResource(recommendationEvidenceRoleLabelRes(it)) }
    val sourceId = entry.targetSourceId
    val isClickable = sourceId != null && onOpenSource != null
    val cardModifier =
        Modifier
            .fillMaxWidth()
            .let { base ->
                if (sourceId != null && onOpenSource != null) {
                    base
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(role = Role.Button) { onOpenSource(sourceId) }
                        .testTag("rec_evidence_source_$sourceId")
                } else {
                    base
                }
            }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = cardModifier,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(text = entry.title, style = MaterialTheme.typography.labelMedium)
                entry.sourceStatus?.let { status ->
                    SourceStatusPill(status = status)
                }
            }
            Text(
                text = listOfNotNull(srcLabel, roleLabel).joinToString(stringResource(R.string.common_dot_separator)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            item.notes?.takeIf { it.isNotBlank() && it != entry.title }?.let { notes ->
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isClickable) {
                Text(
                    text = stringResource(R.string.rec_evidence_open_source_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun SnapshotDecisionsSection(
    decisions: List<UserDecision>,
    zoneId: ZoneId,
    onOpenPlan: ((String) -> Unit)?,
) {
    HorizontalDivider()
    Text(text = stringResource(R.string.rec_snapshot_decisions_title), style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        decisions.forEach { decision ->
            val dateText = DateFormatters.rememberMediumDate(decision.decidedAt, zoneId)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            stringResource(
                                R.string.common_dot_pair_format,
                                stringResource(userDecisionTypeLabelRes(decision.decisionType)),
                                dateText,
                            ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    decision.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                        Text(
                            text = stringResource(R.string.decision_history_override_reason_format, reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val planId = decision.planId
                if (planId != null && onOpenPlan != null) {
                    TextButton(
                        onClick = { onOpenPlan(planId) },
                        modifier = Modifier.testTag("rec_snapshot_open_plan_$planId"),
                    ) {
                        Text(stringResource(R.string.decision_history_open_plan_action))
                    }
                }
            }
        }
    }
}
