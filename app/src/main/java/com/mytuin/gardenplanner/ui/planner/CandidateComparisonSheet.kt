package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.suitabilityDimensionLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

private val COMPARE_COLUMN_WIDTH_TWO = 160.dp
private val COMPARE_COLUMN_WIDTH_MULTI = 148.dp

private val COMPARISON_DIMENSIONS =
    listOf(
        SuitabilityDimension.LIGHT,
        SuitabilityDimension.WATER,
        SuitabilityDimension.SOIL,
        SuitabilityDimension.PH,
        SuitabilityDimension.SPACE,
        SuitabilityDimension.ROTATION,
    )

@Composable
internal fun DecisionStatusBadge(
    decisionType: UserDecisionType?,
    expired: Boolean,
) {
    val labelRes =
        when {
            expired -> R.string.planner_decision_expired
            decisionType == UserDecisionType.ACCEPTED -> R.string.planner_decision_accepted
            decisionType == UserDecisionType.DEFERRED -> R.string.planner_decision_deferred
            decisionType == UserDecisionType.REJECTED -> R.string.planner_decision_rejected
            decisionType == UserDecisionType.OVERRIDDEN -> R.string.planner_decision_overridden
            else -> null
        } ?: return
    StatusPill(
        text = stringResource(labelRes),
        modifier = Modifier.testTag("recommendation_decision_badge"),
    )
}

@Composable
internal fun CompareBannerCard(
    selectedCount: Int,
    onOpenCompare: () -> Unit,
    onClearCompare: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("planner_compare_banner"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.planner_compare_banner_format, selectedCount),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = Spacing.xs),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onClearCompare,
                    modifier = Modifier.testTag("planner_clear_compare_button"),
                ) {
                    Text(stringResource(R.string.planner_compare_clear_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenCompare,
                    enabled = selectedCount >= MIN_COMPARE_CANDIDATES,
                    modifier = Modifier.testTag("planner_open_compare_button"),
                ) {
                    Text(stringResource(R.string.planner_compare_open_action, selectedCount), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CandidateComparisonSheet(
    candidates: List<PlantRecommendationEvaluation>,
    onDismiss: () -> Unit,
    onInspectCandidate: (PlantRecommendationEvaluation) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin)
                    .padding(bottom = Spacing.xl)
                    .testTag("planner_compare_sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                text = stringResource(R.string.planner_compare_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            val horizontalScrollState = rememberScrollState()
            val columnWidth = if (candidates.size <= MIN_COMPARE_CANDIDATES) COMPARE_COLUMN_WIDTH_TWO else COMPARE_COLUMN_WIDTH_MULTI
            Column(
                modifier = Modifier.fillMaxWidth().horizontalScroll(horizontalScrollState),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                CandidateComparisonDimensionRows(candidates = candidates, columnWidth = columnWidth)
                HorizontalDivider()
                ComparisonInspectRow(
                    candidates = candidates,
                    columnWidth = columnWidth,
                    onInspectCandidate = onInspectCandidate,
                )
            }
        }
    }
}

@Composable
private fun CandidateComparisonDimensionRows(
    candidates: List<PlantRecommendationEvaluation>,
    columnWidth: Dp,
) {
    ComparisonSummaryRow(
        label = stringResource(R.string.planner_compare_status_row),
        candidates = candidates,
        columnWidth = columnWidth,
        cellContent = { eval -> SuitabilityStatusBadge(eval.status) },
    )
    HorizontalDivider()
    ComparisonTextRow(
        label = stringResource(R.string.planner_compare_confidence_row),
        columnWidth = columnWidth,
        values = candidates.map { stringResource(confidenceLabelRes(it.confidence)) },
    )
    HorizontalDivider()
    ComparisonTextRow(
        label = stringResource(R.string.planner_compare_cultivar_row),
        columnWidth = columnWidth,
        values = candidates.map { it.matchedCultivar?.name ?: stringResource(R.string.planner_compare_none) },
    )
    HorizontalDivider()
    ComparisonTextRow(
        label = stringResource(R.string.planner_compare_timing_row),
        columnWidth = columnWidth,
        values =
            candidates.map { eval ->
                eval.factors
                    .firstOrNull { it.dimension == SuitabilityDimension.TIMING }
                    ?.shortSummary
                    ?: stringResource(R.string.planner_compare_none)
            },
    )
    COMPARISON_DIMENSIONS.forEach { dim ->
        HorizontalDivider()
        ComparisonTextRow(
            label = stringResource(suitabilityDimensionLabelRes(dim)),
            columnWidth = columnWidth,
            values =
                candidates.map { eval ->
                    eval.factors
                        .firstOrNull { it.dimension == dim }
                        ?.shortSummary
                        ?: stringResource(R.string.planner_compare_none)
                },
        )
    }
}

@Composable
private fun ComparisonSummaryRow(
    label: String,
    candidates: List<PlantRecommendationEvaluation>,
    columnWidth: Dp,
    cellContent: @Composable (PlantRecommendationEvaluation) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            candidates.forEach { eval ->
                Card(
                    modifier = Modifier.width(columnWidth),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.s),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            text = eval.plant.canonicalName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        cellContent(eval)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonTextRow(
    label: String,
    columnWidth: Dp,
    values: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            values.forEach { value ->
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(columnWidth),
                )
            }
        }
    }
}

@Composable
private fun ComparisonInspectRow(
    candidates: List<PlantRecommendationEvaluation>,
    columnWidth: Dp,
    onInspectCandidate: (PlantRecommendationEvaluation) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        candidates.forEach { eval ->
            OutlinedButton(
                onClick = { onInspectCandidate(eval) },
                modifier = Modifier.width(columnWidth).testTag("planner_compare_inspect_${eval.plant.id}"),
            ) {
                Text(stringResource(R.string.planner_compare_inspect_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
