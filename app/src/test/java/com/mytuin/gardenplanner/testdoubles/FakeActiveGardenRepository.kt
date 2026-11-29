package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeActiveGardenRepository(
    initialGardenId: String? = null,
) : ActiveGardenRepository {
    private val state = MutableStateFlow(initialGardenId)

    override val activeGardenId: Flow<String?> = state.asStateFlow()

    override suspend fun setActiveGardenId(gardenId: String?) {
        state.value = gardenId
    }
}
