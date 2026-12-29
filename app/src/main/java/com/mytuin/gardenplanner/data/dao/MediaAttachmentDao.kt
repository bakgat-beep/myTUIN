package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.MediaAttachmentEntity
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaAttachmentDao {
    @Query(
        "SELECT * FROM media_attachment WHERE entity_type = :entityType AND entity_id = :entityId " +
            "ORDER BY COALESCE(taken_at, created_at) DESC, created_at DESC",
    )
    fun observeForEntity(
        entityType: MediaEntityType,
        entityId: String,
    ): Flow<List<MediaAttachmentEntity>>

    @Query(
        "SELECT * FROM media_attachment WHERE garden_id = :gardenId " +
            "ORDER BY COALESCE(taken_at, created_at) DESC, created_at DESC",
    )
    fun observeForGarden(gardenId: String): Flow<List<MediaAttachmentEntity>>

    @Query("SELECT * FROM media_attachment WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaAttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: MediaAttachmentEntity)

    @Query("UPDATE media_attachment SET caption = :caption WHERE id = :id")
    suspend fun updateCaption(
        id: String,
        caption: String?,
    )

    @Query("DELETE FROM media_attachment WHERE id = :id")
    suspend fun deleteById(id: String)
}
