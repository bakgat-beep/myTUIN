package com.mytuin.gardenplanner.ui.components.labels

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.recommendations.LocalizedFindingText
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingSupport
import com.mytuin.gardenplanner.domain.recommendations.SoilPhClassification

@Composable
fun resolveFindingStatement(finding: PersonalFinding): String =
    finding.localizedStatement?.let { resolveLocalizedFindingText(it) } ?: finding.statement

@Composable
fun resolveFindingDetail(finding: PersonalFinding): String? =
    finding.localizedDetail?.let { resolveLocalizedFindingText(it) } ?: finding.detailSummary

@Composable
fun resolveFindingSupportLabel(support: PersonalFindingSupport): String =
    support.localizedLabel?.let { resolveLocalizedFindingText(it) } ?: support.label

@Composable
fun resolveLocalizedFindingText(text: LocalizedFindingText): String =
    resolveCropFindingText(text)
        ?: resolveSpaceOrDecisionText(text)
        ?: resolveSupportFindingText(text)

@Composable
private fun resolveCropFindingText(text: LocalizedFindingText): String? =
    when (text) {
        is LocalizedFindingText.Literal -> text.text
        is LocalizedFindingText.CropSuccess -> {
            val spaceText =
                text.spaces
                    .takeIf { it.isNotEmpty() }
                    ?.let { stringResource(R.string.finding_in_spaces_suffix, it.joinToString(", ")) }
                    .orEmpty()
            stringResource(R.string.finding_stmt_crop_success, text.plantName, text.harvestCount, spaceText)
        }
        is LocalizedFindingText.CropMixed ->
            stringResource(
                R.string.finding_stmt_crop_mixed,
                text.plantName,
                text.harvestCount,
                text.lossCount,
                text.failedCount,
            )
        is LocalizedFindingText.CropStruggle -> {
            val causeSuffix =
                text.topCause
                    ?.let { stringResource(R.string.finding_main_loss_cause_suffix, it) }
                    .orEmpty()
            stringResource(
                R.string.finding_stmt_crop_struggle,
                text.plantName,
                text.lossCount,
                text.failedCount,
                causeSuffix,
            )
        }
        is LocalizedFindingText.ObservedIn ->
            stringResource(R.string.finding_detail_observed_in, text.spaces.joinToString(", "))
        is LocalizedFindingText.HarvestTotal ->
            stringResource(R.string.finding_detail_logged_yield, text.formattedTotals)
        else -> null
    }

@Composable
private fun resolveSpaceOrDecisionText(text: LocalizedFindingText): String? =
    when (text) {
        is LocalizedFindingText.SoilPhTrend -> resolveSoilPhTrend(text)
        is LocalizedFindingText.MostRecent ->
            stringResource(R.string.finding_detail_most_recent_ph, text.value, text.date)
        is LocalizedFindingText.SpaceRecurringProblem ->
            stringResource(
                R.string.finding_stmt_space_recurring_problem,
                text.spaceName,
                text.count,
                text.category,
            )
        is LocalizedFindingText.SpaceSevereProblem ->
            stringResource(R.string.finding_stmt_space_severe_problem, text.spaceName, text.count)
        is LocalizedFindingText.DecisionOverride -> {
            val reasonPart =
                text.reason
                    ?.let { stringResource(R.string.finding_reason_suffix, it) }
                    .orEmpty()
            stringResource(R.string.finding_stmt_decision_override, text.count, text.plantName, reasonPart)
        }
        is LocalizedFindingText.DecisionDeclined ->
            stringResource(R.string.finding_stmt_decision_declined, text.plantName, text.count)
        is LocalizedFindingText.SpacesList ->
            stringResource(R.string.finding_detail_spaces_list, text.spaces.joinToString(", "))
        else -> null
    }

@Composable
private fun resolveSoilPhTrend(text: LocalizedFindingText.SoilPhTrend): String {
    val classLabel =
        stringResource(
            when (text.classification) {
                SoilPhClassification.ACIDIC -> R.string.finding_soil_ph_acidic
                SoilPhClassification.NEUTRAL -> R.string.finding_soil_ph_neutral
                SoilPhClassification.ALKALINE -> R.string.finding_soil_ph_alkaline
            },
        )
    return stringResource(
        R.string.finding_stmt_soil_ph_trend,
        text.spaceName,
        classLabel,
        text.averagePh,
        text.readingCount,
    )
}

@Composable
private fun resolveSupportFindingText(text: LocalizedFindingText): String =
    when (text) {
        is LocalizedFindingText.SupportHarvest ->
            stringResource(R.string.finding_support_harvest, text.quantity, text.date)
        is LocalizedFindingText.SupportLoss ->
            stringResource(
                R.string.finding_support_loss,
                text.quantity,
                text.cause ?: stringResource(R.string.finding_value_unknown),
            )
        is LocalizedFindingText.SupportFailedPlanting ->
            stringResource(R.string.finding_support_failed_planting, text.label)
        is LocalizedFindingText.SupportPhReading ->
            stringResource(R.string.finding_support_ph_reading, text.value, text.date)
        is LocalizedFindingText.SupportExperiment ->
            stringResource(R.string.finding_support_experiment, text.name)
        is LocalizedFindingText.SupportLinkedRecord ->
            stringResource(R.string.finding_support_linked_record, text.typeId)
        is LocalizedFindingText.SupportDecision ->
            stringResource(R.string.finding_support_decision, text.decisionTypeId, text.statusId)
        else -> ""
    }
