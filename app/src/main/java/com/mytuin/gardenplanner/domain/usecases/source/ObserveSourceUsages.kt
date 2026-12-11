package com.mytuin.gardenplanner.domain.usecases.source

import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.repository.SourceUsageRepository
import javax.inject.Inject

/**
 * Loads aggregated citation backlinks for a [com.mytuin.gardenplanner.domain.model.garden.Source].
 */
class ObserveSourceUsages
    @Inject
    constructor(
        private val repository: SourceUsageRepository,
    ) {
        suspend operator fun invoke(sourceId: String): SourceUsageSummary = repository.getSourceUsages(sourceId)
    }
