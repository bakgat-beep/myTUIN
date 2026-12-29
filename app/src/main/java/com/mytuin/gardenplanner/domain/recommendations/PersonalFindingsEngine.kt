package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import java.time.ZoneId
import java.util.Locale

data class PersonalFindingsInput(
    val gardenId: String,
    val gardenName: String,
    val zoneId: ZoneId,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val spaces: List<GrowingSpace> = emptyList(),
    val plants: List<Plant> = emptyList(),
    val plantInstances: List<PlantInstance> = emptyList(),
    val harvests: List<Harvest> = emptyList(),
    val harvestLosses: List<HarvestLoss> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val problems: List<Problem> = emptyList(),
    val experiments: List<Experiment> = emptyList(),
    val experimentLinks: Map<String, List<ExperimentLink>> = emptyMap(),
    val recommendations: List<Recommendation> = emptyList(),
    val userDecisions: List<UserDecision> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val nowMillis: Long = 0L,
)

/**
 * Deterministically derives V1_DATABASE_SCHEMA §51 PersonalFinding records from
 * existing garden history. Underlying database records remain authoritative.
 */
@Suppress("TooManyFunctions")
object PersonalFindingsEngine {
    private const val MAX_SUPPORT_REFS = 6
    private const val PH_ACIDIC_THRESHOLD = 6.0
    private const val PH_ALKALINE_THRESHOLD = 7.2
    private const val PH_TREND_WINDOW_DAYS = 365L
    private const val PH_TREND_FALLBACK_COUNT = 3
    private const val OBSERVED_HEADER = "Observed result:"
    private const val CONCLUSION_HEADER = "Garden conclusion:"

    fun derive(input: PersonalFindingsInput): List<PersonalFinding> {
        val plantById = input.plants.associateBy { it.id }
        val spaceById = input.spaces.associateBy { it.id }
        val instanceById = input.plantInstances.associateBy { it.id }
        val recById = input.recommendations.associateBy { it.id }
        val planById = input.plans.associateBy { it.id }

        val findings =
            buildList {
                addAll(deriveCropOutcomeFindings(input, plantById, spaceById))
                addAll(deriveSpaceSoilFindings(input, spaceById))
                addAll(deriveSpaceProblemFindings(input, spaceById, instanceById))
                addAll(deriveExperimentFindings(input))
                addAll(deriveDecisionFindings(input, plantById, spaceById, recById, planById))
            }
        return findings
            .filter { it.supportingRecords.isNotEmpty() }
            .sortedByDescending { it.createdAt }
    }

    private fun deriveCropOutcomeFindings(
        input: PersonalFindingsInput,
        plantById: Map<String, Plant>,
        spaceById: Map<String, GrowingSpace>,
    ): List<PersonalFinding> =
        input.plantInstances
            .groupBy { it.plantId }
            .mapNotNull { (plantId, instances) ->
                buildCropOutcomeFinding(plantId, instances, input, plantById, spaceById)
            }

    private fun buildCropOutcomeFinding(
        plantId: String,
        instances: List<PlantInstance>,
        input: PersonalFindingsInput,
        plantById: Map<String, Plant>,
        spaceById: Map<String, GrowingSpace>,
    ): PersonalFinding? {
        val instanceIds = instances.map { it.id }.toSet()
        val harvests = input.harvests.filter { it.plantInstanceId in instanceIds }
        val losses = input.harvestLosses.filter { it.plantInstanceId in instanceIds }
        val failed = instances.filter { it.lifecycle == PlantInstanceLifecycle.FAILED && it.status != RecordStatus.ARCHIVED }
        if (harvests.isEmpty() && losses.isEmpty() && failed.isEmpty()) return null

        val plantName = plantById[plantId]?.canonicalName ?: instances.firstNotNullOfOrNull { it.name } ?: plantId
        val support = buildCropSupportRefs(harvests, losses, failed, input.zoneId, input.unitSystem)
        val createdAt = support.maxOfOrNull { it.timestampMillis ?: 0L }?.takeIf { it > 0L } ?: input.nowMillis
        val spaceNames =
            (
                harvests.mapNotNull { it.growingSpaceId } + losses.mapNotNull { it.growingSpaceId } +
                    failed.mapNotNull { it.growingSpaceId }
            ).distinct().mapNotNull { spaceById[it]?.name }

        return when {
            losses.isEmpty() && failed.isEmpty() ->
                buildCropSuccessFinding(
                    plantId = plantId,
                    plantName = plantName,
                    harvests = harvests,
                    spaceNames = spaceNames,
                    unitSystem = input.unitSystem,
                    support = support,
                    createdAt = createdAt,
                )
            harvests.isEmpty() ->
                buildCropStruggleFinding(
                    plantId = plantId,
                    plantName = plantName,
                    losses = losses,
                    failedCount = failed.size,
                    spaceNames = spaceNames,
                    support = support,
                    createdAt = createdAt,
                )
            else ->
                buildCropMixedFinding(
                    plantId = plantId,
                    plantName = plantName,
                    harvests = harvests,
                    lossesCount = losses.size,
                    failedCount = failed.size,
                    unitSystem = input.unitSystem,
                    support = support,
                    createdAt = createdAt,
                )
        }
    }

    @Suppress("LongParameterList")
    private fun buildCropSuccessFinding(
        plantId: String,
        plantName: String,
        harvests: List<Harvest>,
        spaceNames: List<String>,
        unitSystem: UnitSystem,
        support: List<PersonalFindingSupport>,
        createdAt: Long,
    ): PersonalFinding {
        val confidence = if (harvests.size >= 2 || spaceNames.size >= 2) Confidence.HIGH else Confidence.MODERATE
        val spaceText = spaceNames.takeIf { it.isNotEmpty() }?.let { " in ${it.joinToString(", ")}" }.orEmpty()
        return PersonalFinding(
            id = "finding_crop_success_$plantId",
            subjectType = PersonalFindingSubjectType.PLANT,
            subjectId = plantId,
            subjectLabel = plantName,
            category = PersonalFindingCategory.YIELD_SUCCESS,
            statement = "$plantName has produced ${harvests.size} recorded harvest(s)$spaceText.",
            detailSummary = buildHarvestTotalSummary(harvests, unitSystem),
            supportingRecords = support,
            confidence = confidence,
            createdAt = createdAt,
            localizedStatement = LocalizedFindingText.CropSuccess(plantName, harvests.size, spaceNames),
            localizedDetail = buildHarvestTotalLocalized(harvests, unitSystem),
        )
    }

    @Suppress("LongParameterList")
    private fun buildCropMixedFinding(
        plantId: String,
        plantName: String,
        harvests: List<Harvest>,
        lossesCount: Int,
        failedCount: Int,
        unitSystem: UnitSystem,
        support: List<PersonalFindingSupport>,
        createdAt: Long,
    ): PersonalFinding =
        PersonalFinding(
            id = "finding_crop_mixed_$plantId",
            subjectType = PersonalFindingSubjectType.PLANT,
            subjectId = plantId,
            subjectLabel = plantName,
            category = PersonalFindingCategory.CROP_STRUGGLE,
            statement =
                "Mixed results for $plantName: ${harvests.size} harvest(s) alongside " +
                    "$lossesCount loss(es) and $failedCount failure(s).",
            detailSummary = buildHarvestTotalSummary(harvests, unitSystem),
            supportingRecords = support,
            confidence = Confidence.MODERATE,
            createdAt = createdAt,
            localizedStatement = LocalizedFindingText.CropMixed(plantName, harvests.size, lossesCount, failedCount),
            localizedDetail = buildHarvestTotalLocalized(harvests, unitSystem),
        )

    @Suppress("LongParameterList")
    private fun buildCropStruggleFinding(
        plantId: String,
        plantName: String,
        losses: List<HarvestLoss>,
        failedCount: Int,
        spaceNames: List<String>,
        support: List<PersonalFindingSupport>,
        createdAt: Long,
    ): PersonalFinding {
        val topCause =
            losses
                .mapNotNull { it.cause?.id?.replace('_', ' ') }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
        val causeSuffix = topCause?.let { " (main loss cause: $it)" }.orEmpty()
        val confidence = if (losses.size + failedCount >= 2) Confidence.HIGH else Confidence.MODERATE
        return PersonalFinding(
            id = "finding_crop_struggle_$plantId",
            subjectType = PersonalFindingSubjectType.PLANT,
            subjectId = plantId,
            subjectLabel = plantName,
            category = PersonalFindingCategory.CROP_STRUGGLE,
            statement =
                "$plantName recorded ${losses.size} harvest loss(es) and " +
                    "$failedCount failed planting(s)$causeSuffix.",
            detailSummary =
                spaceNames
                    .takeIf { it.isNotEmpty() }
                    ?.let { "Observed in: ${it.joinToString(", ")}" },
            supportingRecords = support,
            confidence = confidence,
            createdAt = createdAt,
            localizedStatement = LocalizedFindingText.CropStruggle(plantName, losses.size, failedCount, topCause),
            localizedDetail = spaceNames.takeIf { it.isNotEmpty() }?.let { LocalizedFindingText.ObservedIn(it) },
        )
    }

    private fun buildCropSupportRefs(
        harvests: List<Harvest>,
        losses: List<HarvestLoss>,
        failed: List<PlantInstance>,
        zoneId: ZoneId,
        unitSystem: UnitSystem,
    ): List<PersonalFindingSupport> =
        buildList {
            harvests.sortedByDescending { it.date.date }.take(MAX_SUPPORT_REFS).forEach { h ->
                val ts =
                    h.date.date
                        .atStartOfDay(zoneId)
                        .toInstant()
                        .toEpochMilli()
                val qty = UnitConverter.formatMeasurement(h.quantity, h.unit, unitSystem)
                add(
                    PersonalFindingSupport(
                        sourceType = RecommendationEvidenceSourceType.HARVEST,
                        sourceId = h.id,
                        label = "Harvest $qty (${h.date.date})",
                        timestampMillis = ts,
                        plantInstanceId = h.plantInstanceId,
                        growingSpaceId = h.growingSpaceId,
                        localizedLabel = LocalizedFindingText.SupportHarvest(qty, h.date.date.toString()),
                    ),
                )
            }
            losses.sortedByDescending { it.date.date }.take(MAX_SUPPORT_REFS).forEach { l ->
                val ts =
                    l.date.date
                        .atStartOfDay(zoneId)
                        .toInstant()
                        .toEpochMilli()
                val qty = UnitConverter.formatMeasurement(l.quantity, l.unit, unitSystem)
                add(
                    PersonalFindingSupport(
                        sourceType = RecommendationEvidenceSourceType.HARVEST,
                        sourceId = l.id,
                        label = "Loss $qty (${l.cause?.id ?: "unknown"})",
                        timestampMillis = ts,
                        plantInstanceId = l.plantInstanceId,
                        growingSpaceId = l.growingSpaceId,
                        localizedLabel = LocalizedFindingText.SupportLoss(qty, l.cause?.id?.replace('_', ' ')),
                    ),
                )
            }
            failed.sortedByDescending { it.updatedAt }.take(MAX_SUPPORT_REFS).forEach { inst ->
                val failedLabel = inst.name ?: inst.plantId
                add(
                    PersonalFindingSupport(
                        sourceType = RecommendationEvidenceSourceType.PLANT_INSTANCE,
                        sourceId = inst.id,
                        label = "Failed planting: $failedLabel",
                        timestampMillis = inst.updatedAt,
                        plantInstanceId = inst.id,
                        growingSpaceId = inst.growingSpaceId,
                        localizedLabel = LocalizedFindingText.SupportFailedPlanting(failedLabel),
                    ),
                )
            }
        }.take(MAX_SUPPORT_REFS)

    private fun buildHarvestTotalSummary(
        harvests: List<Harvest>,
        unitSystem: UnitSystem,
    ): String? {
        if (harvests.isEmpty()) return null
        val totalsByUnit =
            harvests
                .groupBy { it.unit }
                .map { (unit, rows) -> UnitConverter.formatMeasurement(rows.sumOf { it.quantity }, unit, unitSystem) }
        return "Logged yield: ${totalsByUnit.joinToString(", ")}"
    }

    private fun buildHarvestTotalLocalized(
        harvests: List<Harvest>,
        unitSystem: UnitSystem,
    ): LocalizedFindingText? {
        if (harvests.isEmpty()) return null
        val totalsByUnit =
            harvests
                .groupBy { it.unit }
                .map { (unit, rows) -> UnitConverter.formatMeasurement(rows.sumOf { it.quantity }, unit, unitSystem) }
        return LocalizedFindingText.HarvestTotal(totalsByUnit.joinToString(", "))
    }

    private fun deriveSpaceSoilFindings(
        input: PersonalFindingsInput,
        spaceById: Map<String, GrowingSpace>,
    ): List<PersonalFinding> {
        val phBySpace =
            input.measurements
                .filter { it.property == MeasurementProperty.PH }
                .mapNotNull { measurement -> measurement.growingSpaceId?.let { spaceId -> spaceId to measurement } }
                .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        return phBySpace.mapNotNull { (spaceId, rows) ->
            buildSpaceSoilFinding(input, spaceById, spaceId, rows)
        }
    }

    private fun buildSpaceSoilFinding(
        input: PersonalFindingsInput,
        spaceById: Map<String, GrowingSpace>,
        spaceId: String,
        rows: List<Measurement>,
    ): PersonalFinding? {
        if (rows.size < 2) return null
        val space = spaceById[spaceId] ?: return null
        val sortedAllRows = rows.sortedByDescending { it.measuredAt.date }
        val latestDate = sortedAllRows.first().measuredAt.date
        val recentRows = sortedAllRows.filter { !it.measuredAt.date.isBefore(latestDate.minusDays(PH_TREND_WINDOW_DAYS)) }
        val windowRows = if (recentRows.size >= 2) recentRows else sortedAllRows.take(PH_TREND_FALLBACK_COUNT)
        val avgPh = windowRows.map { it.value }.average()
        val phClass =
            when {
                avgPh < PH_ACIDIC_THRESHOLD -> SoilPhClassification.ACIDIC
                avgPh > PH_ALKALINE_THRESHOLD -> SoilPhClassification.ALKALINE
                else -> SoilPhClassification.NEUTRAL
            }
        val classification = phClass.name.lowercase(Locale.US)
        val avgFormatted = String.format(Locale.US, "%.1f", avgPh)
        val support =
            windowRows.take(MAX_SUPPORT_REFS).map { m ->
                val valueFormatted = String.format(Locale.US, "%.1f", m.value)
                val dateFormatted = m.measuredAt.date.toString()
                PersonalFindingSupport(
                    sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                    sourceId = m.id,
                    label = "pH $valueFormatted ($dateFormatted)",
                    timestampMillis =
                        m.measuredAt.date
                            .atStartOfDay(input.zoneId)
                            .toInstant()
                            .toEpochMilli(),
                    growingSpaceId = spaceId,
                    localizedLabel = LocalizedFindingText.SupportPhReading(valueFormatted, dateFormatted),
                )
            }
        val latestRow = windowRows.firstOrNull()
        return PersonalFinding(
            id = "finding_soil_ph_$spaceId",
            subjectType = PersonalFindingSubjectType.GROWING_SPACE,
            subjectId = spaceId,
            subjectLabel = space.name,
            category = PersonalFindingCategory.SOIL_TREND,
            statement = "${space.name} trends $classification (average pH $avgFormatted across ${windowRows.size} readings).",
            detailSummary = support.firstOrNull()?.let { "Most recent: ${it.label}" },
            supportingRecords = support,
            confidence = if (windowRows.size >= 3) Confidence.HIGH else Confidence.MODERATE,
            createdAt = support.maxOf { it.timestampMillis ?: 0L },
            localizedStatement = LocalizedFindingText.SoilPhTrend(space.name, phClass, avgFormatted, windowRows.size),
            localizedDetail =
                latestRow?.let {
                    LocalizedFindingText.MostRecent(
                        value = String.format(Locale.US, "%.1f", it.value),
                        date = it.measuredAt.date.toString(),
                    )
                },
        )
    }

    private fun deriveSpaceProblemFindings(
        input: PersonalFindingsInput,
        spaceById: Map<String, GrowingSpace>,
        instanceById: Map<String, PlantInstance>,
    ): List<PersonalFinding> {
        val problemsBySpace =
            input.problems
                .filter { it.recordStatus != RecordStatus.ARCHIVED }
                .mapNotNull { problem ->
                    val spaceId =
                        problem.growingSpaceId
                            ?: problem.plantInstanceId?.let { instanceById[it]?.growingSpaceId }
                            ?: return@mapNotNull null
                    spaceId to problem
                }.groupBy({ it.first }, { it.second })

        return problemsBySpace.mapNotNull { (spaceId, spaceProblems) ->
            buildSpaceProblemFinding(spaceById, spaceId, spaceProblems)
        }
    }

    private fun buildSpaceProblemFinding(
        spaceById: Map<String, GrowingSpace>,
        spaceId: String,
        spaceProblems: List<Problem>,
    ): PersonalFinding? {
        val space = spaceById[spaceId] ?: return null
        val openSevere =
            spaceProblems.filter {
                it.status != ProblemStatus.RESOLVED &&
                    (it.severity == ProblemSeverity.CRITICAL || it.severity == ProblemSeverity.MAJOR)
            }
        val recurrent =
            spaceProblems.groupBy { it.problemType }.values.firstOrNull { it.size >= 2 }
        if (openSevere.isEmpty() && recurrent == null) return null

        val relevant = (openSevere + recurrent.orEmpty()).distinctBy { it.id }.sortedByDescending { it.updatedAt }
        val support =
            relevant.take(MAX_SUPPORT_REFS).map { p ->
                PersonalFindingSupport(
                    sourceType = RecommendationEvidenceSourceType.PROBLEM,
                    sourceId = p.id,
                    label = "${p.name} (${p.status.id})",
                    timestampMillis = p.updatedAt,
                    growingSpaceId = spaceId,
                    plantInstanceId = p.plantInstanceId,
                    problemId = p.id,
                )
            }
        val (statement, localizedStatement) =
            if (recurrent != null) {
                val catName =
                    recurrent
                        .first()
                        .problemType.id
                        .replace('_', ' ')
                "${space.name} has ${recurrent.size} recorded $catName issues." to
                    LocalizedFindingText.SpaceRecurringProblem(space.name, recurrent.size, catName)
            } else {
                "${space.name} has ${openSevere.size} unresolved high-severity issue(s)." to
                    LocalizedFindingText.SpaceSevereProblem(space.name, openSevere.size)
            }
        return PersonalFinding(
            id = "finding_space_problem_$spaceId",
            subjectType = PersonalFindingSubjectType.GROWING_SPACE,
            subjectId = spaceId,
            subjectLabel = space.name,
            category = PersonalFindingCategory.SPACE_PATTERN,
            statement = statement,
            detailSummary = relevant.firstOrNull()?.name,
            supportingRecords = support,
            confidence = if (relevant.size >= 2) Confidence.HIGH else Confidence.MODERATE,
            createdAt = relevant.maxOf { it.updatedAt },
            localizedStatement = localizedStatement,
        )
    }

    private fun deriveExperimentFindings(input: PersonalFindingsInput): List<PersonalFinding> =
        input.experiments
            .filter { it.status != ExperimentStatus.CANCELLED && it.status != ExperimentStatus.ABANDONED }
            .mapNotNull { exp -> buildExperimentFinding(exp, input) }

    private fun buildExperimentFinding(
        exp: Experiment,
        input: PersonalFindingsInput,
    ): PersonalFinding? {
        val (_, observed, conclusion) = parseExperimentNotes(exp.notes)
        val body = conclusion.ifBlank { observed }
        if (exp.status != ExperimentStatus.COMPLETED && body.isBlank()) return null

        val links = input.experimentLinks[exp.id].orEmpty()
        val confidence =
            when {
                exp.status == ExperimentStatus.COMPLETED && conclusion.isNotBlank() && links.isNotEmpty() -> Confidence.HIGH
                exp.status == ExperimentStatus.COMPLETED || body.isNotBlank() -> Confidence.MODERATE
                else -> Confidence.LOW
            }
        return PersonalFinding(
            id = "finding_exp_${exp.id}",
            subjectType = PersonalFindingSubjectType.GARDEN,
            subjectId = input.gardenId,
            subjectLabel = exp.name,
            category = PersonalFindingCategory.EXPERIMENT_CONCLUSION,
            statement = if (body.isNotBlank()) body else exp.question,
            detailSummary = observed.takeIf { it.isNotBlank() && it != body },
            supportingRecords = buildExperimentSupport(exp, links),
            confidence = confidence,
            createdAt = exp.updatedAt,
        )
    }

    private fun buildExperimentSupport(
        exp: Experiment,
        links: List<ExperimentLink>,
    ): List<PersonalFindingSupport> =
        buildList {
            add(
                PersonalFindingSupport(
                    sourceType = RecommendationEvidenceSourceType.EXPERIMENT,
                    sourceId = exp.id,
                    label = "Experiment: ${exp.name}",
                    timestampMillis = exp.updatedAt,
                    localizedLabel = LocalizedFindingText.SupportExperiment(exp.name),
                ),
            )
            links.take(MAX_SUPPORT_REFS - 1).forEach { link ->
                val noteLabel = link.notes?.takeIf { it.isNotBlank() }
                add(
                    PersonalFindingSupport(
                        sourceType = experimentLinkSourceType(link.linkedType),
                        sourceId = link.linkedId,
                        label = noteLabel ?: "${link.linkedType.id} record",
                        timestampMillis = exp.updatedAt,
                        planId = if (link.linkedType == ExperimentLinkType.PLAN) link.linkedId else null,
                        localizedLabel =
                            noteLabel?.let { LocalizedFindingText.Literal(it) }
                                ?: LocalizedFindingText.SupportLinkedRecord(link.linkedType.id),
                    ),
                )
            }
        }

    private fun experimentLinkSourceType(linkedType: ExperimentLinkType): RecommendationEvidenceSourceType =
        when (linkedType) {
            ExperimentLinkType.ACTIVITY -> RecommendationEvidenceSourceType.ACTIVITY
            ExperimentLinkType.OBSERVATION -> RecommendationEvidenceSourceType.OBSERVATION
            ExperimentLinkType.MEASUREMENT -> RecommendationEvidenceSourceType.MEASUREMENT
            ExperimentLinkType.PLAN,
            ExperimentLinkType.RECOMMENDATION,
            -> RecommendationEvidenceSourceType.SOURCE
        }

    private fun deriveDecisionFindings(
        input: PersonalFindingsInput,
        plantById: Map<String, Plant>,
        spaceById: Map<String, GrowingSpace>,
        recById: Map<String, Recommendation>,
        planById: Map<String, Plan>,
    ): List<PersonalFinding> =
        input.userDecisions
            .mapNotNull { dec ->
                val rec = dec.recommendationId?.let { recById[it] } ?: return@mapNotNull null
                if (rec.subjectType != RecommendationSubjectType.PLANT) return@mapNotNull null
                Triple(rec.subjectId, dec, rec)
            }.groupBy { it.first }
            .mapNotNull { (plantId, entries) ->
                buildDecisionFinding(plantId, entries, plantById, spaceById, planById)
            }

    private fun buildDecisionFinding(
        plantId: String,
        entries: List<Triple<String, UserDecision, Recommendation>>,
        plantById: Map<String, Plant>,
        spaceById: Map<String, GrowingSpace>,
        planById: Map<String, Plan>,
    ): PersonalFinding? {
        val overrides = entries.filter { it.second.decisionType == UserDecisionType.OVERRIDDEN }
        val declined =
            entries.filter {
                it.second.decisionType == UserDecisionType.REJECTED || it.second.decisionType == UserDecisionType.DEFERRED
            }
        if (overrides.isEmpty() && declined.size < 2) return null

        val plantName = plantById[plantId]?.canonicalName ?: plantId
        val sortedFocus = (if (overrides.isNotEmpty()) overrides else declined).sortedByDescending { it.second.decidedAt }
        val latestReason = sortedFocus.firstNotNullOfOrNull { it.second.reason?.takeIf { r -> r.isNotBlank() } }
        val spaceNames =
            sortedFocus
                .mapNotNull { parseSpaceIdFromContext(it.third.context)?.let { id -> spaceById[id]?.name } }
                .distinct()
        val (statement, localizedStatement) =
            if (overrides.isNotEmpty()) {
                val reasonPart = latestReason?.let { " — \"$it\"" }.orEmpty()
                "You overrode ${overrides.size} warning(s) for $plantName$reasonPart." to
                    LocalizedFindingText.DecisionOverride(overrides.size, plantName, latestReason)
            } else {
                "You deferred or declined $plantName ${declined.size} time(s) in planning." to
                    LocalizedFindingText.DecisionDeclined(plantName, declined.size)
            }
        val support =
            sortedFocus.take(MAX_SUPPORT_REFS).map { (_, dec, rec) ->
                val planId = dec.planId?.takeIf { planById.containsKey(it) } ?: dec.planId
                PersonalFindingSupport(
                    sourceType = RecommendationEvidenceSourceType.PLANT,
                    sourceId = plantId,
                    label = "Decision: ${dec.decisionType.id} (${rec.status.id})",
                    timestampMillis = dec.decidedAt,
                    growingSpaceId = parseSpaceIdFromContext(rec.context),
                    planId = planId,
                    localizedLabel = LocalizedFindingText.SupportDecision(dec.decisionType.id, rec.status.id),
                )
            }
        return PersonalFinding(
            id = "finding_decision_$plantId",
            subjectType = PersonalFindingSubjectType.PLANT,
            subjectId = plantId,
            subjectLabel = plantName,
            category = PersonalFindingCategory.DECISION_PATTERN,
            statement = statement,
            detailSummary = spaceNames.takeIf { it.isNotEmpty() }?.let { "Spaces: ${it.joinToString(", ")}" },
            supportingRecords = support,
            confidence = if (sortedFocus.size >= 2) Confidence.HIGH else Confidence.MODERATE,
            createdAt = sortedFocus.maxOf { it.second.decidedAt },
            localizedStatement = localizedStatement,
            localizedDetail = spaceNames.takeIf { it.isNotEmpty() }?.let { LocalizedFindingText.SpacesList(it) },
        )
    }

    internal fun parseSpaceIdFromContext(context: String?): String? =
        context?.takeIf { it.startsWith("growing_space:") }?.removePrefix("growing_space:")?.takeIf { it.isNotBlank() }

    private fun parseExperimentNotes(raw: String?): Triple<String, String, String> {
        if (raw.isNullOrBlank()) return Triple("", "", "")
        val obsIdx = raw.indexOf(OBSERVED_HEADER)
        val concIdx = raw.indexOf(CONCLUSION_HEADER)
        if (obsIdx == -1 && concIdx == -1) return Triple(raw.trim(), "", "")
        val first = listOf(obsIdx, concIdx).filter { it >= 0 }.minOrNull() ?: raw.length
        val setup = raw.substring(0, first).trim()
        val obs =
            if (obsIdx >= 0) {
                val end = if (concIdx > obsIdx) concIdx else raw.length
                raw.substring(obsIdx + OBSERVED_HEADER.length, end).trim()
            } else {
                ""
            }
        val conc =
            if (concIdx >= 0) {
                val end = if (obsIdx > concIdx) obsIdx else raw.length
                raw.substring(concIdx + CONCLUSION_HEADER.length, end).trim()
            } else {
                ""
            }
        return Triple(setup, obs, conc)
    }
}
