package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.mytuin.gardenplanner.data.dao.CultivarDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.PlantDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceHistoryDao
import com.mytuin.gardenplanner.data.dao.SpatialObjectDao
import com.mytuin.gardenplanner.data.database.GardenDatabase
import com.mytuin.gardenplanner.data.entities.PlantInstanceHistoryEntity
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstanceLocation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceDetailsUpdate
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * PlantInstance has five foreign keys on insert, so a bare
 * SQLiteConstraintException cannot say which one failed. This
 * implementation pre-checks each optional parent, following the
 * pattern established by SpatialObjectRepositoryImpl and
 * GardenPreferenceRepositoryImpl.
 *
 * updateLocation is the single mutation path for the three location
 * fields. Per DEC-041 it writes the prior location to the companion
 * history table in the same transaction (H2).
 */
class PlantInstanceRepositoryImpl
    @Inject
    constructor(
        private val db: GardenDatabase,
        private val plantInstanceDao: PlantInstanceDao,
        private val plantInstanceHistoryDao: PlantInstanceHistoryDao,
        private val idGenerator: IdGenerator,
        private val gardenDao: GardenDao,
        private val plantDao: PlantDao,
        private val cultivarDao: CultivarDao,
        private val growingSpaceDao: GrowingSpaceDao,
        private val spatialObjectDao: SpatialObjectDao,
    ) : PlantInstanceRepository {
        override fun observePlantInstancesInGarden(
            gardenId: String,
            includeArchived: Boolean,
        ): Flow<List<PlantInstance>> {
            val source =
                if (includeArchived) {
                    plantInstanceDao.observeAllForGarden(gardenId)
                } else {
                    plantInstanceDao.observeActiveForGarden(gardenId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observePlantInstancesInGrowingSpace(
            growingSpaceId: String,
            includeArchived: Boolean,
        ): Flow<List<PlantInstance>> {
            val source =
                if (includeArchived) {
                    plantInstanceDao.observeAllForGrowingSpace(growingSpaceId)
                } else {
                    plantInstanceDao.observeActiveForGrowingSpace(growingSpaceId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observePlantInstance(id: String): Flow<PlantInstance?> = plantInstanceDao.observeById(id).map { it?.toDomain() }

        override suspend fun getPlantInstance(id: String): PlantInstance? = plantInstanceDao.getById(id)?.toDomain()

        override suspend fun getExistingIds(ids: Collection<String>): Set<String> {
            if (ids.isEmpty()) return emptySet()
            val result = HashSet<String>()
            ids.distinct().chunked(500).forEach { chunk ->
                result.addAll(plantInstanceDao.getExistingIds(chunk))
            }
            return result
        }

        override suspend fun insert(plantInstance: PlantInstance) {
            requireGardenExists(plantInstance.gardenId)
            requirePlantExists(plantInstance.plantId)
            plantInstance.cultivarId?.let { requireCultivarForPlant(it, plantInstance.plantId) }
            plantInstance.growingSpaceId?.let { requireGrowingSpaceInGarden(it, plantInstance.gardenId) }
            plantInstance.spatialObjectId?.let { requireSpatialObjectInGarden(it, plantInstance.gardenId) }
            try {
                plantInstanceDao.insert(plantInstance.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "plant_instance",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun updateDetails(
            id: String,
            details: PlantInstanceDetailsUpdate,
            updatedAt: Long,
        ) {
            details.cultivarId?.let { cultivarId ->
                val current =
                    plantInstanceDao.getById(id)
                        ?: throw NotFoundError("PlantInstance", id)
                requireCultivarForPlant(cultivarId, current.plant_id)
            }
            if (details.quantity != null && details.quantity <= 0) {
                throw ValidationError(field = "quantity", reason = "Quantity must be positive")
            }
            val rows =
                plantInstanceDao.updateDetails(
                    id = id,
                    name = details.name,
                    quantity = details.quantity,
                    cultivarId = details.cultivarId,
                    plannedEpochDay =
                        details.plannedDate
                            ?.date
                            ?.toEpochDay()
                            ?.toInt(),
                    plannedTimeOfDayMillis =
                        details.plannedDate
                            ?.time
                            ?.toNanoOfDay()
                            ?.let { (it / NANOS_PER_MILLI).toInt() },
                    plantedEpochDay =
                        details.plantedDate
                            ?.date
                            ?.toEpochDay()
                            ?.toInt(),
                    plantedTimeOfDayMillis =
                        details.plantedDate
                            ?.time
                            ?.toNanoOfDay()
                            ?.let { (it / NANOS_PER_MILLI).toInt() },
                    plantingStock = details.plantingStock,
                    notes = details.notes,
                    iconKey = details.iconKey,
                    updatedAt = updatedAt,
                )
            if (rows == 0) {
                throw NotFoundError("PlantInstance", id)
            }
        }

        override suspend fun updateLocation(
            id: String,
            location: NewPlantInstanceLocation,
            effectiveAt: Long,
            reason: String?,
        ) {
            db.withTransaction {
                val current =
                    plantInstanceDao.getById(id)
                        ?: throw NotFoundError("PlantInstance", id)
                location.growingSpaceId?.let { requireGrowingSpaceInGarden(it, current.garden_id) }
                location.spatialObjectId?.let { requireSpatialObjectInGarden(it, current.garden_id) }

                val previousHistory = plantInstanceHistoryDao.getLatestForInstance(id)
                val validFrom = previousHistory?.valid_to ?: current.created_at

                plantInstanceHistoryDao.insert(
                    PlantInstanceHistoryEntity(
                        id = idGenerator.newPlantInstanceHistoryId(),
                        plant_instance_id = current.id,
                        growing_space_id = current.growing_space_id,
                        spatial_object_id = current.spatial_object_id,
                        geometry_type = current.geometry_type,
                        geometry_data = current.geometry_data,
                        valid_from = validFrom,
                        valid_to = effectiveAt,
                        recorded_at = effectiveAt,
                        reason = reason,
                    ),
                )

                plantInstanceDao.updateLocation(
                    id = id,
                    growingSpaceId = location.growingSpaceId,
                    spatialObjectId = location.spatialObjectId,
                    geometryType = location.geometry?.geometryType,
                    geometryData = location.geometry?.let { GeometryGeoJson.encode(it) },
                    updatedAt = effectiveAt,
                )
            }
        }

        override suspend fun updateLifecycle(
            id: String,
            lifecycle: com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle,
            updatedAt: Long,
        ) {
            val rows = plantInstanceDao.updateLifecycle(id, lifecycle, updatedAt)
            if (rows == 0) {
                throw NotFoundError("PlantInstance", id)
            }
        }

        override suspend fun archive(
            id: String,
            archivedAt: Long,
        ) {
            val rows = plantInstanceDao.updateStatus(id, RecordStatus.ARCHIVED, archivedAt)
            if (rows == 0) {
                throw NotFoundError("PlantInstance", id)
            }
        }

        override suspend fun restore(
            id: String,
            restoredAt: Long,
        ) {
            val rows = plantInstanceDao.updateStatus(id, RecordStatus.ACTIVE, restoredAt)
            if (rows == 0) {
                throw NotFoundError("PlantInstance", id)
            }
        }

        private suspend fun requireGardenExists(gardenId: String) {
            gardenDao.getById(gardenId)
                ?: throw ValidationError(
                    field = "garden_id",
                    reason = "Garden does not exist: $gardenId",
                )
        }

        private suspend fun requirePlantExists(plantId: String) {
            plantDao.getById(plantId)
                ?: throw ValidationError(
                    field = "plant_id",
                    reason = "Plant does not exist: $plantId",
                )
        }

        private suspend fun requireCultivarForPlant(
            cultivarId: String,
            plantId: String,
        ) {
            val cultivar =
                cultivarDao.getById(cultivarId)
                    ?: throw ValidationError(
                        field = "cultivar_id",
                        reason = "Cultivar does not exist: $cultivarId",
                    )
            if (cultivar.plant_id != plantId) {
                throw ValidationError(
                    field = "cultivar_id",
                    reason = "Cultivar $cultivarId belongs to a different plant",
                )
            }
        }

        private suspend fun requireGrowingSpaceInGarden(
            growingSpaceId: String,
            gardenId: String,
        ) {
            val space =
                growingSpaceDao.getById(growingSpaceId)
                    ?: throw ValidationError(
                        field = "growing_space_id",
                        reason = "GrowingSpace does not exist: $growingSpaceId",
                    )
            if (space.garden_id != gardenId) {
                throw ValidationError(
                    field = "growing_space_id",
                    reason = "GrowingSpace $growingSpaceId belongs to a different garden",
                )
            }
        }

        private suspend fun requireSpatialObjectInGarden(
            spatialObjectId: String,
            gardenId: String,
        ) {
            val obj =
                spatialObjectDao.getById(spatialObjectId)
                    ?: throw ValidationError(
                        field = "spatial_object_id",
                        reason = "SpatialObject does not exist: $spatialObjectId",
                    )
            if (obj.garden_id != gardenId) {
                throw ValidationError(
                    field = "spatial_object_id",
                    reason = "SpatialObject $spatialObjectId belongs to a different garden",
                )
            }
        }

        private companion object {
            const val NANOS_PER_MILLI = 1_000_000L
        }
    }
