package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.entities.PlantInstanceHistoryEntity
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory

/**
 * Mapping between PlantInstanceHistoryEntity and PlantInstanceHistory
 * domain model. One-way: history rows are created by
 * PlantInstanceRepositoryImpl and read via this mapper.
 */

fun PlantInstanceHistoryEntity.toDomain(): PlantInstanceHistory =
    PlantInstanceHistory(
        id = id,
        plantInstanceId = plant_instance_id,
        growingSpaceId = growing_space_id,
        spatialObjectId = spatial_object_id,
        geometry = geometryFromEntity(geometry_type, geometry_data),
        validFrom = valid_from,
        validTo = valid_to,
        recordedAt = recorded_at,
        reason = reason,
    )

fun PlantInstanceHistory.toEntity(): PlantInstanceHistoryEntity =
    PlantInstanceHistoryEntity(
        id = id,
        plant_instance_id = plantInstanceId,
        valid_from = validFrom,
        valid_to = validTo,
        recorded_at = recordedAt,
        growing_space_id = growingSpaceId,
        spatial_object_id = spatialObjectId,
        geometry_type = geometry?.geometryType,
        geometry_data = geometry?.let { GeometryGeoJson.encode(it) },
        reason = reason,
    )
