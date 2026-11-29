package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import javax.inject.Inject

class SetActiveGarden
    @Inject
    constructor(
        private val activeGardenRepository: ActiveGardenRepository,
    ) {
        suspend operator fun invoke(gardenId: String?) {
            activeGardenRepository.setActiveGardenId(gardenId)
        }
    }
