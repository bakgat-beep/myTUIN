package com.mytuin.gardenplanner.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.ui.graphics.vector.ImageVector
import com.mytuin.gardenplanner.R
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val inactiveIcon: ImageVector = icon,
) {
    data object Home : Destination("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home)

    data object Garden : Destination("garden", R.string.nav_garden, Icons.Filled.Yard, Icons.Outlined.Yard)

    data object Plants : Destination("plants", R.string.nav_plants, Icons.Filled.Eco, Icons.Outlined.Eco)

    data object Planner : Destination("planner", R.string.nav_planner, Icons.Filled.EditCalendar, Icons.Outlined.EditCalendar)

    data object Inbox : Destination("inbox", R.string.nav_inbox, Icons.Filled.Inbox, Icons.Outlined.Inbox)

    companion object {
        val all: List<Destination> = listOf(Home, Garden, Plants, Planner, Inbox)
    }
}

object Routes {
    private fun encodeArg(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    const val CREATE_GARDEN: String = "create_garden"

    const val GARDEN_DETAIL_ARG_GARDEN_ID: String = "gardenId"
    const val GARDEN_DETAIL_PATTERN: String = "garden_detail/{$GARDEN_DETAIL_ARG_GARDEN_ID}"

    const val AREA_DETAIL_ARG_AREA_ID: String = "areaId"
    const val AREA_DETAIL_PATTERN: String = "area_detail/{$AREA_DETAIL_ARG_AREA_ID}"

    const val GROWING_SPACES_ARG_GARDEN_ID: String = "gardenId"
    const val GROWING_SPACES_PATTERN: String = "growing_spaces/{$GROWING_SPACES_ARG_GARDEN_ID}"

    const val GROWING_SPACE_DETAIL_ARG_ID: String = "growingSpaceId"
    const val GROWING_SPACE_DETAIL_PATTERN: String = "growing_space/{$GROWING_SPACE_DETAIL_ARG_ID}"

    const val CREATE_GROWING_SPACE_ARG_GARDEN_ID: String = "gardenId"
    const val CREATE_GROWING_SPACE_ARG_AREA_ID: String = "areaId"
    const val CREATE_GROWING_SPACE_PATTERN: String =
        "create_growing_space?gardenId={gardenId}&areaId={areaId}"

    const val EDIT_GROWING_SPACE_ARG_ID: String = "growingSpaceId"
    const val EDIT_GROWING_SPACE_PATTERN: String =
        "edit_growing_space/{$EDIT_GROWING_SPACE_ARG_ID}"

    fun gardenDetail(gardenId: String): String = "garden_detail/${encodeArg(gardenId)}"

    fun areaDetail(areaId: String): String = "area_detail/${encodeArg(areaId)}"

    fun growingSpaces(gardenId: String = "active"): String = "growing_spaces/${encodeArg(gardenId)}"

    fun growingSpaceDetail(growingSpaceId: String): String = "growing_space/${encodeArg(growingSpaceId)}"

    fun createGrowingSpace(
        gardenId: String? = null,
        areaId: String? = null,
    ): String {
        val params = mutableListOf<String>()
        if (!gardenId.isNullOrBlank()) params.add("gardenId=${encodeArg(gardenId)}")
        if (!areaId.isNullOrBlank()) params.add("areaId=${encodeArg(areaId)}")
        return if (params.isEmpty()) {
            "create_growing_space"
        } else {
            "create_growing_space?${params.joinToString("&")}"
        }
    }

    fun editGrowingSpace(growingSpaceId: String): String = "edit_growing_space/${encodeArg(growingSpaceId)}"

    const val SPATIAL_OBJECTS_ARG_GARDEN_ID: String = "gardenId"
    const val SPATIAL_OBJECTS_PATTERN: String = "spatial_objects/{$SPATIAL_OBJECTS_ARG_GARDEN_ID}"

    const val SPATIAL_OBJECT_DETAIL_ARG_ID: String = "spatialObjectId"
    const val SPATIAL_OBJECT_DETAIL_PATTERN: String = "spatial_object/{$SPATIAL_OBJECT_DETAIL_ARG_ID}"

    const val CREATE_SPATIAL_OBJECT_ARG_GARDEN_ID: String = "gardenId"
    const val CREATE_SPATIAL_OBJECT_PATTERN: String =
        "create_spatial_object/{$CREATE_SPATIAL_OBJECT_ARG_GARDEN_ID}"

    const val EDIT_SPATIAL_OBJECT_ARG_ID: String = "spatialObjectId"
    const val EDIT_SPATIAL_OBJECT_PATTERN: String =
        "edit_spatial_object/{$EDIT_SPATIAL_OBJECT_ARG_ID}"

    fun spatialObjects(gardenId: String): String = "spatial_objects/${encodeArg(gardenId)}"

    fun spatialObjectDetail(spatialObjectId: String): String = "spatial_object/${encodeArg(spatialObjectId)}"

    fun createSpatialObject(gardenId: String): String = "create_spatial_object/${encodeArg(gardenId)}"

    fun editSpatialObject(spatialObjectId: String): String = "edit_spatial_object/${encodeArg(spatialObjectId)}"

    const val GARDEN_HISTORY: String = "garden_history"

    const val CREATE_PLANT_INSTANCE_ARG_PLANT_ID: String = "plantId"
    const val CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID: String = "cultivarId"
    const val CREATE_PLANT_INSTANCE_ARG_SPACE_ID: String = "growingSpaceId"
    const val CREATE_PLANT_INSTANCE_ARG_COORD_X: String = "coordX"
    const val CREATE_PLANT_INSTANCE_ARG_COORD_Y: String = "coordY"
    const val CREATE_PLANT_INSTANCE_ARG_PLAN_ID: String = "planId"
    const val CREATE_PLANT_INSTANCE_PATTERN: String =
        "create_plant_instance?plantId={plantId}&cultivarId={cultivarId}" +
            "&growingSpaceId={growingSpaceId}&coordX={coordX}&coordY={coordY}&planId={planId}"

    @Suppress("LongParameterList")
    fun createPlantInstance(
        plantId: String? = null,
        growingSpaceId: String? = null,
        coordX: Double? = null,
        coordY: Double? = null,
        cultivarId: String? = null,
        planId: String? = null,
    ): String {
        val params = mutableListOf<String>()
        if (!plantId.isNullOrBlank()) params.add("plantId=${encodeArg(plantId)}")
        if (!cultivarId.isNullOrBlank()) params.add("cultivarId=${encodeArg(cultivarId)}")
        if (!growingSpaceId.isNullOrBlank()) params.add("growingSpaceId=${encodeArg(growingSpaceId)}")
        if (coordX != null && coordY != null) {
            params.add("coordX=$coordX")
            params.add("coordY=$coordY")
        }
        if (!planId.isNullOrBlank()) params.add("planId=${encodeArg(planId)}")
        return if (params.isEmpty()) {
            "create_plant_instance"
        } else {
            "create_plant_instance?${params.joinToString("&")}"
        }
    }

    const val PLANT_DETAIL_ARG_PLANT_ID: String = "plantId"
    const val PLANT_DETAIL_ARG_CULTIVAR_ID: String = "cultivarId"
    const val PLANT_DETAIL_PATTERN: String =
        "plant_detail/{$PLANT_DETAIL_ARG_PLANT_ID}?cultivarId={$PLANT_DETAIL_ARG_CULTIVAR_ID}"

    fun plantDetail(
        plantId: String,
        cultivarId: String? = null,
    ): String =
        if (cultivarId.isNullOrBlank()) {
            "plant_detail/${encodeArg(plantId)}"
        } else {
            "plant_detail/${encodeArg(plantId)}?cultivarId=${encodeArg(cultivarId)}"
        }

    const val PLANT_EDITOR_ARG_PLANT_ID: String = "plantId"
    const val PLANT_EDITOR_PATTERN: String = "plant_editor?plantId={$PLANT_EDITOR_ARG_PLANT_ID}"

    fun plantEditor(plantId: String? = null): String =
        if (plantId.isNullOrBlank()) {
            "plant_editor"
        } else {
            "plant_editor?plantId=${encodeArg(plantId)}"
        }

    const val PLANT_IMPORT_EXPORT: String = "plant_import_export"

    const val PLANT_INSTANCE_DETAIL_ARG_ID: String = "plantInstanceId"
    const val PLANT_INSTANCE_DETAIL_PATTERN: String =
        "plant_instance_detail/{$PLANT_INSTANCE_DETAIL_ARG_ID}"

    fun plantInstanceDetail(plantInstanceId: String): String = "plant_instance_detail/${encodeArg(plantInstanceId)}"

    const val PLANNER_ARG_SPACE_ID: String = "growingSpaceId"
    const val PLANNER_FOR_SPACE_PATTERN: String = "planner/{$PLANNER_ARG_SPACE_ID}"

    fun plannerForSpace(growingSpaceId: String): String = "planner/${encodeArg(growingSpaceId)}"

    const val SETTINGS: String = "settings"
    const val HELP: String = "help"
    const val GARDEN_PREFERENCES: String = "garden_preferences"
    const val GARDEN_PREFERENCES_ARG_FOCUS: String = "focusSection"
    const val GARDEN_PREFERENCES_FOCUS_REMINDERS: String = "reminders"
    const val GARDEN_PREFERENCES_PATTERN: String =
        "garden_preferences?$GARDEN_PREFERENCES_ARG_FOCUS={$GARDEN_PREFERENCES_ARG_FOCUS}"

    fun gardenPreferences(focusSection: String? = null): String =
        if (focusSection.isNullOrBlank()) {
            GARDEN_PREFERENCES
        } else {
            "$GARDEN_PREFERENCES?$GARDEN_PREFERENCES_ARG_FOCUS=${encodeArg(focusSection)}"
        }

    const val IMPORT_EXPORT: String = "import_export"
    const val EXPERIMENTS: String = "experiments"
    const val EXPERIMENTS_ARG_ID: String = "experimentId"
    const val EXPERIMENTS_PATTERN: String = "experiments?$EXPERIMENTS_ARG_ID={$EXPERIMENTS_ARG_ID}"

    fun experiments(experimentId: String? = null): String =
        if (experimentId.isNullOrBlank()) {
            EXPERIMENTS
        } else {
            "$EXPERIMENTS?$EXPERIMENTS_ARG_ID=${encodeArg(experimentId)}"
        }
    const val SOIL_OVERVIEW: String = "soil_overview"
    const val UNIFIED_HISTORY: String = "unified_history"
    const val DECISION_HISTORY: String = "decision_history"
    const val HARVEST_ANALYTICS: String = "harvest_analytics"
    const val GARDEN_JOURNAL: String = "garden_journal"
    const val PLANTING_CALENDAR: String = "planting_calendar"

    const val PLAN_DETAIL_ARG_ID: String = "planId"
    const val PLAN_DETAIL_PATTERN: String = "plan_detail/{$PLAN_DETAIL_ARG_ID}"

    fun planDetail(planId: String): String = "plan_detail/${encodeArg(planId)}"

    const val PROBLEM_DETAIL_ARG_ID: String = "problemId"
    const val PROBLEM_DETAIL_PATTERN: String = "problem_detail/{$PROBLEM_DETAIL_ARG_ID}"

    fun problemDetail(problemId: String): String = "problem_detail/${encodeArg(problemId)}"

    const val SOURCES_ARG_SOURCE_ID: String = "sourceId"
    const val SOURCES_PATTERN: String = "sources?$SOURCES_ARG_SOURCE_ID={$SOURCES_ARG_SOURCE_ID}"

    fun sources(sourceId: String? = null): String =
        if (sourceId.isNullOrBlank()) {
            "sources"
        } else {
            "sources?$SOURCES_ARG_SOURCE_ID=${encodeArg(sourceId)}"
        }
}
