package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObservePlants
    @Inject
    constructor(
        private val repository: PlantRepository,
    ) {
        operator fun invoke(): Flow<List<Plant>> = repository.observePlants()
    }
