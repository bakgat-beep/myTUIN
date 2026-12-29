package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.dao.MediaAttachmentDao
import com.mytuin.gardenplanner.data.entities.MediaAttachmentEntity
import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.domain.repository.MediaAttachmentRepository
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

fun MediaAttachmentEntity.toDomain(): MediaAttachment =
    MediaAttachment(
        id = id,
        gardenId = garden_id,
        entityType = entity_type,
        entityId = entity_id,
        filePath = file_path,
        thumbnailPath = thumbnail_path,
        caption = caption,
        takenAt = taken_at,
        createdAt = created_at,
    )

fun MediaAttachment.toEntity(): MediaAttachmentEntity =
    MediaAttachmentEntity(
        id = id,
        garden_id = gardenId,
        entity_type = entityType,
        entity_id = entityId,
        file_path = filePath,
        thumbnail_path = thumbnailPath,
        caption = caption,
        taken_at = takenAt,
        created_at = createdAt,
    )

class MediaAttachmentRepositoryImpl
    @Inject
    constructor(
        private val dao: MediaAttachmentDao,
    ) : MediaAttachmentRepository {
        override fun observeForEntity(
            entityType: MediaEntityType,
            entityId: String,
        ): Flow<List<MediaAttachment>> = dao.observeForEntity(entityType, entityId).map { rows -> rows.map { it.toDomain() } }

        override fun observeForGarden(gardenId: String): Flow<List<MediaAttachment>> =
            dao.observeForGarden(gardenId).map { rows -> rows.map { it.toDomain() } }

        override suspend fun getById(id: String): MediaAttachment? = dao.getById(id)?.toDomain()

        override suspend fun insert(attachment: MediaAttachment) = dao.insert(attachment.toEntity())

        override suspend fun updateCaption(
            id: String,
            caption: String?,
        ) = dao.updateCaption(id, caption)

        override suspend fun deleteById(id: String) = dao.deleteById(id)
    }
