package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus

internal data class MapBaseData(
    val areas: List<Area>,
    val objects: List<SpatialObject>,
    val spaces: List<GrowingSpace>,
    val instances: List<PlantInstance>,
    val plants: List<Plant>,
    val cultivars: List<Cultivar>,
    val temporalFacts: List<PlantTemporalFact>,
    val multiValues: List<PlantMultiValue>,
    val numericFacts: List<PlantNumericFact>,
    val cultivarOverrides: List<CultivarTraitOverride>,
    val rotationGroups: List<RotationGroup>,
)

internal data class MapOverlayData(
    val measurements: List<Measurement>,
    val observations: List<Observation>,
    val soilRecords: List<SoilRecord>,
    val activities: List<Activity>,
    val problems: List<Problem>,
    val experiments: List<Experiment>,
    val experimentLinks: List<ExperimentLink>,
    val plantHistoryBySpaceId: Map<String, List<PlantInstanceHistory>>,
    val planTargets: List<PlanTarget> = emptyList(),
    val recommendations: List<Recommendation> = emptyList(),
    val suitabilityBySpaceId: Map<String, RecommendationStatus> = emptyMap(),
)

internal data class MapPlantCatalogData(
    val plants: List<Plant>,
    val cultivars: List<Cultivar>,
    val temporalFacts: List<PlantTemporalFact>,
    val multiValues: List<PlantMultiValue>,
    val numericFacts: List<PlantNumericFact>,
    val cultivarOverrides: List<CultivarTraitOverride>,
    val rotationGroups: List<RotationGroup>,
)

internal object MapShapeBuilder {
    val PAST_LIFECYCLES: Set<PlantInstanceLifecycle> =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.FAILED,
            PlantInstanceLifecycle.COMPLETED,
        )

    fun tagInstancesFor(
        activeInstances: List<PlantInstance>,
        filters: MapFilterState,
    ): List<PlantInstance> = activeInstances.filter { isLifecycleEnabled(it.lifecycle, filters) }

    fun buildFilterTagMaps(
        spaces: List<GrowingSpace>,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        seasonMatchByPlantId: Map<String, MapSeasonMatch>,
        spatialObjects: List<SpatialObject> = emptyList(),
    ): Pair<Map<String, List<SpacePlantFilterTag>>, Map<String, List<SpacePlantFilterTag>>> {
        val spacesById = spaces.associateBy { it.id }
        val objectsById = spatialObjects.associateBy { it.id }
        val tagsBySpaceId =
            activeInstances
                .filter { it.growingSpaceId != null }
                .groupBy { it.growingSpaceId.orEmpty() }
                .mapValues { (_, list) ->
                    list.map { MapFilterMetadataBuilder.tagForInstance(it, plantMap, seasonMatchByPlantId) }
                }
        val tagsByAreaId =
            activeInstances
                .mapNotNull { instance ->
                    val areaId =
                        instance.growingSpaceId?.let { spacesById[it]?.areaId }
                            ?: instance.spatialObjectId?.let { objectsById[it]?.areaId }
                            ?: return@mapNotNull null
                    areaId to MapFilterMetadataBuilder.tagForInstance(instance, plantMap, seasonMatchByPlantId)
                }.groupBy({ it.first }, { it.second })
        return tagsBySpaceId to tagsByAreaId
    }

    @Suppress("LongParameterList")
    fun buildOverlayContext(
        garden: Garden,
        nowMillis: Long,
        overlay: MapOverlayData,
        base: MapBaseData,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
    ): MapOverlayContext {
        val numericFactsByPlantId = base.numericFacts.groupBy { it.plantId }
        val fallbackSpacingCmByPlantId =
            numericFactsByPlantId
                .mapNotNull { (plantId, facts) ->
                    val fact = facts.firstOrNull { it.factKind == PlantNumericFactKind.SPACING } ?: return@mapNotNull null
                    val resolvedCm = BedCapacityCalculator.resolvePrimaryFactCentimetres(fact) ?: return@mapNotNull null
                    plantId to resolvedCm
                }.toMap()
        return MapOverlayContext(
            hemisphere = garden.effectiveHemisphere(),
            nowMillis = nowMillis,
            measurements = overlay.measurements,
            observations = overlay.observations,
            soilRecords = overlay.soilRecords,
            activities = overlay.activities,
            activeInstances = activeInstances,
            plantMap = plantMap,
            problems = overlay.problems,
            experiments = overlay.experiments,
            experimentLinks = overlay.experimentLinks,
            zoneId = garden.resolvedZoneId(),
            allInstances = base.instances,
            spatialObjects = base.objects,
            allSpaces = base.spaces,
            multiValuesByPlantId = base.multiValues.groupBy { it.plantId },
            numericFactsByPlantId = numericFactsByPlantId,
            cultivarsById = base.cultivars.associateBy { it.id },
            cultivarOverridesById = base.cultivarOverrides.associateBy { it.cultivarId },
            fallbackSpacingCmByPlantId = fallbackSpacingCmByPlantId,
            plantHistoryBySpaceId = overlay.plantHistoryBySpaceId,
            rotationGroupsById = base.rotationGroups.associateBy { it.id },
            planTargets = overlay.planTargets,
            recommendations = overlay.recommendations,
            suitabilityBySpaceId = overlay.suitabilityBySpaceId,
        )
    }

    @Suppress("LongParameterList")
    fun buildCombinedShapes(
        base: MapBaseData,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        cultivarMap: Map<String, Cultivar>,
        seasonMatchByPlantId: Map<String, MapSeasonMatch>,
        effectiveFilters: MapFilterState,
        overlayContext: MapOverlayContext,
        tagsBySpaceId: Map<String, List<SpacePlantFilterTag>>,
        tagsByAreaId: Map<String, List<SpacePlantFilterTag>>,
        soilProfileEstimator: SoilProfileEstimator,
    ): List<MapShape> {
        val spaceCountByAreaId =
            base.spaces
                .mapNotNull { it.areaId }
                .groupingBy { it }
                .eachCount()
        return buildBaseShapes(base.areas, base.objects, spaceCountByAreaId, tagsByAreaId) +
            buildSpaceShapes(
                spaces = base.spaces,
                activeInstances = activeInstances,
                plantMap = plantMap,
                filters = effectiveFilters,
                overlayContext = overlayContext,
                tagsBySpaceId = tagsBySpaceId,
                soilProfileEstimator = soilProfileEstimator,
            ) +
            buildPlantShapes(base.spaces, base.objects, activeInstances, plantMap, cultivarMap, seasonMatchByPlantId)
    }

    fun originOf(garden: Garden): Wgs84 {
        val completeness = garden.evaluateLocationCompleteness()
        val lat = garden.latitude
        val lon = garden.longitude
        return if (completeness.hasValidCoordinates && lat != null && lon != null) {
            Wgs84(latitude = lat, longitude = lon)
        } else {
            Wgs84(latitude = MetresToWgs84.FALLBACK_ORIGIN_LAT, longitude = MetresToWgs84.FALLBACK_ORIGIN_LON)
        }
    }

    private fun buildBaseShapes(
        areas: List<Area>,
        objects: List<SpatialObject>,
        spaceCountByAreaId: Map<String, Int>,
        tagsByAreaId: Map<String, List<SpacePlantFilterTag>>,
    ): List<MapShape> =
        areas.mapNotNull { area ->
            area.geometry?.let { geom ->
                MapShape(
                    id = area.id,
                    kind =
                        MapShapeKind.Area(
                            name = area.name,
                            areaType = area.areaType,
                            description = area.description,
                            spaceCount = spaceCountByAreaId[area.id] ?: 0,
                            containedPlantTags = tagsByAreaId[area.id].orEmpty(),
                        ),
                    geometry = geom,
                )
            }
        } +
            objects.map { obj ->
                MapShape(
                    id = obj.id,
                    kind = MapShapeKind.SpatialObject(obj.objectType, obj.name.orEmpty(), areaId = obj.areaId),
                    geometry = obj.geometry,
                )
            }

    @Suppress("LongParameterList")
    private fun buildSpaceShapes(
        spaces: List<GrowingSpace>,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        filters: MapFilterState,
        overlayContext: MapOverlayContext,
        tagsBySpaceId: Map<String, List<SpacePlantFilterTag>>,
        soilProfileEstimator: SoilProfileEstimator,
    ): List<MapShape> {
        val visibleInstances = activeInstances.filter { isLifecycleEnabled(it.lifecycle, filters) }
        val instancesBySpaceId = visibleInstances.groupBy { it.growingSpaceId }
        val overlayVisuals =
            MapThematicOverlayEvaluator.evaluateSpaces(
                overlay = filters.activeOverlay,
                spaces = spaces,
                context = overlayContext,
                soilEstimator = soilProfileEstimator,
            )
        return spaces.mapNotNull { space ->
            val geometry = space.geometry ?: return@mapNotNull null
            val spaceInstances = instancesBySpaceId[space.id].orEmpty()
            val crops =
                spaceInstances.map { instance ->
                    val name = instance.name ?: plantMap[instance.plantId]?.canonicalName.orEmpty()
                    val qty = instance.quantity?.let { " ($it)" } ?: ""
                    "$name$qty"
                }
            val totalPlantCount = spaceInstances.sumOf { (it.quantity ?: 1).coerceAtLeast(1) }
            val visual = overlayVisuals[space.id]
            MapShape(
                id = space.id,
                kind =
                    MapShapeKind.GrowingSpace(
                        type = space.spaceType,
                        plantNames = crops,
                        name = space.name,
                        thematicStyle = visual?.style,
                        overlayBadge = visual?.badge,
                        overlayBadgeRes = visual?.badgeRes,
                        overlayBadgeArgs = visual?.badgeArgs.orEmpty(),
                        areaId = space.areaId,
                        containedPlantTags = tagsBySpaceId[space.id].orEmpty(),
                        totalPlantCount = totalPlantCount,
                    ),
                geometry = geometry,
            )
        }
    }

    @Suppress("LongParameterList")
    private fun buildPlantShapes(
        spaces: List<GrowingSpace>,
        spatialObjects: List<SpatialObject>,
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        cultivarMap: Map<String, Cultivar>,
        seasonMatchByPlantId: Map<String, MapSeasonMatch>,
    ): List<MapShape> {
        val spacesById = spaces.associateBy { it.id }
        val objectsById = spatialObjects.associateBy { it.id }
        val slotPeersBySpace =
            activeInstances
                .filter { it.growingSpaceId != null }
                .groupBy { it.growingSpaceId.orEmpty() }
                .mapValues { (_, list) -> list.sortedWith(compareBy({ it.createdAt }, { it.id })) }

        return activeInstances.mapNotNull { instance ->
            val geom =
                instance.geometry ?: computeDistributedPlacement(instance, spaces, slotPeersBySpace)
                    ?: return@mapNotNull null
            val plant = plantMap[instance.plantId]
            val cultivar = instance.cultivarId?.let { cultivarMap[it] }
            val areaId =
                instance.growingSpaceId?.let { spacesById[it]?.areaId }
                    ?: instance.spatialObjectId?.let { objectsById[it]?.areaId }
            val spaceGeom = instance.growingSpaceId?.let { spacesById[it]?.geometry }
            val qty = instance.quantity ?: 1
            val spreadPoints =
                if (qty > 1) {
                    val anchor = MapEditorGeometryOps.centroidOf(geom)
                    val targetGeom = if (instance.geometry != null) geom else (spaceGeom ?: geom)
                    MapBedLayoutHelper.distributeUnits(
                        geometry = targetGeom,
                        quantity = qty,
                        centerOverride = anchor,
                    )
                } else {
                    emptyList()
                }
            MapShape(
                id = instance.id,
                kind =
                    MapShapeKind.Plant(
                        plantName = formatPlantLabel(instance, plant),
                        isPlanned = instance.lifecycle == PlantInstanceLifecycle.PLANNED,
                        isHistorical = instance.lifecycle in PAST_LIFECYCLES,
                        growingSpaceId = instance.growingSpaceId,
                        spatialObjectId = instance.spatialObjectId,
                        areaId = areaId,
                        plantId = instance.plantId,
                        canonicalPlantName = plant?.canonicalName,
                        plantFamily = plant?.family,
                        cultivarId = instance.cultivarId,
                        cultivarName = cultivar?.name,
                        seasonMatch = seasonMatchByPlantId[instance.plantId] ?: MapSeasonMatch.NONE,
                        quantity = instance.quantity,
                        plantIconKey = plant?.iconKey,
                        cultivarIconKey = cultivar?.iconKey,
                        instanceIconKey = instance.iconKey,
                        spreadPoints = spreadPoints,
                    ),
                geometry = geom,
            )
        }
    }

    internal fun isLifecycleEnabled(
        lifecycle: PlantInstanceLifecycle?,
        filters: MapFilterState,
    ): Boolean =
        when {
            lifecycle in PAST_LIFECYCLES -> filters.showHistoricalPlants
            lifecycle == PlantInstanceLifecycle.PLANNED -> filters.showPlannedPlants
            else -> filters.showActivePlants
        }

    private fun formatPlantLabel(
        instance: PlantInstance,
        plant: Plant?,
    ): String {
        val baseName = instance.name ?: plant?.canonicalName.orEmpty()
        val qtySuffix = instance.quantity?.takeIf { it > 1 }?.let { " ($it)" } ?: ""
        return "$baseName$qtySuffix"
    }

    private fun computeDistributedPlacement(
        instance: PlantInstance,
        spaces: List<GrowingSpace>,
        slotPeersBySpace: Map<String, List<PlantInstance>>,
    ): Geometry? {
        val spaceId = instance.growingSpaceId ?: return null
        val spaceGeom = spaces.firstOrNull { it.id == spaceId }?.geometry ?: return null
        val peers = slotPeersBySpace[spaceId].orEmpty()
        val index = peers.indexOfFirst { it.id == instance.id }.coerceAtLeast(0)
        val total = peers.size.coerceAtLeast(1)
        return MapBedLayoutHelper.orientedSlotPoint(spaceGeom, index, total)?.let { Geometry.Point(it) }
    }
}
