package com.mytuin.gardenplanner.ui.problem

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import java.time.ZoneId
import java.time.ZoneOffset

data class LinkedObservationUi(
    val link: ProblemObservation,
    val observation: Observation,
)

data class ProblemDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val loadFailed: Boolean = false,
    val problem: Problem? = null,
    val space: GrowingSpace? = null,
    val plantInstance: PlantInstance? = null,
    val linkedObservations: List<LinkedObservationUi> = emptyList(),
    val availableObservations: List<Observation> = emptyList(),
    val relatedActivities: List<Activity> = emptyList(),
    val gardenZoneId: ZoneId = ZoneOffset.UTC,
    val isSaving: Boolean = false,
    val actionMessage: String? = null,
    @StringRes val actionMessageRes: Int? = null,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)
