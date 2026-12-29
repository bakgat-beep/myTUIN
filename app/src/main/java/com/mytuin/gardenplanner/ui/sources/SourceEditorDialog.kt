package com.mytuin.gardenplanner.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.geographicScopeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.hemisphereLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class SourceEditorDraft(
    val title: String = "",
    val author: String = "",
    val sourceType: SourceType = SourceType.USER,
    val status: SourceStatus = SourceStatus.UNVERIFIED,
    val pubDate: KnownDate? = null,
    val accessDate: KnownDate? = null,
    val geoScope: GeographicScope? = null,
    val hemisphere: Hemisphere? = null,
    val url: String = "",
    val context: String = "",
    val notes: String = "",
)

internal fun isValidSourceUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    return trimmed.isEmpty() ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}

private val SourceEditorDraftSaver: Saver<SourceEditorDraft, Any> =
    listSaver(
        save = { draft ->
            listOf(
                draft.title,
                draft.author,
                draft.sourceType.name,
                draft.status.name,
                draft.pubDate?.date?.toString().orEmpty(),
                draft.accessDate?.date?.toString().orEmpty(),
                draft.geoScope?.name.orEmpty(),
                draft.hemisphere?.name.orEmpty(),
                draft.url,
                draft.context,
                draft.notes,
            )
        },
        restore = { list ->
            SourceEditorDraft(
                title = list[0],
                author = list[1],
                sourceType = SourceType.entries.firstOrNull { it.name == list[2] } ?: SourceType.USER,
                status = SourceStatus.entries.firstOrNull { it.name == list[3] } ?: SourceStatus.UNVERIFIED,
                pubDate = list[4].takeIf { it.isNotEmpty() }?.let { runCatching { KnownDate(LocalDate.parse(it)) }.getOrNull() },
                accessDate = list[5].takeIf { it.isNotEmpty() }?.let { runCatching { KnownDate(LocalDate.parse(it)) }.getOrNull() },
                geoScope = list[6].takeIf { it.isNotEmpty() }?.let { name -> GeographicScope.entries.firstOrNull { it.name == name } },
                hemisphere = list[7].takeIf { it.isNotEmpty() }?.let { name -> Hemisphere.entries.firstOrNull { it.name == name } },
                url = list[8],
                context = list[9],
                notes = list[10],
            )
        },
    )

private fun Source?.toEditorDraft(): SourceEditorDraft =
    SourceEditorDraft(
        title = this?.title.orEmpty(),
        author = this?.authorOrOrganisation.orEmpty(),
        sourceType = this?.sourceType ?: SourceType.USER,
        status = this?.status ?: SourceStatus.UNVERIFIED,
        pubDate = this?.publicationDate,
        accessDate = this?.accessDate,
        geoScope = this?.geographicScope,
        hemisphere = this?.hemisphere,
        url = this?.url.orEmpty(),
        context = this?.context.orEmpty(),
        notes = this?.notes.orEmpty(),
    )

@Composable
fun SourceEditorDialog(
    initialSource: Source?,
    isSaving: Boolean,
    errorMessageRes: Int?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        authorOrOrganisation: String,
        sourceType: SourceType,
        status: SourceStatus,
        publicationDate: KnownDate?,
        accessDate: KnownDate?,
        url: String,
        geographicScope: GeographicScope?,
        hemisphere: Hemisphere?,
        context: String,
        notes: String,
    ) -> Unit,
) {
    var draft by rememberSaveable(initialSource?.id, stateSaver = SourceEditorDraftSaver) {
        mutableStateOf(initialSource.toEditorDraft())
    }
    var localError by rememberSaveable(initialSource?.id) { mutableStateOf<Int?>(null) }
    var pickingPubDate by rememberSaveable(initialSource?.id) { mutableStateOf(false) }
    var pickingAccessDate by rememberSaveable(initialSource?.id) { mutableStateOf(false) }

    SourceEditorDatePickers(
        draft = draft,
        pickingPubDate = pickingPubDate,
        pickingAccessDate = pickingAccessDate,
        onDismissPub = { pickingPubDate = false },
        onConfirmPub = { picked ->
            draft = draft.copy(pubDate = picked)
            pickingPubDate = false
        },
        onDismissAccess = { pickingAccessDate = false },
        onConfirmAccess = { picked ->
            draft = draft.copy(accessDate = picked)
            pickingAccessDate = false
        },
    )

    SourceEditorAlertDialog(
        isEditing = initialSource != null,
        isSaving = isSaving,
        draft = draft,
        effectiveError = localError ?: errorMessageRes,
        onDraftChange = {
            draft = it
            localError = null
        },
        onPickPubDate = { pickingPubDate = true },
        onPickAccessDate = { pickingAccessDate = true },
        onConfirm = {
            when {
                draft.title.isBlank() && draft.author.isBlank() ->
                    localError = R.string.source_editor_error_title_or_author
                !isValidSourceUrl(draft.url) ->
                    localError = R.string.source_editor_error_invalid_url
                else ->
                    saveSourceDraft(initialSource?.id, draft, onSave)
            }
        },
        onDismiss = onDismiss,
    )
}

@Suppress("LongParameterList")
@Composable
private fun SourceEditorAlertDialog(
    isEditing: Boolean,
    isSaving: Boolean,
    draft: SourceEditorDraft,
    effectiveError: Int?,
    onDraftChange: (SourceEditorDraft) -> Unit,
    onPickPubDate: () -> Unit,
    onPickAccessDate: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.screenMargin).testTag("source_editor_dialog"),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(
                stringResource(
                    if (!isEditing) R.string.source_editor_create_title else R.string.source_editor_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                SourceEditorFormBody(
                    draft = draft,
                    onDraftChange = onDraftChange,
                    onPickPubDate = onPickPubDate,
                    onPickAccessDate = onPickAccessDate,
                    modifier = Modifier.weight(1f, fill = false),
                )
                effectiveError?.let { err ->
                    Text(
                        text = stringResource(err),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().testTag("source_editor_error_text"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onConfirm,
                modifier = Modifier.testTag("source_editor_save_button"),
            ) {
                Text(stringResource(R.string.source_editor_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("source_editor_cancel_button")) {
                Text(stringResource(R.string.source_editor_cancel_action))
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun SourceEditorDatePickers(
    draft: SourceEditorDraft,
    pickingPubDate: Boolean,
    pickingAccessDate: Boolean,
    onDismissPub: () -> Unit,
    onConfirmPub: (KnownDate) -> Unit,
    onDismissAccess: () -> Unit,
    onConfirmAccess: (KnownDate) -> Unit,
) {
    if (pickingPubDate) {
        SourceKnownDatePickerModal(initialDate = draft.pubDate, onDismiss = onDismissPub, onConfirm = onConfirmPub)
    }
    if (pickingAccessDate) {
        SourceKnownDatePickerModal(initialDate = draft.accessDate, onDismiss = onDismissAccess, onConfirm = onConfirmAccess)
    }
}

private fun saveSourceDraft(
    existingId: String?,
    draft: SourceEditorDraft,
    onSave: (
        String?,
        String,
        String,
        SourceType,
        SourceStatus,
        KnownDate?,
        KnownDate?,
        String,
        GeographicScope?,
        Hemisphere?,
        String,
        String,
    ) -> Unit,
) {
    onSave(
        existingId,
        draft.title,
        draft.author,
        draft.sourceType,
        draft.status,
        draft.pubDate,
        draft.accessDate,
        draft.url,
        draft.geoScope,
        draft.hemisphere,
        draft.context,
        draft.notes,
    )
}

@Composable
private fun SourceEditorFormBody(
    draft: SourceEditorDraft,
    onDraftChange: (SourceEditorDraft) -> Unit,
    onPickPubDate: () -> Unit,
    onPickAccessDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = draft.title,
            onValueChange = { onDraftChange(draft.copy(title = it)) },
            label = { Text(stringResource(R.string.source_editor_title_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("source_editor_title_input"),
        )
        OutlinedTextField(
            value = draft.author,
            onValueChange = { onDraftChange(draft.copy(author = it)) },
            label = { Text(stringResource(R.string.source_editor_author_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("source_editor_author_input"),
        )
        SourceTypeAndStatusSelectors(draft = draft, onDraftChange = onDraftChange)
        DatePickerRow(
            labelRes = R.string.source_editor_pub_date_label,
            date = draft.pubDate,
            onPick = onPickPubDate,
            onClear = { onDraftChange(draft.copy(pubDate = null)) },
            testTagPrefix = "source_editor_pub_date",
        )
        DatePickerRow(
            labelRes = R.string.source_editor_access_date_label,
            date = draft.accessDate,
            onPick = onPickAccessDate,
            onClear = { onDraftChange(draft.copy(accessDate = null)) },
            testTagPrefix = "source_editor_access_date",
        )
        SourceScopeAndHemisphereSelectors(draft = draft, onDraftChange = onDraftChange)
        SourceEditorUrlAndNotesFields(draft = draft, onDraftChange = onDraftChange)
    }
}

@Composable
private fun SourceEditorUrlAndNotesFields(
    draft: SourceEditorDraft,
    onDraftChange: (SourceEditorDraft) -> Unit,
) {
    OutlinedTextField(
        value = draft.url,
        onValueChange = { onDraftChange(draft.copy(url = it)) },
        label = { Text(stringResource(R.string.source_editor_url_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("source_editor_url_input"),
    )
    OutlinedTextField(
        value = draft.context,
        onValueChange = { onDraftChange(draft.copy(context = it)) },
        label = { Text(stringResource(R.string.source_editor_context_label)) },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("source_editor_context_input"),
    )
    OutlinedTextField(
        value = draft.notes,
        onValueChange = { onDraftChange(draft.copy(notes = it)) },
        label = { Text(stringResource(R.string.source_editor_notes_label)) },
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("source_editor_notes_input"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceTypeAndStatusSelectors(
    draft: SourceEditorDraft,
    onDraftChange: (SourceEditorDraft) -> Unit,
) {
    Text(stringResource(R.string.source_editor_type_label), style = MaterialTheme.typography.labelLarge)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SourceType.entries.forEach { entry ->
            FilterChip(
                selected = draft.sourceType == entry,
                onClick = { onDraftChange(draft.copy(sourceType = entry)) },
                label = { Text(stringResource(sourceTypeLabelRes(entry))) },
                modifier = Modifier.testTag("source_editor_type_${entry.id}"),
            )
        }
    }
    Text(stringResource(R.string.source_editor_status_label), style = MaterialTheme.typography.labelLarge)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SourceStatus.entries.forEach { entry ->
            FilterChip(
                selected = draft.status == entry,
                onClick = { onDraftChange(draft.copy(status = entry)) },
                label = { Text(stringResource(sourceStatusLabelRes(entry))) },
                modifier = Modifier.testTag("source_editor_status_${entry.id}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceScopeAndHemisphereSelectors(
    draft: SourceEditorDraft,
    onDraftChange: (SourceEditorDraft) -> Unit,
) {
    Text(stringResource(R.string.source_editor_scope_label), style = MaterialTheme.typography.labelLarge)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = draft.geoScope == null,
            onClick = { onDraftChange(draft.copy(geoScope = null)) },
            label = { Text(stringResource(R.string.source_editor_none_selected)) },
        )
        GeographicScope.entries.filter { it != GeographicScope.UNKNOWN }.forEach { entry ->
            FilterChip(
                selected = draft.geoScope == entry,
                onClick = { onDraftChange(draft.copy(geoScope = if (draft.geoScope == entry) null else entry)) },
                label = { Text(stringResource(geographicScopeLabelRes(entry))) },
            )
        }
    }
    Text(stringResource(R.string.source_editor_hemisphere_label), style = MaterialTheme.typography.labelLarge)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = draft.hemisphere == null,
            onClick = { onDraftChange(draft.copy(hemisphere = null)) },
            label = { Text(stringResource(R.string.source_editor_none_selected)) },
        )
        Hemisphere.entries.filter { it != Hemisphere.UNKNOWN }.forEach { entry ->
            FilterChip(
                selected = draft.hemisphere == entry,
                onClick = { onDraftChange(draft.copy(hemisphere = if (draft.hemisphere == entry) null else entry)) },
                label = { Text(stringResource(hemisphereLabelRes(entry))) },
            )
        }
    }
}

@Composable
private fun DatePickerRow(
    labelRes: Int,
    date: KnownDate?,
    onPick: () -> Unit,
    onClear: () -> Unit,
    testTagPrefix: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.xs)) {
            Text(stringResource(labelRes), style = MaterialTheme.typography.labelLarge)
            Text(
                text = date?.date?.let { DateFormatters.rememberMediumDate(it) } ?: stringResource(R.string.source_editor_none_selected),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            OutlinedButton(
                onClick = onPick,
                modifier = Modifier.testTag("${testTagPrefix}_pick"),
            ) {
                Text(stringResource(R.string.source_editor_pick_date_action))
            }
            if (date != null) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("${testTagPrefix}_clear"),
                ) {
                    Text(stringResource(R.string.source_editor_clear_date_action))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceKnownDatePickerModal(
    initialDate: KnownDate?,
    onDismiss: () -> Unit,
    onConfirm: (KnownDate) -> Unit,
) {
    val initialMillis =
        initialDate
            ?.date
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val localDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirm(KnownDate(date = localDate))
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text(stringResource(R.string.source_editor_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.source_editor_cancel_action))
            }
        },
    ) {
        DatePicker(state = pickerState)
    }
}
