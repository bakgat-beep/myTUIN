package com.mytuin.gardenplanner.ui.home

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.Season
import java.time.LocalDate

enum class SetupStepKind {
    LOCATION,
    GROWING_SPACE,
    SOIL_CONDITION,
    ADD_PLANT,
}

data class SetupStepItem(
    val kind: SetupStepKind,
    val isComplete: Boolean,
)

sealed interface HomeFeedLabel {
    data class Activity(
        val activityType: ActivityType,
    ) : HomeFeedLabel

    data class Observation(
        val observationType: ObservationType,
    ) : HomeFeedLabel

    data class Harvest(
        val quantityText: String,
        val localDate: LocalDate? = null,
    ) : HomeFeedLabel
}

/**
 * UI entry for the Recent Activity feed.
 *
 * When [label] is non-null, the UI formats the display title from [label];
 * [title] serves solely as a fallback for unlabeled entries.
 */
data class HomeFeedItem(
    val id: String,
    val title: String = "",
    val subtitle: String,
    val timestampMillis: Long,
    val spaceId: String? = null,
    val plantInstanceId: String? = null,
    val label: HomeFeedLabel? = null,
    val hasCustomSubtitle: Boolean = true,
    val quantityText: String? = null,
    val targetLabel: String? = null,
)

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object NoGarden : HomeUiState

    data class Ready(
        val garden: Garden,
        val allGardens: List<Garden> = emptyList(),
        val activeSpacesCount: Int = 0,
        val activePlantsCount: Int = 0,
        val currentSeason: Season = Season.UNKNOWN,
        val setupSteps: List<SetupStepItem> = emptyList(),
        val showSetupChecklist: Boolean = false,
        val priorityInbox: List<InboxItem> = emptyList(),
        val activePlans: List<Plan> = emptyList(),
        val planTargetSummaries: Map<String, String> = emptyMap(),
        val activeExperiments: List<Experiment> = emptyList(),
        val recentFeed: List<HomeFeedItem> = emptyList(),
        @param:StringRes val errorMessageRes: Int? = null,
    ) : HomeUiState

    data object Error : HomeUiState
}
