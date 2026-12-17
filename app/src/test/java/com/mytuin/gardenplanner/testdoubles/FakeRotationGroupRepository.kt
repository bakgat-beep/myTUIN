package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeRotationGroupRepository(
    initial: List<RotationGroup> = emptyList(),
) : RotationGroupRepository {
    private val groups = MutableStateFlow(initial)

    fun setGroups(items: List<RotationGroup>) {
        groups.value = items
    }

    override fun observeSystemGroups(): Flow<List<RotationGroup>> = groups.map { list -> list.filter { it.gardenId == null } }

    override fun observeGroupsForGarden(gardenId: String): Flow<List<RotationGroup>> =
        groups.map { list -> list.filter { it.gardenId == gardenId } }

    override fun observeAvailableGroupsForGarden(gardenId: String): Flow<List<RotationGroup>> =
        groups.map { list -> list.filter { it.gardenId == null || it.gardenId == gardenId } }

    override fun observeGroup(id: String): Flow<RotationGroup?> = groups.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getGroup(id: String): RotationGroup? = groups.value.firstOrNull { it.id == id }

    override suspend fun getAllGroups(): List<RotationGroup> = groups.value

    override suspend fun upsertGroup(group: RotationGroup) {
        groups.value = groups.value.filterNot { it.id == group.id } + group
    }
}
