package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.RecommendationEvidenceEntity
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import kotlinx.coroutines.flow.Flow

@Dao
interface RecommendationEvidenceDao {
    @Insert
    suspend fun insert(evidence: RecommendationEvidenceEntity)

    @Query("SELECT * FROM recommendation_evidence WHERE recommendation_id = :recommendationId")
    fun observeForRecommendation(recommendationId: String): Flow<List<RecommendationEvidenceEntity>>

    @Query("SELECT * FROM recommendation_evidence WHERE source_type = :sourceType AND source_id = :sourceId")
    suspend fun getBySourceRef(
        sourceType: RecommendationEvidenceSourceType,
        sourceId: String,
    ): List<RecommendationEvidenceEntity>
}
