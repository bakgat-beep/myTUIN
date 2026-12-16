package com.mytuin.gardenplanner.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.data.database.GARDEN_DATABASE_VERSION
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.platform.locale.AppLocaleController
import com.mytuin.gardenplanner.ui.home.DiagnosticsFooter
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import com.mytuin.gardenplanner.ui.theme.paperGrainBackground

private val SETTINGS_MAX_CONTENT_WIDTH = 720.dp
private val ICON_BADGE_SIZE = 40.dp
private val ICON_BADGE_CORNER = 12.dp
private val ICON_GLYPH_SIZE = 22.dp

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToPlantImportExport: () -> Unit,
    onNavigateToGardenPreferences: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToSources: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    Scaffold(
        modifier =
            modifier
                .paperGrainBackground(
                    baseColor = colorScheme.background,
                    highlightColor = colorScheme.surfaceContainerLowest,
                    warmTintColor = colorScheme.secondaryContainer,
                    grainColor = colorScheme.outline,
                ).testTag("settings_screen"),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_screen_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier =
                            Modifier
                                .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                                .testTag("settings_back_button"),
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
        SettingsContent(
            uiState = uiState,
            onSelectLanguage = { language ->
                viewModel.setLanguage(language)
                AppLocaleController.applyLocale(context, language.code, recreateOnLegacyChange = true)
            },
            onSelectUnitSystem = viewModel::setUnitSystem,
            onSelectThemeMode = viewModel::setThemeMode,
            onNavigateToBackup = onNavigateToBackup,
            onNavigateToPlantImportExport = onNavigateToPlantImportExport,
            onNavigateToGardenPreferences = onNavigateToGardenPreferences,
            onNavigateToHelp = onNavigateToHelp,
            onNavigateToSources = onNavigateToSources,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToPlantImportExport: () -> Unit,
    onNavigateToGardenPreferences: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = SETTINGS_MAX_CONTENT_WIDTH)
                    .testTag("settings_list"),
            contentPadding = PaddingValues(Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item(key = "intro_banner") { SettingsOfflineBanner() }
            item(key = "display_section") {
                DisplaySettingsSection(
                    selectedLanguage = AppLanguage.fromCode(uiState.languageCode),
                    unitSystem = uiState.unitSystem,
                    themeMode = uiState.themeMode,
                    onSelectLanguage = onSelectLanguage,
                    onSelectUnitSystem = onSelectUnitSystem,
                    onSelectThemeMode = onSelectThemeMode,
                )
            }
            item(key = "garden_section") {
                GardenAndRemindersSection(
                    remindersEnabled = uiState.remindersEnabled,
                    reminderFrequency = uiState.reminderFrequency,
                    onOpenGardenPreferences = onNavigateToGardenPreferences,
                )
            }
            item(key = "data_section") {
                BackupAndDataSection(
                    onOpenBackup = onNavigateToBackup,
                    onOpenPlantImportExport = onNavigateToPlantImportExport,
                )
            }
            item(key = "help_section") {
                HelpAndAboutSection(
                    onOpenHelp = onNavigateToHelp,
                    onOpenSources = onNavigateToSources,
                )
            }
            item(key = "diagnostics_footer") {
                DiagnosticsFooter(
                    appVersion = BuildConfig.VERSION_NAME,
                    schemaVersion = GARDEN_DATABASE_VERSION,
                    modifier = Modifier.testTag("settings_diagnostics_footer"),
                )
            }
        }
    }
}

@Composable
private fun SettingsOfflineBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.botanicalWashColors(),
        border = PaperCardDefaults.hairlineBorder(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(ICON_GLYPH_SIZE),
            )
            Text(
                text = stringResource(R.string.settings_offline_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun DisplaySettingsSection(
    selectedLanguage: AppLanguage,
    unitSystem: UnitSystem,
    themeMode: ThemeMode,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SettingsSectionHeader(R.string.settings_section_display)
        Card(
            modifier = Modifier.fillMaxWidth().testTag("settings_display_card"),
            colors = PaperCardDefaults.sheetColors(),
            border = PaperCardDefaults.hairlineBorder(),
            elevation = PaperCardDefaults.cardElevation(),
        ) {
            Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SettingsChipGroup(
                    icon = Icons.Filled.Language,
                    labelRes = R.string.preferences_language_label,
                    options = AppLanguage.entries,
                    selected = selectedLanguage,
                    optionLabel = { settingsLanguageLabel(it) },
                    optionTag = { "settings_lang_${it.name.lowercase()}" },
                    onSelect = onSelectLanguage,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsChipGroup(
                    icon = Icons.Filled.Straighten,
                    labelRes = R.string.preferences_units_label,
                    hintRes = R.string.settings_units_hint,
                    options = UnitSystem.entries,
                    selected = unitSystem,
                    optionLabel = { settingsUnitLabel(it) },
                    optionTag = { "settings_unit_${it.id}" },
                    onSelect = onSelectUnitSystem,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsChipGroup(
                    icon = Icons.Filled.Palette,
                    labelRes = R.string.preferences_theme_label,
                    options = ThemeMode.entries,
                    selected = themeMode,
                    optionLabel = { settingsThemeLabel(it) },
                    optionTag = { "settings_theme_${it.id}" },
                    onSelect = onSelectThemeMode,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingsChipGroup(
    icon: ImageVector,
    @StringRes labelRes: Int,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    optionTag: (T) -> String,
    onSelect: (T) -> Unit,
    @StringRes hintRes: Int? = null,
) {
    SettingGroupLabel(icon, labelRes)
    if (hintRes != null) {
        Text(
            text = stringResource(hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(optionLabel(option)) },
                modifier =
                    Modifier
                        .sizeIn(minHeight = TouchTarget.minimum)
                        .testTag(optionTag(option)),
            )
        }
    }
}

@Composable
private fun GardenAndRemindersSection(
    remindersEnabled: Boolean,
    reminderFrequency: ReminderFrequency,
    onOpenGardenPreferences: () -> Unit,
) {
    val badgeText =
        if (remindersEnabled) {
            stringResource(
                R.string.settings_reminders_badge_on,
                stringResource(reminderFrequencyLabelRes(reminderFrequency)),
            )
        } else {
            stringResource(R.string.settings_reminders_badge_off)
        }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SettingsSectionHeader(R.string.settings_section_garden)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = PaperCardDefaults.sheetColors(),
            border = PaperCardDefaults.hairlineBorder(),
            elevation = PaperCardDefaults.cardElevation(),
        ) {
            Column {
                SettingsNavigationRow(
                    icon = Icons.Filled.Notifications,
                    titleRes = R.string.settings_reminders_row_title,
                    subtitleRes = R.string.settings_reminders_row_subtitle,
                    trailingBadge = badgeText,
                    testTag = "settings_reminders_row",
                    onClick = onOpenGardenPreferences,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = Spacing.l),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                SettingsNavigationRow(
                    icon = Icons.Filled.Tune,
                    titleRes = R.string.preferences_screen_title,
                    subtitleRes = R.string.settings_garden_prefs_row_subtitle,
                    testTag = "settings_garden_preferences_row",
                    onClick = onOpenGardenPreferences,
                )
            }
        }
    }
}

@Composable
private fun BackupAndDataSection(
    onOpenBackup: () -> Unit,
    onOpenPlantImportExport: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SettingsSectionHeader(R.string.settings_section_data)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = PaperCardDefaults.sheetColors(),
            border = PaperCardDefaults.hairlineBorder(),
            elevation = PaperCardDefaults.cardElevation(),
        ) {
            Column {
                SettingsNavigationRow(
                    icon = Icons.Filled.Download,
                    titleRes = R.string.import_export_title,
                    subtitleRes = R.string.settings_backup_row_subtitle,
                    testTag = "settings_backup_row",
                    onClick = onOpenBackup,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = Spacing.l),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                SettingsNavigationRow(
                    icon = Icons.Filled.Eco,
                    titleRes = R.string.settings_plant_transfer_row_title,
                    subtitleRes = R.string.settings_plant_transfer_row_subtitle,
                    testTag = "settings_plant_transfer_row",
                    onClick = onOpenPlantImportExport,
                )
            }
        }
    }
}

@Composable
private fun HelpAndAboutSection(
    onOpenHelp: () -> Unit,
    onOpenSources: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SettingsSectionHeader(R.string.settings_section_help)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = PaperCardDefaults.sheetColors(),
            border = PaperCardDefaults.hairlineBorder(),
            elevation = PaperCardDefaults.cardElevation(),
        ) {
            Column {
                SettingsNavigationRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    titleRes = R.string.settings_help_row_title,
                    subtitleRes = R.string.settings_help_row_subtitle,
                    testTag = "settings_help_row",
                    onClick = onOpenHelp,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = Spacing.l),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                SettingsNavigationRow(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    titleRes = R.string.sources_screen_title,
                    subtitleRes = R.string.settings_sources_row_subtitle,
                    testTag = "settings_sources_row",
                    onClick = onOpenSources,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    @StringRes titleRes: Int,
) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = Spacing.xs),
    )
}

@Composable
private fun SettingGroupLabel(
    icon: ImageVector,
    @StringRes labelRes: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(ICON_GLYPH_SIZE),
        )
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    testTag: String,
    onClick: () -> Unit,
    trailingBadge: String? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = TouchTarget.minimum)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.l, vertical = Spacing.m)
                .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(ICON_BADGE_SIZE)
                    .clip(RoundedCornerShape(ICON_BADGE_CORNER))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(ICON_GLYPH_SIZE),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trailingBadge != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(ICON_BADGE_CORNER),
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun settingsLanguageLabel(language: AppLanguage): String =
    when (language) {
        AppLanguage.SYSTEM -> stringResource(R.string.preferences_language_system)
        AppLanguage.ENGLISH -> stringResource(R.string.preferences_language_english)
        AppLanguage.AFRIKAANS -> stringResource(R.string.preferences_language_afrikaans)
    }

@Composable
private fun settingsUnitLabel(system: UnitSystem): String =
    when (system) {
        UnitSystem.METRIC -> stringResource(R.string.preferences_units_metric)
        UnitSystem.IMPERIAL -> stringResource(R.string.preferences_units_imperial)
    }

@Composable
private fun settingsThemeLabel(mode: ThemeMode): String =
    when (mode) {
        ThemeMode.SYSTEM -> stringResource(R.string.preferences_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.preferences_theme_light)
        ThemeMode.DARK -> stringResource(R.string.preferences_theme_dark)
    }

@StringRes
private fun reminderFrequencyLabelRes(frequency: ReminderFrequency): Int =
    when (frequency) {
        ReminderFrequency.DAILY -> R.string.preferences_reminders_freq_daily
        ReminderFrequency.EVERY_THREE_DAYS -> R.string.preferences_reminders_freq_every_three_days
        ReminderFrequency.WEEKLY -> R.string.preferences_reminders_freq_weekly
    }
