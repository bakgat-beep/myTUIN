package com.mytuin.gardenplanner.domain.usecases.plan

import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import javax.inject.Inject

/**
 * Clears completion timestamp for one target of a Plan (e.g. on Snackbar Undo).
 */
class UncompletePlanTarget
    @Inject
    constructor(
        private val repository: PlanRepository,
    ) {
        suspend operator fun invoke(
            planId: String,
            targetType: PlanTargetType,
            targetId: String,
        ) {
            repository.uncompleteTarget(
                planId = planId,
                targetType = targetType,
                targetId = targetId,
            )
        }
    }
