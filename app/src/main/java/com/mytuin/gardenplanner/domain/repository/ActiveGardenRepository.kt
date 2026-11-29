package com.mytuin.gardenplanner.domain.repository

import kotlinx.coroutines.flow.Flow

interface ActiveGardenRepository {
    val activeGardenId: Flow<String?>

    suspend fun setActiveGardenId(gardenId: String?)
}
