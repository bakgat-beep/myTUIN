package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObservePlantInstancesInGrowingSpace
    @Inject
    constructor(
        private val repository: PlantInstanceRepository,
    ) {
        operator fun invoke(
            growingSpaceId: String,
            includeArchived: Boolean = false,
        ): Flow<List<PlantInstance>> = repository.observePlantInstancesInGrowingSpace(growingSpaceId, includeArchived)
    }
