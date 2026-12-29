package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType

data class MediaAttachment(
    val id: String,
    val gardenId: String,
    val entityType: MediaEntityType,
    val entityId: String,
    val filePath: String,
    val thumbnailPath: String,
    val caption: String? = null,
    val takenAt: Long? = null,
    val createdAt: Long,
)
