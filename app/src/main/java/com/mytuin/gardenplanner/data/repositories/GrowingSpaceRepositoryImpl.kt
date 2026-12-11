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
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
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

        override suspend fun insert(growingSpace: GrowingSpace) {
            requireGardenExists(growingSpace.gardenId)
            growingSpace.areaId?.let { requireAreaExists(it) }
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

                val dims = newGeometry?.let(GeometryDimensionsCalculator::computeDimensions)
                val newLength = dims?.lengthMetres ?: current.length
                val newWidth = dims?.widthMetres ?: current.width
                val newArea = dims?.areaSquareMetres ?: current.area
                val newVolume =
                    if (newGeometry is Geometry.Polygon && newArea != null && current.height != null) {
                        newArea * current.height
                    } else {
                        current.volume
                    }

                growingSpaceDao.updateGeometryAndDimensions(
                    id = id,
                    geometryType = newGeometry?.geometryType,
                    geometryData = newGeometry?.let { GeometryGeoJson.encode(it) },
                    length = newLength,
                    width = newWidth,
                    area = newArea,
                    volume = newVolume,
                    updatedAt = effectiveAt,
                )
            }
        }

        override suspend fun revertGeometryWithoutHistory(
            id: String,
            geometry: Geometry?,
            updatedAt: Long,
            lengthMetres: Double?,
            widthMetres: Double?,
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
            fields.areaId?.let { requireAreaExists(it) }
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

        private suspend fun requireAreaExists(areaId: String) {
            areaDao.getById(areaId)
                ?: throw ValidationError(
                    field = "area_id",
                    reason = "Area does not exist: $areaId",
                )
        }
    }
