package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.AreaDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.MeasurementDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceDao
import com.mytuin.gardenplanner.data.dao.SourceDao
import com.mytuin.gardenplanner.data.dao.SpatialObjectDao
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MeasurementRepositoryImpl
    @Inject
    constructor(
        private val measurementDao: MeasurementDao,
        private val gardenDao: GardenDao,
        private val areaDao: AreaDao,
        private val growingSpaceDao: GrowingSpaceDao,
        private val spatialObjectDao: SpatialObjectDao,
        private val plantInstanceDao: PlantInstanceDao,
        private val sourceDao: SourceDao,
    ) : MeasurementRepository {
        override fun observeMeasurementsInGarden(gardenId: String): Flow<List<Measurement>> =
            measurementDao
                .observeForGarden(gardenId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeRecentMeasurementsInGarden(
            gardenId: String,
            limit: Int,
        ): Flow<List<Measurement>> =
            measurementDao
                .observeRecentForGarden(gardenId, limit)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeHasMeasurementsOfPropertiesInGarden(
            gardenId: String,
            properties: Set<com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty>,
        ): Flow<Boolean> =
            if (properties.isEmpty()) {
                kotlinx.coroutines.flow.flowOf(false)
            } else {
                measurementDao.observeExistsOfPropertiesForGarden(gardenId, properties.toList())
            }

        override fun observeMeasurementsForPlantInstance(plantInstanceId: String): Flow<List<Measurement>> =
            measurementDao
                .observeForPlantInstance(plantInstanceId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeMeasurementsInGrowingSpace(growingSpaceId: String): Flow<List<Measurement>> =
            measurementDao
                .observeForGrowingSpace(growingSpaceId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeMeasurement(id: String): Flow<Measurement?> = measurementDao.observeById(id).map { it?.toDomain() }

        override suspend fun getMeasurement(id: String): Measurement? = measurementDao.getById(id)?.toDomain()

        override suspend fun getDistinctGrowingSpaceIdsInGarden(gardenId: String): Set<String> =
            measurementDao.getDistinctGrowingSpaceIds(gardenId).toSet()

        override suspend fun insert(measurement: Measurement) {
            requireGardenExists(measurement.gardenId)
            measurement.areaId?.let { requireAreaInGarden(it, measurement.gardenId) }
            measurement.growingSpaceId?.let { requireGrowingSpaceInGarden(it, measurement.gardenId) }
            measurement.spatialObjectId?.let { requireSpatialObjectInGarden(it, measurement.gardenId) }
            measurement.plantInstanceId?.let { requirePlantInstanceInGarden(it, measurement.gardenId) }
            measurement.sourceId?.let { requireSourceExists(it) }
            try {
                measurementDao.insert(measurement.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "measurement",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun update(measurement: Measurement) {
            requireGardenExists(measurement.gardenId)
            measurement.areaId?.let { requireAreaInGarden(it, measurement.gardenId) }
            measurement.growingSpaceId?.let { requireGrowingSpaceInGarden(it, measurement.gardenId) }
            measurement.spatialObjectId?.let { requireSpatialObjectInGarden(it, measurement.gardenId) }
            measurement.plantInstanceId?.let { requirePlantInstanceInGarden(it, measurement.gardenId) }
            measurement.sourceId?.let { requireSourceExists(it) }
            try {
                val rows = measurementDao.update(measurement.toEntity())
                if (rows == 0) {
                    throw NotFoundError("Measurement", measurement.id)
                }
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "measurement",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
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

        private suspend fun requirePlantInstanceInGarden(
            plantInstanceId: String,
            gardenId: String,
        ) {
            val instance =
                plantInstanceDao.getById(plantInstanceId)
                    ?: throw ValidationError(
                        field = "plant_instance_id",
                        reason = "PlantInstance does not exist: $plantInstanceId",
                    )
            if (instance.garden_id != gardenId) {
                throw ValidationError(
                    field = "plant_instance_id",
                    reason = "PlantInstance $plantInstanceId belongs to a different garden",
                )
            }
        }

        private suspend fun requireSourceExists(sourceId: String) {
            sourceDao.getById(sourceId)
                ?: throw ValidationError(
                    field = "source_id",
                    reason = "Source does not exist: $sourceId",
                )
        }
    }
