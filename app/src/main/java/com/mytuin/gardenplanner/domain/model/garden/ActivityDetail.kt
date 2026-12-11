package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod

/**
 * Type-specific detail carried by an Activity.
 *
 * ACTIVITY_VOCABULARIES §4. The subtype that applies depends on
 * ActivityType:
 *
 *   planting     -> Planting
 *   watering     -> Watering
 *   feeding      -> Feeding
 *   pruning      -> Pruning
 *   soil_work    -> SoilWork
 *   intervention -> Intervention
 *   harvesting, observation, maintenance, moving,
 *   removal      -> Plain (no subtype)
 *
 * A sealed hierarchy enforces the invariant that an activity of one
 * type cannot carry a subtype belonging to another. The mapper
 * enforces the same invariant on the persistence boundary.
 */
sealed interface ActivityDetail {
    data object Plain : ActivityDetail

    data class Planting(
        val method: PlantingMethod?,
    ) : ActivityDetail

    data class Watering(
        val method: WateringMethod?,
    ) : ActivityDetail

    data class Feeding(
        val method: FeedingMethod?,
    ) : ActivityDetail

    data class Pruning(
        val method: PruningMethod?,
    ) : ActivityDetail

    data class SoilWork(
        val method: SoilWorkMethod?,
    ) : ActivityDetail

    data class Intervention(
        val method: InterventionType?,
    ) : ActivityDetail
}
