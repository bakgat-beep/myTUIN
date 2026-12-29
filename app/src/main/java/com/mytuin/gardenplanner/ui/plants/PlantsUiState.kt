package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle

enum class PlantsTab {
    MY_PLANTS,
    LIBRARY,
}

enum class PlantCategory {
    ALL,
    VEGETABLES,
    HERBS,
    FRUIT,
}

enum class MyPlantsFilter {
    ALL,
    GROWING,
    PLANNED,
    PAST,
}

enum class PlantOriginFilter {
    ALL,
    BUILT_IN,
    CUSTOM_ONLY,
}

data class PlantFilterState(
    val lightRequirement: LightRequirement? = null,
    val lifecycle: PlantLifecycle? = null,
    val frostSensitivity: FrostSensitivity? = null,
    val containerOnly: Boolean = false,
    val rotationGroupId: String? = null,
    val family: String? = null,
    val originFilter: PlantOriginFilter = PlantOriginFilter.ALL,
    val suitableNowOnly: Boolean = false,
) {
    val activeCount: Int
        get() =
            listOfNotNull(
                lightRequirement,
                lifecycle,
                frostSensitivity,
                rotationGroupId,
                family,
            ).size +
                (if (containerOnly) 1 else 0) +
                (if (originFilter != PlantOriginFilter.ALL) 1 else 0) +
                (if (suitableNowOnly) 1 else 0)
}

data class CultivarSearchResult(
    val cultivar: Cultivar,
    val parentPlant: Plant,
)

data class GroupedSearchResults(
    val plants: List<Plant> = emptyList(),
    val cultivars: List<CultivarSearchResult> = emptyList(),
    val myPlants: List<UserPlantSummaryItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = plants.isEmpty() && cultivars.isEmpty() && myPlants.isEmpty()
}

data class UserPlantSummaryItem(
    val instance: PlantInstance,
    val plantName: String,
    val cultivarName: String?,
    val spaceName: String?,
    val canonicalPlantName: String? = null,
    val parentPlantFamily: String? = null,
    val parentPlantIconKey: String? = null,
    val cultivarIconKey: String? = null,
)

data class PlantsUiState(
    val selectedTab: PlantsTab = PlantsTab.MY_PLANTS,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val myPlantsError: Boolean = false,
    val rotationGroupsError: Boolean = false,
    val suitabilityError: Boolean = false,
    val searchQuery: String = "",
    val selectedCategory: PlantCategory = PlantCategory.ALL,
    val filters: PlantFilterState = PlantFilterState(),
    val availableRotationGroups: List<RotationGroup> = emptyList(),
    val availableFamilies: List<String> = emptyList(),
    val isEvaluatingSuitability: Boolean = false,
    val allPlants: List<Plant> = emptyList(),
    val filteredPlants: List<Plant> = emptyList(),
    val matchedHintsByPlantId: Map<String, String> = emptyMap(),
    val groupedSearchResults: GroupedSearchResults? = null,
    val myPlantsQuery: String = "",
    val selectedMyPlantsFilter: MyPlantsFilter = MyPlantsFilter.ALL,
    val myPlants: List<UserPlantSummaryItem> = emptyList(),
    val filteredMyPlants: List<UserPlantSummaryItem> = emptyList(),
    val isSavingCultivar: Boolean = false,
    val cultivarSaveError: String? = null,
    val cultivarSaveErrorRes: Int? = null,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
)
