package com.mytuin.gardenplanner.ui.sources

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.sourceStatusLabelRes

@Composable
fun SourceStatusPill(
    status: SourceStatus,
    modifier: Modifier = Modifier,
) {
    val (containerColor, contentColor, borderColor) = sourceStatusColors(status)
    StatusPill(
        text = stringResource(sourceStatusLabelRes(status)),
        containerColor = containerColor,
        contentColor = contentColor,
        borderColor = borderColor,
        modifier = modifier,
    )
}

@Composable
private fun sourceStatusColors(status: SourceStatus): Triple<Color, Color, Color> =
    when (status) {
        SourceStatus.VERIFIED ->
            Triple(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            )
        SourceStatus.PARTIALLY_VERIFIED ->
            Triple(
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
            )
        SourceStatus.OUTDATED, SourceStatus.SUPERSEDED ->
            Triple(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
            )
        SourceStatus.DISPUTED, SourceStatus.UNAVAILABLE ->
            Triple(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            )
        SourceStatus.UNVERIFIED ->
            Triple(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.onSurfaceVariant,
                MaterialTheme.colorScheme.outlineVariant,
            )
    }

@Composable
fun sourceDisplayTitle(source: Source): String =
    source.title?.takeIf { it.isNotBlank() }
        ?: source.authorOrOrganisation?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.sources_untitled)
