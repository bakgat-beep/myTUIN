package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

class ObserveActiveGarden
    @Inject
    constructor(
        private val gardenRepository: GardenRepository,
        private val activeGardenRepository: ActiveGardenRepository,
    ) {
        operator fun invoke(): Flow<Garden?> =
            combine(
                gardenRepository.observeGardens(),
                activeGardenRepository.activeGardenId,
            ) { gardens, activeId ->
                activeId?.let { id -> gardens.firstOrNull { it.id == id } }
                    ?: gardens.firstOrNull { it.status == RecordStatus.ACTIVE }
                    ?: gardens.firstOrNull()
            }.distinctUntilChanged()
    }
