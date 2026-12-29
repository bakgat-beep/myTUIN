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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.gardenPriorityLabelRes
import com.mytuin.gardenplanner.ui.navigation.Routes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

private const val REMINDERS_CARD_INDEX = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenPreferencesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialFocusSection: String? = null,
    viewModel: GardenPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.setRemindersEnabled(granted)
            viewModel.refreshPermissionState()
        }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionState()
    }
    ObservePreferenceMessages(uiState = uiState, snackbarHostState = snackbarHostState, viewModel = viewModel)

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("garden_preferences_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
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
            onSetIncludeExperimentalRules = viewModel::setIncludeExperimentalRules,
            onSetWeatherEnabled = viewModel::setWeatherEnabled,
            onSelectReminderTimeSlot = viewModel::setReminderTimeSlot,
            onToggleReminders = { enabled ->
                if (enabled && needsRuntimeNotificationPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.setRemindersEnabled(enabled)
                }
            },
            onSelectReminderFrequency = viewModel::setReminderFrequency,
            onSetQuietHours = viewModel::setQuietHours,
            onToggleReminderCategory = viewModel::toggleReminderCategory,
            onOpenNotificationSettings = { openAppNotificationSettings(context) },
            onCheckRemindersNow = viewModel::checkRemindersNow,
            initialFocusSection = initialFocusSection,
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
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearError()
        }
    }

    LaunchedEffect(resolvedStatusText) {
        val message = resolvedStatusText ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearStatus()
        }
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
    onSetIncludeExperimentalRules: (Boolean) -> Unit = {},
    onSetWeatherEnabled: (Boolean) -> Unit = {},
    onSelectReminderTimeSlot: (ReminderTimeSlot) -> Unit = {},
    onToggleReminders: (Boolean) -> Unit = {},
    onSelectReminderFrequency: (ReminderFrequency) -> Unit = {},
    onSetQuietHours: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onToggleReminderCategory: (InboxItemType) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onCheckRemindersNow: () -> Unit = {},
    initialFocusSection: String? = null,
) {
    if (uiState.isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val listState = rememberLazyListState()
    var plantSearchQuery by rememberSaveable { mutableStateOf("") }
    var plantPrefFilter by rememberSaveable { mutableStateOf(PlantPrefFilter.ALL) }
    var hasScrolledToFocus by rememberSaveable(initialFocusSection) { mutableStateOf(false) }

    LaunchedEffect(initialFocusSection, uiState.isLoading) {
        if (!hasScrolledToFocus && initialFocusSection == Routes.GARDEN_PREFERENCES_FOCUS_REMINDERS) {
            hasScrolledToFocus = true
            listState.animateScrollToItem(REMINDERS_CARD_INDEX)
        }
    }

    val filteredPlants =
        remember(uiState.plants, plantSearchQuery, plantPrefFilter, uiState.plantPreferences) {
            filterPlants(uiState.plants, plantSearchQuery, plantPrefFilter, uiState.plantPreferences)
        }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "rec_rules_card") {
            RecommendationRulesCard(
                includeExperimentalRules = uiState.includeExperimentalRules,
                onToggleExperimentalRules = onSetIncludeExperimentalRules,
            )
        }
        item(key = "weather_card") {
            WeatherPreferencesCard(
                weatherEnabled = uiState.weatherEnabled,
                onToggleWeatherEnabled = onSetWeatherEnabled,
            )
        }
        item(key = "reminders_card") {
            ReminderPreferencesCard(
                uiState = uiState,
                onToggleReminders = onToggleReminders,
                onSelectFrequency = onSelectReminderFrequency,
                onSelectTimeSlot = onSelectReminderTimeSlot,
                onSetQuietHours = onSetQuietHours,
                onToggleCategory = onToggleReminderCategory,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onCheckRemindersNow = onCheckRemindersNow,
            )
        }
        gardenPreferenceItems(
            uiState = uiState,
            filteredPlants = filteredPlants,
            plantSearchQuery = plantSearchQuery,
            plantPrefFilter = plantPrefFilter,
            onPlantSearchQueryChange = { plantSearchQuery = it },
            onPlantPrefFilterChange = { plantPrefFilter = it },
            onSetPriority = onSetPriority,
            onSetPlantPref = onSetPlantPref,
        )
        item(key = "diagnostics_footer") {
            DiagnosticsFooter(appVersion = BuildConfig.VERSION_NAME, schemaVersion = GARDEN_DATABASE_VERSION)
        }
    }
}

private enum class PlantPrefFilter {
    ALL,
    FAVOURITE,
    AVOID,
}

@Suppress("LongParameterList")
private fun androidx.compose.foundation.lazy.LazyListScope.gardenPreferenceItems(
    uiState: GardenPreferencesUiState,
    filteredPlants: List<Plant>,
    plantSearchQuery: String,
    plantPrefFilter: PlantPrefFilter,
    onPlantSearchQueryChange: (String) -> Unit,
    onPlantPrefFilterChange: (PlantPrefFilter) -> Unit,
    onSetPriority: (GardenPreferenceKey, GardenPriority?) -> Unit,
    onSetPlantPref: (String, GardenPlantPreferenceKind?) -> Unit,
) {
    if (uiState.garden == null) {
        item(key = "no_garden_notice") {
            EmptyState(
                title = stringResource(R.string.empty_garden_title),
                description = stringResource(R.string.preferences_no_garden_description),
                icon = Icons.Filled.Yard,
                scrollable = false,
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
        plantPreferenceSection(
            allPlantsCount = uiState.plants.size,
            filteredPlants = filteredPlants,
            plantSearchQuery = plantSearchQuery,
            plantPrefFilter = plantPrefFilter,
            plantPreferences = uiState.plantPreferences,
            onPlantSearchQueryChange = onPlantSearchQueryChange,
            onPlantPrefFilterChange = onPlantPrefFilterChange,
            onSetPlantPref = onSetPlantPref,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("LongParameterList")
private fun androidx.compose.foundation.lazy.LazyListScope.plantPreferenceSection(
    allPlantsCount: Int,
    filteredPlants: List<Plant>,
    plantSearchQuery: String,
    plantPrefFilter: PlantPrefFilter,
    plantPreferences: Map<String, GardenPlantPreferenceKind>,
    onPlantSearchQueryChange: (String) -> Unit,
    onPlantPrefFilterChange: (PlantPrefFilter) -> Unit,
    onSetPlantPref: (String, GardenPlantPreferenceKind?) -> Unit,
) {
    item(key = "plants_header") {
        Text(
            text = stringResource(R.string.preferences_plants_header),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = Spacing.s),
        )
    }
    if (allPlantsCount > 0) {
        item(key = "plants_search") {
            PlantSearchField(
                query = plantSearchQuery,
                onQueryChange = onPlantSearchQueryChange,
            )
        }
        item(key = "plants_pref_filter") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                PlantPrefFilter.entries.forEach { filter ->
                    val labelRes =
                        when (filter) {
                            PlantPrefFilter.ALL -> R.string.common_filter_all
                            PlantPrefFilter.FAVOURITE -> R.string.preferences_favourite
                            PlantPrefFilter.AVOID -> R.string.preferences_avoid
                        }
                    FilterChip(
                        selected = plantPrefFilter == filter,
                        onClick = { onPlantPrefFilterChange(filter) },
                        label = { Text(stringResource(labelRes)) },
                        modifier =
                            Modifier
                                .sizeIn(minHeight = TouchTarget.minimum)
                                .testTag("pref_plants_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }
    }
    if (filteredPlants.isEmpty() && (plantSearchQuery.isNotBlank() || plantPrefFilter != PlantPrefFilter.ALL)) {
        item(key = "plants_search_empty") {
            Text(
                text = stringResource(R.string.preferences_plants_search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.s).testTag("pref_plants_search_empty"),
            )
        }
    } else {
        items(filteredPlants, key = { it.id }) { plant ->
            PlantPreferenceRow(
                plant = plant,
                currentKind = plantPreferences[plant.id],
                onSelect = { kind -> onSetPlantPref(plant.id, kind) },
            )
        }
    }
}

private fun filterPlants(
    plants: List<Plant>,
    rawQuery: String,
    filter: PlantPrefFilter,
    plantPreferences: Map<String, GardenPlantPreferenceKind>,
): List<Plant> {
    val query = rawQuery.trim()
    return plants.filter { plant ->
        val matchesPref =
            when (filter) {
                PlantPrefFilter.ALL -> true
                PlantPrefFilter.FAVOURITE -> plantPreferences[plant.id] == GardenPlantPreferenceKind.FAVOURITE
                PlantPrefFilter.AVOID -> plantPreferences[plant.id] == GardenPlantPreferenceKind.AVOID
            }
        val matchesQuery =
            query.isEmpty() ||
                plant.canonicalName.contains(query, ignoreCase = true) ||
                plant.family?.contains(query, ignoreCase = true) == true
        matchesPref && matchesQuery
    }
}

@Composable
private fun PlantSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        label = { Text(stringResource(R.string.preferences_plants_search_label)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon =
            if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.plants_clear_search_cd),
                        )
                    }
                }
            } else {
                null
            },
        modifier = Modifier.fillMaxWidth().testTag("pref_plants_search_input"),
    )
}

@Composable
private fun RecommendationRulesCard(
    includeExperimentalRules: Boolean,
    onToggleExperimentalRules: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("pref_rec_rules_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScalarPreferenceCard(
    key: GardenPreferenceKey,
    selected: GardenPriority?,
    onSelect: (GardenPriority?) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("pref_card_${key.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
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
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("pref_${key.id}_unset"),
                )
                GardenPriority.entries.forEach { prio ->
                    FilterChip(
                        selected = selected == prio,
                        onClick = { onSelect(prio) },
                        label = { Text(stringResource(gardenPriorityLabelRes(prio))) },
                        modifier =
                            Modifier
                                .sizeIn(minHeight = TouchTarget.minimum)
                                .testTag("pref_${key.id}_${prio.id}"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantPreferenceRow(
    plant: Plant,
    currentKind: GardenPlantPreferenceKind?,
    onSelect: (GardenPlantPreferenceKind?) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(plant.canonicalName, style = MaterialTheme.typography.bodyLarge)
            plant.family?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                FilterChip(
                    selected = currentKind == GardenPlantPreferenceKind.FAVOURITE,
                    onClick = {
                        onSelect(if (currentKind == GardenPlantPreferenceKind.FAVOURITE) null else GardenPlantPreferenceKind.FAVOURITE)
                    },
                    label = { Text(stringResource(R.string.preferences_favourite)) },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("plant_pref_fav_${plant.id}"),
                )
                FilterChip(
                    selected = currentKind == GardenPlantPreferenceKind.AVOID,
                    onClick = {
                        onSelect(if (currentKind == GardenPlantPreferenceKind.AVOID) null else GardenPlantPreferenceKind.AVOID)
                    },
                    label = { Text(stringResource(R.string.preferences_avoid)) },
                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                    modifier =
                        Modifier
                            .sizeIn(minHeight = TouchTarget.minimum)
                            .testTag("plant_pref_avoid_${plant.id}"),
                )
            }
        }
    }
}

@Composable
private fun WeatherPreferencesCard(
    weatherEnabled: Boolean,
    onToggleWeatherEnabled: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("pref_weather_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(text = stringResource(R.string.pref_weather_header), style = MaterialTheme.typography.labelLarge)
                    Text(text = stringResource(R.string.pref_weather_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.pref_weather_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = weatherEnabled,
                    onCheckedChange = onToggleWeatherEnabled,
                    modifier = Modifier.testTag("pref_weather_switch"),
                )
            }
            Text(
                text = stringResource(R.string.pref_weather_attribution_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
