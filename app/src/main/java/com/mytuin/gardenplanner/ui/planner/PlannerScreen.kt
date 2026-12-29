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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingSubjectType
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarHost
import com.mytuin.gardenplanner.ui.components.CapacityProgressBar
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.monthShortLabelRes
import com.mytuin.gardenplanner.ui.components.labels.seasonLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

internal val FAB_BOTTOM_CLEARANCE = 88.dp
private const val MONTHS_AHEAD_COUNT = 5
private const val MONTHS_IN_YEAR = 12
private const val MAX_AMENDMENT_NOTE_HINTS = 3
private val SECTION_ICON_SIZE = 18.dp

internal data class PlanCardCallbacks(
    val onOpenCreatePlan: () -> Unit,
    val onPlanClick: (String) -> Unit,
    val onCompleteTarget: (PlanItemUi, PlanTarget) -> Unit,
    val onRemoveTarget: (PlanItemUi, PlanTarget) -> Unit,
    val onUpdatePlanStatus: (String, PlanningStatus) -> Unit,
    val onArchivePlan: (String) -> Unit,
    val onLogPlanActivity: (PlanItemUi) -> Unit,
    val onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
)

@Suppress("LongParameterList")
@Composable
fun PlannerScreen(
    modifier: Modifier = Modifier,
    onPlantNow: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit = { _, _, _, _ -> },
    onCreateGrowingSpace: () -> Unit = {},
    onCreateGarden: () -> Unit = {},
    onOpenSoilDialog: (spaceId: String) -> Unit = {},
    onPlanClick: (planId: String) -> Unit = {},
    onSelectedSpaceChanged: (String?) -> Unit = {},
    onOpenDecisionHistory: () -> Unit = {},
    onSourceClick: (String) -> Unit = {},
    viewModel: PlannerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeQuickLogPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeQuickLogPlan = activeQuickLogPlanId?.let { id -> uiState.plans.firstOrNull { it.plan.id == id } }
    var lastSavedEvent by remember { mutableStateOf<QuickLogSavedEvent?>(null) }

    val callbacks =
        remember(viewModel, onPlanClick, onPlantNow) {
            buildPlanCardCallbacks(viewModel, onPlanClick, onPlantNow) { activeQuickLogPlanId = it.plan.id }
        }
    PlannerEffects(uiState, lastSavedEvent, snackbarHostState, onSelectedSpaceChanged, viewModel::clearMessages) {
        lastSavedEvent = null
    }
    PlannerModals(
        uiState = uiState,
        activeQuickLogPlan = activeQuickLogPlan,
        onDismissQuickLog = { activeQuickLogPlanId = null },
        onQuickLogSaved = { planItem, result, undo ->
            viewModel.completePlanFromActivity(planItem, result)
            lastSavedEvent =
                QuickLogSavedEvent(result) {
                    undo()
                    viewModel.undoPlanCompletionForRecord(result.recordId ?: planItem.plan.id)
                }
        },
        viewModel = viewModel,
        onPlantNow = onPlantNow,
        onOpenSoilDialog = onOpenSoilDialog,
        onPlanClick = onPlanClick,
        onOpenDecisionHistory = onOpenDecisionHistory,
        onSourceClick = onSourceClick,
    )
    PlannerContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        viewModel = viewModel,
        onOpenSoilDialog = onOpenSoilDialog,
        planCallbacks = callbacks,
        onCreateGarden = onCreateGarden,
        onCreateGrowingSpace = onCreateGrowingSpace,
        onOpenDecisionHistory = onOpenDecisionHistory,
        modifier = modifier,
    )
}

internal fun buildPlanCardCallbacks(
    viewModel: PlannerViewModel,
    onPlanClick: (String) -> Unit,
    onPlantNow: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenQuickLog: (PlanItemUi) -> Unit,
): PlanCardCallbacks =
    PlanCardCallbacks(
        onOpenCreatePlan = { viewModel.setCreatePlanDialogOpen(true) },
        onPlanClick = onPlanClick,
        onCompleteTarget = viewModel::toggleTargetCompletion,
        onRemoveTarget = viewModel::removeTarget,
        onUpdatePlanStatus = viewModel::setPlanStatus,
        onArchivePlan = viewModel::removePlan,
        onLogPlanActivity = onOpenQuickLog,
        onPlantFromPlan = onPlantNow,
    )

@Composable
private fun PlannerEffects(
    uiState: PlannerUiState,
    lastSavedEvent: QuickLogSavedEvent?,
    snackbarHostState: SnackbarHostState,
    onSelectedSpaceChanged: (String?) -> Unit,
    onClearMessages: () -> Unit,
    onQuickLogHandled: () -> Unit,
) {
    LaunchedEffect(uiState.selectedSpaceId) {
        onSelectedSpaceChanged(uiState.selectedSpaceId)
    }

    val resolvedActionMsg = uiState.actionMessage ?: uiState.actionMessageRes?.let { resolvePlannerMessage(it) }
    val resolvedErrorMsg = uiState.errorMessage ?: uiState.errorMessageRes?.let { resolvePlannerMessage(it) }
    LaunchedEffect(resolvedActionMsg, resolvedErrorMsg) {
        val msg = resolvedActionMsg ?: resolvedErrorMsg ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(msg)
        } finally {
            onClearMessages()
        }
    }

    QuickLogSnackbarEffect(
        event = lastSavedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = onQuickLogHandled,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlannerModals(
    uiState: PlannerUiState,
    activeQuickLogPlan: PlanItemUi?,
    onDismissQuickLog: () -> Unit,
    onQuickLogSaved: (PlanItemUi, QuickLogSavedResult, () -> Unit) -> Unit,
    viewModel: PlannerViewModel,
    onPlantNow: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenSoilDialog: (spaceId: String) -> Unit,
    onPlanClick: (String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onSourceClick: (String) -> Unit,
) {
    PlannerRecommendationModals(
        uiState = uiState,
        viewModel = viewModel,
        onPlantNow = onPlantNow,
        onOpenSoilDialog = onOpenSoilDialog,
        onPlanClick = onPlanClick,
        onOpenDecisionHistory = onOpenDecisionHistory,
        onSourceClick = onSourceClick,
    )
    PlannerPlanActionModals(
        uiState = uiState,
        activeQuickLogPlan = activeQuickLogPlan,
        onDismissQuickLog = onDismissQuickLog,
        onQuickLogSaved = onQuickLogSaved,
        viewModel = viewModel,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlannerRecommendationModals(
    uiState: PlannerUiState,
    viewModel: PlannerViewModel,
    onPlantNow: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenSoilDialog: (spaceId: String) -> Unit,
    onPlanClick: (String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onSourceClick: (String) -> Unit,
) {
    uiState.selectedEvaluation?.let { evaluation ->
        PlannerDetailSheetModal(
            uiState = uiState,
            evaluation = evaluation,
            viewModel = viewModel,
            onPlantNow = onPlantNow,
            onOpenSoilDialog = onOpenSoilDialog,
            onOpenDecisionHistory = onOpenDecisionHistory,
        )
    }

    uiState.inspectedSnapshot?.let { snapshot ->
        RecommendationSnapshotDialog(
            snapshot = snapshot,
            zoneId = uiState.garden?.resolvedZoneId() ?: java.time.ZoneOffset.UTC,
            nowMillis = uiState.snapshotNowMillis.takeIf { it > 0L } ?: viewModel.nowMillis(),
            onDismiss = viewModel::dismissInspectedSnapshot,
            onOpenPlan = { planId ->
                viewModel.dismissInspectedSnapshot()
                onPlanClick(planId)
            },
            onOpenSource = { sourceId ->
                viewModel.dismissInspectedSnapshot()
                onSourceClick(sourceId)
            },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlannerDetailSheetModal(
    uiState: PlannerUiState,
    evaluation: PlantRecommendationEvaluation,
    viewModel: PlannerViewModel,
    onPlantNow: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenSoilDialog: (spaceId: String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
) {
    val context = LocalContext.current
    val effectiveSpaceId = uiState.inspectedSpaceId ?: uiState.selectedSpaceId
    val matchingFindings =
        uiState.gardenFindings.filter { f ->
            (f.subjectType == PersonalFindingSubjectType.PLANT && f.subjectId == evaluation.plant.id) ||
                (f.subjectType == PersonalFindingSubjectType.GROWING_SPACE && f.subjectId == effectiveSpaceId)
        }
    val matchingDecisions = uiState.pastDecisions.filter { it.plantId == evaluation.plant.id }
    val zoneId = uiState.garden?.resolvedZoneId() ?: java.time.ZoneOffset.UTC
    val report = uiState.evaluationReport
    val targetMonth =
        if (uiState.inspectedSpaceId != null) {
            uiState.inspectedTargetMonth
        } else {
            uiState.selectedTargetMonth
        }
    val spaceName = uiState.growingSpaces.firstOrNull { it.id == effectiveSpaceId }?.name.orEmpty()
    RecommendationDetailSheet(
        evaluation = evaluation,
        onDismiss = viewModel::dismissDetailSheet,
        onPlanCrop = { cultivar ->
            val note = formatPlanRecommendationNote(context, evaluation, cultivar?.name, spaceName, targetMonth, reason = null)
            viewModel.acceptAndCreatePlan(evaluation, cultivar, noteOverride = note)
        },
        onPlantNow = { cultivar ->
            viewModel.dismissDetailSheet()
            onPlantNow(evaluation.plant.id, effectiveSpaceId, null, cultivar?.id)
        },
        onRequestOverride = { cultivar -> viewModel.requestOverride(evaluation, cultivar) },
        onRecordSoilConditions = {
            val spaceId = effectiveSpaceId ?: return@RecommendationDetailSheet
            viewModel.dismissDetailSheet()
            onOpenSoilDialog(spaceId)
        },
        onDefer = { viewModel.deferRecommendation(evaluation) },
        onReject = { viewModel.rejectRecommendation(evaluation) },
        onSelectCultivar = { cultivar -> viewModel.selectCultivarForEvaluation(evaluation.plant.id, cultivar.id) },
        ruleVersion = uiState.inspectedRuleVersion ?: report?.ruleVersion ?: RECOMMENDATION_RULE_VERSION,
        knowledgeVersion = uiState.inspectedKnowledgeVersion ?: report?.knowledgeVersion ?: PLANT_KNOWLEDGE_VERSION,
        personalFindings = matchingFindings,
        pastDecisions = matchingDecisions,
        onInspectDecisionSnapshot = viewModel::inspectRecommendationSnapshot,
        onOpenDecisionHistory = {
            viewModel.dismissDetailSheet()
            onOpenDecisionHistory()
        },
        zoneId = zoneId,
        isEvaluatingCultivar = uiState.isEvaluatingCultivar,
        pendingCultivarId = uiState.pendingCultivarId,
        isSaving = uiState.isSavingAction,
    )
}

@Composable
private fun PlannerPlanActionModals(
    uiState: PlannerUiState,
    activeQuickLogPlan: PlanItemUi?,
    onDismissQuickLog: () -> Unit,
    onQuickLogSaved: (PlanItemUi, QuickLogSavedResult, () -> Unit) -> Unit,
    viewModel: PlannerViewModel,
) {
    PlannerCompareModal(
        showCompareSheet = uiState.showCompareSheet,
        compareCandidateIds = uiState.compareCandidateIds,
        evaluations = uiState.evaluationReport?.evaluations.orEmpty(),
        onDismiss = viewModel::dismissCompareSheet,
        onInspectCandidate = { eval ->
            viewModel.dismissCompareSheet()
            viewModel.openDetailSheet(eval)
        },
    )

    val context = LocalContext.current
    uiState.overrideTarget?.let { target ->
        OverrideConfirmationDialog(
            evaluation = target,
            isSaving = uiState.isSavingAction,
            onDismiss = viewModel::dismissOverrideDialog,
            onConfirm = { reason ->
                val spaceId = uiState.inspectedSpaceId ?: uiState.selectedSpaceId
                val spaceName = uiState.growingSpaces.firstOrNull { it.id == spaceId }?.name.orEmpty()
                val targetMonth =
                    if (uiState.inspectedSpaceId != null) uiState.inspectedTargetMonth else uiState.selectedTargetMonth
                val cultivar = uiState.overrideCultivar ?: target.matchedCultivar
                val note =
                    formatPlanRecommendationNote(
                        context = context,
                        evaluation = target,
                        cultivarName = cultivar?.name,
                        spaceName = spaceName,
                        targetMonth = targetMonth,
                        reason = reason.trim().ifBlank { null },
                    )
                viewModel.confirmOverrideAndCreatePlan(target, reason, noteOverride = note)
            },
        )
    }

    if (uiState.showCreatePlanDialog) {
        CreatePlanDialog(
            spaces = uiState.growingSpaces,
            plants = uiState.availablePlants,
            initialSpaceId = uiState.selectedSpaceId,
            onDismiss = { viewModel.setCreatePlanDialogOpen(false) },
            onConfirm = viewModel::createCustomPlan,
            defaultDate =
                uiState.gardenToday.takeIf { it != java.time.LocalDate.EPOCH } ?: java.time.LocalDate.now(java.time.ZoneOffset.UTC),
            isSaving = uiState.isSavingAction,
        )
    }

    activeQuickLogPlan?.let { planItem ->
        PlanQuickLogModal(
            planItem = planItem,
            onDismiss = onDismissQuickLog,
            onQuickLogSaved = onQuickLogSaved,
        )
    }
}

@Composable
private fun PlannerCompareModal(
    showCompareSheet: Boolean,
    compareCandidateIds: List<String>,
    evaluations: List<PlantRecommendationEvaluation>,
    onDismiss: () -> Unit,
    onInspectCandidate: (PlantRecommendationEvaluation) -> Unit,
) {
    if (!showCompareSheet) return
    val compared = compareCandidateIds.mapNotNull { id -> evaluations.firstOrNull { it.plant.id == id } }
    if (compared.size >= MIN_COMPARE_CANDIDATES) {
        CandidateComparisonSheet(
            candidates = compared,
            onDismiss = onDismiss,
            onInspectCandidate = onInspectCandidate,
        )
    }
}

@Composable
private fun PlanQuickLogModal(
    planItem: PlanItemUi,
    onDismiss: () -> Unit,
    onQuickLogSaved: (PlanItemUi, QuickLogSavedResult, () -> Unit) -> Unit,
) {
    val spaceId =
        planItem.targets
            .firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE && it.target.completedAt == null }
            ?.target
            ?.targetId
            ?: planItem.targets
                .firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE }
                ?.target
                ?.targetId
    val instanceId =
        planItem.targets
            .firstOrNull { it.target.targetType == PlanTargetType.PLANT_INSTANCE && it.target.completedAt == null }
            ?.target
            ?.targetId
    QuickLogDialog(
        mode = quickLogModeForPlan(planItem.plan.planType),
        onDismiss = onDismiss,
        initialSpaceId = spaceId,
        initialPlantInstanceId = instanceId,
        initialPlanId = planItem.plan.id,
        onSavedResult = { result, undo -> onQuickLogSaved(planItem, result, undo) },
    )
}

private fun quickLogModeForPlan(type: ActivityType): QuickLogMode =
    when (type) {
        ActivityType.WATERING -> QuickLogMode.Water
        ActivityType.HARVESTING -> QuickLogMode.Harvest
        else -> QuickLogMode.GeneralActivity(type)
    }

@Suppress("LongParameterList")
@Composable
internal fun PlannerContent(
    uiState: PlannerUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: PlannerViewModel,
    onOpenSoilDialog: (String) -> Unit,
    planCallbacks: PlanCardCallbacks,
    onCreateGarden: () -> Unit,
    onCreateGrowingSpace: () -> Unit,
    onOpenDecisionHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().testTag("planner_screen")) {
        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            uiState.loadFailed && uiState.garden == null ->
                EmptyState(
                    title = stringResource(R.string.planner_error_load),
                    description = stringResource(R.string.planner_error_load_description),
                    icon = Icons.Filled.ErrorOutline,
                    actionLabel = stringResource(R.string.error_retry),
                    onAction = viewModel::retryLoad,
                    modifier = Modifier.fillMaxSize().testTag("planner_load_error_state"),
                )
            uiState.garden == null ->
                EmptyState(
                    title = stringResource(R.string.empty_planner_title),
                    description = stringResource(R.string.planner_no_garden_description),
                    icon = Icons.Filled.EditCalendar,
                    actionLabel = stringResource(R.string.home_no_garden_action),
                    onAction = onCreateGarden,
                    modifier = Modifier.fillMaxSize(),
                )
            else ->
                Column(modifier = Modifier.fillMaxSize()) {
                    PlannerSectionHeader(
                        activeSection = uiState.activeSection,
                        plansCount = uiState.plans.size,
                        onSelectSection = viewModel::selectSection,
                        onOpenDecisionHistory = onOpenDecisionHistory,
                    )
                    PlannerActiveSectionBody(
                        uiState = uiState,
                        viewModel = viewModel,
                        onOpenSoilDialog = onOpenSoilDialog,
                        planCallbacks = planCallbacks,
                        onCreateGrowingSpace = onCreateGrowingSpace,
                    )
                }
        }
        QuickLogSnackbarHost(
            snackbarHostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = FAB_BOTTOM_CLEARANCE),
        )
    }
}

@Composable
private fun PlannerActiveSectionBody(
    uiState: PlannerUiState,
    viewModel: PlannerViewModel,
    onOpenSoilDialog: (String) -> Unit,
    planCallbacks: PlanCardCallbacks,
    onCreateGrowingSpace: () -> Unit,
) {
    val context = LocalContext.current
    when (uiState.activeSection) {
        PlannerSection.GROW_HERE ->
            GrowHereTab(
                uiState = uiState,
                onSelectSpace = viewModel::selectSpace,
                onSelectTargetMonth = viewModel::selectTargetMonth,
                onSelectFilter = viewModel::selectFilter,
                onOpenEvaluation = viewModel::openDetailSheet,
                onPlanCrop = { eval ->
                    val spaceName = uiState.growingSpaces.firstOrNull { it.id == uiState.selectedSpaceId }?.name.orEmpty()
                    val note =
                        formatPlanRecommendationNote(
                            context = context,
                            evaluation = eval,
                            cultivarName = eval.matchedCultivar?.name,
                            spaceName = spaceName,
                            targetMonth = uiState.selectedTargetMonth,
                            reason = null,
                        )
                    viewModel.acceptAndCreatePlan(eval, noteOverride = note)
                },
                onRequestOverride = viewModel::requestOverride,
                onRestAmendBed = { report ->
                    val note = formatRestOrAmendNote(context, report)
                    viewModel.createRestOrAmendPlan(report, noteOverride = note)
                },
                onOpenSoilDialog = onOpenSoilDialog,
                onToggleCompare = viewModel::toggleCompareCandidate,
                onOpenCompare = viewModel::openCompareSheet,
                onClearCompare = viewModel::clearCompareSelection,
                onCreateGrowingSpace = onCreateGrowingSpace,
            )
        PlannerSection.FORWARD_PLAN ->
            ForwardPlanTab(
                uiState = uiState,
                onSelectHorizon = viewModel::setForwardHorizon,
                onSelectGroupBy = viewModel::setForwardGroupBy,
                onToggleUnplannedOnly = viewModel::toggleForwardUnplannedOnly,
                onExploreSpaceMonth = viewModel::openGrowHereFor,
                onPlanCropInSpaceMonth = { spaceId, month, eval ->
                    val spaceName = uiState.growingSpaces.firstOrNull { it.id == spaceId }?.name.orEmpty()
                    val note =
                        formatPlanRecommendationNote(
                            context = context,
                            evaluation = eval,
                            cultivarName = eval.matchedCultivar?.name,
                            spaceName = spaceName,
                            targetMonth = month,
                            reason = null,
                        )
                    viewModel.planForwardCrop(spaceId, month, eval, noteOverride = note)
                },
                onInspectEvaluation = { spaceId, month, eval ->
                    val forecast = uiState.forwardSpaceForecasts.firstOrNull { it.space.id == spaceId }
                    viewModel.openDetailSheet(
                        evaluation = eval,
                        spaceId = spaceId,
                        targetMonth = month,
                        ruleVersion = forecast?.ruleVersion,
                        knowledgeVersion = forecast?.knowledgeVersion,
                    )
                },
                onCreateGrowingSpace = onCreateGrowingSpace,
            )
        PlannerSection.PLANS -> PlansTab(plans = uiState.plans, callbacks = planCallbacks)
    }
}

private fun formatPlanRecommendationNote(
    context: android.content.Context,
    evaluation: PlantRecommendationEvaluation,
    cultivarName: String?,
    spaceName: String,
    targetMonth: Int?,
    reason: String?,
): String {
    val cropLabel =
        if (!cultivarName.isNullOrBlank()) {
            context.getString(R.string.planner_note_crop_with_cultivar_format, evaluation.plant.canonicalName, cultivarName)
        } else {
            evaluation.plant.canonicalName
        }
    val monthLabel =
        targetMonth?.let { month ->
            monthShortLabelRes(month)?.let { context.getString(it) }
        }
    return when {
        monthLabel != null && reason != null ->
            context.getString(R.string.planner_note_grow_month_override_format, cropLabel, spaceName, monthLabel, reason)
        monthLabel != null ->
            context.getString(R.string.planner_note_grow_month_format, cropLabel, spaceName, monthLabel)
        reason != null ->
            context.getString(R.string.planner_note_grow_override_format, cropLabel, spaceName, reason)
        else ->
            context.getString(R.string.planner_note_grow_format, cropLabel, spaceName)
    }
}

private fun formatRestOrAmendNote(
    context: android.content.Context,
    report: SpaceEvaluationReport,
): String {
    val suggestions =
        report.evaluations
            .flatMap { it.conditionsRequired }
            .map { it.title }
            .distinct()
            .take(MAX_AMENDMENT_NOTE_HINTS)
    val blockers = report.topBlockingReasons.take(MAX_AMENDMENT_NOTE_HINTS)
    return buildList {
        add(context.getString(R.string.planner_note_rest_amend_header_format, report.space.name))
        if (blockers.isNotEmpty()) {
            add(context.getString(R.string.planner_note_rest_amend_blockers_format, blockers.joinToString("; ")))
        }
        if (suggestions.isNotEmpty()) {
            add(context.getString(R.string.planner_note_rest_amend_actions_format, suggestions.joinToString(", ")))
        } else {
            add(context.getString(R.string.planner_note_rest_amend_default_action))
        }
    }.joinToString(". ")
}

private const val PLANNER_SECTION_COUNT = 3

@Composable
private fun PlannerSectionHeader(
    activeSection: PlannerSection,
    plansCount: Int,
    onSelectSection: (PlannerSection) -> Unit,
    onOpenDecisionHistory: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_planner),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = Spacing.s),
            )
            TextButton(
                onClick = onOpenDecisionHistory,
                modifier = Modifier.testTag("planner_decision_history_button"),
            ) {
                Icon(Icons.Filled.Insights, contentDescription = null, modifier = Modifier.size(SECTION_ICON_SIZE))
                Text(
                    text = stringResource(R.string.planner_history_action),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = activeSection == PlannerSection.GROW_HERE,
                onClick = { onSelectSection(PlannerSection.GROW_HERE) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = PLANNER_SECTION_COUNT),
                modifier = Modifier.testTag("planner_tab_grow_here"),
            ) {
                Text(stringResource(R.string.planner_tab_grow_here), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SegmentedButton(
                selected = activeSection == PlannerSection.FORWARD_PLAN,
                onClick = { onSelectSection(PlannerSection.FORWARD_PLAN) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = PLANNER_SECTION_COUNT),
                modifier = Modifier.testTag("planner_tab_forward"),
            ) {
                Text(stringResource(R.string.planner_tab_forward), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SegmentedButton(
                selected = activeSection == PlannerSection.PLANS,
                onClick = { onSelectSection(PlannerSection.PLANS) },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = PLANNER_SECTION_COUNT),
                modifier = Modifier.testTag("planner_tab_plans"),
            ) {
                Text(stringResource(R.string.planner_tab_plans_format, plansCount), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun GrowHereTab(
    uiState: PlannerUiState,
    onSelectSpace: (String) -> Unit,
    onSelectTargetMonth: (Int?) -> Unit,
    onSelectFilter: (SuitabilityFilter) -> Unit,
    onOpenEvaluation: (PlantRecommendationEvaluation) -> Unit,
    onPlanCrop: (PlantRecommendationEvaluation) -> Unit,
    onRequestOverride: (PlantRecommendationEvaluation) -> Unit,
    onRestAmendBed: (SpaceEvaluationReport) -> Unit,
    onOpenSoilDialog: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onOpenCompare: () -> Unit,
    onClearCompare: () -> Unit,
    onCreateGrowingSpace: () -> Unit,
) {
    if (uiState.growingSpaces.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.growing_spaces_list_empty_title),
            description = stringResource(R.string.planner_no_spaces_description),
            icon = Icons.Filled.Yard,
            actionLabel = stringResource(R.string.growing_spaces_list_empty_action),
            onAction = onCreateGrowingSpace,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val filtered = filterEvaluations(uiState.evaluationReport, uiState.suitabilityFilter)
    val excludedByPref =
        if (uiState.suitabilityFilter == SuitabilityFilter.SHOW_ALL) {
            emptyList()
        } else {
            uiState.evaluationReport?.evaluations.orEmpty().filter {
                it.preferenceEffect == PreferenceEffectType.SUPPRESSED_AVOID
            }
        }
    var showExcluded by rememberSaveable { mutableStateOf(false) }

    GrowHereRecommendationsList(
        uiState = uiState,
        filtered = filtered,
        excludedByPref = excludedByPref,
        showExcluded = showExcluded,
        onToggleExcluded = { showExcluded = !showExcluded },
        onSelectSpace = onSelectSpace,
        onSelectTargetMonth = onSelectTargetMonth,
        onSelectFilter = onSelectFilter,
        onOpenEvaluation = onOpenEvaluation,
        onPlanCrop = onPlanCrop,
        onRequestOverride = onRequestOverride,
        onRestAmendBed = onRestAmendBed,
        onOpenSoilDialog = onOpenSoilDialog,
        onToggleCompare = onToggleCompare,
        onOpenCompare = onOpenCompare,
        onClearCompare = onClearCompare,
    )
}

@Suppress("LongParameterList")
@Composable
private fun GrowHereRecommendationsList(
    uiState: PlannerUiState,
    filtered: List<PlantRecommendationEvaluation>,
    excludedByPref: List<PlantRecommendationEvaluation>,
    showExcluded: Boolean,
    onToggleExcluded: () -> Unit,
    onSelectSpace: (String) -> Unit,
    onSelectTargetMonth: (Int?) -> Unit,
    onSelectFilter: (SuitabilityFilter) -> Unit,
    onOpenEvaluation: (PlantRecommendationEvaluation) -> Unit,
    onPlanCrop: (PlantRecommendationEvaluation) -> Unit,
    onRequestOverride: (PlantRecommendationEvaluation) -> Unit,
    onRestAmendBed: (SpaceEvaluationReport) -> Unit,
    onOpenSoilDialog: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onOpenCompare: () -> Unit,
    onClearCompare: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = FAB_BOTTOM_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        growHereHeaderItems(
            uiState = uiState,
            onSelectSpace = onSelectSpace,
            onSelectTargetMonth = onSelectTargetMonth,
            onSelectFilter = onSelectFilter,
            onRestAmendBed = onRestAmendBed,
            onOpenSoilDialog = onOpenSoilDialog,
            onOpenCompare = onOpenCompare,
            onClearCompare = onClearCompare,
        )
        growHereResultsItems(
            uiState = uiState,
            filtered = filtered,
            excludedByPref = excludedByPref,
            showExcluded = showExcluded,
            onToggleExcluded = onToggleExcluded,
            onOpenEvaluation = onOpenEvaluation,
            onPlanCrop = onPlanCrop,
            onRequestOverride = onRequestOverride,
            onToggleCompare = onToggleCompare,
        )
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.growHereHeaderItems(
    uiState: PlannerUiState,
    onSelectSpace: (String) -> Unit,
    onSelectTargetMonth: (Int?) -> Unit,
    onSelectFilter: (SuitabilityFilter) -> Unit,
    onRestAmendBed: (SpaceEvaluationReport) -> Unit,
    onOpenSoilDialog: (String) -> Unit,
    onOpenCompare: () -> Unit,
    onClearCompare: () -> Unit,
) {
    item { SpaceSelectorRow(uiState.growingSpaces, uiState.selectedSpaceId, onSelectSpace) }
    item { TargetMonthSelectorRow(uiState.currentMonth, uiState.selectedTargetMonth, onSelectTargetMonth) }
    item { FilterChipsRow(uiState.suitabilityFilter, onSelectFilter) }
    if (uiState.compareCandidateIds.isNotEmpty()) {
        item {
            CompareBannerCard(
                selectedCount = uiState.compareCandidateIds.size,
                onOpenCompare = onOpenCompare,
                onClearCompare = onClearCompare,
            )
        }
    }
    if (!uiState.isEvaluating) {
        uiState.evaluationReport?.let { report ->
            item { SiteConditionStrip(report = report, unitSystem = uiState.unitSystem) }
            if (report.nothingSuitableRightNow && uiState.suitabilityFilter == SuitabilityFilter.READY_NOW) {
                item {
                    NothingSuitableCard(
                        report = report,
                        onShowAll = { onSelectFilter(SuitabilityFilter.SHOW_ALL) },
                        onRestAmendBed = { onRestAmendBed(report) },
                        onRecordSoil = { onOpenSoilDialog(report.space.id) },
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.growHereResultsItems(
    uiState: PlannerUiState,
    filtered: List<PlantRecommendationEvaluation>,
    excludedByPref: List<PlantRecommendationEvaluation>,
    showExcluded: Boolean,
    onToggleExcluded: () -> Unit,
    onOpenEvaluation: (PlantRecommendationEvaluation) -> Unit,
    onPlanCrop: (PlantRecommendationEvaluation) -> Unit,
    onRequestOverride: (PlantRecommendationEvaluation) -> Unit,
    onToggleCompare: (String) -> Unit,
) {
    if (uiState.isEvaluating) {
        item { Box(Modifier.fillMaxWidth().padding(Spacing.l), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        return
    }
    items(filtered, key = { it.plant.id }) { eval ->
        val isCompared = eval.plant.id in uiState.compareCandidateIds
        val canAddCompare = uiState.compareCandidateIds.size < MAX_COMPARE_CANDIDATES
        RecommendationCard(
            evaluation = eval,
            unitSystem = uiState.unitSystem,
            onClick = { onOpenEvaluation(eval) },
            onPlanCrop = { onPlanCrop(eval) },
            onRequestOverride = { onRequestOverride(eval) },
            isCompared = isCompared,
            canAddCompare = canAddCompare,
            onToggleCompare = { onToggleCompare(eval.plant.id) },
        )
    }
    if (excludedByPref.isNotEmpty()) {
        item {
            ExcludedByPreferenceSection(
                excluded = excludedByPref,
                unitSystem = uiState.unitSystem,
                expanded = showExcluded,
                onToggle = onToggleExcluded,
                onOpenEvaluation = onOpenEvaluation,
                onRequestOverride = onRequestOverride,
            )
        }
    }
}

@Composable
private fun SpaceSelectorRow(
    spaces: List<GrowingSpace>,
    selectedSpaceId: String?,
    onSelectSpace: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        spaces.forEach { space ->
            FilterChip(
                selected = space.id == selectedSpaceId,
                onClick = { onSelectSpace(space.id) },
                label = { Text(space.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("planner_space_chip_${space.id}"),
            )
        }
    }
}

@Composable
private fun TargetMonthSelectorRow(
    currentMonth: Int,
    selectedTargetMonth: Int?,
    onSelectTargetMonth: (Int?) -> Unit,
) {
    val upcomingMonths =
        (1..MONTHS_AHEAD_COUNT).map { offset ->
            ((currentMonth - 1 + offset) % MONTHS_IN_YEAR) + 1
        }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedTargetMonth == null,
            onClick = { onSelectTargetMonth(null) },
            label = { Text(stringResource(R.string.planner_target_timing_now, localizedMonthLabel(currentMonth))) },
            modifier = Modifier.testTag("planner_month_chip_now"),
        )
        upcomingMonths.forEach { month ->
            FilterChip(
                selected = selectedTargetMonth == month,
                onClick = { onSelectTargetMonth(month) },
                label = { Text(stringResource(R.string.planner_target_timing_month_format, localizedMonthLabel(month))) },
                modifier = Modifier.testTag("planner_month_chip_$month"),
            )
        }
    }
}

@Composable
private fun FilterChipsRow(
    selectedFilter: SuitabilityFilter,
    onSelectFilter: (SuitabilityFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedFilter == SuitabilityFilter.READY_NOW,
            onClick = { onSelectFilter(SuitabilityFilter.READY_NOW) },
            label = { Text(stringResource(R.string.planner_filter_ready_now)) },
            modifier = Modifier.testTag("planner_filter_ready"),
        )
        FilterChip(
            selected = selectedFilter == SuitabilityFilter.ALL_SUITABLE,
            onClick = { onSelectFilter(SuitabilityFilter.ALL_SUITABLE) },
            label = { Text(stringResource(R.string.planner_filter_all_suitable)) },
            modifier = Modifier.testTag("planner_filter_viable"),
        )
        FilterChip(
            selected = selectedFilter == SuitabilityFilter.SHOW_ALL,
            onClick = { onSelectFilter(SuitabilityFilter.SHOW_ALL) },
            label = { Text(stringResource(R.string.planner_filter_show_all)) },
            modifier = Modifier.testTag("planner_filter_all"),
        )
    }
}

@Composable
private fun SiteConditionStrip(
    report: SpaceEvaluationReport,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
) {
    val cond = report.spaceCondition
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            val seasonLabel = stringResource(seasonLabelRes(cond.currentSeason))
            val monthLabel = localizedMonthLabel(cond.evaluatedMonth)
            Text(
                text = stringResource(R.string.planner_site_summary_month_format, monthLabel, seasonLabel),
                style = MaterialTheme.typography.titleSmall,
            )
            val details =
                listOfNotNull(
                    cond.lightCondition.summary,
                    cond.drainage.summary,
                    cond.soilTexture.summary,
                    cond.soilFertility.summary,
                    cond.ph.summary,
                )
            Text(
                text = if (details.isEmpty()) stringResource(R.string.planner_no_site_data) else details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            report.bedCapacitySummary?.let { cap ->
                if (cap.dimensions.areaSquareMetres != null && cap.dimensions.areaSquareMetres > 0.0) {
                    val pctInt = kotlin.math.round(cap.utilizationPercent ?: 0.0).toInt()
                    val freeLabel =
                        if (cap.status == OccupancyStatus.OVERCROWDED) {
                            stringResource(R.string.bed_capacity_over_format, UnitConverter.formatArea(cap.overageSqM, unitSystem))
                        } else {
                            stringResource(R.string.bed_capacity_free_format, UnitConverter.formatArea(cap.remainingSqM ?: 0.0, unitSystem))
                        }
                    CapacityProgressBar(
                        activeFraction = ((cap.activeUtilizationPercent ?: 0.0) / 100.0).toFloat(),
                        plannedFraction = ((cap.plannedUtilizationPercent ?: 0.0) / 100.0).toFloat(),
                        isOvercrowded = cap.status == OccupancyStatus.OVERCROWDED,
                        modifier = Modifier.testTag("planner_site_capacity_bar"),
                    )
                    Text(
                        text = stringResource(R.string.planner_bed_capacity_strip_format, pctInt, freeLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (cap.status == OccupancyStatus.OVERCROWDED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NothingSuitableCard(
    report: SpaceEvaluationReport,
    onShowAll: () -> Unit,
    onRestAmendBed: () -> Unit,
    onRecordSoil: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().testTag("planner_nothing_suitable_card"),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.planner_nothing_suitable_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.planner_nothing_suitable_desc),
                style = MaterialTheme.typography.bodySmall,
            )
            report.topBlockingReasons.forEach { reason ->
                Text(text = "• $reason", style = MaterialTheme.typography.bodySmall)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedButton(onClick = onRestAmendBed, modifier = Modifier.testTag("planner_rest_amend_button")) {
                    Text(stringResource(R.string.planner_rest_amend_action))
                }
                TextButton(onClick = onRecordSoil) {
                    Text(stringResource(R.string.planner_record_soil_action))
                }
                TextButton(onClick = onShowAll) {
                    Text(stringResource(R.string.planner_show_all_anyway))
                }
            }
        }
    }
}

@Composable
private fun ExcludedByPreferenceSection(
    excluded: List<PlantRecommendationEvaluation>,
    unitSystem: UnitSystem,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenEvaluation: (PlantRecommendationEvaluation) -> Unit,
    onRequestOverride: (PlantRecommendationEvaluation) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        TextButton(
            onClick = onToggle,
            modifier = Modifier.testTag("planner_excluded_by_pref_toggle"),
        ) {
            Text(stringResource(R.string.planner_excluded_by_pref_format, excluded.size))
        }
        if (expanded) {
            Text(
                text = stringResource(R.string.planner_excluded_by_pref_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            excluded.forEach { eval ->
                RecommendationCard(
                    evaluation = eval,
                    unitSystem = unitSystem,
                    onClick = { onOpenEvaluation(eval) },
                    onPlanCrop = { onRequestOverride(eval) },
                    onRequestOverride = { onRequestOverride(eval) },
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RecommendationCard(
    evaluation: PlantRecommendationEvaluation,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    onClick: () -> Unit,
    onPlanCrop: () -> Unit,
    onRequestOverride: () -> Unit,
    isCompared: Boolean = false,
    canAddCompare: Boolean = false,
    onToggleCompare: (() -> Unit)? = null,
) {
    val needsOverride =
        evaluation.status in setOf(RecommendationStatus.NOT_RECOMMENDED, RecommendationStatus.UNSUITABLE) ||
            evaluation.preferenceEffect == PreferenceEffectType.SUPPRESSED_AVOID

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("planner_eval_card_${evaluation.plant.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            RecommendationCardHeader(evaluation = evaluation)
            RecommendationCardStatusRow(evaluation = evaluation)
            evaluation.cropFitEstimate?.let { fit ->
                RecommendationCropFitText(fit = fit, unitSystem = unitSystem)
            }
            Text(evaluation.summaryLine, style = MaterialTheme.typography.bodyMedium)
            RecommendationActionsRow(
                plantId = evaluation.plant.id,
                needsOverride = needsOverride,
                isCompared = isCompared,
                canAddCompare = canAddCompare,
                onToggleCompare = onToggleCompare,
                onClick = onClick,
                onPlanCrop = onPlanCrop,
                onRequestOverride = onRequestOverride,
            )
        }
    }
}

@Composable
private fun RecommendationCropFitText(
    fit: CropFitEstimate,
    unitSystem: UnitSystem,
) {
    val spacingStr = UnitConverter.formatSpacingCm(fit.spec.spacingCm, unitSystem)
    val fitDetail =
        when {
            fit.maxInEmptyBed == null ->
                stringResource(R.string.planner_spacing_only_format, spacingStr)
            fit.additionalFitRemaining != null && fit.additionalFitRemaining != fit.maxInEmptyBed ->
                stringResource(
                    R.string.planner_spacing_and_remaining_fit_format,
                    spacingStr,
                    fit.additionalFitRemaining,
                    fit.maxInEmptyBed,
                )
            else ->
                stringResource(
                    R.string.planner_spacing_and_max_fit_format,
                    spacingStr,
                    fit.maxInEmptyBed,
                )
        }
    Text(
        text = fitDetail,
        style = MaterialTheme.typography.labelMedium,
        color =
            if (fit.additionalFitRemaining == 0) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
    )
}

@Composable
private fun RecommendationCardHeader(evaluation: PlantRecommendationEvaluation) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(
                text = evaluation.plant.canonicalName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            evaluation.plant.scientificName?.let { sci ->
                Text(
                    text = sci,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            evaluation.matchedCultivar?.let { cultivar ->
                Text(
                    text = stringResource(R.string.planner_matched_cultivar_format, cultivar.name),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (evaluation.preferenceEffect == PreferenceEffectType.BOOSTED_FAVOURITE) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(R.string.planner_favourite_cd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun RecommendationCardStatusRow(evaluation: PlantRecommendationEvaluation) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SuitabilityStatusBadge(evaluation.status)
            DecisionStatusBadge(evaluation.latestDecisionType, evaluation.latestDecisionExpired)
        }
        Text(
            text = stringResource(R.string.planner_confidence_format, stringResource(confidenceLabelRes(evaluation.confidence))),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun RecommendationActionsRow(
    plantId: String,
    needsOverride: Boolean,
    isCompared: Boolean,
    canAddCompare: Boolean,
    onToggleCompare: (() -> Unit)?,
    onClick: () -> Unit,
    onPlanCrop: () -> Unit,
    onRequestOverride: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onToggleCompare != null) {
            FilterChip(
                selected = isCompared,
                onClick = onToggleCompare,
                enabled = isCompared || canAddCompare,
                label = { Text(stringResource(if (isCompared) R.string.planner_compare_selected else R.string.planner_compare_add)) },
                modifier = Modifier.testTag("planner_compare_toggle_$plantId"),
            )
        } else {
            Spacer(Modifier)
        }
        Row {
            TextButton(onClick = onClick) {
                Text(stringResource(R.string.planner_why_action))
            }
            if (needsOverride) {
                TextButton(onClick = onRequestOverride) {
                    Text(stringResource(R.string.planner_override_action))
                }
            } else {
                TextButton(onClick = onPlanCrop) {
                    Text(stringResource(R.string.planner_plan_crop_action))
                }
            }
        }
    }
}

private fun filterEvaluations(
    report: SpaceEvaluationReport?,
    filter: SuitabilityFilter,
): List<PlantRecommendationEvaluation> {
    val all = report?.evaluations ?: return emptyList()
    return when (filter) {
        SuitabilityFilter.READY_NOW ->
            all.filter {
                it.preferenceEffect != PreferenceEffectType.SUPPRESSED_AVOID &&
                    it.status in setOf(RecommendationStatus.RECOMMENDED, RecommendationStatus.CONDITIONAL)
            }
        SuitabilityFilter.ALL_SUITABLE ->
            all.filter {
                it.preferenceEffect != PreferenceEffectType.SUPPRESSED_AVOID &&
                    it.status !in setOf(RecommendationStatus.UNSUITABLE, RecommendationStatus.NOT_RECOMMENDED)
            }
        SuitabilityFilter.SHOW_ALL -> all
    }
}
