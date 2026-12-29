package com.mytuin.gardenplanner.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType

@Entity(
    tableName = "media_attachment",
    foreignKeys = [
        ForeignKey(
            entity = GardenEntity::class,
            parentColumns = ["id"],
            childColumns = ["garden_id"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["garden_id", "created_at"]),
        Index(value = ["entity_type", "entity_id"]),
    ],
)
data class MediaAttachmentEntity(
    @PrimaryKey
    val id: String,
    val garden_id: String,
    val entity_type: MediaEntityType,
    val entity_id: String,
    val file_path: String,
    val thumbnail_path: String,
    val caption: String? = null,
    val taken_at: Long? = null,
    val created_at: Long,
)
