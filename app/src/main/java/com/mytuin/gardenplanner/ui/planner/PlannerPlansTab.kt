package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planRecurrenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

private enum class PendingPlanCardAction {
    ARCHIVE,
    CANCEL,
    SKIP,
}

@Composable
internal fun PlansTab(
    plans: List<PlanItemUi>,
    callbacks: PlanCardCallbacks,
) {
    var pendingPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingActionName by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingAction = pendingActionName?.let { name -> PendingPlanCardAction.entries.firstOrNull { it.name == name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = FAB_BOTTOM_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.planner_plans_header),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = Spacing.s),
                )
                Button(onClick = callbacks.onOpenCreatePlan, modifier = Modifier.testTag("planner_new_plan_button")) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(R.string.planner_new_plan_button),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (plans.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = PaperCardDefaults.sheetColors(),
                    border = PaperCardDefaults.hairlineBorder(),
                    elevation = PaperCardDefaults.cardElevation(),
                ) {
                    Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(R.string.empty_planner_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(R.string.empty_planner_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(plans, key = { it.plan.id }) { planItem ->
                PlanCard(
                    item = planItem,
                    callbacks = callbacks,
                    onRequestConfirmAction = { action ->
                        pendingPlanId = planItem.plan.id
                        pendingActionName = action.name
                    },
                )
            }
        }
    }

    val confirmPlanId = pendingPlanId
    if (confirmPlanId != null && pendingAction != null) {
        PlanCardConfirmActionDialog(
            action = pendingAction,
            onDismiss = {
                pendingPlanId = null
                pendingActionName = null
            },
            onConfirm = {
                when (pendingAction) {
                    PendingPlanCardAction.ARCHIVE -> callbacks.onArchivePlan(confirmPlanId)
                    PendingPlanCardAction.CANCEL -> callbacks.onUpdatePlanStatus(confirmPlanId, PlanningStatus.CANCELLED)
                    PendingPlanCardAction.SKIP -> callbacks.onUpdatePlanStatus(confirmPlanId, PlanningStatus.SKIPPED)
                }
                pendingPlanId = null
                pendingActionName = null
            },
        )
    }
}

@Composable
private fun PlanCardConfirmActionDialog(
    action: PendingPlanCardAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val (titleRes, messageRes, confirmRes) =
        when (action) {
            PendingPlanCardAction.ARCHIVE ->
                Triple(
                    R.string.planner_plan_archive_confirm_title,
                    R.string.planner_plan_archive_confirm_message,
                    R.string.growing_space_detail_archive_action,
                )
            PendingPlanCardAction.CANCEL ->
                Triple(
                    R.string.planner_plan_cancel_confirm_title,
                    R.string.planner_plan_cancel_confirm_message,
                    R.string.planner_cancel_action,
                )
            PendingPlanCardAction.SKIP ->
                Triple(
                    R.string.planner_plan_skip_confirm_title,
                    R.string.planner_plan_skip_confirm_message,
                    R.string.planner_skip_action,
                )
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("plan_confirm_action_dialog"),
        title = { Text(stringResource(titleRes)) },
        text = { Text(stringResource(messageRes)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("plan_confirm_action_button"),
            ) {
                Text(stringResource(confirmRes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("plan_confirm_cancel_button"),
            ) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun PlanCard(
    item: PlanItemUi,
    callbacks: PlanCardCallbacks,
    onRequestConfirmAction: (PendingPlanCardAction) -> Unit,
) {
    val plan = item.plan
    val targetIdOf = { type: PlanTargetType ->
        item.targets
            .firstOrNull { it.target.targetType == type }
            ?.target
            ?.targetId
    }
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { callbacks.onPlanClick(plan.id) }
                .testTag("plan_card_${plan.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            PlanCardHeader(plan.planType, plan.status, item.isOverdue, plan.recurrence)
            plan.plannedStart?.date?.let { start ->
                val formattedDate = DateFormatters.rememberMediumDate(start)
                Text(
                    text = stringResource(R.string.planner_planned_for_format, formattedDate),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            plan.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (item.targets.isNotEmpty()) {
                PlanTargetsSection(
                    planId = plan.id,
                    targets = item.targets,
                    onCompleteTarget = { callbacks.onCompleteTarget(item, it) },
                    onRemoveTarget = { callbacks.onRemoveTarget(item, it) },
                )
            }
            PlanCardActionsRow(
                planId = plan.id,
                status = plan.status,
                planType = plan.planType,
                plantTargetId = targetIdOf(PlanTargetType.PLANT),
                cultivarTargetId = targetIdOf(PlanTargetType.CULTIVAR),
                spaceTargetId = targetIdOf(PlanTargetType.GROWING_SPACE),
                onPlantFromPlan = callbacks.onPlantFromPlan,
                onLogActivity = { callbacks.onLogPlanActivity(item) },
                onMarkDone = { callbacks.onUpdatePlanStatus(plan.id, PlanningStatus.COMPLETED) },
                onRequestConfirmAction = onRequestConfirmAction,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanCardHeader(
    planType: ActivityType,
    status: PlanningStatus,
    isOverdue: Boolean,
    recurrence: PlanRecurrence?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(activityTypeLabelRes(planType)),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = Spacing.s),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (isOverdue) {
                StatusPill(
                    text = stringResource(R.string.planner_overdue_badge),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                    modifier = Modifier.testTag("plan_overdue_badge"),
                )
            }
            recurrence?.let { cadence ->
                StatusPill(
                    text = stringResource(planRecurrenceLabelRes(cadence)),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("plan_recurrence_badge"),
                )
            }
            StatusPill(
                text = stringResource(planningStatusLabelRes(status)),
            )
        }
    }
}

@Composable
private fun PlanTargetsSection(
    planId: String,
    targets: List<PlanTargetUi>,
    onCompleteTarget: (PlanTarget) -> Unit,
    onRemoveTarget: (PlanTarget) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        targets.forEach { targetUi ->
            val targetKey = "${planId}_${targetUi.target.targetType.id}_${targetUi.target.targetId}"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Checkbox(
                        checked = targetUi.target.completedAt != null,
                        onCheckedChange = { onCompleteTarget(targetUi.target) },
                        modifier = Modifier.testTag("plan_target_checkbox_$targetKey"),
                    )
                    Text(
                        text =
                            if (targetUi.isFallbackLabel) {
                                stringResource(planTargetFallbackLabelRes(targetUi.target.targetType))
                            } else {
                                targetUi.label
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (targetUi.target.completedAt == null && targets.size > 1) {
                    IconButton(
                        onClick = { onRemoveTarget(targetUi.target) },
                        modifier = Modifier.testTag("plan_target_remove_$targetKey"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.planner_remove_target_cd),
                        )
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanCardActionsRow(
    planId: String,
    status: PlanningStatus,
    planType: ActivityType,
    plantTargetId: String?,
    cultivarTargetId: String?,
    spaceTargetId: String?,
    onPlantFromPlan: (String, String?, String?, String?) -> Unit,
    onLogActivity: () -> Unit,
    onMarkDone: () -> Unit,
    onRequestConfirmAction: (PendingPlanCardAction) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val isOpen = status in OPEN_PLAN_CARD_STATUSES
        if (isOpen) {
            if (planType == ActivityType.PLANTING && plantTargetId != null) {
                OutlinedButton(
                    onClick = { onPlantFromPlan(plantTargetId, spaceTargetId, planId, cultivarTargetId) },
                    modifier = Modifier.testTag("plan_plant_now_$planId"),
                ) {
                    Text(stringResource(R.string.planner_plant_from_plan_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                OutlinedButton(
                    onClick = onLogActivity,
                    modifier = Modifier.testTag("plan_log_activity_$planId"),
                ) {
                    Text(stringResource(R.string.planner_log_activity_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = onMarkDone,
                modifier = Modifier.testTag("plan_mark_done_$planId"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.planner_mark_done), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(
                onClick = { onRequestConfirmAction(PendingPlanCardAction.SKIP) },
                modifier = Modifier.testTag("plan_skip_$planId"),
            ) {
                Text(stringResource(R.string.planner_skip_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(
                onClick = { onRequestConfirmAction(PendingPlanCardAction.CANCEL) },
                modifier = Modifier.testTag("plan_cancel_$planId"),
            ) {
                Text(stringResource(R.string.planner_cancel_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        TextButton(
            onClick = { onRequestConfirmAction(PendingPlanCardAction.ARCHIVE) },
            modifier = Modifier.testTag("plan_archive_$planId"),
        ) {
            Text(stringResource(R.string.growing_space_detail_archive_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
