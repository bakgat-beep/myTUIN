package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantNoteEntity
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantNoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: PlantNoteEntity)

    @Query("SELECT * FROM plant_note WHERE plant_id = :plantId")
    fun observeForPlant(plantId: String): Flow<List<PlantNoteEntity>>

    @Query("SELECT * FROM plant_note")
    suspend fun getAll(): List<PlantNoteEntity>

    @Query("DELETE FROM plant_note WHERE plant_id = :plantId AND note_kind = :kind")
    suspend fun deleteNote(
        plantId: String,
        kind: PlantNoteKind,
    )

    @Query("DELETE FROM plant_note WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        notes: List<PlantNoteEntity>,
    ) {
        deleteForPlant(plantId)
        notes.forEach { upsert(it) }
    }
}
