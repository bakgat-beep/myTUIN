package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.RotationGroupDao
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RotationGroupRepositoryImpl
    @Inject
    constructor(
        private val rotationGroupDao: RotationGroupDao,
        private val gardenDao: GardenDao,
    ) : RotationGroupRepository {
        override fun observeSystemGroups(): Flow<List<RotationGroup>> =
            rotationGroupDao
                .observeSystemGroups()
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeGroupsForGarden(gardenId: String): Flow<List<RotationGroup>> =
            rotationGroupDao
                .observeGroupsForGarden(gardenId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeAvailableGroupsForGarden(gardenId: String): Flow<List<RotationGroup>> =
            rotationGroupDao
                .observeAvailableForGarden(gardenId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeGroup(id: String): Flow<RotationGroup?> = rotationGroupDao.observeById(id).map { it?.toDomain() }

        override suspend fun getGroup(id: String): RotationGroup? = rotationGroupDao.getById(id)?.toDomain()

        override suspend fun getAllGroups(): List<RotationGroup> = rotationGroupDao.getAll().map { it.toDomain() }

        override suspend fun upsertGroup(group: RotationGroup) {
            group.gardenId?.let { gardenId ->
                gardenDao.getById(gardenId)
                    ?: throw ValidationError(
                        field = "garden_id",
                        reason = "Garden does not exist: $gardenId",
                    )
            }
            try {
                rotationGroupDao.upsert(group.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "rotation_group",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }
    }
