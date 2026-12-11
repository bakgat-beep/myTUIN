package com.mytuin.gardenplanner.data.database.seed

/**
 * Seed content for first database creation and existing database enrichment.
 *
 * Combines [CorePlantSeedData] and [ExtendedSeedData] into unified SQL batches
 * and provides the idempotency check used on startup.
 */
object SeedData {
    private val removeLegacyExamplePlants: List<String> =
        listOf(
            """
            DELETE FROM plant
            WHERE id IN ('plant_example_0001', 'plant_example_0002')
              AND NOT EXISTS (SELECT 1 FROM plant_instance WHERE plant_id = plant.id)
              AND NOT EXISTS (SELECT 1 FROM garden_plant_preference WHERE plant_id = plant.id)
              AND NOT EXISTS (SELECT 1 FROM cultivar WHERE plant_id = plant.id)
              AND NOT EXISTS (SELECT 1 FROM plant_relationship WHERE plant_id = plant.id OR related_plant_id = plant.id)
            """.trimIndent(),
        )

    val insertStatements: List<String> =
        CorePlantSeedData.corePlantInserts + ExtendedSeedData.plantAndCultivarInserts +
            CorePlantSeedData.rotationGroups + ExtendedSeedData.rotationGroupInserts +
            CorePlantSeedData.multiValues + ExtendedSeedData.multiValueInserts +
            CorePlantSeedData.numericFacts + ExtendedSeedData.numericFactInserts +
            CorePlantSeedData.temporalFacts + ExtendedSeedData.temporalFactInserts +
            ExtendedSeedData.noteInserts +
            CorePlantSeedData.relationships + ExtendedSeedData.relationshipInserts

    val ensureStandardPlantsStatements: List<String> =
        (CorePlantSeedData.corePlantInserts + ExtendedSeedData.plantAndCultivarInserts).map { stmt ->
            stmt.replace("INSERT INTO", "INSERT OR IGNORE INTO")
        } + CorePlantSeedData.traitBackfillUpdates + CorePlantSeedData.repairInvalidVocabularyIds +
            CorePlantSeedData.rotationGroups + ExtendedSeedData.rotationGroupInserts +
            CorePlantSeedData.multiValues + ExtendedSeedData.multiValueInserts +
            CorePlantSeedData.numericFacts + ExtendedSeedData.numericFactInserts +
            CorePlantSeedData.temporalFacts + ExtendedSeedData.temporalFactInserts +
            ExtendedSeedData.noteInserts +
            CorePlantSeedData.relationships + ExtendedSeedData.relationshipInserts +
            removeLegacyExamplePlants

    val needsSeedMaintenanceQuery: String =
        """
        SELECT (
            (SELECT COUNT(*) FROM plant WHERE id IN (
                'plant_tomato', 'plant_carrot', 'plant_lettuce', 'plant_bell_pepper', 'plant_basil',
                'plant_strawberry', 'plant_spinach', 'plant_cucumber', 'plant_pea', 'plant_zucchini',
                'plant_rosemary', 'plant_chives', 'plant_mint', 'plant_parsley', 'plant_coriander',
                'plant_kale', 'plant_broccoli', 'plant_radish', 'plant_garlic', 'plant_beetroot',
                'plant_onion', 'plant_bush_bean', 'plant_crimson_clover', 'plant_blueberry', 'plant_marigold'
            )) < 25
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE id IN (
                    'plant_tomato', 'plant_carrot', 'plant_lettuce', 'plant_bell_pepper', 'plant_basil',
                    'plant_strawberry', 'plant_spinach', 'plant_cucumber', 'plant_pea', 'plant_zucchini'
                ) AND (temperature_class IS NULL OR data_origin IS NULL)
            )
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE heat_tolerance IN ('high', 'low', 'very_low')
                   OR pollination_requirement IN ('cross_pollinated', 'wind_pollinated', 'insect_pollinated')
                   OR maturity IN ('quick', 'moderate', 'slow')
            )
            OR NOT EXISTS (SELECT 1 FROM rotation_group WHERE id = 'rotationgroup_brassicaceae')
            OR NOT EXISTS (SELECT 1 FROM plant_note WHERE plant_id = 'plant_garlic' AND note_kind = 'harvest_indicators')
            OR NOT EXISTS (
                SELECT 1 FROM plant_relationship
                WHERE plant_id = 'plant_radish' AND related_plant_id = 'plant_lettuce' AND relationship_type = 'succession'
            )
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE id IN ('plant_example_0001', 'plant_example_0002')
                  AND NOT EXISTS (SELECT 1 FROM plant_instance WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM garden_plant_preference WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM cultivar WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM plant_relationship WHERE plant_id = plant.id OR related_plant_id = plant.id)
            )
            OR NOT EXISTS (SELECT 1 FROM plant_multi_value WHERE plant_id = 'plant_tomato' AND kind = 'propagation_method')
            OR NOT EXISTS (SELECT 1 FROM plant_multi_value WHERE plant_id = 'plant_tomato' AND kind = 'preservation_method')
        )
        """.trimIndent()
}
