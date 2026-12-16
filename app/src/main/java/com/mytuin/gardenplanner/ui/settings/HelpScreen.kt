package com.mytuin.gardenplanner.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.data.database.GARDEN_DATABASE_VERSION
import com.mytuin.gardenplanner.ui.home.DiagnosticsFooter
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import com.mytuin.gardenplanner.ui.theme.paperGrainBackground

private val HELP_MAX_CONTENT_WIDTH = 720.dp
private val HELP_ICON_SIZE = 22.dp

private data class HelpGuideTopic(
    val key: String,
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
)

private val HELP_TOPICS =
    listOf(
        HelpGuideTopic(
            key = "map",
            icon = Icons.Filled.Map,
            titleRes = R.string.help_topic_map_title,
            bodyRes = R.string.help_topic_map_body,
        ),
        HelpGuideTopic(
            key = "plants",
            icon = Icons.Filled.Eco,
            titleRes = R.string.help_topic_plants_title,
            bodyRes = R.string.help_topic_plants_body,
        ),
        HelpGuideTopic(
            key = "backup",
            icon = Icons.Filled.Download,
            titleRes = R.string.help_topic_backup_title,
            bodyRes = R.string.help_topic_backup_body,
        ),
        HelpGuideTopic(
            key = "display",
            icon = Icons.Filled.Straighten,
            titleRes = R.string.help_topic_display_title,
            bodyRes = R.string.help_topic_display_body,
        ),
        HelpGuideTopic(
            key = "offline",
            icon = Icons.Filled.CloudOff,
            titleRes = R.string.help_topic_offline_title,
            bodyRes = R.string.help_topic_offline_body,
        ),
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onNavigateBack: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Scaffold(
        modifier =
            modifier
                .paperGrainBackground(
                    baseColor = colorScheme.background,
                    highlightColor = colorScheme.surfaceContainerLowest,
                    warmTintColor = colorScheme.secondaryContainer,
                    grainColor = colorScheme.outline,
                ).testTag("help_screen"),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.help_screen_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier =
                            Modifier
                                .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                                .testTag("help_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        HelpContent(
            onNavigateToBackup = onNavigateToBackup,
            onNavigateToSources = onNavigateToSources,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
fun HelpContent(
    onNavigateToBackup: () -> Unit,
    onNavigateToSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = HELP_MAX_CONTENT_WIDTH)
                    .testTag("help_list"),
            contentPadding = PaddingValues(Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item(key = "intro") {
                Text(
                    text = stringResource(R.string.help_intro_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.xs),
                )
            }
            items(HELP_TOPICS, key = { it.key }) { topic ->
                HelpTopicCard(topic)
            }
            item(key = "quick_actions") {
                HelpQuickActionsCard(
                    onNavigateToBackup = onNavigateToBackup,
                    onNavigateToSources = onNavigateToSources,
                )
            }
            item(key = "diagnostics_footer") {
                DiagnosticsFooter(
                    appVersion = BuildConfig.VERSION_NAME,
                    schemaVersion = GARDEN_DATABASE_VERSION,
                )
            }
        }
    }
}

@Composable
private fun HelpTopicCard(topic: HelpGuideTopic) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("help_topic_${topic.key}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = topic.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HELP_ICON_SIZE),
                )
                Text(
                    text = stringResource(topic.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text = stringResource(topic.bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HelpQuickActionsCard(
    onNavigateToBackup: () -> Unit,
    onNavigateToSources: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sandstoneWashColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                text = stringResource(R.string.help_quick_links_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            FilledTonalButton(
                onClick = onNavigateToBackup,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = TouchTarget.minimum)
                        .testTag("help_open_backup_button"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(Modifier.size(Spacing.s))
                Text(stringResource(R.string.import_export_title))
            }
            OutlinedButton(
                onClick = onNavigateToSources,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = TouchTarget.minimum)
                        .testTag("help_open_sources_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                Spacer(Modifier.size(Spacing.s))
                Text(stringResource(R.string.sources_screen_title))
            }
        }
    }
}
