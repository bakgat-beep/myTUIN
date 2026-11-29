package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import javax.inject.Inject

class GetPlantInstance
    @Inject
    constructor(
        private val repository: PlantInstanceRepository,
    ) {
        suspend operator fun invoke(id: String): PlantInstance? = repository.getPlantInstance(id)
    }
