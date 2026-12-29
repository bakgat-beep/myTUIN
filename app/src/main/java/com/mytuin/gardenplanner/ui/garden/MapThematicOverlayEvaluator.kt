package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.recommendations.RecommendationPlanningEvaluators
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileInference
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.SpatialAdjacencyCalculator
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

data class MapOverlayLegendItem(
    @StringRes val labelRes: Int,
    val swatchHex: String,
)

data class SpaceOverlayVisual(
    val style: ShapeStyle,
    val badge: String?,
    @StringRes val badgeRes: Int? = null,
    val badgeArgs: List<Any> = emptyList(),
)

data class MapOverlayContext(
    val hemisphere: Hemisphere,
    val nowMillis: Long,
    val measurements: List<Measurement>,
    val observations: List<Observation>,
    val soilRecords: List<SoilRecord>,
    val activities: List<Activity>,
    val activeInstances: List<PlantInstance>,
    val plantMap: Map<String, Plant>,
    val problems: List<Problem>,
    val experiments: List<Experiment>,
    val experimentLinks: List<ExperimentLink>,
    val zoneId: ZoneId = ZoneOffset.UTC,
    val allInstances: List<PlantInstance> = activeInstances,
    val spatialObjects: List<SpatialObject> = emptyList(),
    val allSpaces: List<GrowingSpace> = emptyList(),
    val multiValuesByPlantId: Map<String, List<PlantMultiValue>> = emptyMap(),
    val numericFactsByPlantId: Map<String, List<PlantNumericFact>> = emptyMap(),
    val cultivarsById: Map<String, Cultivar> = emptyMap(),
    val cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
    val fallbackSpacingCmByPlantId: Map<String, Double> = emptyMap(),
    val plantHistoryBySpaceId: Map<String, List<PlantInstanceHistory>> = emptyMap(),
    val rotationGroupsById: Map<String, RotationGroup> = emptyMap(),
    val planTargets: List<PlanTarget> = emptyList(),
    val recommendations: List<Recommendation> = emptyList(),
    val suitabilityBySpaceId: Map<String, RecommendationStatus> = emptyMap(),
)

@Suppress("TooManyFunctions")
object MapThematicOverlayEvaluator {
    private const val OPTIMAL_PH_MIN = 5.8
    private const val OPTIMAL_PH_MAX = 7.2
    private const val EXTREME_PH_MIN = 5.0
    private const val EXTREME_PH_MAX = 8.0
    private const val DRY_MOISTURE_THRESHOLD = 25.0
    private const val WET_MOISTURE_THRESHOLD = 80.0
    private const val RECENT_WATER_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_WATER_INFRA_DISTANCE_M = 5.0
    private const val NEARBY_DISEASE_RADIUS_M = 1.5
    private const val DAYS_PER_YEAR = 365.25
    private val WATER_INFRASTRUCTURE = setOf(InfrastructureType.IRRIGATION, InfrastructureType.WATER_SOURCE)
    private val LIGHT_CONFLICT_KEYWORDS = listOf("light", "sun", "shade")
    private val SOIL_CONFLICT_KEYWORDS = listOf("soil", "ph", "drain", "texture", "fertil", "moisture", "water", "salin", "wet", "dry")

    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.FAILED,
            PlantInstanceLifecycle.COMPLETED,
        )

    private val EXCLUDED_EXPERIMENT_STATUSES =
        setOf(
            ExperimentStatus.CANCELLED,
            ExperimentStatus.ABANDONED,
        )

    fun evaluateSpaces(
        overlay: MapThematicOverlay,
        spaces: List<GrowingSpace>,
        context: MapOverlayContext,
        soilEstimator: SoilProfileEstimator,
    ): Map<String, SpaceOverlayVisual?> {
        if (overlay == MapThematicOverlay.NONE || spaces.isEmpty()) return emptyMap()
        val precomputedExperiments =
            if (overlay == MapThematicOverlay.EXPERIMENTS) resolveSpaceExperiments(context, spaces) else emptyMap()
        return spaces.associate { space ->
            space.id to evaluateSpace(overlay, space, context, soilEstimator, precomputedExperiments, spaces)
        }
    }

    fun evaluateSpace(
        overlay: MapThematicOverlay,
        space: GrowingSpace,
        context: MapOverlayContext,
        soilEstimator: SoilProfileEstimator,
        precomputedSpaceExperiments: Map<String, Set<String>>? = null,
        allSpaces: List<GrowingSpace> = context.allSpaces,
    ): SpaceOverlayVisual? {
        if (overlay == MapThematicOverlay.NONE) return null
        val summary by lazy {
            soilEstimator.summarize(
                space = space,
                measurements = context.measurements,
                observations = context.observations,
                soilRecords = context.soilRecords,
                hemisphere = context.hemisphere,
                nowMillis = context.nowMillis,
                activities = context.activities,
                zoneId = context.zoneId,
            )
        }
        return when (overlay) {
            MapThematicOverlay.NONE -> null
            MapThematicOverlay.SOIL -> evaluateSoil(summary)
            MapThematicOverlay.LIGHT -> evaluateLight(summary)
            MapThematicOverlay.WATER -> evaluateWater(space, summary, context)
            MapThematicOverlay.ROTATION -> evaluateRotation(space, context)
            MapThematicOverlay.PROBLEMS -> evaluateProblems(space, context, allSpaces)
            MapThematicOverlay.EXPERIMENTS ->
                evaluateExperiments(space, context, precomputedSpaceExperiments ?: resolveSpaceExperiments(context, allSpaces))
            MapThematicOverlay.CAPACITY ->
                MapCapacityOverlayHelper.evaluate(
                    space = space,
                    activeInstances = context.activeInstances,
                    plantMap = context.plantMap,
                    numericFactsByPlantId = context.numericFactsByPlantId,
                    cultivarsById = context.cultivarsById,
                    cultivarOverridesById = context.cultivarOverridesById,
                    fallbackSpacingCmByPlantId = context.fallbackSpacingCmByPlantId,
                )
            MapThematicOverlay.SUITABILITY -> MapOverlayLegendHelper.evaluateSuitability(space, context)
        }
    }

    fun legendFor(overlay: MapThematicOverlay): List<MapOverlayLegendItem> = MapOverlayLegendHelper.legendFor(overlay)

    private fun evaluateSoil(summary: SpaceConditionSummary): SpaceOverlayVisual {
        val phVal = summary.ph.value
        val texture = summary.soilTexture.value
        val hasSoilConflict =
            summary.conflictNotes.any { note ->
                val lower = note.lowercase(Locale.ROOT)
                SOIL_CONFLICT_KEYWORDS.any { it in lower }
            }
        return when {
            hasSoilConflict ->
                SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Soil!", R.string.map_badge_soil_conflict)
            phVal != null -> {
                val phBadge = String.format(Locale.US, "pH %.1f", phVal)
                val isExtreme = phVal < EXTREME_PH_MIN || phVal > EXTREME_PH_MAX
                val style =
                    when {
                        summary.ph.provenance == ValueProvenance.MEASURED && isExtreme -> MapShapeStyle.overlayAlertStyle
                        phVal in OPTIMAL_PH_MIN..OPTIMAL_PH_MAX && summary.ph.provenance == ValueProvenance.MEASURED ->
                            MapShapeStyle.overlayGoodStyle
                        else -> MapShapeStyle.overlayModerateStyle
                    }
                SpaceOverlayVisual(style, phBadge)
            }
            texture != null -> {
                val style =
                    if (summary.soilTexture.provenance == ValueProvenance.MEASURED) {
                        MapShapeStyle.overlayGoodStyle
                    } else {
                        MapShapeStyle.overlayModerateStyle
                    }
                SpaceOverlayVisual(style, texture.id.replaceFirstChar { it.uppercase() })
            }
            summary.drainage.value != null || summary.soilFertility.value != null ->
                SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, "Est.", R.string.map_badge_estimated)
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun evaluateLight(summary: SpaceConditionSummary): SpaceOverlayVisual {
        val hasLightConflict =
            summary.conflictNotes.any { note ->
                val lower = note.lowercase(Locale.ROOT)
                LIGHT_CONFLICT_KEYWORDS.any { it in lower }
            }
        if (hasLightConflict) {
            return SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Light!", R.string.map_badge_light_conflict)
        }
        val hours = summary.sunlightHours.value
        val hoursBadge = hours?.let { String.format(Locale.US, "%.1fh", it) }
        return when (summary.lightCondition.value) {
            LightRequirement.FULL_SUN ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayModerateStyle,
                    badge = hoursBadge ?: "Sun",
                    badgeRes = if (hoursBadge == null) R.string.map_badge_light_full else null,
                )
            LightRequirement.PARTIAL_SHADE,
            LightRequirement.VARIABLE,
            ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayGoodStyle,
                    badge = hoursBadge ?: "Part",
                    badgeRes = if (hoursBadge == null) R.string.map_badge_light_partial else null,
                )
            LightRequirement.FULL_SHADE ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayCoolStyle,
                    badge = hoursBadge ?: "Shade",
                    badgeRes = if (hoursBadge == null) R.string.map_badge_light_shade else null,
                )
            LightRequirement.UNKNOWN,
            null,
            -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun evaluateWater(
        space: GrowingSpace,
        summary: SpaceConditionSummary,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val moisture = summary.moisturePercent.value
        if (moisture != null) {
            val style =
                when {
                    moisture >= WET_MOISTURE_THRESHOLD -> MapShapeStyle.overlayCoolStyle
                    moisture < DRY_MOISTURE_THRESHOLD -> MapShapeStyle.overlayAlertStyle
                    else -> MapShapeStyle.overlayGoodStyle
                }
            return SpaceOverlayVisual(style, "${moisture.toInt()}%")
        }
        val drainage = summary.drainage.value
        return when (drainage) {
            SoilDrainage.VERY_SLOW,
            SoilDrainage.SLOW,
            -> SpaceOverlayVisual(MapShapeStyle.overlayCoolStyle, "Slow", R.string.map_badge_water_slow)
            SoilDrainage.VERY_FAST -> SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Dry", R.string.map_badge_water_dry)
            else -> evaluateRecentWaterOrDrainage(space, drainage, context)
        }
    }

    private fun evaluateRecentWaterOrDrainage(
        space: GrowingSpace,
        drainage: SoilDrainage?,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val wateredRecently =
            context.activities.any { act ->
                act.status == RecordStatus.ACTIVE &&
                    act.activityType == ActivityType.WATERING &&
                    (
                        act.growingSpaceId == space.id ||
                            (act.growingSpaceId == null && space.areaId != null && act.areaId == space.areaId)
                    ) &&
                    (context.nowMillis - act.occurredAt) in 0L..RECENT_WATER_WINDOW_MS
            }
        val hasWaterInfra = hasNearbyWaterInfrastructure(space, context.spatialObjects)
        return when {
            wateredRecently -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Watered", R.string.map_badge_water_watered)
            hasWaterInfra -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Irrig.", R.string.map_badge_water_irrig)
            drainage == SoilDrainage.MODERATE || drainage == SoilDrainage.FAST ->
                SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Drain ok", R.string.map_badge_water_drain_ok)
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun hasNearbyWaterInfrastructure(
        space: GrowingSpace,
        spatialObjects: List<SpatialObject>,
    ): Boolean {
        val spaceGeom = space.geometry
        return spatialObjects.any { obj ->
            val matchesLocation =
                if (spaceGeom != null) {
                    SpatialAdjacencyCalculator.minDistanceMetres(spaceGeom, obj.geometry) <= MAX_WATER_INFRA_DISTANCE_M
                } else {
                    space.areaId != null && obj.areaId == space.areaId
                }
            obj.status == RecordStatus.ACTIVE &&
                obj.objectType in WATER_INFRASTRUCTURE &&
                matchesLocation
        }
    }

    private data class PastPlantRecord(
        val instance: PlantInstance,
        val ageDays: Double,
    )

    private fun evaluateRotation(
        space: GrowingSpace,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val currentInstances =
            context.activeInstances.filter {
                it.growingSpaceId == space.id && it.lifecycle !in PAST_LIFECYCLES
            }
        val pastRecords = collectPastRotationRecords(space.id, context)
        val repeatedLabels =
            currentInstances
                .filter { current ->
                    val currentPlant = context.plantMap[current.plantId]
                    val currentGroups = rotationGroupsOf(current.plantId, context)
                    val windowDays =
                        RecommendationPlanningEvaluators.resolveRotationWindowYears(currentPlant?.family, currentGroups) * DAYS_PER_YEAR
                    pastRecords.any { past ->
                        past.ageDays <= windowDays && matchesRotationFamily(current.plantId, past.instance.plantId, context)
                    }
                }.map { rotationLabelFor(it.plantId, context) }
                .distinctBy { it.lowercase(Locale.ROOT) }
        val currentLabels =
            currentInstances
                .mapNotNull { rotationFamilyOrGroupLabel(it.plantId, context) }
                .distinctBy { it.lowercase(Locale.ROOT) }
        val recentPastLabels =
            pastRecords
                .filter { past ->
                    val pastPlant = context.plantMap[past.instance.plantId]
                    val groups = rotationGroupsOf(past.instance.plantId, context)
                    val windowDays =
                        RecommendationPlanningEvaluators.resolveRotationWindowYears(pastPlant?.family, groups) * DAYS_PER_YEAR
                    past.ageDays <= windowDays
                }.mapNotNull { rotationFamilyOrGroupLabel(it.instance.plantId, context) }
                .distinctBy { it.lowercase(Locale.ROOT) }
        return when {
            repeatedLabels.size == 1 ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayAlertStyle,
                    badge = "Repeat: ${repeatedLabels.first()}",
                    badgeRes = R.string.map_badge_rotation_repeat,
                    badgeArgs = listOf(repeatedLabels.first()),
                )
            repeatedLabels.size > 1 ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayAlertStyle,
                    badge = "${repeatedLabels.size} repeats",
                    badgeRes = R.string.map_badge_rotation_repeats,
                    badgeArgs = listOf(repeatedLabels.size),
                )
            currentLabels.isNotEmpty() -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, currentLabels.first())
            recentPastLabels.isNotEmpty() ->
                SpaceOverlayVisual(
                    style = MapShapeStyle.overlayGoodStyle,
                    badge = "Past: ${recentPastLabels.first()}",
                    badgeRes = R.string.map_badge_rotation_past,
                    badgeArgs = listOf(recentPastLabels.first()),
                )
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun collectPastRotationRecords(
        spaceId: String,
        context: MapOverlayContext,
    ): List<PastPlantRecord> {
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(context.zoneId).toLocalDate()
        val instanceById = context.allInstances.associateBy { it.id }
        val inSpacePast =
            context.allInstances
                .filter { it.growingSpaceId == spaceId && it.lifecycle in PAST_LIFECYCLES }
                .map { PastPlantRecord(it, instanceAgeDays(it, context.nowMillis, nowDate)) }
        val historyPast =
            context.plantHistoryBySpaceId[spaceId]
                .orEmpty()
                .mapNotNull { hist ->
                    val inst = instanceById[hist.plantInstanceId] ?: return@mapNotNull null
                    if (inst.growingSpaceId == spaceId && inst.lifecycle in PAST_LIFECYCLES) return@mapNotNull null
                    val ageDays =
                        ((context.nowMillis - hist.validTo).coerceAtLeast(0L) / SoilProfileInference.MILLIS_PER_DAY.toDouble())
                    PastPlantRecord(inst, ageDays)
                }
        return inSpacePast + historyPast
    }

    private fun rotationFamilyOrGroupLabel(
        plantId: String,
        context: MapOverlayContext,
    ): String? {
        val family =
            context.plantMap[plantId]
                ?.family
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        if (family != null) return family
        val groupName =
            rotationGroupsOf(plantId, context)
                .mapNotNull { groupId ->
                    context.rotationGroupsById[groupId]
                        ?.name
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                }.firstOrNull()
        return groupName
    }

    private fun rotationLabelFor(
        plantId: String,
        context: MapOverlayContext,
    ): String = rotationFamilyOrGroupLabel(plantId, context) ?: "Rotation"

    private fun rotationGroupsOf(
        plantId: String,
        context: MapOverlayContext,
    ): Set<String> =
        context.multiValuesByPlantId[plantId]
            .orEmpty()
            .filterIsInstance<PlantMultiValue.Rotation>()
            .mapTo(mutableSetOf()) { it.rotationGroupId }

    private fun matchesRotationFamily(
        currentPlantId: String,
        pastPlantId: String,
        context: MapOverlayContext,
    ): Boolean {
        val currentGroups = rotationGroupsOf(currentPlantId, context)
        val pastGroups = rotationGroupsOf(pastPlantId, context)
        if (currentGroups.isNotEmpty() && currentGroups.intersect(pastGroups).isNotEmpty()) return true
        val currentFamily =
            context.plantMap[currentPlantId]
                ?.family
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        val pastFamily =
            context.plantMap[pastPlantId]
                ?.family
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        return currentFamily != null && pastFamily != null && currentFamily.equals(pastFamily, ignoreCase = true)
    }

    private fun instanceAgeDays(
        instance: PlantInstance,
        nowMillis: Long,
        nowDate: java.time.LocalDate,
    ): Double {
        val refDate = instance.removedDate?.date ?: instance.plantedDate?.date
        return if (refDate != null) {
            ChronoUnit.DAYS
                .between(refDate, nowDate)
                .coerceAtLeast(0L)
                .toDouble()
        } else {
            ((nowMillis - instance.updatedAt).coerceAtLeast(0L) / SoilProfileInference.MILLIS_PER_DAY.toDouble())
        }
    }

    private fun evaluateProblems(
        space: GrowingSpace,
        context: MapOverlayContext,
        allSpaces: List<GrowingSpace>,
    ): SpaceOverlayVisual {
        val instanceSpaceById =
            context.allInstances
                .mapNotNull { inst -> inst.growingSpaceId?.let { inst.id to it } }
                .toMap()
        val activeProblems =
            context.problems.filter { prob ->
                (prob.recordStatus == null || prob.recordStatus == RecordStatus.ACTIVE) &&
                    prob.status != ProblemStatus.RESOLVED
            }
        val openProblems = activeProblems.filter { problemMatchesSpace(it, space, instanceSpaceById) }
        return if (openProblems.isEmpty()) {
            buildNoOpenProblemsVisual(space, activeProblems, instanceSpaceById, allSpaces, context)
        } else {
            buildOpenProblemsVisual(openProblems)
        }
    }

    private fun problemMatchesSpace(
        prob: Problem,
        space: GrowingSpace,
        instanceSpaceById: Map<String, String>,
    ): Boolean =
        when {
            prob.growingSpaceId != null -> prob.growingSpaceId == space.id
            prob.plantInstanceId != null -> instanceSpaceById[prob.plantInstanceId] == space.id
            else -> space.areaId != null && prob.areaId == space.areaId
        }

    private fun buildNoOpenProblemsVisual(
        space: GrowingSpace,
        activeProblems: List<Problem>,
        instanceSpaceById: Map<String, String>,
        allSpaces: List<GrowingSpace>,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        if (hasNearbySevereDisease(space, activeProblems, instanceSpaceById, allSpaces)) {
            return SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, "Nearby!", R.string.map_badge_problems_nearby)
        }
        val hasPlants =
            context.activeInstances.any {
                it.growingSpaceId == space.id && it.lifecycle !in PAST_LIFECYCLES
            }
        return SpaceOverlayVisual(
            style = MapShapeStyle.overlayGoodStyle,
            badge = if (hasPlants) "Clear" else null,
            badgeRes = if (hasPlants) R.string.map_badge_problems_clear else null,
        )
    }

    private fun buildOpenProblemsVisual(openProblems: List<Problem>): SpaceOverlayVisual {
        val urgent = openProblems.any { it.severity == ProblemSeverity.MAJOR || it.severity == ProblemSeverity.CRITICAL }
        val isSingle = openProblems.size == 1
        return SpaceOverlayVisual(
            style = if (urgent) MapShapeStyle.overlayAlertStyle else MapShapeStyle.overlayModerateStyle,
            badge = if (isSingle) "1 issue" else "${openProblems.size} issues",
            badgeRes = if (isSingle) R.string.map_badge_problems_one else R.string.map_badge_problems_many,
            badgeArgs = if (isSingle) emptyList() else listOf(openProblems.size),
        )
    }

    private fun hasNearbySevereDisease(
        space: GrowingSpace,
        activeProblems: List<Problem>,
        instanceSpaceById: Map<String, String>,
        allSpaces: List<GrowingSpace>,
    ): Boolean =
        hasNearbySevereDiseaseHelper(
            space = space,
            activeProblems = activeProblems,
            instanceSpaceById = instanceSpaceById,
            allSpaces = allSpaces,
            radiusMetres = NEARBY_DISEASE_RADIUS_M,
        )

    private fun evaluateExperiments(
        space: GrowingSpace,
        context: MapOverlayContext,
        spaceIdsByLink: Map<String, Set<String>>,
    ): SpaceOverlayVisual {
        val matched =
            context.experiments.filter { exp ->
                exp.status !in EXCLUDED_EXPERIMENT_STATUSES && exp.id in spaceIdsByLink[space.id].orEmpty()
            }
        if (matched.isEmpty()) {
            return SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
        val activeCount = matched.count { it.status == ExperimentStatus.ACTIVE }
        return if (activeCount > 0) {
            SpaceOverlayVisual(
                style = MapShapeStyle.overlayGoodStyle,
                badge = "$activeCount exp",
                badgeRes = R.string.map_badge_experiments_count,
                badgeArgs = listOf(activeCount),
            )
        } else {
            SpaceOverlayVisual(
                style = MapShapeStyle.overlayModerateStyle,
                badge = "${matched.size} exp",
                badgeRes = R.string.map_badge_experiments_count,
                badgeArgs = listOf(matched.size),
            )
        }
    }

    private fun resolveSpaceExperiments(
        context: MapOverlayContext,
        spaces: List<GrowingSpace>,
    ): Map<String, Set<String>> {
        val spacesByArea =
            buildMap<String, MutableList<String>> {
                for (space in spaces) {
                    val areaId = space.areaId ?: continue
                    getOrPut(areaId) { mutableListOf() }.add(space.id)
                }
            }
        val instanceSpaceById =
            context.allInstances
                .mapNotNull { inst -> inst.growingSpaceId?.let { inst.id to it } }
                .toMap()
        val activityById = context.activities.associateBy { it.id }
        val observationById = context.observations.associateBy { it.id }
        val measurementById = context.measurements.associateBy { it.id }
        val planTargetsByPlanId = context.planTargets.groupBy { it.planId }
        val recommendationById = context.recommendations.associateBy { it.id }
        val result = mutableMapOf<String, MutableSet<String>>()
        context.experimentLinks.forEach { link ->
            val targetSpaceIds: List<String> =
                when (link.linkedType) {
                    ExperimentLinkType.ACTIVITY -> {
                        val act = activityById[link.linkedId]
                        resolveScopedSpaceIds(act?.growingSpaceId, act?.plantInstanceId, act?.areaId, instanceSpaceById, spacesByArea)
                    }
                    ExperimentLinkType.OBSERVATION -> {
                        val obs = observationById[link.linkedId]
                        resolveScopedSpaceIds(obs?.growingSpaceId, obs?.plantInstanceId, obs?.areaId, instanceSpaceById, spacesByArea)
                    }
                    ExperimentLinkType.MEASUREMENT -> {
                        val meas = measurementById[link.linkedId]
                        resolveScopedSpaceIds(meas?.growingSpaceId, meas?.plantInstanceId, meas?.areaId, instanceSpaceById, spacesByArea)
                    }
                    ExperimentLinkType.PLAN ->
                        resolvePlanTargetSpaceIds(planTargetsByPlanId[link.linkedId].orEmpty(), instanceSpaceById, spacesByArea)
                    ExperimentLinkType.RECOMMENDATION ->
                        resolveRecommendationSpaceIds(recommendationById[link.linkedId], instanceSpaceById, spacesByArea)
                }
            targetSpaceIds.forEach { spaceId ->
                result.getOrPut(spaceId) { mutableSetOf() }.add(link.experimentId)
            }
        }
        return result
    }

    private fun resolvePlanTargetSpaceIds(
        targets: List<PlanTarget>,
        instanceSpaceById: Map<String, String>,
        spacesByArea: Map<String, List<String>>,
    ): List<String> =
        targets.flatMap { target ->
            when (target.targetType) {
                PlanTargetType.GROWING_SPACE -> listOf(target.targetId)
                PlanTargetType.PLANT_INSTANCE -> instanceSpaceById[target.targetId]?.let(::listOf).orEmpty()
                PlanTargetType.AREA -> spacesByArea[target.targetId].orEmpty()
                PlanTargetType.PLANT,
                PlanTargetType.CULTIVAR,
                PlanTargetType.SPATIAL_OBJECT,
                -> emptyList()
            }
        }

    private fun resolveRecommendationSpaceIds(
        recommendation: Recommendation?,
        instanceSpaceById: Map<String, String>,
        spacesByArea: Map<String, List<String>>,
    ): List<String> {
        if (recommendation == null) return emptyList()
        val directSpaceIds =
            when (recommendation.subjectType) {
                RecommendationSubjectType.GROWING_SPACE -> listOf(recommendation.subjectId)
                RecommendationSubjectType.PLANT_INSTANCE ->
                    instanceSpaceById[recommendation.subjectId]?.let(::listOf).orEmpty()
                RecommendationSubjectType.AREA -> spacesByArea[recommendation.subjectId].orEmpty()
                RecommendationSubjectType.PLANT,
                RecommendationSubjectType.CULTIVAR,
                RecommendationSubjectType.SPATIAL_OBJECT,
                -> emptyList()
            }
        if (directSpaceIds.isNotEmpty()) return directSpaceIds
        val contextSpaceId =
            recommendation.context
                ?.takeIf { it.startsWith("growing_space:") }
                ?.removePrefix("growing_space:")
                ?.takeIf { it.isNotBlank() }
        return contextSpaceId?.let(::listOf).orEmpty()
    }

    private fun resolveScopedSpaceIds(
        growingSpaceId: String?,
        plantInstanceId: String?,
        areaId: String?,
        instanceSpaceById: Map<String, String>,
        spacesByArea: Map<String, List<String>>,
    ): List<String> =
        when {
            growingSpaceId != null -> listOf(growingSpaceId)
            plantInstanceId != null -> instanceSpaceById[plantInstanceId]?.let(::listOf).orEmpty()
            areaId != null -> spacesByArea[areaId].orEmpty()
            else -> emptyList()
        }
}

private data class AffectedSevereDiseaseTargets(
    val spaceIds: Set<String>,
    val areaIds: Set<String>,
) {
    val isEmpty: Boolean get() = spaceIds.isEmpty() && areaIds.isEmpty()
}

private fun hasNearbySevereDiseaseHelper(
    space: GrowingSpace,
    activeProblems: List<Problem>,
    instanceSpaceById: Map<String, String>,
    allSpaces: List<GrowingSpace>,
    radiusMetres: Double,
): Boolean {
    val targetGeom = space.geometry ?: return false
    val targetBounds = MapEditorGeometryOps.boundingBoxOf(targetGeom) ?: return false
    val targets = collectSevereDiseaseTargets(activeProblems, instanceSpaceById)
    if (targets.isEmpty) return false
    return allSpaces.any { candidate ->
        isNearbyAffectedSpace(
            targetId = space.id,
            targetGeom = targetGeom,
            targetBounds = targetBounds,
            candidate = candidate,
            targets = targets,
            radiusMetres = radiusMetres,
        )
    }
}

private fun collectSevereDiseaseTargets(
    activeProblems: List<Problem>,
    instanceSpaceById: Map<String, String>,
): AffectedSevereDiseaseTargets {
    val spaceIds = HashSet<String>()
    val areaIds = HashSet<String>()
    for (prob in activeProblems) {
        if (!isSevereDisease(prob)) continue
        when {
            prob.growingSpaceId != null -> spaceIds.add(prob.growingSpaceId)
            prob.plantInstanceId != null -> instanceSpaceById[prob.plantInstanceId]?.let { spaceIds.add(it) }
            prob.areaId != null -> areaIds.add(prob.areaId)
        }
    }
    return AffectedSevereDiseaseTargets(spaceIds = spaceIds, areaIds = areaIds)
}

private fun isSevereDisease(prob: Problem): Boolean =
    prob.problemType == ProblemCategory.DISEASE &&
        (prob.severity == ProblemSeverity.MAJOR || prob.severity == ProblemSeverity.CRITICAL)

@Suppress("LongParameterList")
private fun isNearbyAffectedSpace(
    targetId: String,
    targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
    targetBounds: BoundingBox,
    candidate: GrowingSpace,
    targets: AffectedSevereDiseaseTargets,
    radiusMetres: Double,
): Boolean {
    val candidateGeom = candidate.geometry ?: return false
    val isCandidateAffected =
        candidate.id != targetId &&
            candidate.status == RecordStatus.ACTIVE &&
            (candidate.id in targets.spaceIds || candidate.areaId in targets.areaIds)
    if (!isCandidateAffected) return false
    val candidateBounds = MapEditorGeometryOps.boundingBoxOf(candidateGeom) ?: return false
    return boundingBoxesWithin(targetBounds, candidateBounds, radiusMetres) &&
        SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, candidateGeom) <= radiusMetres
}

private fun boundingBoxesWithin(
    a: BoundingBox,
    b: BoundingBox,
    distanceMetres: Double,
): Boolean =
    a.minX <= b.maxX + distanceMetres &&
        a.maxX >= b.minX - distanceMetres &&
        a.minY <= b.maxY + distanceMetres &&
        a.maxY >= b.minY - distanceMetres
