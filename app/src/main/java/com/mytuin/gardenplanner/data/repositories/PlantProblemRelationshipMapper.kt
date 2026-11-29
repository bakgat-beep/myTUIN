package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.entities.PlantProblemRelationshipEntity
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship

fun PlantProblemRelationshipEntity.toDomain(): PlantProblemRelationship =
    PlantProblemRelationship(
        plantId = plant_id,
        problemId = problem_id,
        relationshipType = relationship_type,
        cultivarId = cultivar_id,
        responseCharacteristic = response_characteristic,
        growthStage = growth_stage,
        severity = severity,
        reason = reason,
        sourceId = source_id,
        confidence = confidence,
        notes = notes,
    )

fun PlantProblemRelationship.toEntity(): PlantProblemRelationshipEntity =
    PlantProblemRelationshipEntity(
        plant_id = plantId,
        problem_id = problemId,
        relationship_type = relationshipType,
        cultivar_id = cultivarId,
        response_characteristic = responseCharacteristic,
        growth_stage = growthStage,
        severity = severity,
        reason = reason,
        source_id = sourceId,
        confidence = confidence,
        notes = notes,
    )
