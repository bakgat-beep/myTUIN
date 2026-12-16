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
            CatalogExpansionSeedData.plantAndCultivarInserts +
            CorePlantSeedData.rotationGroups + ExtendedSeedData.rotationGroupInserts +
            CatalogExpansionSeedData.rotationGroupInserts +
            CorePlantSeedData.multiValues + ExtendedSeedData.multiValueInserts +
            CatalogExpansionSeedData.multiValueInserts +
            CorePlantSeedData.numericFacts + ExtendedSeedData.numericFactInserts +
            CatalogExpansionSeedData.numericFactInserts +
            CatalogEnrichmentSeedData.numericFactInserts +
            CorePlantSeedData.temporalFacts + ExtendedSeedData.temporalFactInserts +
            CatalogExpansionSeedData.temporalFactInserts +
            CatalogEnrichmentSeedData.temporalFactInserts +
            ExtendedSeedData.noteInserts + CatalogExpansionSeedData.noteInserts +
            CorePlantSeedData.relationships + ExtendedSeedData.relationshipInserts +
            CatalogExpansionSeedData.relationshipInserts +
            ProvenanceAndAliasSeedData.sourceInserts +
            CatalogEnrichmentSeedData.relationshipInserts +
            ProvenanceAndAliasSeedData.plantSourceInserts +
            ProvenanceAndAliasSeedData.plantAliasInserts

    val ensureStandardPlantsStatements: List<String> =
        (
            CorePlantSeedData.corePlantInserts + ExtendedSeedData.plantAndCultivarInserts +
                CatalogExpansionSeedData.plantAndCultivarInserts
        ).map { stmt ->
            stmt.replace("INSERT INTO", "INSERT OR IGNORE INTO")
        } + CorePlantSeedData.traitBackfillUpdates + CorePlantSeedData.repairInvalidVocabularyIds +
            CorePlantSeedData.rotationGroups + ExtendedSeedData.rotationGroupInserts +
            CatalogExpansionSeedData.rotationGroupInserts +
            CorePlantSeedData.multiValues + ExtendedSeedData.multiValueInserts +
            CatalogExpansionSeedData.multiValueInserts +
            CorePlantSeedData.numericFacts + ExtendedSeedData.numericFactInserts +
            CatalogExpansionSeedData.numericFactInserts +
            CatalogEnrichmentSeedData.numericFactInserts +
            CorePlantSeedData.temporalFacts + ExtendedSeedData.temporalFactInserts +
            CatalogExpansionSeedData.temporalFactInserts +
            CatalogEnrichmentSeedData.temporalFactInserts +
            ExtendedSeedData.noteInserts + CatalogExpansionSeedData.noteInserts +
            CorePlantSeedData.relationships + ExtendedSeedData.relationshipInserts +
            CatalogExpansionSeedData.relationshipInserts +
            ProvenanceAndAliasSeedData.sourceInserts +
            CatalogEnrichmentSeedData.relationshipInserts +
            ProvenanceAndAliasSeedData.plantSourceInserts +
            ProvenanceAndAliasSeedData.plantAliasInserts +
            removeLegacyExamplePlants

    val needsSeedMaintenanceQuery: String =
        """
        SELECT (
            (SELECT COUNT(*) FROM plant WHERE id IN (
                'plant_tomato', 'plant_carrot', 'plant_lettuce', 'plant_bell_pepper', 'plant_basil',
                'plant_strawberry', 'plant_spinach', 'plant_cucumber', 'plant_pea', 'plant_zucchini',
                'plant_rosemary', 'plant_chives', 'plant_mint', 'plant_parsley', 'plant_coriander',
                'plant_kale', 'plant_broccoli', 'plant_radish', 'plant_garlic', 'plant_beetroot',
                'plant_onion', 'plant_bush_bean', 'plant_crimson_clover', 'plant_blueberry', 'plant_marigold',
                'plant_swiss_chard', 'plant_butternut', 'plant_sweet_potato', 'plant_thyme',
                'plant_lemon', 'plant_fig', 'plant_spekboom', 'plant_kei_apple'
            )) < 33
            OR (SELECT COUNT(*) FROM source WHERE id IN (
                'source_builtin_fao_crops', 'source_builtin_rhs_veg', 'source_builtin_clemson_hgic',
                'source_builtin_arc_sa', 'source_builtin_sanbi_plantzafrica', 'source_builtin_usda_plants'
            )) < 6
            OR NOT EXISTS (
                SELECT 1 FROM plant_source
                WHERE plant_id = 'plant_kei_apple' AND source_id = 'source_builtin_sanbi_plantzafrica'
            )
            OR NOT EXISTS (SELECT 1 FROM plant_alias WHERE id = 'plantalias_plant_tomato_tamatie')
            OR NOT EXISTS (SELECT 1 FROM plant_alias WHERE id = 'plantalias_plant_kei_apple_umqokolo')
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE id IN (
                    'plant_tomato', 'plant_carrot', 'plant_lettuce', 'plant_bell_pepper', 'plant_basil',
                    'plant_strawberry', 'plant_spinach', 'plant_cucumber', 'plant_pea', 'plant_zucchini'
                ) AND status = 'active' AND updated_at = 0 AND (temperature_class IS NULL OR data_origin IS NULL)
            )
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE heat_tolerance IN ('high', 'low', 'very_low')
                   OR pollination_requirement IN ('cross_pollinated', 'wind_pollinated', 'insect_pollinated')
                   OR maturity IN ('quick', 'moderate', 'slow')
            )
            OR NOT EXISTS (SELECT 1 FROM rotation_group WHERE id = 'rotationgroup_brassicaceae')
            OR NOT EXISTS (SELECT 1 FROM rotation_group WHERE id = 'rotationgroup_amaranthaceae')
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_garlic' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (SELECT 1 FROM plant_note WHERE plant_id = 'plant_garlic' AND note_kind = 'harvest_indicators')
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_radish' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_relationship
                    WHERE plant_id = 'plant_radish' AND related_plant_id = 'plant_lettuce' AND relationship_type = 'succession'
                )
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_tomato' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_numeric_fact
                    WHERE plant_id = 'plant_tomato' AND fact_kind = 'germination_time'
                )
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_lemon' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_numeric_fact
                    WHERE plant_id = 'plant_lemon' AND fact_kind = 'mature_height'
                )
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_tomato' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_temporal_fact
                    WHERE plant_id = 'plant_tomato' AND fact_kind = 'flowering_period'
                )
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_pea' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_relationship
                    WHERE plant_id = 'plant_pea' AND related_plant_id = 'plant_kale' AND relationship_type = 'succession'
                )
            )
            OR EXISTS (
                SELECT 1 FROM plant
                WHERE id IN ('plant_example_0001', 'plant_example_0002')
                  AND NOT EXISTS (SELECT 1 FROM plant_instance WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM garden_plant_preference WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM cultivar WHERE plant_id = plant.id)
                  AND NOT EXISTS (SELECT 1 FROM plant_relationship WHERE plant_id = plant.id OR related_plant_id = plant.id)
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_tomato' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (SELECT 1 FROM plant_multi_value WHERE plant_id = 'plant_tomato' AND kind = 'propagation_method')
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_tomato' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (SELECT 1 FROM plant_multi_value WHERE plant_id = 'plant_tomato' AND kind = 'preservation_method')
            )
        )
        """.trimIndent()
}
