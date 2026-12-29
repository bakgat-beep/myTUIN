package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.RuleStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.evidenceSourceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthStageLabelRes
import com.mytuin.gardenplanner.ui.components.labels.personalFindingCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationFactorResultLabelRes
import com.mytuin.gardenplanner.ui.components.labels.resolveFindingStatement
import com.mytuin.gardenplanner.ui.components.labels.suitabilityDimensionLabelRes
import com.mytuin.gardenplanner.ui.components.labels.userDecisionTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Clay
import com.mytuin.gardenplanner.ui.theme.Moss
import com.mytuin.gardenplanner.ui.theme.Ochre
import com.mytuin.gardenplanner.ui.theme.Sage
import com.mytuin.gardenplanner.ui.theme.SlateBlue
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecommendationDetailSheet(
    evaluation: PlantRecommendationEvaluation,
    onDismiss: () -> Unit,
    onPlanCrop: (Cultivar?) -> Unit,
    onPlantNow: (Cultivar?) -> Unit,
    onRequestOverride: (Cultivar?) -> Unit,
    onRecordSoilConditions: () -> Unit,
    onDefer: () -> Unit = {},
    onReject: () -> Unit = {},
    onSelectCultivar: (Cultivar) -> Unit = {},
    ruleVersion: String = RECOMMENDATION_RULE_VERSION,
    knowledgeVersion: String = PLANT_KNOWLEDGE_VERSION,
    personalFindings: List<PersonalFinding> = emptyList(),
    pastDecisions: List<DecisionHistoryEntry> = emptyList(),
    onInspectDecisionSnapshot: (String) -> Unit = {},
    onOpenDecisionHistory: () -> Unit = {},
    zoneId: ZoneId = ZoneOffset.UTC,
    isEvaluatingCultivar: Boolean = false,
    pendingCultivarId: String? = null,
    isSaving: Boolean = false,
) {
    var showLevel3Evidence by rememberSaveable { mutableStateOf(false) }
    val selectedCultivar = resolveSelectedCultivar(evaluation, pendingCultivarId)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin)
                    .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            SheetHeader(evaluation)
            PreferenceAndHistoryBanners(evaluation)
            if (evaluation.availableCultivars.isNotEmpty()) {
                CultivarSelectorSection(
                    cultivars = evaluation.availableCultivars,
                    selected = selectedCultivar,
                    matchNote = evaluation.cultivarMatchNote,
                    isEvaluatingCultivar = isEvaluatingCultivar,
                    onSelect = onSelectCultivar,
                )
            }
            FactorsBreakdownSection(evaluation)
            ConflictsSection(evaluation.conflictNotes)
            PersonalFindingsAndPastDecisionsSection(
                personalFindings,
                pastDecisions,
                zoneId,
                onInspectDecisionSnapshot,
                onOpenDecisionHistory,
            )
            ConditionsAndMissingSection(evaluation, onRecordSoilConditions)
            Level3EvidenceToggle(evaluation, showLevel3Evidence, ruleVersion, knowledgeVersion) {
                showLevel3Evidence = !showLevel3Evidence
            }
            SheetActionButtons(
                evaluation = evaluation,
                actionsEnabled = !isEvaluatingCultivar && !isSaving,
                onPlanCrop = { onPlanCrop(evaluation.matchedCultivar) },
                onPlantNow = { onPlantNow(evaluation.matchedCultivar) },
                onRequestOverride = { onRequestOverride(evaluation.matchedCultivar) },
                onDefer = onDefer,
                onReject = onReject,
            )
        }
    }
}

private fun resolveSelectedCultivar(
    evaluation: PlantRecommendationEvaluation,
    pendingCultivarId: String?,
): Cultivar? = pendingCultivarId?.let { id -> evaluation.availableCultivars.firstOrNull { it.id == id } } ?: evaluation.matchedCultivar

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetHeader(evaluation: PlantRecommendationEvaluation) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = evaluation.plant.canonicalName,
            style = MaterialTheme.typography.headlineSmall,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SuitabilityStatusBadge(evaluation.status)
            Text(
                text = stringResource(R.string.planner_confidence_format, stringResource(confidenceLabelRes(evaluation.confidence))),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            DecisionStatusBadge(evaluation.latestDecisionType, evaluation.latestDecisionExpired)
        }
        Text(
            text = evaluation.summaryLine,
            style = MaterialTheme.typography.bodyMedium,
        )
        evaluation.seasonalWindowNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        evaluation.evaluatedGrowthStage
            ?.takeIf { it != GrowthStage.UNKNOWN }
            ?.let { stage ->
                Text(
                    text = stringResource(R.string.planner_growth_stage_format, stringResource(growthStageLabelRes(stage))),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.testTag("recommendation_growth_stage_note"),
                )
            }
    }
}

@Composable
private fun PreferenceAndHistoryBanners(evaluation: PlantRecommendationEvaluation) {
    val prefNote = evaluation.preferenceNotes
    if (prefNote != null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = prefNote,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(Spacing.m),
            )
        }
    }
    val historyNote = evaluation.personalHistoryNotes
    if (historyNote != null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.planner_personal_history_format, historyNote),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(Spacing.m),
            )
        }
    }
    evaluation.experimentNotes?.let { expNote ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth().testTag("recommendation_experiment_banner"),
        ) {
            Text(
                text = stringResource(R.string.planner_experiment_banner_format, expNote),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(Spacing.m),
            )
        }
    }
}

private const val MAX_RECENT_DISPLAY_ITEMS = 3

@Composable
private fun PersonalFindingsAndPastDecisionsSection(
    findings: List<PersonalFinding>,
    pastDecisions: List<DecisionHistoryEntry>,
    zoneId: ZoneId,
    onInspectDecisionSnapshot: (String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
) {
    if (findings.isEmpty() && pastDecisions.isEmpty()) return
    HorizontalDivider()
    if (findings.isNotEmpty()) {
        PersonalFindingsBlock(findings = findings)
    }
    if (pastDecisions.isNotEmpty()) {
        PastDecisionsBlock(
            pastDecisions = pastDecisions,
            zoneId = zoneId,
            onInspectDecisionSnapshot = onInspectDecisionSnapshot,
            onOpenDecisionHistory = onOpenDecisionHistory,
        )
    }
}

@Composable
private fun PersonalFindingsBlock(findings: List<PersonalFinding>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier.testTag("rec_sheet_findings_section"),
    ) {
        Text(
            text = stringResource(R.string.rec_sheet_personal_findings_title),
            style = MaterialTheme.typography.titleMedium,
        )
        findings.take(MAX_RECENT_DISPLAY_ITEMS).forEach { finding ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "${stringResource(
                            personalFindingCategoryLabelRes(finding.category),
                        )} · ${stringResource(confidenceLabelRes(finding.confidence))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(text = resolveFindingStatement(finding), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PastDecisionsBlock(
    pastDecisions: List<DecisionHistoryEntry>,
    zoneId: ZoneId,
    onInspectDecisionSnapshot: (String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier.testTag("rec_sheet_past_decisions_section"),
    ) {
        Text(
            text = stringResource(R.string.rec_sheet_past_decisions_title),
            style = MaterialTheme.typography.titleMedium,
        )
        pastDecisions.take(MAX_RECENT_DISPLAY_ITEMS).forEach { entry ->
            val dateText = DateFormatters.rememberMediumDate(entry.decision.decidedAt, zoneId)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            listOfNotNull(
                                stringResource(userDecisionTypeLabelRes(entry.decision.decisionType)),
                                entry.spaceName,
                                dateText,
                            ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    entry.decision.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                        Text(
                            text = stringResource(R.string.decision_history_override_reason_format, reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                entry.decision.recommendationId?.let { recId ->
                    TextButton(
                        onClick = { onInspectDecisionSnapshot(recId) },
                        modifier = Modifier.testTag("rec_sheet_open_snapshot_$recId"),
                    ) {
                        Text(stringResource(R.string.decision_history_open_snapshot_action))
                    }
                }
            }
        }
        TextButton(
            onClick = onOpenDecisionHistory,
            modifier = Modifier.testTag("rec_sheet_history_button"),
        ) {
            Text(stringResource(R.string.planner_history_action))
        }
    }
}

@Composable
private fun CultivarSelectorSection(
    cultivars: List<Cultivar>,
    selected: Cultivar?,
    matchNote: String?,
    isEvaluatingCultivar: Boolean,
    onSelect: (Cultivar) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.planner_cultivar_header),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            cultivars.forEach { cultivar ->
                FilterChip(
                    selected = selected?.id == cultivar.id,
                    onClick = { onSelect(cultivar) },
                    enabled = !isEvaluatingCultivar,
                    label = { Text(cultivar.name) },
                    modifier = Modifier.testTag("planner_cultivar_chip_${cultivar.id}"),
                )
            }
        }
        if (isEvaluatingCultivar) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().testTag("cultivar_evaluating_indicator"))
            Text(
                text = stringResource(R.string.planner_evaluating_cultivar),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val activeNote =
            selected?.let { chosen ->
                chosen.notes?.takeIf { it.isNotBlank() } ?: chosen.description
            } ?: matchNote
        activeNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FactorsBreakdownSection(evaluation: PlantRecommendationEvaluation) {
    Text(
        text = stringResource(R.string.planner_factors_header),
        style = MaterialTheme.typography.titleMedium,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        evaluation.factors.forEach { factor ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = factorIcon(factor.result),
                    contentDescription = stringResource(recommendationFactorResultLabelRes(factor.result)),
                    tint = factorTint(factor.result),
                )
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            text = "${stringResource(suitabilityDimensionLabelRes(factor.dimension))}: ${factor.shortSummary}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                        if (factor.cultivarSpecific) {
                            Text(
                                text = stringResource(R.string.planner_cultivar_specific_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                        if (factor.ruleStatus == RuleStatus.EXPERIMENTAL) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.align(Alignment.CenterVertically).testTag("experimental_factor_badge"),
                            ) {
                                Text(
                                    text = stringResource(R.string.planner_experimental_rule_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                                )
                            }
                        }
                    }
                    Text(
                        text = factor.detailExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConflictsSection(conflictNotes: List<String>) {
    if (conflictNotes.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().testTag("recommendation_conflicts_section"),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = stringResource(R.string.planner_conflicts_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            conflictNotes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun ConditionsAndMissingSection(
    evaluation: PlantRecommendationEvaluation,
    onRecordSoilConditions: () -> Unit,
) {
    if (evaluation.conditionsRequired.isNotEmpty()) {
        HorizontalDivider()
        Text(
            text = stringResource(R.string.planner_conditions_header),
            style = MaterialTheme.typography.titleMedium,
        )
        evaluation.conditionsRequired.forEach { condition ->
            Text(
                text = "• ${condition.title}: ${condition.detail}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (evaluation.missingInformation.isNotEmpty()) {
        HorizontalDivider()
        Text(
            text = stringResource(R.string.planner_missing_info_header),
            style = MaterialTheme.typography.titleMedium,
        )
        evaluation.missingInformation.forEach { info ->
            Text(
                text = "• $info",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onRecordSoilConditions,
            modifier = Modifier.testTag("rec_sheet_record_soil_button"),
        ) {
            Text(stringResource(R.string.planner_record_soil_action))
        }
    }
}

@Composable
private fun Level3EvidenceToggle(
    evaluation: PlantRecommendationEvaluation,
    expanded: Boolean,
    ruleVersion: String,
    knowledgeVersion: String,
    onToggle: () -> Unit,
) {
    TextButton(
        onClick = onToggle,
        modifier = Modifier.testTag("recommendation_evidence_toggle"),
    ) {
        Text(
            if (expanded) {
                stringResource(R.string.planner_hide_evidence)
            } else {
                stringResource(R.string.planner_show_evidence)
            },
        )
    }
    if (expanded) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.planner_version_footer_format, ruleVersion, knowledgeVersion),
                    style = MaterialTheme.typography.labelSmall,
                )
                if (evaluation.rotationGroupNames.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.planner_rotation_footer_format, evaluation.rotationGroupNames.joinToString(", ")),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (evaluation.evidenceRefs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.planner_no_local_evidence),
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    evaluation.evidenceRefs.forEach { ref ->
                        val sourceLabel = stringResource(evidenceSourceTypeLabelRes(ref.sourceType))
                        Text(
                            text = "[$sourceLabel] ${ref.summary}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SheetActionButtons(
    evaluation: PlantRecommendationEvaluation,
    actionsEnabled: Boolean,
    onPlanCrop: () -> Unit,
    onPlantNow: () -> Unit,
    onRequestOverride: () -> Unit,
    onDefer: () -> Unit,
    onReject: () -> Unit,
) {
    val requiresOverride =
        evaluation.status in setOf(RecommendationStatus.NOT_RECOMMENDED, RecommendationStatus.UNSUITABLE) ||
            evaluation.preferenceEffect == PreferenceEffectType.SUPPRESSED_AVOID

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (requiresOverride) {
                OutlinedButton(
                    onClick = onRequestOverride,
                    enabled = actionsEnabled,
                    modifier = Modifier.weight(1f).testTag("planner_override_button"),
                ) {
                    Text(stringResource(R.string.planner_override_action))
                }
            } else {
                OutlinedButton(
                    onClick = onPlanCrop,
                    enabled = actionsEnabled,
                    modifier = Modifier.weight(1f).testTag("planner_create_plan_button"),
                ) {
                    Text(stringResource(R.string.planner_plan_crop_action))
                }
            }
            Button(
                onClick = onPlantNow,
                enabled = actionsEnabled,
                modifier = Modifier.weight(1f).testTag("planner_plant_now_button"),
            ) {
                Text(stringResource(R.string.planner_plant_now_action))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onDefer,
                enabled = actionsEnabled,
                modifier = Modifier.testTag("planner_defer_button"),
            ) {
                Text(stringResource(R.string.planner_defer_action))
            }
            TextButton(
                onClick = onReject,
                enabled = actionsEnabled,
                modifier = Modifier.testTag("planner_reject_button"),
            ) {
                Text(stringResource(R.string.planner_reject_action))
            }
        }
    }
}

@Composable
fun OverrideConfirmationDialog(
    evaluation: PlantRecommendationEvaluation,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit,
    isSaving: Boolean = false,
) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.planner_override_dialog_title, evaluation.plant.canonicalName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(
                    text = evaluation.summaryLine,
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.planner_override_reason_label)) },
                    placeholder = { Text(stringResource(R.string.planner_override_reason_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("override_reason_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason) },
                enabled = !isSaving,
                modifier = Modifier.testTag("confirm_override_button"),
            ) {
                Text(stringResource(R.string.planner_override_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
fun SuitabilityStatusBadge(status: RecommendationStatus) {
    val (icon, tint, labelRes) = statusPresentation(status)
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = tint,
        )
    }
}

private fun statusPresentation(status: RecommendationStatus): Triple<ImageVector, Color, Int> =
    when (status) {
        RecommendationStatus.RECOMMENDED -> Triple(Icons.Filled.CheckCircle, Moss, R.string.rec_status_recommended)
        RecommendationStatus.CONDITIONAL -> Triple(Icons.Filled.Warning, Ochre, R.string.rec_status_conditional)
        RecommendationStatus.POSSIBLE -> Triple(Icons.Filled.ThumbUp, Sage, R.string.rec_status_possible)
        RecommendationStatus.MARGINAL -> Triple(Icons.Filled.Info, Ochre, R.string.rec_status_marginal)
        RecommendationStatus.NOT_RECOMMENDED -> Triple(Icons.Filled.Block, Clay, R.string.rec_status_not_recommended)
        RecommendationStatus.UNSUITABLE -> Triple(Icons.Filled.Block, Clay, R.string.rec_status_unsuitable)
        RecommendationStatus.INSUFFICIENT_INFORMATION ->
            Triple(Icons.AutoMirrored.Filled.HelpOutline, SlateBlue, R.string.rec_status_insufficient)
        RecommendationStatus.EXPIRED -> Triple(Icons.Filled.Info, SlateBlue, R.string.rec_status_expired)
    }

private fun factorIcon(result: RecommendationFactorResult): ImageVector =
    when (result) {
        RecommendationFactorResult.EXCELLENT, RecommendationFactorResult.GOOD -> Icons.Filled.CheckCircle
        RecommendationFactorResult.MARGINAL -> Icons.Filled.Warning
        RecommendationFactorResult.POOR -> Icons.Filled.Block
        RecommendationFactorResult.UNKNOWN -> Icons.AutoMirrored.Filled.HelpOutline
    }

private fun factorTint(result: RecommendationFactorResult): Color =
    when (result) {
        RecommendationFactorResult.EXCELLENT, RecommendationFactorResult.GOOD -> Moss
        RecommendationFactorResult.MARGINAL -> Ochre
        RecommendationFactorResult.POOR -> Clay
        RecommendationFactorResult.UNKNOWN -> SlateBlue
    }
