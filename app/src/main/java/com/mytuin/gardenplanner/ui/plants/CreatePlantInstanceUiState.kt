package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.garden.PlantSpacingSpec
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import java.time.LocalDate

data class CreatePlantInstanceUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null,
    val errorRes: Int? = null,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val gardens: List<Garden> = emptyList(),
    val selectedGardenId: String? = null,
    val plants: List<Plant> = emptyList(),
    val selectedPlantId: String? = null,
    val cultivars: List<Cultivar> = emptyList(),
    val selectedCultivarId: String? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val selectedGrowingSpaceId: String? = null,
    val existingInstances: List<PlantInstance> = emptyList(),
    val selectedPlantSpacingSpec: PlantSpacingSpec? = null,
    val selectedSpaceCapacity: BedCapacitySummary? = null,
    val selectedCropFit: CropFitEstimate? = null,
    val coordX: Double? = null,
    val coordY: Double? = null,
    val customName: String = "",
    val quantity: String = "1",
    val isPlanted: Boolean = true,
    val date: LocalDate = LocalDate.EPOCH,
    val selectedStock: PlantingStockType = PlantingStockType.SEEDLING,
    val notes: String = "",
    val iconKey: String? = null,
)
