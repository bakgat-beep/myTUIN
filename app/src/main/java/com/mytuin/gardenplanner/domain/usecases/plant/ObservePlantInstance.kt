package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObservePlantInstance
    @Inject
    constructor(
        private val repository: PlantInstanceRepository,
    ) {
        operator fun invoke(id: String): Flow<PlantInstance?> = repository.observePlantInstance(id)
    }
