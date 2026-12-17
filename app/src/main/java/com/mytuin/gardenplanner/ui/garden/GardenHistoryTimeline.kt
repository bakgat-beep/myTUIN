package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.sin

/**
 * Immutable timeline of garden history (Step 9i + V1 planting history).
 *
 * Pure logic. No Android, no Compose, no MapLibre. Consumes domain
 * history rows and planting windows to produce MapShape values and
 * active plantings at a requested instant.
 */
class GardenHistoryTimeline private constructor(
    val minTime: Long,
    val maxTime: Long,
    val hasAnyHistory: Boolean,
    val viewport: MapViewport,
    private val spaceSnapshots: List<GrowingSpaceHistorySnapshot>,
    private val objectSnapshots: List<SpatialObjectHistorySnapshot>,
    private val plantingSnapshots: List<PlantingHistorySnapshot>,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val yearMilestones: List<Pair<Int, Long>> = buildYearMilestones(minTime, maxTime, zoneId)

    private val spaceNamesById: Map<String, String> =
        spaceSnapshots.associate { it.id to it.name }.filterValues { it.isNotBlank() }

    /**
     * The shapes (including historical plant pins) that existed at [t], without clamping.
     */
    fun shapesAt(t: Long): List<MapShape> {
        val result = mutableListOf<MapShape>()
        val spaceGeometryById = mutableMapOf<String, Geometry>()
        spaceSnapshots.forEach { snapshot ->
            if (t < snapshot.createdAt) return@forEach
            if (snapshot.isArchived && snapshot.archivedAt != null && t >= snapshot.archivedAt) return@forEach
            val geometry = spaceGeometryAt(snapshot, t) ?: return@forEach
            spaceGeometryById[snapshot.id] = geometry
            result +=
                MapShape(
                    id = snapshot.id,
                    kind = MapShapeKind.GrowingSpace(snapshot.type, name = snapshot.name),
                    geometry = geometry,
                )
        }
        objectSnapshots.forEach { snapshot ->
            if (t < snapshot.createdAt) return@forEach
            if (snapshot.isArchived && snapshot.archivedAt != null && t >= snapshot.archivedAt) return@forEach
            val geometry = objectGeometryAt(snapshot, t)
            result +=
                MapShape(
                    id = snapshot.id,
                    kind = MapShapeKind.SpatialObject(snapshot.type, name = snapshot.name),
                    geometry = geometry,
                )
        }
        result += plantShapesAt(t, spaceGeometryById)
        return result
    }

    /**
     * Plantings that were planned or growing at instant [t].
     */
    fun plantingsAt(t: Long): List<HistoricalPlantingEntry> =
        plantingSnapshots
            .filter { p -> isPlantingActiveAt(p, t) }
            .map { p ->
                val resolvedSpaceId = plantingSpaceIdAt(p, t)
                val resolvedSpaceName =
                    resolvedSpaceId?.let { id ->
                        spaceNamesById[id] ?: if (id == p.currentSpaceId) p.currentSpaceName else null
                    }
                HistoricalPlantingEntry(
                    id = p.id,
                    plantName = p.plantName,
                    cultivarName = p.cultivarName,
                    growingSpaceId = resolvedSpaceId,
                    growingSpaceName = resolvedSpaceName,
                    isPlanned = p.isPlanned,
                    lifecycle = p.lifecycle,
                    dateSummary = p.dateSummary,
                    lifecycleIsCurrent = t < maxTime && p.lifecycle != null,
                    cultivarIsCurrent = t < maxTime && p.cultivarName != null,
                )
            }

    private fun plantShapesAt(
        t: Long,
        spaceGeometryById: Map<String, Geometry>,
    ): List<MapShape> {
        val indexInSpace = mutableMapOf<String, Int>()
        return plantingSnapshots
            .filter { isPlantingActiveAt(it, t) }
            .mapNotNull { p ->
                val spaceId = plantingSpaceIdAt(p, t)
                val geom =
                    plantingGeometryAt(p, t)
                        ?: spaceId?.let { id ->
                            val idx = indexInSpace.getOrPut(id) { 0 }
                            indexInSpace[id] = idx + 1
                            spaceGeometryById[id]?.let { spaceGeom -> markerInSpaceGeometry(spaceGeom, idx) }
                        }
                        ?: return@mapNotNull null
                MapShape(
                    id = "hist_plant_${p.id}",
                    kind =
                        MapShapeKind.Plant(
                            plantName = p.plantName,
                            isPlanned = p.isPlanned,
                            growingSpaceId = spaceId,
                            plantId = p.plantId,
                            canonicalPlantName = p.canonicalPlantName,
                            plantFamily = p.plantFamily,
                        ),
                    geometry = geom,
                )
            }
    }

    private fun isPlantingActiveAt(
        p: PlantingHistorySnapshot,
        t: Long,
    ): Boolean = t >= p.activeFromMillis && (p.activeUntilMillis == null || t <= p.activeUntilMillis)

    private fun plantingSpaceIdAt(
        p: PlantingHistorySnapshot,
        t: Long,
    ): String? {
        val row = p.locationHistory.firstOrNull { t >= it.validFrom && t < it.validTo }
        return if (row != null) row.growingSpaceId else p.currentSpaceId
    }

    private fun plantingGeometryAt(
        p: PlantingHistorySnapshot,
        t: Long,
    ): Geometry? {
        val row = p.locationHistory.firstOrNull { t >= it.validFrom && t < it.validTo }
        return if (row != null) row.geometry else p.currentGeometry
    }

    private fun spaceGeometryAt(
        snapshot: GrowingSpaceHistorySnapshot,
        t: Long,
    ): Geometry? {
        val row = snapshot.history.firstOrNull { t >= it.validFrom && t < it.validTo }
        return if (row != null) row.geometry else snapshot.currentGeometry
    }

    private fun objectGeometryAt(
        snapshot: SpatialObjectHistorySnapshot,
        t: Long,
    ): Geometry {
        val row = snapshot.history.firstOrNull { t >= it.validFrom && t < it.validTo }
        return row?.geometry ?: snapshot.currentGeometry
    }

    companion object {
        private const val GOLDEN_ANGLE_RAD = 2.399963229728653
        private const val PIN_SPIRAL_STEP_METRES = 0.22
        private const val YEAR_MIDPOINT_MONTH = 6
        private const val YEAR_MIDPOINT_DAY = 15

        /**
         * Returns null if no entity has ever had a geometry to render.
         */
        fun build(
            now: Long,
            spaces: List<GrowingSpaceHistorySnapshot>,
            objects: List<SpatialObjectHistorySnapshot>,
            plantings: List<PlantingHistorySnapshot> = emptyList(),
            zoneId: ZoneId = ZoneOffset.UTC,
        ): GardenHistoryTimeline? {
            val allShapesAcrossTime = buildAllShapesAcrossTime(spaces, objects, plantings)
            if (allShapesAcrossTime.isEmpty()) return null
            val earliest =
                (spaces.map { it.createdAt } + objects.map { it.createdAt } + plantings.map { it.activeFromMillis })
                    .minOrNull()
                    ?: return null
            val maxTime = maxOf(now, earliest)
            val hasHistory =
                spaces.any { it.history.isNotEmpty() } ||
                    objects.any { it.history.isNotEmpty() } ||
                    plantings.isNotEmpty()
            return GardenHistoryTimeline(
                minTime = earliest,
                maxTime = maxTime,
                hasAnyHistory = hasHistory,
                viewport = MapViewport.union(allShapesAcrossTime),
                spaceSnapshots = spaces,
                objectSnapshots = objects,
                plantingSnapshots = plantings,
                zoneId = zoneId,
            )
        }

        private fun buildYearMilestones(
            minTime: Long,
            maxTime: Long,
            zoneId: ZoneId,
        ): List<Pair<Int, Long>> {
            val startYear = Instant.ofEpochMilli(minTime).atZone(zoneId).year
            val endYear = Instant.ofEpochMilli(maxTime).atZone(zoneId).year
            if (endYear <= startYear) return emptyList()
            val seenMillis = mutableSetOf<Long>()
            return (startYear..endYear).mapNotNull { year ->
                val midYearMillis =
                    Instant
                        .from(
                            java.time.LocalDate
                                .of(year, YEAR_MIDPOINT_MONTH, YEAR_MIDPOINT_DAY)
                                .atStartOfDay(zoneId),
                        ).toEpochMilli()
                if (midYearMillis < minTime || midYearMillis > maxTime) return@mapNotNull null
                if (!seenMillis.add(midYearMillis)) return@mapNotNull null
                year to midYearMillis
            }
        }

        private const val MAX_NUDGE_STEPS = 4
        private const val NUDGE_DENOMINATOR = 5.0

        private fun markerInSpaceGeometry(
            geometry: Geometry,
            index: Int,
        ): Geometry.Point? {
            val center = MapEditorGeometryOps.centroidOf(geometry) ?: return null
            if (index == 0) return Geometry.Point(center)
            val angle = index * GOLDEN_ANGLE_RAD
            val radius = PIN_SPIRAL_STEP_METRES * kotlin.math.sqrt(index.toDouble())
            val candidate = Coordinate(center.x + radius * cos(angle), center.y + radius * sin(angle))
            val point =
                if (MapEditorGeometryOps.containsPoint(geometry, candidate)) {
                    candidate
                } else {
                    nudgeInsideSpace(geometry, center, candidate) ?: center
                }
            return Geometry.Point(point)
        }

        private fun nudgeInsideSpace(
            geometry: Geometry,
            center: Coordinate,
            candidate: Coordinate,
        ): Coordinate? =
            (1..MAX_NUDGE_STEPS)
                .map { step ->
                    val factor = 1.0 - (step / NUDGE_DENOMINATOR)
                    Coordinate(
                        center.x + (candidate.x - center.x) * factor,
                        center.y + (candidate.y - center.y) * factor,
                    )
                }.firstOrNull { MapEditorGeometryOps.containsPoint(geometry, it) }

        private fun buildAllShapesAcrossTime(
            spaces: List<GrowingSpaceHistorySnapshot>,
            objects: List<SpatialObjectHistorySnapshot>,
            plantings: List<PlantingHistorySnapshot>,
        ): List<MapShape> {
            val result = mutableListOf<MapShape>()
            spaces.forEach { snapshot ->
                snapshot.currentGeometry?.let {
                    result += MapShape(snapshot.id, MapShapeKind.GrowingSpace(snapshot.type, name = snapshot.name), it)
                }
                snapshot.history.forEach { row ->
                    row.geometry?.let {
                        result += MapShape(snapshot.id, MapShapeKind.GrowingSpace(snapshot.type, name = snapshot.name), it)
                    }
                }
            }
            objects.forEach { snapshot ->
                result += MapShape(snapshot.id, MapShapeKind.SpatialObject(snapshot.type, name = snapshot.name), snapshot.currentGeometry)
                snapshot.history.forEach { row ->
                    result += MapShape(snapshot.id, MapShapeKind.SpatialObject(snapshot.type, name = snapshot.name), row.geometry)
                }
            }
            plantings.forEach { p ->
                val kind =
                    MapShapeKind.Plant(
                        plantName = p.plantName,
                        isPlanned = p.isPlanned,
                        growingSpaceId = p.currentSpaceId,
                        plantId = p.plantId,
                        canonicalPlantName = p.canonicalPlantName,
                        plantFamily = p.plantFamily,
                    )
                p.currentGeometry?.let {
                    result += MapShape(id = "hist_plant_${p.id}", kind = kind, geometry = it)
                }
                p.locationHistory.forEach { row ->
                    row.geometry?.let {
                        result += MapShape(id = "hist_plant_${p.id}", kind = kind, geometry = it)
                    }
                }
            }
            return result
        }
    }
}

data class GrowingSpaceHistorySnapshot(
    val id: String,
    val type: GrowingSpaceType,
    val createdAt: Long,
    val currentGeometry: Geometry?,
    val history: List<GrowingSpaceHistory>,
    val name: String = "",
    val isArchived: Boolean = false,
    val archivedAt: Long? = null,
)

data class SpatialObjectHistorySnapshot(
    val id: String,
    val type: InfrastructureType,
    val createdAt: Long,
    val currentGeometry: Geometry,
    val history: List<SpatialObjectHistory>,
    val name: String = "",
    val isArchived: Boolean = false,
    val archivedAt: Long? = null,
)

data class PlantingHistorySnapshot(
    val id: String,
    val plantName: String,
    val cultivarName: String?,
    val activeFromMillis: Long,
    val activeUntilMillis: Long?,
    val isPlanned: Boolean,
    val currentSpaceId: String?,
    val currentSpaceName: String?,
    val currentGeometry: Geometry?,
    val locationHistory: List<PlantInstanceHistory>,
    val lifecycle: PlantInstanceLifecycle?,
    val dateSummary: String?,
    val plantId: String? = null,
    val canonicalPlantName: String? = null,
    val plantFamily: String? = null,
)

data class HistoricalPlantingEntry(
    val id: String,
    val plantName: String,
    val cultivarName: String?,
    val growingSpaceId: String?,
    val growingSpaceName: String?,
    val isPlanned: Boolean,
    val lifecycle: PlantInstanceLifecycle?,
    val dateSummary: String?,
    val lifecycleIsCurrent: Boolean = false,
    val cultivarIsCurrent: Boolean = false,
)
