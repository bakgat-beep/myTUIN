package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for Area.
 */
interface AreaRepository {
    fun observeAreasInGarden(
        gardenId: String,
        includeArchived: Boolean = false,
    ): Flow<List<Area>>

    fun observeArea(id: String): Flow<Area?>

    suspend fun getArea(id: String): Area?

    suspend fun insert(area: Area)

    suspend fun updateFields(
        id: String,
        name: String,
        areaType: AreaType,
        description: String?,
        updatedAt: Long,
    )

    suspend fun updateGeometry(
        id: String,
        geometry: Geometry?,
        updatedAt: Long,
    )

    suspend fun archive(
        id: String,
        archivedAt: Long,
    )

    suspend fun restore(
        id: String,
        restoredAt: Long,
    )
}
