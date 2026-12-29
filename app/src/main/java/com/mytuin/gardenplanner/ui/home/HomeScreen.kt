package com.mytuin.gardenplanner.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import com.mytuin.gardenplanner.ui.weather.WeatherSummaryCard
import java.time.ZoneId

private val HOME_BOTTOM_CLEARANCE = 88.dp
private val HOME_MAX_CONTENT_WIDTH = 840.dp

@Suppress("LongParameterList")
@Composable
fun HomeScreen(
    onNavigateToCreateGarden: () -> Unit,
    onGardenClick: (gardenId: String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToInbox: () -> Unit = {},
    onInboxItemClick: (InboxItem) -> Unit = { onNavigateToInbox() },
    onNavigateToAddSpace: () -> Unit = {},
    onNavigateToAddPlant: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onExperimentClick: (experimentId: String) -> Unit = { onNavigateToExperiments() },
    onNavigateToSources: () -> Unit = {},
    onNavigateToHarvestAnalytics: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onPlanClick: (planId: String) -> Unit = {},
    onFeedItemClick: (HomeFeedItem) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorRes = (uiState as? HomeUiState.Ready)?.errorMessageRes
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onScreenResumed()
    }
    LaunchedEffect(errorRes) {
        val resId = errorRes ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(context.getString(resId))
        } finally {
            viewModel.clearError()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        HomeContent(
            uiState = uiState,
            onNavigateToCreateGarden = onNavigateToCreateGarden,
            onGardenClick = onGardenClick,
            onNavigateToPlanner = onNavigateToPlanner,
            onNavigateToInbox = onNavigateToInbox,
            onInboxItemClick = onInboxItemClick,
            onNavigateToAddSpace = onNavigateToAddSpace,
            onNavigateToAddPlant = onNavigateToAddPlant,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToSoil = onNavigateToSoil,
            onNavigateToHistory = onNavigateToHistory,
            onNavigateToExperiments = onNavigateToExperiments,
            onExperimentClick = onExperimentClick,
            onNavigateToSources = onNavigateToSources,
            onNavigateToHarvestAnalytics = onNavigateToHarvestAnalytics,
            onNavigateToJournal = onNavigateToJournal,
            onNavigateToCalendar = onNavigateToCalendar,
            onPlanClick = onPlanClick,
            onFeedItemClick = onFeedItemClick,
            onSelectGarden = viewModel::selectGarden,
            onDismissSetup = viewModel::dismissSetupChecklist,
            onRetry = viewModel::retry,
            weatherCardContent = { WeatherSummaryCard() },
            modifier = Modifier.fillMaxSize(),
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = HOME_BOTTOM_CLEARANCE),
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onNavigateToCreateGarden: () -> Unit,
    onGardenClick: (gardenId: String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToInbox: () -> Unit = {},
    onInboxItemClick: (InboxItem) -> Unit = { onNavigateToInbox() },
    onNavigateToAddSpace: () -> Unit = {},
    onNavigateToAddPlant: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onExperimentClick: (experimentId: String) -> Unit = { onNavigateToExperiments() },
    onNavigateToSources: () -> Unit = {},
    onNavigateToHarvestAnalytics: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onPlanClick: (planId: String) -> Unit = {},
    onFeedItemClick: (HomeFeedItem) -> Unit = {},
    onSelectGarden: (gardenId: String) -> Unit = {},
    onDismissSetup: () -> Unit = {},
    onRetry: () -> Unit = {},
    weatherCardContent: @Composable () -> Unit = {},
) {
    when (uiState) {
        HomeUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.testTag("home_loading_indicator"))
            }
        HomeUiState.NoGarden -> HomeNoGardenState(onNavigateToCreateGarden, onNavigateToSettings, modifier)
        is HomeUiState.Ready ->
            HomeDashboard(
                state = uiState,
                onGardenClick = { onGardenClick(uiState.garden.id) },
                onNavigateToCreateGarden = onNavigateToCreateGarden,
                onSelectGarden = onSelectGarden,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToInbox = onNavigateToInbox,
                onInboxItemClick = onInboxItemClick,
                onNavigateToAddSpace = onNavigateToAddSpace,
                onNavigateToAddPlant = onNavigateToAddPlant,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToExperiments = onNavigateToExperiments,
                onExperimentClick = onExperimentClick,
                onNavigateToSources = onNavigateToSources,
                onNavigateToHarvestAnalytics = onNavigateToHarvestAnalytics,
                onNavigateToJournal = onNavigateToJournal,
                onNavigateToCalendar = onNavigateToCalendar,
                onPlanClick = onPlanClick,
                onFeedItemClick = onFeedItemClick,
                onDismissSetup = onDismissSetup,
                weatherCardContent = weatherCardContent,
                modifier = modifier,
            )
        HomeUiState.Error ->
            ErrorState(
                message = stringResource(R.string.home_error_generic),
                onRetry = onRetry,
                modifier = modifier.testTag("home_error_state"),
            )
    }
}

@Composable
private fun HomeNoGardenState(
    onNavigateToCreateGarden: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().testTag("home_no_garden_state")) {
        EmptyState(
            title = stringResource(R.string.home_no_garden_title),
            description = stringResource(R.string.home_no_garden_description),
            icon = Icons.Filled.Yard,
            actionLabel = stringResource(R.string.home_no_garden_action),
            onAction = onNavigateToCreateGarden,
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = onNavigateToSettings,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(Spacing.m)
                    .sizeIn(minWidth = TouchTarget.minimum, minHeight = TouchTarget.minimum)
                    .testTag("home_empty_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.settings_open_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeDashboard(
    state: HomeUiState.Ready,
    onGardenClick: () -> Unit,
    onNavigateToCreateGarden: () -> Unit,
    onSelectGarden: (gardenId: String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToInbox: () -> Unit,
    onInboxItemClick: (InboxItem) -> Unit,
    onNavigateToAddSpace: () -> Unit,
    onNavigateToAddPlant: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onExperimentClick: (experimentId: String) -> Unit,
    onNavigateToSources: () -> Unit,
    onNavigateToHarvestAnalytics: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onPlanClick: (planId: String) -> Unit,
    onFeedItemClick: (HomeFeedItem) -> Unit,
    onDismissSetup: () -> Unit,
    weatherCardContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoneId = state.garden.resolvedZoneId()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = HOME_MAX_CONTENT_WIDTH)
                    .testTag("home_dashboard"),
            contentPadding = PaddingValues(Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin, HOME_BOTTOM_CLEARANCE),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item(key = "garden_summary") {
                GardenSummaryCard(state, onGardenClick, onSelectGarden, onNavigateToCreateGarden, onNavigateToSettings)
            }
            item(key = "weather_summary") {
                weatherCardContent()
            }
            item(key = "quick_tools") {
                QuickToolsRow(
                    onNavigateToPlanner = onNavigateToPlanner,
                    onNavigateToSoil = onNavigateToSoil,
                    onNavigateToHistory = onNavigateToHistory,
                    onNavigateToExperiments = onNavigateToExperiments,
                    onNavigateToSources = onNavigateToSources,
                    onNavigateToHarvestAnalytics = onNavigateToHarvestAnalytics,
                    onNavigateToJournal = onNavigateToJournal,
                    onNavigateToCalendar = onNavigateToCalendar,
                )
            }
            homeDashboardSections(
                state = state,
                zoneId = zoneId,
                onGardenClick = onGardenClick,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToInbox = onNavigateToInbox,
                onInboxItemClick = onInboxItemClick,
                onNavigateToAddSpace = onNavigateToAddSpace,
                onNavigateToAddPlant = onNavigateToAddPlant,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToExperiments = onNavigateToExperiments,
                onExperimentClick = onExperimentClick,
                onPlanClick = onPlanClick,
                onFeedItemClick = onFeedItemClick,
                onDismissSetup = onDismissSetup,
            )
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.homeDashboardSections(
    state: HomeUiState.Ready,
    zoneId: ZoneId,
    onGardenClick: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToInbox: () -> Unit,
    onInboxItemClick: (InboxItem) -> Unit,
    onNavigateToAddSpace: () -> Unit,
    onNavigateToAddPlant: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onExperimentClick: (experimentId: String) -> Unit,
    onPlanClick: (planId: String) -> Unit,
    onFeedItemClick: (HomeFeedItem) -> Unit,
    onDismissSetup: () -> Unit,
) {
    if (state.showSetupChecklist && state.setupSteps.isNotEmpty()) {
        item(key = "setup_checklist") {
            SetupChecklistCard(
                steps = state.setupSteps,
                onStepClick = { kind ->
                    handleSetupStepClick(kind, onGardenClick, onNavigateToAddSpace, onNavigateToSoil, onNavigateToAddPlant)
                },
                onDismiss = onDismissSetup,
            )
        }
    }
    if (state.priorityInbox.isNotEmpty()) {
        item(key = "priority_inbox") {
            PriorityInboxCard(items = state.priorityInbox, onOpenInbox = onNavigateToInbox, onItemClick = onInboxItemClick)
        }
    }
    if (state.activePlans.isNotEmpty()) {
        item(key = "active_plans") {
            ActivePlansCard(
                plans = state.activePlans,
                targetSummaries = state.planTargetSummaries,
                onOpenPlanner = onNavigateToPlanner,
                onPlanClick = onPlanClick,
            )
        }
    }
    if (state.activeExperiments.isNotEmpty()) {
        item(key = "active_experiments") {
            ActiveExperimentsCard(
                experiments = state.activeExperiments,
                onOpenExperiments = onNavigateToExperiments,
                onExperimentClick = onExperimentClick,
            )
        }
    }
    if (state.recentFeed.isNotEmpty()) {
        item(key = "recent_feed") {
            RecentActivityCard(feed = state.recentFeed, zoneId = zoneId, onFeedItemClick = onFeedItemClick)
        }
    }
}

private fun handleSetupStepClick(
    kind: SetupStepKind,
    onGardenClick: () -> Unit,
    onNavigateToAddSpace: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToAddPlant: () -> Unit,
) {
    when (kind) {
        SetupStepKind.LOCATION -> onGardenClick()
        SetupStepKind.GROWING_SPACE -> onNavigateToAddSpace()
        SetupStepKind.SOIL_CONDITION -> onNavigateToSoil()
        SetupStepKind.ADD_PLANT -> onNavigateToAddPlant()
    }
}
