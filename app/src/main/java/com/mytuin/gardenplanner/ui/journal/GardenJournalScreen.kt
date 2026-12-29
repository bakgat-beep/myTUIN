package com.mytuin.gardenplanner.ui.journal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.PhotoCaptionDialog
import com.mytuin.gardenplanner.ui.components.PhotoFullScreenViewerDialog
import com.mytuin.gardenplanner.ui.components.PhotoThumbnailTile
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenJournalScreen(
    onBack: () -> Unit,
    viewModel: GardenJournalViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var previewPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    var captionTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    val allPhotos = remember(uiState.entries) { uiState.entries.flatMap { it.photos } }
    val previewPhoto = previewPhotoId?.let { id -> allPhotos.firstOrNull { it.id == id } }
    val captionTarget = captionTargetId?.let { id -> allPhotos.firstOrNull { it.id == id } }
    val deleteTarget = deleteTargetId?.let { id -> allPhotos.firstOrNull { it.id == id } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.journal_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("journal_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text(stringResource(R.string.journal_search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin).testTag("journal_search_input"),
            )

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.screenMargin, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                FilterChip(
                    selected = uiState.photosOnly,
                    onClick = viewModel::togglePhotosOnly,
                    label = { Text(stringResource(R.string.journal_filter_photos)) },
                    leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                    modifier = Modifier.testTag("journal_filter_photos"),
                )
                listOf(
                    JournalEntryKind.HARVEST to R.string.journal_kind_harvest,
                    JournalEntryKind.OBSERVATION to R.string.journal_kind_observation,
                    JournalEntryKind.PROBLEM to R.string.journal_kind_problem,
                    JournalEntryKind.ACTIVITY to R.string.journal_kind_activity,
                    JournalEntryKind.PHOTO to R.string.journal_kind_photo,
                ).forEach { (kind, labelRes) ->
                    FilterChip(
                        selected = uiState.selectedKind == kind,
                        onClick = { viewModel.toggleKind(kind) },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
                uiState.availableYears.forEach { year ->
                    FilterChip(
                        selected = uiState.selectedYear == year,
                        onClick = { viewModel.toggleYear(year) },
                        label = { Text(year.toString()) },
                    )
                }
            }

            if (uiState.availableSpaces.size > 1) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Spacing.screenMargin),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    uiState.availableSpaces.forEach { (id, name) ->
                        FilterChip(
                            selected = uiState.selectedSpaceId == id,
                            onClick = { viewModel.toggleSpace(id) },
                            label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.entries.isEmpty() -> {
                    EmptyState(
                        title = stringResource(R.string.journal_empty_title),
                        description = stringResource(R.string.journal_empty_desc),
                        icon = Icons.Outlined.MenuBook,
                        actionLabel = if (uiState.hasActiveFilters) stringResource(R.string.form_action_clear) else null,
                        onAction = if (uiState.hasActiveFilters) viewModel::clearFilters else null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag("journal_entries_list"),
                        contentPadding = PaddingValues(Spacing.screenMargin),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        items(uiState.entries, key = { it.id }) { entry ->
                            JournalEntryCard(
                                entry = entry,
                                resolveFile = viewModel::resolvePhotoFile,
                                onPhotoClick = { previewPhotoId = it.id },
                            )
                        }
                    }
                }
            }
        }
    }

    if (previewPhoto != null) {
        val viewerFile by produceState<File?>(initialValue = null, key1 = previewPhoto.filePath) {
            value = withContext(Dispatchers.IO) { viewModel.resolvePhotoFile(previewPhoto.filePath) }
        }
        PhotoFullScreenViewerDialog(
            photo = previewPhoto,
            file = viewerFile,
            onDismiss = { previewPhotoId = null },
            onEditCaption = { captionTargetId = previewPhoto.id },
            onRequestDelete = { deleteTargetId = previewPhoto.id },
        )
    }

    if (captionTarget != null) {
        PhotoCaptionDialog(
            initialCaption = captionTarget.caption.orEmpty(),
            onDismiss = { captionTargetId = null },
            onSave = { updated ->
                viewModel.updatePhotoCaption(captionTarget.id, updated)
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
                            if (previewPhotoId == target.id) previewPhotoId = null
                        }
                    },
                    modifier = Modifier.testTag("journal_photo_delete_confirm_button"),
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
private fun JournalEntryCard(
    entry: JournalEntry,
    resolveFile: (String) -> File?,
    onPhotoClick: (MediaAttachment) -> Unit,
) {
    val dateText =
        remember(entry.timestampMillis) {
            Instant
                .ofEpochMilli(entry.timestampMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }
    val kindLabel =
        when (entry.kind) {
            JournalEntryKind.ACTIVITY -> stringResource(R.string.journal_kind_activity)
            JournalEntryKind.OBSERVATION -> stringResource(R.string.journal_kind_observation)
            JournalEntryKind.PROBLEM -> stringResource(R.string.journal_kind_problem)
            JournalEntryKind.HARVEST -> stringResource(R.string.journal_kind_harvest)
            JournalEntryKind.PHOTO -> stringResource(R.string.journal_kind_photo)
        }
    val resolvedTitle =
        when {
            entry.hasCustomTitle -> entry.title
            entry.activityType != null -> stringResource(activityTypeLabelRes(entry.activityType))
            entry.observationType != null -> stringResource(observationTypeLabelRes(entry.observationType))
            entry.kind == JournalEntryKind.PHOTO -> stringResource(R.string.journal_kind_photo)
            else -> entry.title.replaceFirstChar { it.titlecase() }
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (entry.spaceName != null) "$kindLabel · ${entry.spaceName}" else kindLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Spacing.s))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = resolvedTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            if (entry.body.isNotBlank()) {
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(entry.photos, key = { it.id }) { photo ->
                        val resolvedFile by produceState<File?>(initialValue = null, key1 = photo.thumbnailPath) {
                            value = withContext(Dispatchers.IO) { resolveFile(photo.thumbnailPath) }
                        }
                        PhotoThumbnailTile(
                            file = resolvedFile,
                            caption = photo.caption,
                            onClick = { onPhotoClick(photo) },
                        )
                    }
                }
            }
        }
    }
}
