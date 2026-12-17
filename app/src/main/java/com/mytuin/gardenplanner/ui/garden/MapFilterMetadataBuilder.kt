package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind

/**
 * Pure read-only helper deriving seasonal match flags, filter option lists,
 * and per-space/per-area filter tags for composable map filtering.
 */
internal object MapFilterMetadataBuilder {
    private const val UPCOMING_MONTH_RANGE = 2
    private val PLANTING_FACT_KINDS =
        setOf(
            PlantTemporalFactKind.PLANTING_PERIOD,
            PlantTemporalFactKind.SOWING_PERIOD,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
        )

    fun computeSeasonMatches(
        garden: Garden,
        temporalFacts: List<PlantTemporalFact>,
        nowMillis: Long,
    ): Map<String, MapSeasonMatch> {
        val currentMonth = SeasonResolver.currentMonth(nowMillis, garden.resolvedZoneId())
        val byPlant = temporalFacts.filter { it.factKind in PLANTING_FACT_KINDS }.groupBy { it.plantId }
        return byPlant.mapValues { (_, facts) ->
            val windows =
                facts.mapNotNull { fact ->
                    val adapted = SeasonResolver.adaptWindow(fact, garden.effectiveHemisphere())
                    val start = adapted.startMonth
                    val end = adapted.endMonth
                    if (start != null && end != null) start to end else null
                }
            when {
                windows.any { (start, end) -> SeasonResolver.isMonthInWindow(currentMonth, start, end) } -> MapSeasonMatch.ACTIVE
                windows.any { (start, end) ->
                    SeasonResolver.monthDistanceToWindow(currentMonth, start, end) in 1..UPCOMING_MONTH_RANGE
                } -> MapSeasonMatch.UPCOMING
                else -> MapSeasonMatch.NONE
            }
        }
    }

    fun buildFilterOptions(
        activeInstances: List<PlantInstance>,
        plantMap: Map<String, Plant>,
        cultivarMap: Map<String, Cultivar>,
        excludedLifecycles: Set<PlantInstanceLifecycle> = emptySet(),
    ): MapFilterOptions {
        val eligibleInstances =
            if (excludedLifecycles.isEmpty()) {
                activeInstances
            } else {
                activeInstances.filter { it.lifecycle !in excludedLifecycles }
            }
        val plants =
            eligibleInstances
                .mapNotNull { instance -> plantMap[instance.plantId] }
                .distinctBy { it.id }
                .sortedBy { it.canonicalName.lowercase() }
                .map { MapFilterOption(id = it.id, label = it.canonicalName) }
        val families =
            eligibleInstances
                .mapNotNull { instance ->
                    plantMap[instance.plantId]?.family?.trim()?.takeIf { it.isNotEmpty() }
                }.distinct()
                .sorted()
        val cultivars =
            eligibleInstances
                .mapNotNull { instance -> instance.cultivarId?.let { cultivarMap[it] } }
                .distinctBy { it.id }
                .sortedBy { it.name.lowercase() }
                .map { MapFilterOption(id = it.id, label = it.name) }
        return MapFilterOptions(
            plants = plants,
            families = families,
            cultivars = cultivars,
        )
    }

    fun tagForInstance(
        instance: PlantInstance,
        plantMap: Map<String, Plant>,
        seasonMatchByPlantId: Map<String, MapSeasonMatch>,
    ): SpacePlantFilterTag {
        val plant = plantMap[instance.plantId]
        return SpacePlantFilterTag(
            plantId = instance.plantId,
            family = plant?.family,
            cultivarId = instance.cultivarId,
            seasonMatch = seasonMatchByPlantId[instance.plantId] ?: MapSeasonMatch.NONE,
        )
    }

    fun sanitizeFilters(
        filters: MapFilterState,
        validAreaIds: Set<String>,
        options: MapFilterOptions,
        validSuitabilityPlantIds: Set<String>? = null,
    ): MapFilterState {
        val validPlantIds = options.plants.mapTo(mutableSetOf()) { it.id }
        val validFamilies = options.families.mapTo(mutableSetOf()) { it.lowercase() }
        val validCultivarIds = options.cultivars.mapTo(mutableSetOf()) { it.id }
        return filters.copy(
            selectedAreaId = filters.selectedAreaId?.takeIf { it in validAreaIds },
            selectedPlantId = filters.selectedPlantId?.takeIf { it in validPlantIds },
            selectedPlantFamily = filters.selectedPlantFamily?.takeIf { it.lowercase() in validFamilies },
            selectedCultivarId = filters.selectedCultivarId?.takeIf { it in validCultivarIds },
            selectedSuitabilityPlantId =
                if (validSuitabilityPlantIds != null) {
                    filters.selectedSuitabilityPlantId?.takeIf { it in validSuitabilityPlantIds }
                } else {
                    filters.selectedSuitabilityPlantId
                },
        )
    }
}
