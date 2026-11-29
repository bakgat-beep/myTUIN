package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveCultivarsForPlant
    @Inject
    constructor(
        private val repository: PlantRepository,
    ) {
        operator fun invoke(plantId: String): Flow<List<Cultivar>> = repository.observeCultivarsForPlant(plantId)
    }
