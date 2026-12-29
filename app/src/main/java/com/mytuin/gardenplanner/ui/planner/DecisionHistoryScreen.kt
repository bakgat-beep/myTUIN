package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingSubjectType
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingSupport
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationHistoryEntry
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.personalFindingCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationSubjectTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.resolveFindingDetail
import com.mytuin.gardenplanner.ui.components.labels.resolveFindingStatement
import com.mytuin.gardenplanner.ui.components.labels.resolveFindingSupportLabel
import com.mytuin.gardenplanner.ui.components.labels.userDecisionTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecisionHistoryScreen(
    onNavigateBack: () -> Unit,
    onPlantClick: (String) -> Unit = {},
    onSpaceClick: (String) -> Unit = {},
    onPlantInstanceClick: (String) -> Unit = {},
    onPlanClick: (String) -> Unit = {},
    onProblemClick: (String) -> Unit = {},
    onOpenExperiments: () -> Unit = {},
    onSourceClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DecisionHistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedGardenFindingId by rememberSaveable { mutableStateOf<String?>(null) }
    val readyState = uiState as? DecisionHistoryUiState.Ready

    readyState?.inspectedSnapshot?.let { snapshot ->
        RecommendationSnapshotDialog(
            snapshot = snapshot,
            zoneId = readyState.zoneId,
            nowMillis = readyState.nowMillis,
            onDismiss = viewModel::dismissSnapshot,
            onOpenSpace = { spaceId ->
                viewModel.dismissSnapshot()
                onSpaceClick(spaceId)
            },
            onOpenPlan = { planId ->
                viewModel.dismissSnapshot()
                onPlanClick(planId)
            },
            onOpenSource = { sourceId ->
                viewModel.dismissSnapshot()
                onSourceClick(sourceId)
            },
        )
    }

    val selectedGardenFinding =
        selectedGardenFindingId?.let { id ->
            readyState?.findings?.firstOrNull { it.id == id && it.subjectType == PersonalFindingSubjectType.GARDEN }
        }
    if (selectedGardenFinding != null && readyState != null) {
        GardenFindingDetailSheet(
            finding = selectedGardenFinding,
            zoneId = readyState.zoneId,
            onDismiss = { selectedGardenFindingId = null },
            onSupportClick = { support ->
                selectedGardenFindingId = null
                routeSupportClick(
                    support = support,
                    onPlantInstanceClick = onPlantInstanceClick,
                    onSpaceClick = onSpaceClick,
                    onPlanClick = onPlanClick,
                    onProblemClick = onProblemClick,
                    onPlantClick = onPlantClick,
                    onOpenExperiments = onOpenExperiments,
                    onSourceClick = onSourceClick,
                )
            },
        )
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection).testTag("decision_history_screen"),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.decision_history_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("decision_history_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
                    }
                },
            )
        },
    ) { innerPadding ->
        DecisionHistoryBody(
            uiState = uiState,
            viewModel = viewModel,
            onPlantClick = onPlantClick,
            onSpaceClick = onSpaceClick,
            onPlantInstanceClick = onPlantInstanceClick,
            onPlanClick = onPlanClick,
            onProblemClick = onProblemClick,
            onOpenExperiments = onOpenExperiments,
            onSourceClick = onSourceClick,
            onOpenGardenFinding = { selectedGardenFindingId = it.id },
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun DecisionHistoryBody(
    uiState: DecisionHistoryUiState,
    viewModel: DecisionHistoryViewModel,
    onPlantClick: (String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onPlanClick: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    onOpenExperiments: () -> Unit,
    onSourceClick: (String) -> Unit,
    onOpenGardenFinding: (PersonalFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        DecisionHistoryUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        DecisionHistoryUiState.NoGarden ->
            EmptyState(
                title = stringResource(R.string.decision_history_no_garden_title),
                description = stringResource(R.string.decision_history_no_garden_desc),
                icon = Icons.Filled.Yard,
                modifier = modifier.fillMaxSize(),
            )
        DecisionHistoryUiState.Error ->
            ErrorState(
                message = stringResource(R.string.decision_history_error),
                onRetry = viewModel::retryLoad,
                modifier = modifier,
            )
        is DecisionHistoryUiState.Ready ->
            DecisionHistoryReadyContent(
                state = uiState,
                onSelectTab = viewModel::selectTab,
                onSelectFilter = viewModel::selectDecisionFilter,
                onInspectRecommendation = viewModel::inspectRecommendation,
                onPlanClick = onPlanClick,
                onSupportClick = { support ->
                    routeSupportClick(
                        support = support,
                        onPlantInstanceClick = onPlantInstanceClick,
                        onSpaceClick = onSpaceClick,
                        onPlanClick = onPlanClick,
                        onProblemClick = onProblemClick,
                        onPlantClick = onPlantClick,
                        onOpenExperiments = onOpenExperiments,
                        onSourceClick = onSourceClick,
                    )
                },
                onFindingSubjectClick = { finding ->
                    when (finding.subjectType) {
                        PersonalFindingSubjectType.PLANT -> onPlantClick(finding.subjectId)
                        PersonalFindingSubjectType.GROWING_SPACE -> onSpaceClick(finding.subjectId)
                        PersonalFindingSubjectType.GARDEN -> onOpenGardenFinding(finding)
                    }
                },
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
private fun routeSupportClick(
    support: PersonalFindingSupport,
    onPlantInstanceClick: (String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlanClick: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onOpenExperiments: () -> Unit,
    onSourceClick: (String) -> Unit,
) {
    when {
        support.problemId != null -> onProblemClick(support.problemId)
        support.planId != null -> onPlanClick(support.planId)
        support.sourceType == RecommendationEvidenceSourceType.EXPERIMENT -> onOpenExperiments()
        support.sourceType == RecommendationEvidenceSourceType.SOURCE -> onSourceClick(support.sourceId)
        support.plantInstanceId != null -> onPlantInstanceClick(support.plantInstanceId)
        support.growingSpaceId != null -> onSpaceClick(support.growingSpaceId)
        support.sourceType == RecommendationEvidenceSourceType.PLANT -> onPlantClick(support.sourceId)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GardenFindingDetailSheet(
    finding: PersonalFinding,
    zoneId: ZoneId,
    onDismiss: () -> Unit,
    onSupportClick: (PersonalFindingSupport) -> Unit,
) {
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(finding.createdAt, zoneId)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("garden_finding_detail_sheet"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = stringResource(R.string.decision_history_finding_sheet_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                StatusPill(text = stringResource(personalFindingCategoryLabelRes(finding.category)))
                StatusPill(
                    text = stringResource(confidenceLabelRes(finding.confidence)),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = finding.subjectLabel, style = MaterialTheme.typography.titleLarge)
            Text(text = resolveFindingStatement(finding), style = MaterialTheme.typography.bodyMedium)
            resolveFindingDetail(finding)?.takeIf { it.isNotBlank() }?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.common_dot_pair_format,
                        stringResource(R.string.decision_history_supporting_records_label),
                        dateText,
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (finding.supportingRecords.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    finding.supportingRecords.forEach { support ->
                        AssistChip(
                            onClick = { onSupportClick(support) },
                            label = { Text(resolveFindingSupportLabel(support)) },
                            modifier = Modifier.testTag("garden_finding_sheet_support_${support.sourceId}"),
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("garden_finding_sheet_dismiss")) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun DecisionHistoryReadyContent(
    state: DecisionHistoryUiState.Ready,
    onSelectTab: (DecisionHistoryTab) -> Unit,
    onSelectFilter: (DecisionHistoryFilter) -> Unit,
    onInspectRecommendation: (String) -> Unit,
    onPlanClick: (String) -> Unit,
    onSupportClick: (PersonalFindingSupport) -> Unit,
    onFindingSubjectClick: (PersonalFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        val tabs = DecisionHistoryTab.entries
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        ) {
            tabs.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = state.activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                    modifier = Modifier.testTag("decision_history_tab_${tab.name.lowercase()}"),
                ) {
                    Text(stringResource(tabLabelRes(tab)))
                }
            }
        }
        when (state.activeTab) {
            DecisionHistoryTab.FINDINGS ->
                FindingsTabList(
                    findings = state.findings,
                    zoneId = state.zoneId,
                    onSubjectClick = onFindingSubjectClick,
                    onSupportClick = onSupportClick,
                )
            DecisionHistoryTab.DECISIONS ->
                DecisionsTabList(
                    decisions = state.decisions,
                    activeFilter = state.decisionFilter,
                    zoneId = state.zoneId,
                    onSelectFilter = onSelectFilter,
                    onInspectRecommendation = onInspectRecommendation,
                    onPlanClick = onPlanClick,
                )
            DecisionHistoryTab.ASSESSMENTS ->
                AssessmentsTabList(
                    assessments = state.recommendations,
                    zoneId = state.zoneId,
                    onInspectRecommendation = onInspectRecommendation,
                )
        }
    }
}

@Composable
private fun FindingsTabList(
    findings: List<PersonalFinding>,
    zoneId: ZoneId,
    onSubjectClick: (PersonalFinding) -> Unit,
    onSupportClick: (PersonalFindingSupport) -> Unit,
) {
    if (findings.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.decision_history_no_findings_title),
            description = stringResource(R.string.decision_history_no_findings_desc),
            icon = Icons.Filled.Insights,
            modifier = Modifier.fillMaxSize().testTag("decision_history_findings_empty"),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("decision_history_findings_list"),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        item(key = "findings_provenance_header") {
            StatusPill(
                text = stringResource(R.string.decision_history_findings_provenance_badge),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        items(findings, key = { it.id }) { finding ->
            PersonalFindingCard(
                finding = finding,
                zoneId = zoneId,
                onSubjectClick = { onSubjectClick(finding) },
                onSupportClick = onSupportClick,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalFindingCard(
    finding: PersonalFinding,
    zoneId: ZoneId,
    onSubjectClick: () -> Unit,
    onSupportClick: (PersonalFindingSupport) -> Unit,
) {
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(finding.createdAt, zoneId)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSubjectClick).testTag("finding_card_${finding.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                StatusPill(text = stringResource(personalFindingCategoryLabelRes(finding.category)))
                StatusPill(
                    text = stringResource(confidenceLabelRes(finding.confidence)),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = finding.subjectLabel, style = MaterialTheme.typography.titleMedium)
            Text(text = resolveFindingStatement(finding), style = MaterialTheme.typography.bodyMedium)
            resolveFindingDetail(finding)?.takeIf { it.isNotBlank() }?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.common_dot_pair_format,
                        stringResource(R.string.decision_history_supporting_records_label),
                        dateText,
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                finding.supportingRecords.forEach { support ->
                    AssistChip(
                        onClick = { onSupportClick(support) },
                        label = { Text(resolveFindingSupportLabel(support)) },
                        modifier = Modifier.testTag("finding_support_${support.sourceId}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun DecisionsTabList(
    decisions: List<DecisionHistoryEntry>,
    activeFilter: DecisionHistoryFilter,
    zoneId: ZoneId,
    onSelectFilter: (DecisionHistoryFilter) -> Unit,
    onInspectRecommendation: (String) -> Unit,
    onPlanClick: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.screenMargin),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            DecisionHistoryFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(stringResource(decisionFilterLabelRes(filter))) },
                    modifier = Modifier.testTag("decision_filter_${filter.name.lowercase()}"),
                )
            }
        }
        if (decisions.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.decision_history_no_decisions_title),
                description = stringResource(R.string.decision_history_no_decisions_desc),
                icon = Icons.Filled.History,
                modifier = Modifier.fillMaxSize().testTag("decision_history_decisions_empty"),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("decision_history_decisions_list"),
                contentPadding = PaddingValues(Spacing.screenMargin),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                items(decisions, key = { it.decision.id }) { entry ->
                    DecisionHistoryCard(
                        entry = entry,
                        zoneId = zoneId,
                        onInspectRecommendation = onInspectRecommendation,
                        onPlanClick = onPlanClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun DecisionHistoryCard(
    entry: DecisionHistoryEntry,
    zoneId: ZoneId,
    onInspectRecommendation: (String) -> Unit,
    onPlanClick: (String) -> Unit,
) {
    val dec = entry.decision
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(dec.decidedAt, zoneId)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("decision_card_${dec.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DecisionHistoryStatusPills(
                decisionType = dec.decisionType,
                recommendationStatus = entry.recommendation?.status,
            )
            Text(
                text =
                    listOfNotNull(entry.subjectLabel, entry.spaceName)
                        .joinToString(stringResource(R.string.common_dot_separator))
                        .ifBlank { stringResource(userDecisionTypeLabelRes(dec.decisionType)) },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            dec.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                Text(
                    text = stringResource(R.string.decision_history_override_reason_format, reason),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            entry.recommendation?.overallResult?.takeIf { it.isNotBlank() }?.let { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DecisionHistoryActionRow(
                decisionId = dec.id,
                recommendationId = dec.recommendationId,
                planId = dec.planId,
                onInspectRecommendation = onInspectRecommendation,
                onPlanClick = onPlanClick,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecisionHistoryStatusPills(
    decisionType: UserDecisionType,
    recommendationStatus: RecommendationStatus?,
) {
    val pillColors =
        if (decisionType == UserDecisionType.OVERRIDDEN) {
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        StatusPill(
            text = stringResource(userDecisionTypeLabelRes(decisionType)),
            containerColor = pillColors.first,
            contentColor = pillColors.second,
        )
        recommendationStatus?.let { status ->
            StatusPill(text = stringResource(recommendationStatusLabelRes(status)))
        }
    }
}

@Composable
private fun DecisionHistoryActionRow(
    decisionId: String,
    recommendationId: String?,
    planId: String?,
    onInspectRecommendation: (String) -> Unit,
    onPlanClick: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        recommendationId?.let { recId ->
            TextButton(
                onClick = { onInspectRecommendation(recId) },
                modifier = Modifier.testTag("decision_inspect_snapshot_$decisionId"),
            ) {
                Text(stringResource(R.string.decision_history_open_snapshot_action))
            }
        }
        planId?.let { id ->
            TextButton(
                onClick = { onPlanClick(id) },
                modifier = Modifier.testTag("decision_open_plan_$decisionId"),
            ) {
                Text(stringResource(R.string.decision_history_open_plan_action))
            }
        }
    }
}

@Composable
private fun AssessmentsTabList(
    assessments: List<RecommendationHistoryEntry>,
    zoneId: ZoneId,
    onInspectRecommendation: (String) -> Unit,
) {
    if (assessments.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.decision_history_no_assessments_title),
            description = stringResource(R.string.decision_history_no_assessments_desc),
            icon = Icons.Filled.History,
            modifier = Modifier.fillMaxSize().testTag("decision_history_assessments_empty"),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("decision_history_assessments_list"),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        items(assessments, key = { it.recommendation.id }) { entry ->
            AssessmentHistoryCard(
                entry = entry,
                zoneId = zoneId,
                onClick = { onInspectRecommendation(entry.recommendation.id) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssessmentHistoryCard(
    entry: RecommendationHistoryEntry,
    zoneId: ZoneId,
    onClick: () -> Unit,
) {
    val rec = entry.recommendation
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(rec.createdAt, zoneId)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("assessment_card_${rec.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                SuitabilityStatusBadge(rec.status)
                StatusPill(text = stringResource(confidenceLabelRes(rec.confidence)))
                entry.latestDecision?.let { dec ->
                    StatusPill(
                        text = stringResource(userDecisionTypeLabelRes(dec.decisionType)),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (entry.isExpired) {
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
                        entry.subjectLabel ?: stringResource(recommendationSubjectTypeLabelRes(rec.subjectType)),
                        entry.spaceName,
                    ).joinToString(stringResource(R.string.common_dot_separator)),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.rec_snapshot_created_format, dateText),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            rec.overallResult?.takeIf { it.isNotBlank() }?.let { summary ->
                Text(text = summary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun tabLabelRes(tab: DecisionHistoryTab): Int =
    when (tab) {
        DecisionHistoryTab.FINDINGS -> R.string.decision_history_tab_findings
        DecisionHistoryTab.DECISIONS -> R.string.decision_history_tab_decisions
        DecisionHistoryTab.ASSESSMENTS -> R.string.decision_history_tab_assessments
    }

private fun decisionFilterLabelRes(filter: DecisionHistoryFilter): Int =
    when (filter) {
        DecisionHistoryFilter.ALL -> R.string.decision_history_filter_all
        DecisionHistoryFilter.OVERRIDDEN -> R.string.decision_history_filter_overridden
        DecisionHistoryFilter.ACCEPTED -> R.string.decision_history_filter_accepted
        DecisionHistoryFilter.DECLINED_DEFERRED -> R.string.decision_history_filter_declined_deferred
    }
