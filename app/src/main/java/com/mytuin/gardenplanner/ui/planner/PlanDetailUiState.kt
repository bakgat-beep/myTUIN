package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.plant.Plant

data class PlanDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val plan: Plan? = null,
    val targets: List<PlanTargetUi> = emptyList(),
    val linkedActivities: List<Activity> = emptyList(),
    val spaces: List<GrowingSpace> = emptyList(),
    val plants: List<Plant> = emptyList(),
    val isOverdue: Boolean = false,
    val isSaving: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null,
)
