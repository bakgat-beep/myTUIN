package com.mytuin.gardenplanner.data.database.seed

/**
 * Seed content for first database creation and existing database enrichment.
 *
 * Combines [CorePlantSeedData] and [ExtendedSeedData] into unified SQL batches
 * and provides the idempotency check used on startup.
 */
object SeedData {
    const val SEED_VERSION: Int = 2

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

    private val GUARDED_PLANT_ID_FIRST_REGEX =
        Regex("""^INSERT OR IGNORE INTO (plant_multi_value|plant_numeric_fact|plant_temporal_fact|plant_note|plant_relationship|plant_source)\s*\(([^)]+)\)\s*VALUES\s*\((.*)\)\s*$""", RegexOption.DOT_MATCHES_ALL)

    private val GUARDED_ALIAS_REGEX =
        Regex("""^INSERT OR IGNORE INTO (plant_alias)\s*\(([^)]+)\)\s*VALUES\s*\((.*)\)\s*$""", RegexOption.DOT_MATCHES_ALL)

    private val FIRST_STRING_LITERAL_REGEX = Regex("""^\s*'([^']+)'""")
    private val SECOND_STRING_LITERAL_REGEX = Regex("""^\s*'[^']+'\s*,\s*'([^']+)'""")

    private fun guardUneditedPlantInsert(sql: String): String {
        val plantFirst = GUARDED_PLANT_ID_FIRST_REGEX.matchEntire(sql.trim())
        if (plantFirst != null) {
            val table = plantFirst.groupValues[1]
            val columns = plantFirst.groupValues[2]
            val values = plantFirst.groupValues[3]
            val plantId = FIRST_STRING_LITERAL_REGEX.find(values)?.groupValues?.get(1) ?: return sql
            return "INSERT OR IGNORE INTO $table ($columns) SELECT $values " +
                "WHERE EXISTS (SELECT 1 FROM plant WHERE id = '$plantId' AND status = 'active' AND updated_at = 0)"
        }
        val aliasMatch = GUARDED_ALIAS_REGEX.matchEntire(sql.trim())
        if (aliasMatch != null) {
            val table = aliasMatch.groupValues[1]
            val columns = aliasMatch.groupValues[2]
            val values = aliasMatch.groupValues[3]
            val plantId = SECOND_STRING_LITERAL_REGEX.find(values)?.groupValues?.get(1) ?: return sql
            return "INSERT OR IGNORE INTO $table ($columns) SELECT $values " +
                "WHERE EXISTS (SELECT 1 FROM plant WHERE id = '$plantId' AND status = 'active' AND updated_at = 0)"
        }
        return sql
    }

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

    private val ensureChildStatements: List<String> =
        (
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
                CatalogEnrichmentSeedData.relationshipInserts +
                ProvenanceAndAliasSeedData.plantSourceInserts +
                ProvenanceAndAliasSeedData.plantAliasInserts
        ).map(::guardUneditedPlantInsert)

    val ensureStandardPlantsStatements: List<String> =
        (
            CorePlantSeedData.corePlantInserts + ExtendedSeedData.plantAndCultivarInserts +
                CatalogExpansionSeedData.plantAndCultivarInserts
        ).map { stmt ->
            stmt.replace("INSERT INTO", "INSERT OR IGNORE INTO")
        } + CorePlantSeedData.traitBackfillUpdates + CorePlantSeedData.repairInvalidVocabularyIds +
            CorePlantSeedData.rotationGroups + ExtendedSeedData.rotationGroupInserts +
            CatalogExpansionSeedData.rotationGroupInserts +
            ProvenanceAndAliasSeedData.sourceInserts +
            ensureChildStatements +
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
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_kei_apple' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (
                    SELECT 1 FROM plant_source
                    WHERE plant_id = 'plant_kei_apple' AND source_id = 'source_builtin_sanbi_plantzafrica'
                )
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_tomato' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (SELECT 1 FROM plant_alias WHERE id = 'plantalias_plant_tomato_tamatie')
            )
            OR (
                EXISTS (SELECT 1 FROM plant WHERE id = 'plant_kei_apple' AND status = 'active' AND updated_at = 0)
                AND NOT EXISTS (SELECT 1 FROM plant_alias WHERE id = 'plantalias_plant_kei_apple_umqokolo')
            )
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
