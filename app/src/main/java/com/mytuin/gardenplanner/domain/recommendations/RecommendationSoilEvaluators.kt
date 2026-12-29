package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale

@Suppress("TooManyFunctions")
internal object RecommendationSoilEvaluators {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val PH_MARGINAL_DELTA = 0.4
    private const val EC_MARGINAL_DS_M = 2.0
    private const val EC_POOR_DS_M = 4.0
    private const val PPM_PER_DS_M = 640.0
    private const val HEAT_STRESS_TEMP_C = 28.0
    private const val WARM_TEMP_C = 24.0
    private const val MAX_SALINE_OBS_DAYS = 365L
    private val HEAT_SENSITIVE_LEVELS = setOf(HeatTolerance.VERY_SENSITIVE, HeatTolerance.SENSITIVE)
    private val HEAT_TOLERANT_LEVELS = setOf(HeatTolerance.TOLERANT, HeatTolerance.VERY_TOLERANT)
    private val SALT_SENSITIVE_LEVELS = setOf(SalinityTolerance.VERY_SENSITIVE, SalinityTolerance.SENSITIVE)
    private val SALINE_KEYWORDS = listOf("salt", "saline", "coastal", "brackish")
    private val NON_SALINE_EPSOM_REGEX = Regex("""\bepsom\s+salt\b""", RegexOption.IGNORE_CASE)

    fun evaluateSoilAndPh(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        evaluateSoilTextureFactor(bundle, condition, factors)
        evaluateFertilityFactor(bundle, condition, factors, conditions)
        evaluatePhFactor(bundle, condition, factors)
        evaluateSalinityFactor(context, bundle, condition, factors)
        evaluateHeatToleranceFactor(bundle, condition, factors)
    }

    private fun evaluateFertilityFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val required = bundle.plant.fertilityRequirement ?: return
        if (required == FertilityRequirement.UNKNOWN) return
        val site = condition.soilFertility.value
        val isHeavyFeeder = required == FertilityRequirement.HIGH || required == FertilityRequirement.VERY_HIGH
        val isLightFeeder = required == FertilityRequirement.LOW || required == FertilityRequirement.VERY_LOW

        when {
            isLightFeeder -> addLightFeederFertilityFactor(site, condition, factors)
            isHeavyFeeder -> addHeavyFeederFertilityFactor(bundle, site, condition, factors, conditions)
            site != null -> addModerateFeederFertilityFactor(site, condition, factors)
        }
    }

    private fun addLightFeederFertilityFactor(
        site: FertilityRequirement?,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val overlyRich = site == FertilityRequirement.VERY_HIGH
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FERTILITY,
                result = if (overlyRich) RecommendationFactorResult.MARGINAL else RecommendationFactorResult.GOOD,
                confidence = if (site != null) condition.soilFertility.confidence else Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = if (overlyRich) RecommendationReasonType.SOIL_CONSTRAINT else RecommendationReasonType.FERTILITY_MATCH,
                shortSummary =
                    if (overlyRich) {
                        "Very rich soil may over-stimulate foliage"
                    } else {
                        "Low nutrient need thrives without heavy feeding"
                    },
                detailExplanation =
                    condition.soilFertility.summary ?: "Low-fertility tolerant or nitrogen-fixing crop suits standard soil.",
                evidenceRefs = condition.soilFertility.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_SOIL_FERTILITY,
            ),
        )
    }

    private fun addHeavyFeederFertilityFactor(
        bundle: PlantKnowledgeBundle,
        site: FertilityRequirement?,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        when (site) {
            FertilityRequirement.HIGH,
            FertilityRequirement.VERY_HIGH,
            ->
                factors.add(
                    fertilityFactor(
                        result = RecommendationFactorResult.EXCELLENT,
                        confidence = condition.soilFertility.confidence,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.FERTILITY_MATCH,
                        summary = "Rich soil matches heavy feeder demand",
                        detail = condition.soilFertility.summary ?: "Fertile bed supports heavy feeding.",
                        condition = condition,
                    ),
                )
            FertilityRequirement.MODERATE ->
                factors.add(
                    fertilityFactor(
                        result = RecommendationFactorResult.GOOD,
                        confidence = condition.soilFertility.confidence,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.FERTILITY_MATCH,
                        summary = "Moderate fertility (side-dress compost helps)",
                        detail = "${bundle.plant.canonicalName} is a heavy feeder; top-dress compost mid-season.",
                        condition = condition,
                    ),
                )
            FertilityRequirement.LOW,
            FertilityRequirement.VERY_LOW,
            -> addLowFertilityHeavyFeeder(bundle, condition, factors, conditions)
            else ->
                conditions.add(
                    ConditionRequirement(
                        title = "Enrich soil before planting",
                        detail = "${bundle.plant.canonicalName} is a heavy feeder; incorporate compost or balanced organic feed.",
                        mitigatesDimension = SuitabilityDimension.FERTILITY,
                        mitigatesRuleId = RecommendationRuleRegistry.RULE_SOIL_FERTILITY,
                    ),
                )
        }
    }

    private fun addLowFertilityHeavyFeeder(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        factors.add(
            fertilityFactor(
                result = RecommendationFactorResult.MARGINAL,
                confidence = condition.soilFertility.confidence,
                weight = WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.SOIL_CONSTRAINT,
                summary = "Low fertility for heavy-feeding crop",
                detail = "${condition.space.name} shows low soil fertility for ${bundle.plant.canonicalName}.",
                condition = condition,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Enrich soil with compost",
                detail =
                    "Mix aged compost or organic fertilizer into ${condition.space.name} " +
                        "before planting ${bundle.plant.canonicalName}.",
                mitigatesDimension = SuitabilityDimension.FERTILITY,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_SOIL_FERTILITY,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun fertilityFactor(
        result: RecommendationFactorResult,
        confidence: Confidence,
        weight: Double,
        reasonType: RecommendationReasonType,
        summary: String,
        detail: String,
        condition: SpaceConditionSummary,
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = SuitabilityDimension.FERTILITY,
            result = result,
            confidence = confidence,
            weight = weight,
            reasonType = reasonType,
            shortSummary = summary,
            detailExplanation = detail,
            evidenceRefs = condition.soilFertility.sourceEvidence,
            ruleId = RecommendationRuleRegistry.RULE_SOIL_FERTILITY,
        )

    private fun addModerateFeederFertilityFactor(
        site: FertilityRequirement,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val depleted = site == FertilityRequirement.LOW || site == FertilityRequirement.VERY_LOW
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FERTILITY,
                result = if (depleted) RecommendationFactorResult.MARGINAL else RecommendationFactorResult.GOOD,
                confidence = condition.soilFertility.confidence,
                weight = WEIGHT_LOW,
                reasonType = if (depleted) RecommendationReasonType.SOIL_CONSTRAINT else RecommendationReasonType.FERTILITY_MATCH,
                shortSummary = if (depleted) "Low fertility may limit growth" else "Soil fertility suits moderate feeder",
                detailExplanation = condition.soilFertility.summary ?: "Balanced organic matter supports growth.",
                evidenceRefs = condition.soilFertility.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_SOIL_FERTILITY,
            ),
        )
    }

    private fun evaluateSoilTextureFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val preferredTextures =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.PreferredSoil>()
                .map { it.texture }
        if (preferredTextures.isEmpty()) return
        val texture = condition.soilTexture.value
        val result =
            when {
                texture == null -> RecommendationFactorResult.UNKNOWN
                texture in preferredTextures -> RecommendationFactorResult.EXCELLENT
                else -> RecommendationFactorResult.MARGINAL
            }
        val reason =
            when (result) {
                RecommendationFactorResult.UNKNOWN -> RecommendationReasonType.MISSING_INFORMATION
                RecommendationFactorResult.EXCELLENT, RecommendationFactorResult.GOOD -> RecommendationReasonType.SOIL_MATCH
                else -> RecommendationReasonType.SOIL_CONSTRAINT
            }
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.SOIL,
                result = result,
                confidence = if (texture != null) condition.soilTexture.confidence else Confidence.LOW,
                weight = WEIGHT_MEDIUM,
                reasonType = reason,
                shortSummary =
                    if (texture == null) {
                        "Soil texture not yet recorded"
                    } else {
                        val prefLabels = preferredTextures.joinToString("/") { RecommendationSiteEvaluators.label(it.id) }
                        "${RecommendationSiteEvaluators.label(texture.id)} soil vs $prefLabels"
                    },
                detailExplanation = condition.soilTexture.summary ?: "Record a soil observation to verify texture compatibility.",
                evidenceRefs = condition.soilTexture.sourceEvidence,
                missingInfoHint = if (texture == null) "Record soil texture observation for ${condition.space.name}" else null,
                ruleId = RecommendationRuleRegistry.RULE_SOIL_TEXTURE,
            ),
        )
    }

    private fun evaluatePhFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val phFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.PREFERRED_PH } ?: return
        val minPh = phFact.minValue
        val maxPh = phFact.maxValue
        if (minPh == null && maxPh == null) return
        factors.add(buildPhFactor(condition.ph.value, minPh, maxPh, condition))
    }

    private fun buildPhFactor(
        phVal: Double?,
        minPh: Double?,
        maxPh: Double?,
        condition: SpaceConditionSummary,
    ): EvaluatedFactor {
        val result = computePhResult(phVal, minPh, maxPh)
        val reason =
            when (result) {
                RecommendationFactorResult.UNKNOWN -> RecommendationReasonType.MISSING_INFORMATION
                RecommendationFactorResult.EXCELLENT, RecommendationFactorResult.GOOD -> RecommendationReasonType.PH_MATCH
                else -> RecommendationReasonType.SOIL_CONSTRAINT
            }
        val boundLabel = formatPhBounds(minPh, maxPh)
        val summary =
            if (phVal == null) {
                "Soil pH not measured (prefers $boundLabel)"
            } else {
                "pH ${formatOneDecimal(phVal)} vs $boundLabel"
            }
        return EvaluatedFactor(
            dimension = SuitabilityDimension.PH,
            result = result,
            confidence = if (phVal != null) condition.ph.confidence else Confidence.LOW,
            weight = WEIGHT_MEDIUM,
            reasonType = reason,
            shortSummary = summary,
            detailExplanation = "Ideal soil pH range is $boundLabel.",
            evidenceRefs = condition.ph.sourceEvidence,
            missingInfoHint = if (phVal == null) "Measure soil pH in ${condition.space.name}" else null,
            ruleId = RecommendationRuleRegistry.RULE_SOIL_PH,
        )
    }

    private fun computePhResult(
        phVal: Double?,
        minPh: Double?,
        maxPh: Double?,
    ): RecommendationFactorResult =
        when {
            phVal == null -> RecommendationFactorResult.UNKNOWN
            (minPh == null || phVal >= minPh) && (maxPh == null || phVal <= maxPh) ->
                RecommendationFactorResult.EXCELLENT
            (minPh == null || phVal >= minPh - PH_MARGINAL_DELTA) &&
                (maxPh == null || phVal <= maxPh + PH_MARGINAL_DELTA) ->
                RecommendationFactorResult.MARGINAL
            else -> RecommendationFactorResult.POOR
        }

    private fun formatPhBounds(
        minPh: Double?,
        maxPh: Double?,
    ): String =
        when {
            minPh != null && maxPh != null -> formatRange(minPh, maxPh)
            minPh != null -> "≥ ${formatOneDecimal(minPh)}"
            maxPh != null -> "≤ ${formatOneDecimal(maxPh)}"
            else -> ""
        }

    private fun evaluateSalinityFactor(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (bundle.plant.salinityTolerance !in SALT_SENSITIVE_LEVELS) return
        val ecMeasurement = findLatestEcMeasurement(context, condition)
        if (ecMeasurement != null) {
            buildEcSalinityFactor(ecMeasurement, context, bundle)?.let { factors.add(it) }
            return
        }
        val salineObs = findSalineObservation(context, condition) ?: return
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.SOIL,
                result = RecommendationFactorResult.MARGINAL,
                confidence = salineObs.confidence,
                weight = WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.SOIL_CONSTRAINT,
                shortSummary = "Salinity note may stress sensitive crop",
                detailExplanation = "${bundle.plant.canonicalName} is salt-sensitive and ${condition.space.name} has saline/coastal notes.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.OBSERVATION,
                            salineObs.id,
                            RecommendationEvidenceRole.CONTRADICTS,
                            salineObs.notes ?: "Saline soil observation",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_SALINITY_TOLERANCE,
            ),
        )
    }

    private fun buildEcSalinityFactor(
        ecMeasurement: com.mytuin.gardenplanner.domain.model.garden.Measurement,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
    ): EvaluatedFactor? {
        val ecVal = toDeciSiemensPerMetre(ecMeasurement.value, ecMeasurement.unit) ?: return null
        val result =
            when {
                ecVal >= EC_POOR_DS_M -> RecommendationFactorResult.POOR
                ecVal >= EC_MARGINAL_DS_M -> RecommendationFactorResult.MARGINAL
                else -> return null
            }
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(context.garden.resolvedZoneId()).toLocalDate()
        val ageDays = ChronoUnit.DAYS.between(ecMeasurement.measuredAt.date, nowDate).coerceAtLeast(0L)
        val decayedConf = if (ageDays > MAX_SALINE_OBS_DAYS) Confidence.LOW else ecMeasurement.confidence
        return EvaluatedFactor(
            dimension = SuitabilityDimension.SOIL,
            result = result,
            confidence = decayedConf,
            weight = WEIGHT_MEDIUM,
            reasonType = RecommendationReasonType.SOIL_CONSTRAINT,
            shortSummary = "Elevated soil salinity (EC ${formatOneDecimal(ecVal)} dS/m)",
            detailExplanation = "${bundle.plant.canonicalName} is salt-sensitive; measured EC is ${formatOneDecimal(ecVal)} dS/m.",
            evidenceRefs =
                listOf(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.MEASUREMENT,
                        ecMeasurement.id,
                        RecommendationEvidenceRole.CONTRADICTS,
                        "EC ${formatOneDecimal(ecVal)} dS/m",
                    ),
                ),
            ruleId = RecommendationRuleRegistry.RULE_SALINITY_TOLERANCE,
        )
    }

    private fun findLatestEcMeasurement(
        context: GardenContextInput,
        condition: SpaceConditionSummary,
    ) = SoilProfileEstimator
        .scopePreferredMeasurements(
            space = condition.space,
            measurements = context.measurements,
            nowMillis = context.nowMillis,
            zoneId = context.garden.resolvedZoneId(),
            includeGardenFallback = true,
        ).filter { it.property == MeasurementProperty.ELECTRICAL_CONDUCTIVITY }
        .maxWithOrNull(compareBy({ it.measuredAt.date }, { it.createdAt }))

    private fun findSalineObservation(
        context: GardenContextInput,
        condition: SpaceConditionSummary,
    ): Observation? {
        val archivedActivityIds =
            context.activities
                .filter { it.status == RecordStatus.ARCHIVED }
                .map { it.id }
                .toSet()
        return SoilProfileEstimator
            .scopePreferredObservations(
                space = condition.space,
                observations = context.observations,
                includeGardenFallback = true,
            ).filter { obs ->
                obs.activityId !in archivedActivityIds &&
                    SoilProfileInference.daysSinceEpochMillis(obs.observedAt, context.nowMillis) <= MAX_SALINE_OBS_DAYS
            }.firstOrNull { obs ->
                val cleaned = NON_SALINE_EPSOM_REGEX.replace(obs.notes.orEmpty().lowercase(), " ")
                SALINE_KEYWORDS.any { kw -> SoilProfileInference.matchesAffirmativePhrase(cleaned, kw) }
            }
    }

    private fun evaluateHeatToleranceFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val heatTolerance = bundle.plant.heatTolerance ?: return
        if (heatTolerance == HeatTolerance.UNKNOWN) return
        if (factors.any { it.ruleId == RecommendationRuleRegistry.RULE_HEAT_TOLERANCE }) return
        val tempC = condition.temperatureC.value
        val isHot = condition.currentSeason == Season.SUMMER || (tempC != null && tempC >= HEAT_STRESS_TEMP_C)
        val hasWarmReading = tempC != null && tempC >= WARM_TEMP_C
        val hasTempMatchFactor = factors.any { it.ruleId == RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE }
        when {
            isHot && heatTolerance in HEAT_SENSITIVE_LEVELS ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary = "Heat-sensitive crop during warm weather",
                        detailExplanation =
                            "${bundle.plant.canonicalName} is sensitive to high summer temperatures; " +
                                "provide afternoon shade.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_HEAT_TOLERANCE,
                    ),
                )
            (hasWarmReading || (condition.currentSeason == Season.SUMMER && !hasTempMatchFactor)) &&
                heatTolerance in HEAT_TOLERANT_LEVELS ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.GOOD,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_MATCH,
                        shortSummary = "Heat-tolerant in warm conditions",
                        detailExplanation = "${bundle.plant.canonicalName} tolerates warm summer temperatures well.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_HEAT_TOLERANCE,
                    ),
                )
        }
    }

    private fun toDeciSiemensPerMetre(
        value: Double,
        unit: QuantityUnit,
    ): Double? =
        when (unit) {
            QuantityUnit.DECISIEMENS_PER_METRE,
            QuantityUnit.MILLISIEMENS_PER_CENTIMETRE,
            -> value
            QuantityUnit.PARTS_PER_MILLION -> value / PPM_PER_DS_M
            else -> null
        }

    private fun formatOneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

    private fun formatRange(
        min: Double,
        max: Double,
    ): String = "${formatOneDecimal(min)}–${formatOneDecimal(max)}"
}
