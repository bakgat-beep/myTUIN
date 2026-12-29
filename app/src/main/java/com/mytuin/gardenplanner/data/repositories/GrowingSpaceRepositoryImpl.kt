package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.mytuin.gardenplanner.data.dao.AreaDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceHistoryDao
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.entities.GrowingSpaceHistoryEntity
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GrowingSpaceRepositoryImpl
    @Inject
    constructor(
        private val db: GardenDatabase,
        private val growingSpaceDao: GrowingSpaceDao,
        private val growingSpaceHistoryDao: GrowingSpaceHistoryDao,
        private val idGenerator: IdGenerator,
        private val gardenDao: GardenDao,
        private val areaDao: AreaDao,
    ) : GrowingSpaceRepository {
        override fun observeGrowingSpacesInGarden(
            gardenId: String,
            includeArchived: Boolean,
        ): Flow<List<GrowingSpace>> {
            val source =
                if (includeArchived) {
                    growingSpaceDao.observeAllForGarden(gardenId)
                } else {
                    growingSpaceDao.observeActiveForGarden(gardenId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observeGrowingSpace(id: String): Flow<GrowingSpace?> = growingSpaceDao.observeById(id).map { it?.toDomain() }

        override suspend fun getGrowingSpace(id: String): GrowingSpace? = growingSpaceDao.getById(id)?.toDomain()

        override suspend fun getExistingIds(ids: Collection<String>): Set<String> {
            if (ids.isEmpty()) return emptySet()
            val result = HashSet<String>()
            ids.distinct().chunked(500).forEach { chunk ->
                result.addAll(growingSpaceDao.getExistingIds(chunk))
            }
            return result
        }

        override suspend fun insert(growingSpace: GrowingSpace) {
            requireGardenExists(growingSpace.gardenId)
            growingSpace.areaId?.let { requireAreaInGarden(it, growingSpace.gardenId) }
            try {
                growingSpaceDao.insert(growingSpace.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "growing_space",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun updateGeometry(
            id: String,
            newGeometry: Geometry?,
            effectiveAt: Long,
            reason: String?,
            preserveDimensions: Boolean,
        ) {
            db.withTransaction {
                val current =
                    growingSpaceDao.getById(id)
                        ?: throw NotFoundError("GrowingSpace", id)

                val previousHistory = growingSpaceHistoryDao.getLatestForSpace(id)
                val validFrom = previousHistory?.valid_to ?: current.created_at

                growingSpaceHistoryDao.insert(
                    GrowingSpaceHistoryEntity(
                        id = idGenerator.newGrowingSpaceHistoryId(),
                        growing_space_id = current.id,
                        geometry_type = current.geometry_type,
                        geometry_data = current.geometry_data,
                        length = current.length,
                        width = current.width,
                        height = current.height,
                        diameter = current.diameter,
                        area = current.area,
                        volume = current.volume,
                        valid_from = validFrom,
                        valid_to = effectiveAt,
                        recorded_at = effectiveAt,
                        reason = reason,
                    ),
                )

                val encodedGeometry = newGeometry?.let { GeometryGeoJson.encode(it) }
                if (preserveDimensions) {
                    growingSpaceDao.updateGeometry(
                        id = id,
                        geometryType = newGeometry?.geometryType,
                        geometryData = encodedGeometry,
                        updatedAt = effectiveAt,
                    )
                } else {
                    val dims = newGeometry?.let(GeometryDimensionsCalculator::computeDimensions)
                    val wasPolygon = current.geometry_type == GeometryType.POLYGON
                    val updated =
                        computeUpdatedDimensions(
                            current = current,
                            newGeometry = newGeometry,
                            dims = dims,
                            wasPolygon = wasPolygon,
                        )

                    growingSpaceDao.updateGeometryAndDimensions(
                        id = id,
                        geometryType = newGeometry?.geometryType,
                        geometryData = encodedGeometry,
                        length = updated.length,
                        width = updated.width,
                        diameter = updated.diameter,
                        area = updated.area,
                        volume = updated.volume,
                        updatedAt = effectiveAt,
                    )
                }
            }
        }

        override suspend fun revertGeometryWithoutHistory(
            id: String,
            geometry: Geometry?,
            updatedAt: Long,
            lengthMetres: Double?,
            widthMetres: Double?,
            diameterMetres: Double?,
            areaSquareMetres: Double?,
            volumeCubicMetres: Double?,
            preserveDimensions: Boolean,
        ) {
            val rows =
                if (preserveDimensions) {
                    growingSpaceDao.updateGeometry(
                        id = id,
                        geometryType = geometry?.geometryType,
                        geometryData = geometry?.let { GeometryGeoJson.encode(it) },
                        updatedAt = updatedAt,
                    )
                } else {
                    growingSpaceDao.updateGeometryAndDimensions(
                        id = id,
                        geometryType = geometry?.geometryType,
                        geometryData = geometry?.let { GeometryGeoJson.encode(it) },
                        length = lengthMetres,
                        width = widthMetres,
                        diameter = diameterMetres,
                        area = areaSquareMetres,
                        volume = volumeCubicMetres,
                        updatedAt = updatedAt,
                    )
                }
            if (rows == 0) {
                throw NotFoundError("GrowingSpace", id)
            }
        }

        override suspend fun updateFields(
            id: String,
            fields: GrowingSpaceFields,
            updatedAt: Long,
        ) {
            db.withTransaction {
                val existing =
                    growingSpaceDao.getById(id)
                        ?: throw NotFoundError("GrowingSpace", id)
                fields.areaId?.let { requireAreaInGarden(it, existing.garden_id) }
                val rows =
                    growingSpaceDao.updateFields(
                        id = id,
                        name = fields.name,
                        spaceType = fields.spaceType,
                        description = fields.description,
                        notes = fields.notes,
                        length = fields.lengthMetres,
                        width = fields.widthMetres,
                        height = fields.heightMetres,
                        diameter = fields.diameterMetres,
                        area = fields.areaSquareMetres,
                        volume = fields.volumeCubicMetres,
                        areaId = fields.areaId,
                        updatedAt = updatedAt,
                    )
                if (rows == 0) {
                    throw NotFoundError("GrowingSpace", id)
                }
            }
        }

        override suspend fun archive(
            id: String,
            archivedAt: Long,
        ) {
            val rows = growingSpaceDao.updateStatus(id, RecordStatus.ARCHIVED, archivedAt)
            if (rows == 0) {
                throw NotFoundError("GrowingSpace", id)
            }
        }

        override suspend fun restore(
            id: String,
            restoredAt: Long,
        ) {
            val rows = growingSpaceDao.updateStatus(id, RecordStatus.ACTIVE, restoredAt)
            if (rows == 0) {
                throw NotFoundError("GrowingSpace", id)
            }
        }

        private suspend fun requireGardenExists(gardenId: String) {
            gardenDao.getById(gardenId)
                ?: throw ValidationError(
                    field = "garden_id",
                    reason = "Garden does not exist: $gardenId",
                )
        }

        private suspend fun requireAreaInGarden(
            areaId: String,
            gardenId: String,
        ) {
            val area =
                areaDao.getById(areaId)
                    ?: throw ValidationError(
                        field = "area_id",
                        reason = "Area does not exist: $areaId",
                    )
            if (area.garden_id != gardenId) {
                throw ValidationError(
                    field = "area_id",
                    reason = "Area $areaId belongs to a different garden",
                )
            }
        }

        private fun computeUpdatedDimensions(
            current: com.mytuin.gardenplanner.data.entities.GrowingSpaceEntity,
            newGeometry: Geometry?,
            dims: com.mytuin.gardenplanner.domain.model.garden.ComputedDimensions?,
            wasPolygon: Boolean,
        ): UpdatedDimensions =
            when (newGeometry) {
                null -> UpdatedDimensions(current.length, current.width, current.diameter, current.area, current.volume)
                is Geometry.Polygon -> computePolygonUpdatedDimensions(current, newGeometry, dims)
                is Geometry.LineString ->
                    nonPolygonDimensions(current, dims?.lengthMetres ?: current.length, diameter = null, wasPolygon = wasPolygon)
                is Geometry.Point ->
                    nonPolygonDimensions(
                        current = current,
                        length = if (wasPolygon) null else current.length,
                        diameter = current.diameter,
                        wasPolygon = wasPolygon,
                    )
            }

        private fun computePolygonUpdatedDimensions(
            current: com.mytuin.gardenplanner.data.entities.GrowingSpaceEntity,
            newGeometry: Geometry.Polygon,
            dims: com.mytuin.gardenplanner.domain.model.garden.ComputedDimensions?,
        ): UpdatedDimensions {
            val newArea = dims?.areaSquareMetres ?: current.area
            val height = current.height
            val previousDerivedVolume = if (current.area != null && height != null) current.area * height else null
            val volumeWasDerived =
                current.volume == null ||
                    (previousDerivedVolume != null && abs(current.volume - previousDerivedVolume) <= VOLUME_MATCH_EPSILON)
            val newVolume =
                if (volumeWasDerived && newArea != null && height != null) newArea * height else current.volume
            val newDiameter = GeometryDimensionsCalculator.approximateDiameterMetres(newGeometry.ring) ?: current.diameter
            return UpdatedDimensions(
                length = dims?.lengthMetres ?: current.length,
                width = dims?.widthMetres ?: current.width,
                diameter = newDiameter,
                area = newArea,
                volume = newVolume,
            )
        }

        private fun nonPolygonDimensions(
            current: com.mytuin.gardenplanner.data.entities.GrowingSpaceEntity,
            length: Double?,
            diameter: Double?,
            wasPolygon: Boolean,
        ): UpdatedDimensions =
            UpdatedDimensions(
                length = length,
                width = if (wasPolygon) null else current.width,
                diameter = diameter,
                area = if (wasPolygon) null else current.area,
                volume = if (wasPolygon) null else current.volume,
            )

        private data class UpdatedDimensions(
            val length: Double?,
            val width: Double?,
            val diameter: Double?,
            val area: Double?,
            val volume: Double?,
        )

        private companion object {
            const val VOLUME_MATCH_EPSILON = 1e-4
        }
    }
