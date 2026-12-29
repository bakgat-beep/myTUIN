package com.mytuin.gardenplanner.ui.components

import android.database.sqlite.SQLiteException
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.domain.repository.MediaAttachmentRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.platform.media.LocalMediaStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@HiltViewModel
class PhotoAttachmentsViewModel
    @Inject
    constructor(
        private val repository: MediaAttachmentRepository,
        private val mediaStorage: LocalMediaStorage,
        private val clock: Clock,
    ) : ViewModel() {
        private val _isBusy = MutableStateFlow(false)
        val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

        private val _errorRes = MutableStateFlow<Int?>(null)
        val errorRes: StateFlow<Int?> = _errorRes.asStateFlow()

        fun observePhotos(
            entityType: MediaEntityType,
            entityId: String,
        ): Flow<List<MediaAttachment>> =
            if (entityId.isBlank()) flowOf(emptyList()) else repository.observeForEntity(entityType, entityId)

        fun resolveFile(relativePath: String): File? = mediaStorage.resolveSafeFile(relativePath)

        fun importPhoto(
            gardenId: String,
            entityType: MediaEntityType,
            entityId: String,
            uri: Uri,
        ) {
            if (gardenId.isBlank() || entityId.isBlank()) return
            viewModelScope.launch {
                _isBusy.value = true
                _errorRes.value = null
                var importedFiles: com.mytuin.gardenplanner.platform.media.StoredMediaFiles? = null
                try {
                    val files = mediaStorage.importFromUri(uri)
                    importedFiles = files
                    val now = clock.nowMillis()
                    repository.insert(
                        MediaAttachment(
                            id = "media_${UUID.randomUUID()}",
                            gardenId = gardenId,
                            entityType = entityType,
                            entityId = entityId,
                            filePath = files.filePath,
                            thumbnailPath = files.thumbnailPath,
                            caption = null,
                            takenAt = now,
                            createdAt = now,
                        ),
                    )
                    importedFiles = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Log.w(TAG, "Failed to import photo", e)
                    _errorRes.value = R.string.photo_error_import
                } catch (e: SQLiteException) {
                    Log.w(TAG, "Database error saving photo record", e)
                    _errorRes.value = R.string.photo_error_import
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save photo record", e)
                    _errorRes.value = R.string.photo_error_import
                } finally {
                    importedFiles?.let { files ->
                        runCatching { mediaStorage.deleteFiles(files.filePath, files.thumbnailPath) }
                    }
                    _isBusy.value = false
                }
            }
        }

        fun updateCaption(
            id: String,
            caption: String?,
        ) {
            viewModelScope.launch {
                try {
                    repository.updateCaption(id, caption?.trim()?.takeIf { it.isNotEmpty() })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update photo caption", e)
                    _errorRes.value = R.string.photo_error_update
                }
            }
        }

        fun deletePhoto(
            attachment: MediaAttachment,
            onDeleted: () -> Unit = {},
        ) {
            viewModelScope.launch {
                try {
                    repository.deleteById(attachment.id)
                    mediaStorage.deleteFiles(attachment.filePath, attachment.thumbnailPath)
                    onDeleted()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to delete photo", e)
                    _errorRes.value = R.string.photo_error_delete
                }
            }
        }

        fun clearError() {
            _errorRes.value = null
        }

        private companion object {
            const val TAG = "PhotoAttachmentsVM"
        }
    }
