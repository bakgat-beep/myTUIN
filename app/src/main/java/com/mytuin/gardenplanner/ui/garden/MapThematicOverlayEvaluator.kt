package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

data class MapOverlayLegendItem(
    @StringRes val labelRes: Int,
    val swatchHex: String,
)

data class SpaceOverlayVisual(
    val style: ShapeStyle,
    val badge: String?,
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
)

@Suppress("TooManyFunctions")
object MapThematicOverlayEvaluator {
    private const val OPTIMAL_PH_MIN = 5.8
    private const val OPTIMAL_PH_MAX = 7.2
    private const val DRY_MOISTURE_THRESHOLD = 25.0
    private const val WET_MOISTURE_THRESHOLD = 75.0
    private const val RECENT_WATER_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L

    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.FAILED,
            PlantInstanceLifecycle.COMPLETED,
        )

    fun evaluateSpace(
        overlay: MapThematicOverlay,
        space: GrowingSpace,
        context: MapOverlayContext,
        soilEstimator: SoilProfileEstimator,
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
            MapThematicOverlay.PROBLEMS -> evaluateProblems(space, context)
            MapThematicOverlay.EXPERIMENTS -> evaluateExperiments(space, context)
        }
    }

    fun legendFor(overlay: MapThematicOverlay): List<MapOverlayLegendItem> =
        when (overlay) {
            MapThematicOverlay.NONE -> emptyList()
            MapThematicOverlay.SOIL ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_soil_good, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_soil_caution, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_soil_conflict, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.LIGHT ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_light_full, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_light_partial, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_light_shade, MapShapeStyle.overlayCoolStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.WATER ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_water_good, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_water_wet, MapShapeStyle.overlayCoolStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_water_dry, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.ROTATION ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_rotation_clean, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_rotation_repeat, MapShapeStyle.overlayAlertStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
            MapThematicOverlay.PROBLEMS ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_problems_clear, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_problems_minor, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_problems_urgent, MapShapeStyle.overlayAlertStyle.fillColor),
                )
            MapThematicOverlay.EXPERIMENTS ->
                listOf(
                    MapOverlayLegendItem(R.string.map_legend_experiments_active, MapShapeStyle.overlayGoodStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_experiments_other, MapShapeStyle.overlayModerateStyle.fillColor),
                    MapOverlayLegendItem(R.string.map_legend_no_data, MapShapeStyle.overlayUnknownStyle.fillColor),
                )
        }

    private fun evaluateSoil(summary: SpaceConditionSummary): SpaceOverlayVisual {
        val phVal = summary.ph.value
        val texture = summary.soilTexture.value
        return when {
            summary.hasConflict -> SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Soil!")
            phVal != null -> {
                val phBadge = String.format(Locale.US, "pH %.1f", phVal)
                val style =
                    if (phVal in OPTIMAL_PH_MIN..OPTIMAL_PH_MAX && summary.ph.provenance == ValueProvenance.MEASURED) {
                        MapShapeStyle.overlayGoodStyle
                    } else {
                        MapShapeStyle.overlayModerateStyle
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
                SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, "Est.")
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun evaluateLight(summary: SpaceConditionSummary): SpaceOverlayVisual {
        val hours = summary.sunlightHours.value
        val hoursBadge = hours?.let { String.format(Locale.US, "%.1fh", it) }
        return when (summary.lightCondition.value) {
            LightRequirement.FULL_SUN ->
                SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, hoursBadge ?: "Sun")
            LightRequirement.PARTIAL_SHADE,
            LightRequirement.VARIABLE,
            ->
                SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, hoursBadge ?: "Part")
            LightRequirement.FULL_SHADE ->
                SpaceOverlayVisual(MapShapeStyle.overlayCoolStyle, hoursBadge ?: "Shade")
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
            -> SpaceOverlayVisual(MapShapeStyle.overlayCoolStyle, "Slow")
            SoilDrainage.VERY_FAST -> SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Dry")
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
                    act.growingSpaceId == space.id &&
                    (context.nowMillis - act.occurredAt) in 0L..RECENT_WATER_WINDOW_MS
            }
        return when {
            wateredRecently -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Watered")
            drainage == SoilDrainage.MODERATE || drainage == SoilDrainage.FAST ->
                SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Drain ok")
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun evaluateRotation(
        space: GrowingSpace,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val spaceInstances = context.activeInstances.filter { it.growingSpaceId == space.id }
        val currentFamilies =
            spaceInstances
                .filter { it.lifecycle !in PAST_LIFECYCLES }
                .mapNotNull { inst ->
                    context.plantMap[inst.plantId]
                        ?.family
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                }
        val pastFamilies =
            spaceInstances
                .filter { it.lifecycle in PAST_LIFECYCLES }
                .mapNotNull { inst ->
                    context.plantMap[inst.plantId]
                        ?.family
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                }
        val repeated = currentFamilies.firstOrNull { family -> pastFamilies.any { it.equals(family, ignoreCase = true) } }
        return when {
            repeated != null -> SpaceOverlayVisual(MapShapeStyle.overlayAlertStyle, "Repeat: $repeated")
            currentFamilies.isNotEmpty() -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, currentFamilies.first())
            pastFamilies.isNotEmpty() -> SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "Past: ${pastFamilies.first()}")
            else -> SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
    }

    private fun evaluateProblems(
        space: GrowingSpace,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val plantIdsInSpace =
            context.activeInstances
                .filter { it.growingSpaceId == space.id }
                .mapTo(HashSet()) { it.id }
        val openProblems =
            context.problems.filter { prob ->
                (prob.recordStatus == null || prob.recordStatus == RecordStatus.ACTIVE) &&
                    prob.status != ProblemStatus.RESOLVED &&
                    (prob.growingSpaceId == space.id || (prob.plantInstanceId != null && prob.plantInstanceId in plantIdsInSpace))
            }
        if (openProblems.isEmpty()) {
            val hasPlants = plantIdsInSpace.isNotEmpty()
            return SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, if (hasPlants) "Clear" else null)
        }
        val urgent =
            openProblems.size > 1 ||
                openProblems.any { it.severity == ProblemSeverity.MAJOR || it.severity == ProblemSeverity.CRITICAL }
        val badge = if (openProblems.size == 1) "1 issue" else "${openProblems.size} issues"
        return SpaceOverlayVisual(
            style = if (urgent) MapShapeStyle.overlayAlertStyle else MapShapeStyle.overlayModerateStyle,
            badge = badge,
        )
    }

    private fun evaluateExperiments(
        space: GrowingSpace,
        context: MapOverlayContext,
    ): SpaceOverlayVisual {
        val spaceIdsByLink = resolveSpaceExperiments(context)
        val matched =
            context.experiments.filter { exp -> exp.id in spaceIdsByLink[space.id].orEmpty() }
        if (matched.isEmpty()) {
            return SpaceOverlayVisual(MapShapeStyle.overlayUnknownStyle, null)
        }
        val activeCount = matched.count { it.status == ExperimentStatus.ACTIVE }
        return if (activeCount > 0) {
            SpaceOverlayVisual(MapShapeStyle.overlayGoodStyle, "$activeCount exp")
        } else {
            SpaceOverlayVisual(MapShapeStyle.overlayModerateStyle, "${matched.size} exp")
        }
    }

    private fun resolveSpaceExperiments(context: MapOverlayContext): Map<String, Set<String>> {
        val activitySpace = context.activities.associate { it.id to it.growingSpaceId }
        val observationSpace = context.observations.associate { it.id to it.growingSpaceId }
        val measurementSpace = context.measurements.associate { it.id to it.growingSpaceId }
        val result = mutableMapOf<String, MutableSet<String>>()
        context.experimentLinks.forEach { link ->
            val spaceId =
                when (link.linkedType) {
                    ExperimentLinkType.ACTIVITY -> activitySpace[link.linkedId]
                    ExperimentLinkType.OBSERVATION -> observationSpace[link.linkedId]
                    ExperimentLinkType.MEASUREMENT -> measurementSpace[link.linkedId]
                    ExperimentLinkType.PLAN,
                    ExperimentLinkType.RECOMMENDATION,
                    -> null
                } ?: return@forEach
            result.getOrPut(spaceId) { mutableSetOf() }.add(link.experimentId)
        }
        return result
    }
}
