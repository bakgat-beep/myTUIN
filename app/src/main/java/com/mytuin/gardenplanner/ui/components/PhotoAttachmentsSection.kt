package com.mytuin.gardenplanner.ui.components

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PhotoAttachmentsSection(
    gardenId: String,
    entityType: MediaEntityType,
    entityId: String,
    modifier: Modifier = Modifier,
    viewModel: PhotoAttachmentsViewModel = hiltViewModel(),
) {
    val photosFlow =
        remember(gardenId, entityType, entityId) {
            viewModel.observePhotos(entityType, entityId)
        }
    val photos by photosFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorRes by viewModel.errorRes.collectAsStateWithLifecycle()

    var selectedPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    var captionTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedPhoto = selectedPhotoId?.let { id -> photos.firstOrNull { it.id == id } }
    val captionTarget = captionTargetId?.let { id -> photos.firstOrNull { it.id == id } }
    val deleteTarget = deleteTargetId?.let { id -> photos.firstOrNull { it.id == id } }

    val pickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                viewModel.importPhoto(gardenId, entityType, entityId, uri)
            }
        }

    Card(
        modifier = modifier.fillMaxWidth().testTag("photo_attachments_section"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.photo_section_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (photos.isNotEmpty()) {
                        Text(
                            text = "(${photos.size})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    enabled = !isBusy && gardenId.isNotBlank() && entityId.isNotBlank(),
                    modifier = Modifier.testTag("add_photo_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.photo_add_action))
                }
            }

            errorRes?.let { resId ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = viewModel::clearError,
                        modifier = Modifier.testTag("photo_error_dismiss_button"),
                    ) {
                        Text(stringResource(R.string.action_dismiss))
                    }
                }
            }

            if (photos.isEmpty()) {
                Text(
                    text = stringResource(R.string.photo_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    items(photos, key = { it.id }) { photo ->
                        val resolvedFile by produceState<File?>(initialValue = null, key1 = photo.thumbnailPath) {
                            value = withContext(Dispatchers.IO) { viewModel.resolveFile(photo.thumbnailPath) }
                        }
                        PhotoThumbnailTile(
                            file = resolvedFile,
                            caption = photo.caption,
                            onClick = { selectedPhotoId = photo.id },
                        )
                    }
                }
            }
        }
    }

    if (selectedPhoto != null) {
        val viewerFile by produceState<File?>(initialValue = null, key1 = selectedPhoto.filePath) {
            value = withContext(Dispatchers.IO) { viewModel.resolveFile(selectedPhoto.filePath) }
        }
        PhotoFullScreenViewerDialog(
            photo = selectedPhoto,
            file = viewerFile,
            onDismiss = { selectedPhotoId = null },
            onEditCaption = {
                captionTargetId = selectedPhoto.id
            },
            onRequestDelete = {
                deleteTargetId = selectedPhoto.id
            },
        )
    }

    if (captionTarget != null) {
        PhotoCaptionDialog(
            initialCaption = captionTarget.caption.orEmpty(),
            onDismiss = { captionTargetId = null },
            onSave = { updated ->
                viewModel.updateCaption(captionTarget.id, updated)
                captionTargetId = null
            },
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            title = { Text(stringResource(R.string.photo_delete_title)) },
            text = { Text(stringResource(R.string.photo_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = deleteTarget
                        deleteTargetId = null
                        viewModel.deletePhoto(target) {
                            if (selectedPhotoId == target.id) selectedPhotoId = null
                        }
                    },
                    modifier = Modifier.testTag("photo_delete_confirm_button"),
                ) {
                    Text(stringResource(R.string.photo_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetId = null }) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        )
    }
}

@Composable
internal fun PhotoThumbnailTile(
    file: File?,
    caption: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap by rememberDecodedBitmap(
        file = file,
        maxWidthPx = THUMBNAIL_MAX_DECODE_PX,
        maxHeightPx = THUMBNAIL_MAX_DECODE_PX,
        cacheInMemory = true,
    )
    Column(
        modifier =
            modifier
                .width(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .testTag("photo_thumbnail_tile"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(92.dp),
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = caption ?: stringResource(R.string.photo_item_content_description),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PhotoFullScreenViewerDialog(
    photo: MediaAttachment,
    file: File?,
    onDismiss: () -> Unit,
    onEditCaption: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val bitmap by rememberDecodedBitmap(
        file = file,
        maxWidthPx = FULLSCREEN_MAX_DECODE_PX,
        maxHeightPx = FULLSCREEN_MAX_DECODE_PX,
        cacheInMemory = false,
    )
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            val maxW = constraints.maxWidth.toFloat()
            val maxH = constraints.maxHeight.toFloat()
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = photo.caption ?: stringResource(R.string.photo_item_content_description),
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2f
                                        }
                                    },
                                )
                            }.pointerInput(maxW, maxH) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    val maxOffsetX = ((nextScale - 1f) * maxW) / 2f
                                    val maxOffsetY = ((nextScale - 1f) * maxH) / 2f
                                    scale = nextScale
                                    offset =
                                        if (nextScale > 1f) {
                                            Offset(
                                                x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                                y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY),
                                            )
                                        } else {
                                            Offset.Zero
                                        }
                                }
                            }.graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y,
                            ),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.photo_unavailable),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(Spacing.s),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("photo_viewer_close")) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                }
                Row {
                    IconButton(onClick = onEditCaption, modifier = Modifier.testTag("photo_viewer_edit_caption")) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.photo_edit_caption), tint = Color.White)
                    }
                    IconButton(onClick = onRequestDelete, modifier = Modifier.testTag("photo_viewer_delete")) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.photo_delete_action),
                            tint = Color.White,
                        )
                    }
                }
            }

            if (!photo.caption.isNullOrBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.l).fillMaxWidth(),
                ) {
                    Text(
                        text = photo.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.m),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PhotoCaptionDialog(
    initialCaption: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialCaption) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.photo_edit_caption)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.photo_caption_label)) },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("photo_caption_input"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, modifier = Modifier.testTag("photo_caption_save")) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

private const val THUMBNAIL_CACHE_MAX_KB = 8 * 1024
internal const val THUMBNAIL_MAX_DECODE_PX = 384
internal const val FULLSCREEN_MAX_DECODE_PX = 2048

internal object PhotoBitmapCache {
    private val cache =
        object : LruCache<String, Bitmap>(THUMBNAIL_CACHE_MAX_KB) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(
        key: String,
        bitmap: Bitmap,
    ) {
        cache.put(key, bitmap)
    }

    fun size(): Int = cache.size()

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(THUMBNAIL_CACHE_MAX_KB / 2)
        }
    }

    fun clear() {
        cache.evictAll()
    }
}

internal fun computeSampleSize(
    outWidth: Int,
    outHeight: Int,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    if (outWidth <= 0 || outHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
    var sampleSize = 1
    while ((outHeight / sampleSize) > reqHeight || (outWidth / sampleSize) > reqWidth) {
        sampleSize *= 2
    }
    return sampleSize.coerceAtLeast(1)
}

internal fun decodeSampledBitmap(
    path: String,
    maxWidthPx: Int,
    maxHeightPx: Int,
    preferredConfig: Bitmap.Config = Bitmap.Config.RGB_565,
): Bitmap? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxWidthPx, maxHeightPx)
                inPreferredConfig = preferredConfig
            }
        BitmapFactory.decodeFile(path, options)
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }

@Composable
internal fun rememberDecodedBitmap(
    file: File?,
    maxWidthPx: Int = FULLSCREEN_MAX_DECODE_PX,
    maxHeightPx: Int = FULLSCREEN_MAX_DECODE_PX,
    cacheInMemory: Boolean = false,
) = produceState<Bitmap?>(
    initialValue =
        file?.absolutePath?.let { path ->
            if (cacheInMemory) PhotoBitmapCache.get("$path@$maxWidthPx") else null
        },
    key1 = file?.absolutePath,
    key2 = cacheInMemory,
    key3 = maxWidthPx,
) {
    val path = file?.absolutePath
    if (path == null) {
        value = null
        return@produceState
    }
    val cacheKey = "$path@$maxWidthPx"
    if (cacheInMemory) {
        PhotoBitmapCache.get(cacheKey)?.let { cached ->
            value = cached
            return@produceState
        }
    }
    value =
        withContext(Dispatchers.IO) {
            decodeSampledBitmap(
                path = path,
                maxWidthPx = maxWidthPx,
                maxHeightPx = maxHeightPx,
            )?.also { decoded ->
                if (cacheInMemory) PhotoBitmapCache.put(cacheKey, decoded)
            }
        }
}
