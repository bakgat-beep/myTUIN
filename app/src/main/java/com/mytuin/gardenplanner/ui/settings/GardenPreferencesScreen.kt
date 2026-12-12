package com.mytuin.gardenplanner.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.data.database.GARDEN_DATABASE_VERSION
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.platform.locale.AppLocaleController
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.gardenPriorityLabelRes
import com.mytuin.gardenplanner.ui.home.DiagnosticsFooter
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenPreferencesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GardenPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            viewModel.refreshPermissionState()
        }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionState()
    }
    ObservePreferenceMessages(uiState = uiState, snackbarHostState = snackbarHostState, viewModel = viewModel)

    Scaffold(
        modifier = modifier.testTag("garden_preferences_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.preferences_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("preferences_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
                    }
                },
            )
        },
    ) { innerPadding ->
        GardenPreferencesContent(
            uiState = uiState,
            onSetPriority = viewModel::setPriority,
            onSetPlantPref = viewModel::setPlantPreference,
            onSetThemeMode = viewModel::setThemeMode,
            onSetUnitSystem = viewModel::setUnitSystem,
            onSetLanguage = { language ->
                viewModel.setLanguage(language)
                AppLocaleController.applyLocale(context, language.code, recreateOnLegacyChange = true)
            },
            onSetIncludeExperimentalRules = viewModel::setIncludeExperimentalRules,
            onToggleReminders = { enabled ->
                viewModel.setRemindersEnabled(enabled)
                if (enabled && needsRuntimeNotificationPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSelectReminderFrequency = viewModel::setReminderFrequency,
            onSetQuietHours = viewModel::setQuietHours,
            onToggleReminderCategory = viewModel::toggleReminderCategory,
            onOpenNotificationSettings = { openAppNotificationSettings(context) },
            onCheckRemindersNow = viewModel::checkRemindersNow,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun ObservePreferenceMessages(
    uiState: GardenPreferencesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: GardenPreferencesViewModel,
) {
    val resolvedErrorText = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
    val resolvedStatusText =
        uiState.statusMessageRes?.let { resId ->
            uiState.statusMessageArg?.let { arg -> stringResource(resId, arg) } ?: stringResource(resId)
        } ?: uiState.statusMessage

    LaunchedEffect(resolvedErrorText) {
        val message = resolvedErrorText ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    LaunchedEffect(resolvedStatusText) {
        val message = resolvedStatusText ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatus()
    }
}

private fun needsRuntimeNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

private fun openAppNotificationSettings(context: Context) {
    val notificationSettingsIntent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    val fallbackIntent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    val resolved =
        if (notificationSettingsIntent.resolveActivity(context.packageManager) != null) {
            notificationSettingsIntent
        } else {
            fallbackIntent
        }
    context.startActivity(resolved)
}

@Suppress("LongParameterList")
@Composable
fun GardenPreferencesContent(
    uiState: GardenPreferencesUiState,
    onSetPriority: (GardenPreferenceKey, GardenPriority?) -> Unit,
    onSetPlantPref: (String, GardenPlantPreferenceKind?) -> Unit,
    modifier: Modifier = Modifier,
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetUnitSystem: (UnitSystem) -> Unit = {},
    onSetLanguage: (AppLanguage) -> Unit = {},
    onSetIncludeExperimentalRules: (Boolean) -> Unit = {},
    onToggleReminders: (Boolean) -> Unit = {},
    onSelectReminderFrequency: (ReminderFrequency) -> Unit = {},
    onSetQuietHours: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onToggleReminderCategory: (InboxItemType) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onCheckRemindersNow: () -> Unit = {},
) {
    if (uiState.isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "appearance_header") {
            Text(text = stringResource(R.string.preferences_appearance_header), style = MaterialTheme.typography.titleMedium)
        }
        item(key = "appearance_card") {
            AppearanceAndUnitsCard(
                themeMode = uiState.themeMode,
                unitSystem = uiState.unitSystem,
                selectedLanguage = AppLanguage.fromCode(uiState.languageCode),
                onSelectTheme = onSetThemeMode,
                onSelectUnitSystem = onSetUnitSystem,
                onSelectLanguage = onSetLanguage,
            )
        }
        item(key = "rec_rules_card") {
            RecommendationRulesCard(
                includeExperimentalRules = uiState.includeExperimentalRules,
                onToggleExperimentalRules = onSetIncludeExperimentalRules,
            )
        }
        item(key = "reminders_card") {
            ReminderPreferencesCard(
                uiState = uiState,
                onToggleReminders = onToggleReminders,
                onSelectFrequency = onSelectReminderFrequency,
                onSetQuietHours = onSetQuietHours,
                onToggleCategory = onToggleReminderCategory,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onCheckRemindersNow = onCheckRemindersNow,
            )
        }
        gardenPreferenceItems(
            uiState = uiState,
            onSetPriority = onSetPriority,
            onSetPlantPref = onSetPlantPref,
        )
        item(key = "diagnostics_footer") {
            DiagnosticsFooter(appVersion = BuildConfig.VERSION_NAME, schemaVersion = GARDEN_DATABASE_VERSION)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.gardenPreferenceItems(
    uiState: GardenPreferencesUiState,
    onSetPriority: (GardenPreferenceKey, GardenPriority?) -> Unit,
    onSetPlantPref: (String, GardenPlantPreferenceKind?) -> Unit,
) {
    if (uiState.garden == null) {
        item(key = "no_garden_notice") {
            EmptyState(
                title = stringResource(R.string.empty_garden_title),
                description = stringResource(R.string.preferences_no_garden_description),
                icon = Icons.Filled.Yard,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.m),
            )
        }
    } else {
        item(key = "goals_header") {
            Text(
                text = stringResource(R.string.preferences_goals_header),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
        items(GardenPreferenceKey.entries, key = { it.id }) { key ->
            ScalarPreferenceCard(
                key = key,
                selected = uiState.scalarPriorities[key],
                onSelect = { priority -> onSetPriority(key, priority) },
            )
        }
        item(key = "plants_header") {
            Text(
                text = stringResource(R.string.preferences_plants_header),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.s),
            )
        }
        items(uiState.plants, key = { it.id }) { plant ->
            PlantPreferenceRow(
                plant = plant,
                currentKind = uiState.plantPreferences[plant.id],
                onSelect = { kind -> onSetPlantPref(plant.id, kind) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceAndUnitsCard(
    themeMode: ThemeMode,
    unitSystem: UnitSystem,
    selectedLanguage: AppLanguage,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("pref_appearance_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.preferences_theme_label), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        label = { Text(themeLabel(mode)) },
                        modifier = Modifier.testTag("pref_theme_${mode.id}"),
                    )
                }
            }
            Text(text = stringResource(R.string.preferences_units_label), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                UnitSystem.entries.forEach { system ->
                    FilterChip(
                        selected = unitSystem == system,
                        onClick = { onSelectUnitSystem(system) },
                        label = { Text(unitLabel(system)) },
                        modifier = Modifier.testTag("pref_unit_${system.id}"),
                    )
                }
            }
            Text(text = stringResource(R.string.preferences_language_label), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                AppLanguage.entries.forEach { language ->
                    FilterChip(
                        selected = selectedLanguage == language,
                        onClick = { onSelectLanguage(language) },
                        label = { Text(languageLabel(language)) },
                        modifier = Modifier.testTag("pref_lang_${language.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendationRulesCard(
    includeExperimentalRules: Boolean,
    onToggleExperimentalRules: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("pref_rec_rules_card")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(text = stringResource(R.string.preferences_rec_rules_header), style = MaterialTheme.typography.labelLarge)
                Text(text = stringResource(R.string.preferences_experimental_rules_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(R.string.preferences_experimental_rules_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = includeExperimentalRules,
                onCheckedChange = onToggleExperimentalRules,
                modifier = Modifier.testTag("pref_experimental_rules_switch"),
            )
        }
    }
}

@Composable
private fun themeLabel(mode: ThemeMode): String =
    when (mode) {
        ThemeMode.SYSTEM -> stringResource(R.string.preferences_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.preferences_theme_light)
        ThemeMode.DARK -> stringResource(R.string.preferences_theme_dark)
    }

@Composable
private fun unitLabel(system: UnitSystem): String =
    when (system) {
        UnitSystem.METRIC -> stringResource(R.string.preferences_units_metric)
        UnitSystem.IMPERIAL -> stringResource(R.string.preferences_units_imperial)
    }

@Composable
private fun languageLabel(language: AppLanguage): String =
    when (language) {
        AppLanguage.SYSTEM -> stringResource(R.string.preferences_language_system)
        AppLanguage.ENGLISH -> stringResource(R.string.preferences_language_english)
        AppLanguage.AFRIKAANS -> stringResource(R.string.preferences_language_afrikaans)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScalarPreferenceCard(
    key: GardenPreferenceKey,
    selected: GardenPriority?,
    onSelect: (GardenPriority?) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("pref_card_${key.id}")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = keyLabel(key), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                FilterChip(
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    label = { Text(stringResource(R.string.preferences_unset)) },
                    modifier = Modifier.testTag("pref_${key.id}_unset"),
                )
                GardenPriority.entries.forEach { prio ->
                    FilterChip(
                        selected = selected == prio,
                        onClick = { onSelect(prio) },
                        label = { Text(stringResource(gardenPriorityLabelRes(prio))) },
                        modifier = Modifier.testTag("pref_${key.id}_${prio.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlantPreferenceRow(
    plant: Plant,
    currentKind: GardenPlantPreferenceKind?,
    onSelect: (GardenPlantPreferenceKind?) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plant.canonicalName, style = MaterialTheme.typography.bodyLarge)
                plant.family?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(
                    selected = currentKind == GardenPlantPreferenceKind.FAVOURITE,
                    onClick = {
                        onSelect(if (currentKind == GardenPlantPreferenceKind.FAVOURITE) null else GardenPlantPreferenceKind.FAVOURITE)
                    },
                    label = { Text(stringResource(R.string.preferences_favourite)) },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    modifier = Modifier.testTag("plant_pref_fav_${plant.id}"),
                )
                FilterChip(
                    selected = currentKind == GardenPlantPreferenceKind.AVOID,
                    onClick = {
                        onSelect(if (currentKind == GardenPlantPreferenceKind.AVOID) null else GardenPlantPreferenceKind.AVOID)
                    },
                    label = { Text(stringResource(R.string.preferences_avoid)) },
                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                    modifier = Modifier.testTag("plant_pref_avoid_${plant.id}"),
                )
            }
        }
    }
}

@Composable
private fun keyLabel(key: GardenPreferenceKey): String =
    when (key) {
        GardenPreferenceKey.WATER_CONSERVATION_PRIORITY -> stringResource(R.string.pref_water_conservation)
        GardenPreferenceKey.POLLINATOR_PRIORITY -> stringResource(R.string.pref_pollinator_support)
        GardenPreferenceKey.LOW_MAINTENANCE_PREFERENCE -> stringResource(R.string.pref_low_maintenance)
        GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY -> stringResource(R.string.pref_food_production)
        GardenPreferenceKey.NATIVE_PLANT_PREFERENCE -> stringResource(R.string.pref_native_plants)
        GardenPreferenceKey.EXPERIMENTATION_PREFERENCE -> stringResource(R.string.pref_experimentation)
    }
