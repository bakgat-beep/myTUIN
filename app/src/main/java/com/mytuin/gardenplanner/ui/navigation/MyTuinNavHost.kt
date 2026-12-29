package com.mytuin.gardenplanner.ui.navigation

import android.util.Log
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mytuin.gardenplanner.domain.reminders.ReminderRouteTarget
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarHost
import com.mytuin.gardenplanner.ui.experiment.ExperimentsScreen
import com.mytuin.gardenplanner.ui.garden.AreaDetailScreen
import com.mytuin.gardenplanner.ui.garden.CreateGardenScreen
import com.mytuin.gardenplanner.ui.garden.CreateGrowingSpaceScreen
import com.mytuin.gardenplanner.ui.garden.CreateSpatialObjectScreen
import com.mytuin.gardenplanner.ui.garden.EditGrowingSpaceScreen
import com.mytuin.gardenplanner.ui.garden.EditSpatialObjectScreen
import com.mytuin.gardenplanner.ui.garden.GardenDetailScreen
import com.mytuin.gardenplanner.ui.garden.GardenMapHistoryScreen
import com.mytuin.gardenplanner.ui.garden.GardenScreen
import com.mytuin.gardenplanner.ui.garden.GrowingSpaceDetailScreen
import com.mytuin.gardenplanner.ui.garden.GrowingSpacesListScreen
import com.mytuin.gardenplanner.ui.garden.SpatialObjectDetailScreen
import com.mytuin.gardenplanner.ui.garden.SpatialObjectsListScreen
import com.mytuin.gardenplanner.ui.garden.UnifiedHistoryScreen
import com.mytuin.gardenplanner.ui.calendar.PlantingCalendarScreen
import com.mytuin.gardenplanner.ui.harvest.HarvestAnalyticsScreen
import com.mytuin.gardenplanner.ui.home.HomeScreen
import com.mytuin.gardenplanner.ui.inbox.InboxScreen
import com.mytuin.gardenplanner.ui.journal.GardenJournalScreen
import com.mytuin.gardenplanner.ui.planner.DecisionHistoryScreen
import com.mytuin.gardenplanner.ui.planner.PlanDetailScreen
import com.mytuin.gardenplanner.ui.planner.PlannerScreen
import com.mytuin.gardenplanner.ui.plants.CreatePlantInstanceScreen
import com.mytuin.gardenplanner.ui.plants.PlantDetailScreen
import com.mytuin.gardenplanner.ui.plants.PlantEditorScreen
import com.mytuin.gardenplanner.ui.plants.PlantImportExportScreen
import com.mytuin.gardenplanner.ui.plants.PlantInstanceDetailScreen
import com.mytuin.gardenplanner.ui.plants.PlantsScreen
import com.mytuin.gardenplanner.ui.problem.ProblemDetailScreen
import com.mytuin.gardenplanner.ui.settings.GardenPreferencesScreen
import com.mytuin.gardenplanner.ui.settings.HelpScreen
import com.mytuin.gardenplanner.ui.settings.ImportExportScreen
import com.mytuin.gardenplanner.ui.settings.SettingsScreen
import com.mytuin.gardenplanner.ui.soil.RecordSoilDialog
import com.mytuin.gardenplanner.ui.soil.SoilEntryTab
import com.mytuin.gardenplanner.ui.soil.SoilOverviewScreen
import com.mytuin.gardenplanner.ui.theme.paperGrainBackground

@Suppress("LongParameterList")
@Composable
fun MyTuinNavHost(
    modifier: Modifier = Modifier,
    pendingReminderTarget: ReminderRouteTarget? = null,
    onReminderTargetHandled: () -> Unit = {},
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )? = null,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    var showSoilDialog by rememberSaveable { mutableStateOf(false) }
    var soilInitialSpaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var soilInitialAreaId by rememberSaveable { mutableStateOf<String?>(null) }
    var soilInitialTabName by rememberSaveable { mutableStateOf<String?>(null) }
    val soilInitialTab =
        soilInitialTabName?.let { name -> SoilEntryTab.entries.firstOrNull { it.name == name } }

    val openSoilDialog: (String?, SoilEntryTab?, String?) -> Unit = { spaceId, tab, areaId ->
        soilInitialSpaceId = spaceId
        soilInitialAreaId = areaId
        soilInitialTabName = tab?.name
        showSoilDialog = true
    }

    val currentDestination = navBackStackEntry?.destination
    val isTopLevelDestination =
        Destination.all.any { destination ->
            currentDestination?.hierarchy?.any { it.route == destination.route } == true
        }

    MyTuinScaffold(
        navController = navController,
        navBackStackEntry = navBackStackEntry,
        isTopLevelDestination = isTopLevelDestination,
        pendingReminderTarget = pendingReminderTarget,
        onReminderTargetHandled = onReminderTargetHandled,
        homeScreenContent = homeScreenContent,
        onOpenSoilDialog = openSoilDialog,
        modifier = modifier,
    )

    if (showSoilDialog) {
        RecordSoilDialog(
            onDismiss = { showSoilDialog = false },
            initialSpaceId = soilInitialSpaceId,
            initialTab = soilInitialTab,
            initialAreaId = soilInitialAreaId,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun MyTuinScaffold(
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
    isTopLevelDestination: Boolean,
    pendingReminderTarget: ReminderRouteTarget?,
    onReminderTargetHandled: () -> Unit,
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSavedEvent by remember { mutableStateOf<QuickLogSavedEvent?>(null) }
    var contextSpaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var contextPlantInstanceId by rememberSaveable { mutableStateOf<String?>(null) }

    ShellEffects(
        navController = navController,
        navBackStackEntry = navBackStackEntry,
        pendingReminderTarget = pendingReminderTarget,
        onReminderTargetHandled = onReminderTargetHandled,
        onOpenSoilDialog = onOpenSoilDialog,
        lastSavedEvent = lastSavedEvent,
        onLastSavedHandled = { lastSavedEvent = null },
        snackbarHostState = snackbarHostState,
        onClearContext = {
            contextSpaceId = null
            contextPlantInstanceId = null
        },
    )

    val colorScheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .paperGrainBackground(
                    baseColor = colorScheme.background,
                    highlightColor = colorScheme.surfaceContainerLowest,
                    warmTintColor = colorScheme.secondaryContainer,
                    grainColor = colorScheme.outline,
                ),
    ) {
        val useNavRail = isTopLevelDestination && maxWidth >= NAV_RAIL_BREAKPOINT
        ShellScaffoldLayout(
            useNavRail = useNavRail,
            isTopLevelDestination = isTopLevelDestination,
            navController = navController,
            navBackStackEntry = navBackStackEntry,
            snackbarHostState = snackbarHostState,
            contextSpaceId = contextSpaceId,
            contextPlantInstanceId = contextPlantInstanceId,
            homeScreenContent = homeScreenContent,
            onOpenSoilDialog = onOpenSoilDialog,
            onQuickLogSaved = { result, undo -> lastSavedEvent = QuickLogSavedEvent(result, undo) },
            onContextChanged = { spaceId, plantInstanceId ->
                contextSpaceId = spaceId
                contextPlantInstanceId = plantInstanceId
            },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ShellScaffoldLayout(
    useNavRail: Boolean,
    isTopLevelDestination: Boolean,
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
    snackbarHostState: SnackbarHostState,
    contextSpaceId: String?,
    contextPlantInstanceId: String?,
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    onQuickLogSaved: (com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult, () -> Unit) -> Unit,
    onContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
) {
    val fab: @Composable () -> Unit = {
        ShellFab(
            navController = navController,
            contextSpaceId = contextSpaceId,
            contextPlantInstanceId = contextPlantInstanceId,
            onOpenSoilDialog = onOpenSoilDialog,
            onQuickLogSaved = onQuickLogSaved,
        )
    }
    Row(modifier = Modifier.fillMaxSize()) {
        if (useNavRail) {
            ShellNavigationRail(navController = navController, navBackStackEntry = navBackStackEntry, fab = fab)
        }
        Scaffold(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            containerColor = Color.Transparent,
            snackbarHost = { ShellSnackbarHost(snackbarHostState = snackbarHostState, navController = navController) },
            bottomBar = { if (isTopLevelDestination && !useNavRail) ShellBottomBar(navController, navBackStackEntry) },
            floatingActionButton = { if (isTopLevelDestination && !useNavRail) fab() },
        ) { innerPadding ->
            ShellBody(
                innerPadding = innerPadding,
                navController = navController,
                homeScreenContent = homeScreenContent,
                onOpenSoilDialog = onOpenSoilDialog,
                onContextChanged = onContextChanged,
            )
        }
    }
}

private val NAV_RAIL_BREAKPOINT = 600.dp
private const val NAV_FADE_IN_MS = 180
private const val NAV_FADE_OUT_MS = 140

@Suppress("LongParameterList")
@Composable
private fun ShellEffects(
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
    pendingReminderTarget: ReminderRouteTarget?,
    onReminderTargetHandled: () -> Unit,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    lastSavedEvent: QuickLogSavedEvent?,
    onLastSavedHandled: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onClearContext: () -> Unit,
) {
    val currentRoute = navBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute != Destination.Garden.route && currentRoute != Destination.Planner.route) {
            onClearContext()
        }
    }
    LaunchedEffect(pendingReminderTarget) {
        val target = pendingReminderTarget ?: return@LaunchedEffect
        routeReminderTarget(
            target = target,
            navController = navController,
            onOpenSoilDialog = onOpenSoilDialog,
        )
        onReminderTargetHandled()
    }
    QuickLogSnackbarEffect(event = lastSavedEvent, snackbarHostState = snackbarHostState, onHandled = onLastSavedHandled)
}

@Composable
private fun ShellSnackbarHost(
    snackbarHostState: SnackbarHostState,
    navController: NavHostController,
) {
    QuickLogSnackbarHost(
        snackbarHostState = snackbarHostState,
        onViewSaved = { result ->
            when {
                result.plantInstanceId != null -> navController.navigate(Routes.plantInstanceDetail(result.plantInstanceId))
                result.spaceId != null -> navController.navigate(Routes.growingSpaceDetail(result.spaceId))
                result.areaId != null -> navController.navigate(Routes.areaDetail(result.areaId))
            }
        },
    )
}

@Composable
private fun ShellFab(
    navController: NavHostController,
    contextSpaceId: String?,
    contextPlantInstanceId: String?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    onQuickLogSaved: (com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult, () -> Unit) -> Unit,
) {
    AddActionFab(
        initialSpaceId = contextSpaceId,
        initialPlantInstanceId = contextPlantInstanceId,
        onNavigateToCreatePlant = { navController.navigate(Routes.createPlantInstance(growingSpaceId = contextSpaceId)) },
        onNavigateToCreateGrowingSpace = { navController.navigate(Routes.createGrowingSpace()) },
        onNavigateToPlanner = { navigateToTopLevel(navController, Destination.Planner.route) },
        onNavigateToExperiments = { navController.navigate(Routes.EXPERIMENTS) },
        onNavigateToSources = { navController.navigate(Routes.sources()) },
        onNavigateToPreferences = { navController.navigate(Routes.SETTINGS) },
        onNavigateToBackup = { navController.navigate(Routes.IMPORT_EXPORT) },
        onOpenSoilDialog = { onOpenSoilDialog(contextSpaceId, null, null) },
        onQuickLogSaved = onQuickLogSaved,
    )
}

@Suppress("LongParameterList")
@Composable
private fun ShellBody(
    innerPadding: androidx.compose.foundation.layout.PaddingValues,
    navController: NavHostController,
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    onContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
    ) {
        ShellNavHost(
            navController = navController,
            homeScreenContent = homeScreenContent,
            onOpenSoilDialog = onOpenSoilDialog,
            onContextChanged = onContextChanged,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

internal fun navigateToTopLevel(
    navController: NavHostController,
    route: String,
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun routeReminderTarget(
    target: ReminderRouteTarget,
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    when (target) {
        is ReminderRouteTarget.GardenDetail -> navController.navigate(Routes.gardenDetail(target.gardenId))
        is ReminderRouteTarget.SpaceDetail -> navController.navigate(Routes.growingSpaceDetail(target.spaceId))
        is ReminderRouteTarget.SoilDialog -> onOpenSoilDialog(target.spaceId, null, null)
        ReminderRouteTarget.Plants -> navigateToTopLevel(navController, Destination.Plants.route)
        ReminderRouteTarget.Planner -> navigateToTopLevel(navController, Destination.Planner.route)
        ReminderRouteTarget.Experiments -> navController.navigate(Routes.EXPERIMENTS)
        ReminderRouteTarget.Inbox -> navigateToTopLevel(navController, Destination.Inbox.route)
    }
}

@Composable
internal fun ShellBottomBar(
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
) {
    val currentDestination = navBackStackEntry?.destination
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
        ) {
            Destination.all.forEach { destination ->
                val selected =
                    currentDestination
                        ?.hierarchy
                        ?.any { it.route == destination.route } == true

                NavigationBarItem(
                    selected = selected,
                    onClick = { navigateToTopLevel(navController, destination.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.icon else destination.inactiveIcon,
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                    colors =
                        NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                )
            }
        }
    }
}

@Composable
internal fun ShellNavigationRail(
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
    fab: @Composable () -> Unit,
) {
    val currentDestination = navBackStackEntry?.destination
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            header = {
                Box(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    fab()
                }
            },
            modifier = Modifier.fillMaxHeight(),
        ) {
            Destination.all.forEach { destination ->
                val selected =
                    currentDestination
                        ?.hierarchy
                        ?.any { it.route == destination.route } == true
                NavigationRailItem(
                    selected = selected,
                    onClick = { navigateToTopLevel(navController, destination.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.icon else destination.inactiveIcon,
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                    colors =
                        NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                )
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Suppress("LongParameterList")
@Composable
private fun ShellNavHost(
    navController: NavHostController,
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    onContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Destination.Home.route,
        enterTransition = { fadeIn(animationSpec = tween(NAV_FADE_IN_MS)) },
        exitTransition = { fadeOut(animationSpec = tween(NAV_FADE_OUT_MS)) },
        popEnterTransition = { fadeIn(animationSpec = tween(NAV_FADE_IN_MS)) },
        popExitTransition = { fadeOut(animationSpec = tween(NAV_FADE_OUT_MS)) },
        modifier = modifier,
    ) {
        addTopLevelRoutes(navController, homeScreenContent, onOpenSoilDialog, onContextChanged)
        addSecondaryRoutes(navController, onOpenSoilDialog)
    }
}

private fun NavGraphBuilder.addTopLevelRoutes(
    navController: NavHostController,
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
    onContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
) {
    composable(Destination.Home.route) {
        HomeScreenOrCustom(
            homeScreenContent = homeScreenContent,
            navController = navController,
            onOpenSoilDialog = onOpenSoilDialog,
        )
    }
    composable(Destination.Garden.route) {
        GardenMapScreenRoute(navController = navController, onContextChanged = onContextChanged)
    }
    composable(Destination.Plants.route) {
        PlantsScreen(
            onPlantClick = { plantId -> navController.navigate(Routes.plantDetail(plantId)) },
            onCultivarClick = { plantId, cultivarId -> navController.navigate(Routes.plantDetail(plantId, cultivarId)) },
            onPlantInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onAddPlantClick = { navController.navigate(Routes.createPlantInstance()) },
            onCreateCustomPlantClick = { navController.navigate(Routes.plantEditor()) },
            onPlantImportExportClick = { navController.navigate(Routes.PLANT_IMPORT_EXPORT) },
            onSourcesClick = { navController.navigate(Routes.sources()) },
        )
    }
    composable(Destination.Planner.route) {
        PlannerScreen(
            onPlantNow = { plantId, spaceId, planId, cultivarId ->
                navController.navigate(
                    Routes.createPlantInstance(
                        plantId = plantId,
                        growingSpaceId = spaceId,
                        planId = planId,
                        cultivarId = cultivarId,
                    ),
                )
            },
            onCreateGrowingSpace = { navController.navigate(Routes.createGrowingSpace()) },
            onCreateGarden = { navController.navigate(Routes.CREATE_GARDEN) },
            onOpenSoilDialog = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
            onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onSelectedSpaceChanged = { spaceId -> onContextChanged(spaceId, null) },
            onOpenDecisionHistory = { navController.navigate(Routes.DECISION_HISTORY) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
        )
    }
    composable(Destination.Inbox.route) {
        InboxScreen(
            onCreateGarden = { navController.navigate(Routes.CREATE_GARDEN) },
            onNavigateToGardenDetail = { gardenId -> navController.navigate(Routes.gardenDetail(gardenId)) },
            onNavigateToPlanner = { navigateToTopLevel(navController, Destination.Planner.route) },
            onNavigateToPlannerForSpace = { spaceId -> navController.navigate(Routes.plannerForSpace(spaceId)) },
            onNavigateToPlanDetail = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onNavigateToProblemDetail = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
            onNavigateToPlants = { navigateToTopLevel(navController, Destination.Plants.route) },
            onNavigateToSoil = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
            onNavigateToExperiments = { experimentId -> navController.navigate(Routes.experiments(experimentId)) },
            onNavigateToSpaceDetail = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onNavigateToPreferences = { navController.navigate(Routes.GARDEN_PREFERENCES) },
        )
    }
}

@Composable
private fun GardenMapScreenRoute(
    navController: NavHostController,
    onContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
) {
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val createdSpaceIdState =
        savedStateHandle?.getStateFlow<String?>(CREATED_SPACE_ID_KEY, null)?.collectAsStateWithLifecycle()
    val createdSpaceId = createdSpaceIdState?.value
    val focusAreaIdState =
        savedStateHandle?.getStateFlow<String?>(FOCUS_AREA_ID_KEY, null)?.collectAsStateWithLifecycle()
    val focusAreaId = focusAreaIdState?.value
    GardenScreen(
        onNavigateToHistory = { navController.navigate(Routes.GARDEN_HISTORY) },
        onNavigateToCreateGarden = { navController.navigate(Routes.CREATE_GARDEN) },
        onNavigateToGrowingSpaces = { navController.navigate(Routes.growingSpaces("active")) },
        onNavigateToCreateGrowingSpace = { navController.navigate(Routes.createGrowingSpace()) },
        onAddPlantAtLocation = { spaceId, coordX, coordY ->
            navController.navigate(
                Routes.createPlantInstance(
                    growingSpaceId = spaceId,
                    coordX = coordX,
                    coordY = coordY,
                ),
            )
        },
        onNavigateToGrowingSpaceDetail = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
        onNavigateToPlantInstanceDetail = { id -> navController.navigate(Routes.plantInstanceDetail(id)) },
        onNavigateToSpatialObjectDetail = { id -> navController.navigate(Routes.spatialObjectDetail(id)) },
        onNavigateToAreaDetail = { areaId -> navController.navigate(Routes.areaDetail(areaId)) },
        onNavigateToGardenDetail = { gardenId -> navController.navigate(Routes.gardenDetail(gardenId)) },
        onSelectionContextChanged = onContextChanged,
        createdSpaceIdToMove = createdSpaceId,
        onCreatedSpaceIdHandled = {
            savedStateHandle?.set(CREATED_SPACE_ID_KEY, null)
        },
        focusAreaId = focusAreaId,
        onFocusAreaIdHandled = {
            savedStateHandle?.set(FOCUS_AREA_ID_KEY, null)
        },
    )
}

private const val CREATED_SPACE_ID_KEY = "created_space_id"
private const val FOCUS_AREA_ID_KEY = "focus_area_id"

private fun NavGraphBuilder.addSecondaryRoutes(
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    plannerForSpaceRoute(navController, onOpenSoilDialog)
    composable(Routes.CREATE_GARDEN) { CreateGardenScreen(onNavigateBack = { navController.popBackStack() }) }
    gardenDetailRoute(navController)
    areaDetailRoute(navController, onOpenSoilDialog)
    growingSpacesRoute(navController)
    growingSpaceDetailRoute(navController, onOpenSoilDialog)
    createGrowingSpaceRoute(navController)
    editGrowingSpaceRoute(navController)
    spatialObjectsRoute(navController)
    spatialObjectDetailRoute(navController)
    createSpatialObjectRoute(navController)
    editSpatialObjectRoute(navController)
    createPlantInstanceRoute(navController)
    plantDetailRoute(navController, onOpenSoilDialog)
    plantEditorRoute(navController)
    plantInstanceDetailRoute(navController)
    composable(Routes.PLANT_IMPORT_EXPORT) {
        PlantImportExportScreen(onNavigateBack = { navController.popBackStack() })
    }
    addHistoryAndDecisionRoutes(navController)
    composable(Routes.SOIL_OVERVIEW) {
        SoilOverviewScreen(
            onNavigateBack = { navController.popBackStack() },
            onOpenRecordSoil = { spaceId, tab -> onOpenSoilDialog(spaceId, tab, null) },
            onNavigateToSpaceDetail = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
        )
    }
    settingsAndHelpRoutes(navController)
    composable(Routes.IMPORT_EXPORT) {
        ImportExportScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToPlantImportExport = { navController.navigate(Routes.PLANT_IMPORT_EXPORT) },
        )
    }
    composable(
        route = Routes.EXPERIMENTS_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.EXPERIMENTS_ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val initialExperimentId = backStackEntry.arguments?.getString(Routes.EXPERIMENTS_ARG_ID)
        ExperimentsScreen(
            onNavigateBack = { navController.popBackStack() },
            initialExperimentId = initialExperimentId,
        )
    }
    sourcesRoute(navController)
    planAndProblemDetailRoutes(navController)
}

private fun NavGraphBuilder.settingsAndHelpRoutes(navController: NavHostController) {
    composable(Routes.SETTINGS) {
        SettingsScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToBackup = { navController.navigate(Routes.IMPORT_EXPORT) },
            onNavigateToPlantImportExport = { navController.navigate(Routes.PLANT_IMPORT_EXPORT) },
            onNavigateToReminders = {
                navController.navigate(Routes.gardenPreferences(Routes.GARDEN_PREFERENCES_FOCUS_REMINDERS))
            },
            onNavigateToGardenPreferences = { navController.navigate(Routes.gardenPreferences()) },
            onNavigateToHelp = { navController.navigate(Routes.HELP) },
            onNavigateToSources = { navController.navigate(Routes.sources()) },
        )
    }
    composable(Routes.HELP) {
        HelpScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToBackup = { navController.navigate(Routes.IMPORT_EXPORT) },
            onNavigateToSources = { navController.navigate(Routes.sources()) },
        )
    }
    gardenPreferencesRoute(navController)
}

private fun NavGraphBuilder.gardenPreferencesRoute(navController: NavHostController) {
    composable(
        route = Routes.GARDEN_PREFERENCES_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.GARDEN_PREFERENCES_ARG_FOCUS) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val focusSection = backStackEntry.arguments?.getString(Routes.GARDEN_PREFERENCES_ARG_FOCUS)
        GardenPreferencesScreen(
            onNavigateBack = { navController.popBackStack() },
            initialFocusSection = focusSection,
        )
    }
}

private fun NavGraphBuilder.addHistoryAndDecisionRoutes(navController: NavHostController) {
    composable(Routes.GARDEN_HISTORY) {
        GardenMapHistoryScreen(
            onNavigateBack = { navController.popBackStack() },
            onOpenUnifiedHistory = { navController.navigate(Routes.UNIFIED_HISTORY) },
        )
    }
    composable(Routes.UNIFIED_HISTORY) {
        UnifiedHistoryScreen(
            onNavigateBack = { navController.popBackStack() },
            onOpenMapHistory = { navController.navigate(Routes.GARDEN_HISTORY) },
            onPlantInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onOpenDecisionHistory = { navController.navigate(Routes.DECISION_HISTORY) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
        )
    }
    composable(Routes.DECISION_HISTORY) {
        DecisionHistoryScreen(
            onNavigateBack = { navController.popBackStack() },
            onPlantClick = { plantId -> navController.navigate(Routes.plantDetail(plantId)) },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onPlantInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onProblemClick = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
            onOpenExperiments = { navController.navigate(Routes.EXPERIMENTS) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
        )
    }
    composable(Routes.HARVEST_ANALYTICS) {
        HarvestAnalyticsScreen(onBack = { navController.popBackStack() })
    }
    composable(Routes.GARDEN_JOURNAL) {
        GardenJournalScreen(onBack = { navController.popBackStack() })
    }
    composable(Routes.PLANTING_CALENDAR) {
        PlantingCalendarScreen(onBack = { navController.popBackStack() })
    }
}

@Composable
private fun HomeScreenOrCustom(
    homeScreenContent: (
        @Composable (
            onNavigateToCreateGarden: () -> Unit,
            onNavigateToGardenDetail: (gardenId: String) -> Unit,
        ) -> Unit
    )?,
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    if (homeScreenContent == null) {
        HomeScreen(
            onNavigateToCreateGarden = { navController.navigate(Routes.CREATE_GARDEN) },
            onGardenClick = { gardenId -> navController.navigate(Routes.gardenDetail(gardenId)) },
            onNavigateToPlanner = { navigateToTopLevel(navController, Destination.Planner.route) },
            onNavigateToInbox = { navigateToTopLevel(navController, Destination.Inbox.route) },
            onInboxItemClick = { item -> navigateFromInboxItem(navController, item, onOpenSoilDialog) },
            onNavigateToAddSpace = { navController.navigate(Routes.createGrowingSpace()) },
            onNavigateToAddPlant = { navController.navigate(Routes.createPlantInstance()) },
            onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
            onNavigateToSoil = { navController.navigate(Routes.SOIL_OVERVIEW) },
            onNavigateToHistory = { navController.navigate(Routes.UNIFIED_HISTORY) },
            onNavigateToExperiments = { navController.navigate(Routes.experiments()) },
            onExperimentClick = { expId -> navController.navigate(Routes.experiments(expId)) },
            onNavigateToSources = { navController.navigate(Routes.sources()) },
            onNavigateToHarvestAnalytics = { navController.navigate(Routes.HARVEST_ANALYTICS) },
            onNavigateToJournal = { navController.navigate(Routes.GARDEN_JOURNAL) },
            onNavigateToCalendar = { navController.navigate(Routes.PLANTING_CALENDAR) },
            onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onFeedItemClick = { item ->
                when {
                    item.plantInstanceId != null -> navController.navigate(Routes.plantInstanceDetail(item.plantInstanceId))
                    item.spaceId != null -> navController.navigate(Routes.growingSpaceDetail(item.spaceId))
                    else -> navController.navigate(Routes.UNIFIED_HISTORY)
                }
            },
        )
    } else {
        homeScreenContent(
            { navController.navigate(Routes.CREATE_GARDEN) },
            { gardenId -> navController.navigate(Routes.gardenDetail(gardenId)) },
        )
    }
}

private fun navigateFromInboxItem(
    navController: NavHostController,
    item: com.mytuin.gardenplanner.domain.model.garden.InboxItem,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    com.mytuin.gardenplanner.ui.inbox.routeInboxItem(
        item = item,
        gardenId = item.gardenId,
        spaceId = com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems.extractSpaceId(item),
        onNavigateToGardenDetail = { gardenId -> navController.navigate(Routes.gardenDetail(gardenId)) },
        onNavigateToPlanner = { navigateToTopLevel(navController, Destination.Planner.route) },
        onNavigateToPlannerForSpace = { spaceId -> navController.navigate(Routes.plannerForSpace(spaceId)) },
        onNavigateToPlanDetail = { planId -> navController.navigate(Routes.planDetail(planId)) },
        onNavigateToProblemDetail = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
        onNavigateToPlants = { navigateToTopLevel(navController, Destination.Plants.route) },
        onNavigateToSoil = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
        onNavigateToExperiments = { experimentId -> navController.navigate(Routes.experiments(experimentId)) },
        onNavigateToSpaceDetail = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
    )
}

private fun NavGraphBuilder.plannerForSpaceRoute(
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    composable(
        route = Routes.PLANNER_FOR_SPACE_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.PLANNER_ARG_SPACE_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        PlannerScreen(
            onPlantNow = { plantId, spaceId, planId, cultivarId ->
                navController.navigate(
                    Routes.createPlantInstance(
                        plantId = plantId,
                        growingSpaceId = spaceId,
                        planId = planId,
                        cultivarId = cultivarId,
                    ),
                )
            },
            onCreateGrowingSpace = { navController.navigate(Routes.createGrowingSpace()) },
            onCreateGarden = { navController.navigate(Routes.CREATE_GARDEN) },
            onOpenSoilDialog = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
            onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
            onOpenDecisionHistory = { navController.navigate(Routes.DECISION_HISTORY) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
        )
    }
}

private fun NavGraphBuilder.gardenDetailRoute(navController: NavHostController) {
    composable(
        route = Routes.GARDEN_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.GARDEN_DETAIL_ARG_GARDEN_ID) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val gardenId =
            backStackEntry.arguments?.getString(Routes.GARDEN_DETAIL_ARG_GARDEN_ID).orEmpty()
        GardenDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToGrowingSpaces = { navController.navigate(Routes.growingSpaces(gardenId)) },
            onNavigateToSpatialObjects = { navController.navigate(Routes.spatialObjects(gardenId)) },
            onNavigateToPreferences = { navController.navigate(Routes.GARDEN_PREFERENCES) },
            onNavigateToBackup = { navController.navigate(Routes.IMPORT_EXPORT) },
            onNavigateToExperiments = { navController.navigate(Routes.EXPERIMENTS) },
            onNavigateToSoil = { navController.navigate(Routes.SOIL_OVERVIEW) },
            onNavigateToHistory = { navController.navigate(Routes.UNIFIED_HISTORY) },
            onNavigateToAreaDetail = { areaId -> navController.navigate(Routes.areaDetail(areaId)) },
        )
    }
}

private fun NavGraphBuilder.areaDetailRoute(
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    composable(
        route = Routes.AREA_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.AREA_DETAIL_ARG_AREA_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        AreaDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onAddGrowingSpace = { gardenId, areaId ->
                navController.navigate(Routes.createGrowingSpace(gardenId = gardenId, areaId = areaId))
            },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onSpatialObjectClick = { objId -> navController.navigate(Routes.spatialObjectDetail(objId)) },
            onProblemClick = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
            onRecordSoil = { areaId -> onOpenSoilDialog(null, null, areaId) },
            onViewOnMap = { areaId ->
                navigateToTopLevel(navController, Destination.Garden.route)
                runCatching {
                    navController.getBackStackEntry(Destination.Garden.route).savedStateHandle[FOCUS_AREA_ID_KEY] = areaId
                }.onFailure { error ->
                    Log.w("MyTuinNavHost", "Failed to set focus area $areaId on garden back stack entry", error)
                }
            },
        )
    }
}

private fun NavGraphBuilder.growingSpacesRoute(navController: NavHostController) {
    composable(
        route = Routes.GROWING_SPACES_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.GROWING_SPACES_ARG_GARDEN_ID) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val gardenId =
            backStackEntry.arguments?.getString(Routes.GROWING_SPACES_ARG_GARDEN_ID).orEmpty()
        GrowingSpacesListScreen(
            onNavigateBack = { navController.popBackStack() },
            onCreateSpace = {
                val targetGarden = if (gardenId == "active") null else gardenId
                navController.navigate(Routes.createGrowingSpace(targetGarden))
            },
            onSpaceClick = { growingSpaceId ->
                navController.navigate(Routes.growingSpaceDetail(growingSpaceId))
            },
        )
    }
}

private fun NavGraphBuilder.growingSpaceDetailRoute(
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    composable(
        route = Routes.GROWING_SPACE_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.GROWING_SPACE_DETAIL_ARG_ID) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val growingSpaceId =
            backStackEntry.arguments?.getString(Routes.GROWING_SPACE_DETAIL_ARG_ID).orEmpty()
        GrowingSpaceDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onEdit = { navController.navigate(Routes.editGrowingSpace(growingSpaceId)) },
            onAddPlant = { spaceId -> navController.navigate(Routes.createPlantInstance(growingSpaceId = spaceId)) },
            onPlantClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onWhatToGrowHere = { spaceId -> navController.navigate(Routes.plannerForSpace(spaceId)) },
            onRecordSoil = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
            onNavigateToSoilOverview = { navController.navigate(Routes.SOIL_OVERVIEW) },
            onNavigateToArea = { areaId -> navController.navigate(Routes.areaDetail(areaId)) },
            onProblemClick = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
        )
    }
}

private fun NavGraphBuilder.createGrowingSpaceRoute(navController: NavHostController) {
    composable(
        route = Routes.CREATE_GROWING_SPACE_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.CREATE_GROWING_SPACE_ARG_GARDEN_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_GROWING_SPACE_ARG_AREA_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        CreateGrowingSpaceScreen(
            onNavigateBack = { navController.popBackStack() },
            onSpaceCreated = { spaceId, autoPlaced ->
                if (autoPlaced) {
                    navController.previousBackStackEntry?.savedStateHandle?.set(CREATED_SPACE_ID_KEY, spaceId)
                }
                navController.popBackStack()
            },
        )
    }
}

private fun NavGraphBuilder.editGrowingSpaceRoute(navController: NavHostController) {
    composable(
        route = Routes.EDIT_GROWING_SPACE_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.EDIT_GROWING_SPACE_ARG_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        EditGrowingSpaceScreen(
            onNavigateBack = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.spatialObjectsRoute(navController: NavHostController) {
    composable(
        route = Routes.SPATIAL_OBJECTS_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.SPATIAL_OBJECTS_ARG_GARDEN_ID) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val gardenId =
            backStackEntry.arguments?.getString(Routes.SPATIAL_OBJECTS_ARG_GARDEN_ID).orEmpty()
        SpatialObjectsListScreen(
            onNavigateBack = { navController.popBackStack() },
            onCreateObject = { navController.navigate(Routes.createSpatialObject(gardenId)) },
            onObjectClick = { spatialObjectId -> navController.navigate(Routes.spatialObjectDetail(spatialObjectId)) },
        )
    }
}

private fun NavGraphBuilder.spatialObjectDetailRoute(navController: NavHostController) {
    composable(
        route = Routes.SPATIAL_OBJECT_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.SPATIAL_OBJECT_DETAIL_ARG_ID) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val spatialObjectId =
            backStackEntry.arguments?.getString(Routes.SPATIAL_OBJECT_DETAIL_ARG_ID).orEmpty()
        SpatialObjectDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onEdit = { navController.navigate(Routes.editSpatialObject(spatialObjectId)) },
            onPlantInstanceClick = { id -> navController.navigate(Routes.plantInstanceDetail(id)) },
        )
    }
}

private fun NavGraphBuilder.createSpatialObjectRoute(navController: NavHostController) {
    composable(
        route = Routes.CREATE_SPATIAL_OBJECT_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.CREATE_SPATIAL_OBJECT_ARG_GARDEN_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        CreateSpatialObjectScreen(
            onNavigateBack = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.editSpatialObjectRoute(navController: NavHostController) {
    composable(
        route = Routes.EDIT_SPATIAL_OBJECT_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.EDIT_SPATIAL_OBJECT_ARG_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        EditSpatialObjectScreen(
            onNavigateBack = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.createPlantInstanceRoute(navController: NavHostController) {
    composable(
        route = Routes.CREATE_PLANT_INSTANCE_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        CreatePlantInstanceScreen(
            onNavigateBack = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.plantDetailRoute(
    navController: NavHostController,
    onOpenSoilDialog: (spaceId: String?, tab: SoilEntryTab?, areaId: String?) -> Unit,
) {
    composable(
        route = Routes.PLANT_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.PLANT_DETAIL_ARG_PLANT_ID) {
                    type = NavType.StringType
                },
                navArgument(Routes.PLANT_DETAIL_ARG_CULTIVAR_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        PlantDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onAddPlant = { plantId, cultivarId ->
                navController.navigate(Routes.createPlantInstance(plantId = plantId, cultivarId = cultivarId))
            },
            onPlantInSpace = { plantId, spaceId ->
                navController.navigate(Routes.createPlantInstance(plantId = plantId, growingSpaceId = spaceId))
            },
            onPlantCultivarInSpace = { plantId, spaceId, cultivarId ->
                navController.navigate(
                    Routes.createPlantInstance(
                        plantId = plantId,
                        cultivarId = cultivarId,
                        growingSpaceId = spaceId,
                    ),
                )
            },
            onOpenPlannerForSpace = { spaceId -> navController.navigate(Routes.plannerForSpace(spaceId)) },
            onOpenSoilDialog = { spaceId -> onOpenSoilDialog(spaceId, null, null) },
            onInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onEditPlantClick = { plantId -> navController.navigate(Routes.plantEditor(plantId)) },
            onRelatedPlantClick = { relatedPlantId -> navController.navigate(Routes.plantDetail(relatedPlantId)) },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
            onOpenSourcesLibrary = { navController.navigate(Routes.sources()) },
        )
    }
}

private fun NavGraphBuilder.plantEditorRoute(navController: NavHostController) {
    composable(
        route = Routes.PLANT_EDITOR_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.PLANT_EDITOR_ARG_PLANT_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val initialPlantId = backStackEntry.arguments?.getString(Routes.PLANT_EDITOR_ARG_PLANT_ID)
        PlantEditorScreen(
            onNavigateBack = { navController.popBackStack() },
            onPlantSaved = { savedPlant ->
                if (savedPlant.id == initialPlantId) {
                    navController.popBackStack()
                } else {
                    navController.navigate(Routes.plantDetail(savedPlant.id)) {
                        popUpTo(Routes.PLANT_EDITOR_PATTERN) { inclusive = true }
                    }
                }
            },
            onPlantDeleted = {
                val poppedToPlants = navController.popBackStack(Destination.Plants.route, inclusive = false)
                if (!poppedToPlants) {
                    navController.popBackStack()
                }
            },
        )
    }
}

private fun NavGraphBuilder.plantInstanceDetailRoute(navController: NavHostController) {
    composable(
        route = Routes.PLANT_INSTANCE_DETAIL_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.PLANT_INSTANCE_DETAIL_ARG_ID) {
                    type = NavType.StringType
                },
            ),
    ) {
        PlantInstanceDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onProblemClick = { problemId -> navController.navigate(Routes.problemDetail(problemId)) },
            onPlantClick = { plantId -> navController.navigate(Routes.plantDetail(plantId)) },
        )
    }
}

private fun NavGraphBuilder.planAndProblemDetailRoutes(navController: NavHostController) {
    composable(
        route = Routes.PLAN_DETAIL_PATTERN,
        arguments = listOf(navArgument(Routes.PLAN_DETAIL_ARG_ID) { type = NavType.StringType }),
    ) {
        PlanDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onPlantClick = { plantId -> navController.navigate(Routes.plantDetail(plantId)) },
            onPlantFromPlan = { plantId, spaceId, planId, cultivarId ->
                navController.navigate(
                    Routes.createPlantInstance(
                        plantId = plantId,
                        growingSpaceId = spaceId,
                        planId = planId,
                        cultivarId = cultivarId,
                    ),
                )
            },
            onSourceClick = { sourceId -> navController.navigate(Routes.sources(sourceId)) },
            onPlantInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
            onAreaClick = { areaId -> navController.navigate(Routes.areaDetail(areaId)) },
            onSpatialObjectClick = { objectId -> navController.navigate(Routes.spatialObjectDetail(objectId)) },
        )
    }
    composable(
        route = Routes.PROBLEM_DETAIL_PATTERN,
        arguments = listOf(navArgument(Routes.PROBLEM_DETAIL_ARG_ID) { type = NavType.StringType }),
    ) {
        ProblemDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onPlantInstanceClick = { instanceId -> navController.navigate(Routes.plantInstanceDetail(instanceId)) },
        )
    }
}

private fun NavGraphBuilder.sourcesRoute(navController: NavHostController) {
    composable(
        route = Routes.SOURCES_PATTERN,
        arguments =
            listOf(
                navArgument(Routes.SOURCES_ARG_SOURCE_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        com.mytuin.gardenplanner.ui.sources.SourcesScreen(
            onNavigateBack = { navController.popBackStack() },
            onPlantClick = { plantId -> navController.navigate(Routes.plantDetail(plantId)) },
            onSpaceClick = { spaceId -> navController.navigate(Routes.growingSpaceDetail(spaceId)) },
            onOpenDecisionHistory = { navController.navigate(Routes.DECISION_HISTORY) },
            onOpenExperiments = { navController.navigate(Routes.EXPERIMENTS) },
        )
    }
}
