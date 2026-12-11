package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary

/**
 * Queries reverse citations (backlinks) for a [com.mytuin.gardenplanner.domain.model.garden.Source]
 * across plant knowledge records, measurements, recommendations, and linked experiments.
 */
interface SourceUsageRepository {
    suspend fun getSourceUsages(sourceId: String): SourceUsageSummary
}
