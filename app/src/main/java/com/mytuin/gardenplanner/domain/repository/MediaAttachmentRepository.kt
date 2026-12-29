package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import kotlinx.coroutines.flow.Flow

interface MediaAttachmentRepository {
    fun observeForEntity(
        entityType: MediaEntityType,
        entityId: String,
    ): Flow<List<MediaAttachment>>

    fun observeForGarden(gardenId: String): Flow<List<MediaAttachment>>

    suspend fun getById(id: String): MediaAttachment?

    suspend fun insert(attachment: MediaAttachment)

    suspend fun updateCaption(
        id: String,
        caption: String?,
    )

    suspend fun deleteById(id: String)
}
