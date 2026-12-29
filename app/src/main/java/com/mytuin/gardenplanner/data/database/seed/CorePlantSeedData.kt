package com.mytuin.gardenplanner.data.database.seed

/**
 * Core 10 built-in crops/herbs/berries, trait backfills, rotation groups, and foundational facts.
 * Combined with [ExtendedSeedData] inside [SeedData].
 */
internal object CorePlantSeedData {
    val corePlantInserts: List<String> =
        listOf(
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_tomato',
                'Tomato',
                'Solanum lycopersicum', 'Solanum', 'lycopersicum', 'Solanaceae',
                'annual', 'full_sun', 'low', 'warm_season',
                'very_sensitive', 'tolerant', 'moderate', 'low',
                'recommended', 'moderate', 'self_fertile',
                1, 'high', 'fast', 'mid_season',
                'Warm-season vegetable that thrives in full sun and fertile, well-drained soil. ' ||
                'Regular watering and sturdy support recommended.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO cultivar (
                id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
            ) VALUES (
                'cultivar_cherry_tomato',
                'plant_tomato',
                'Cherry Tomato',
                'Sweet, bite-sized fruit producing heavy clusters throughout summer.',
                'Indeterminate growth habit.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO cultivar (
                id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
            ) VALUES (
                'cultivar_roma_tomato',
                'plant_tomato',
                'Roma Tomato',
                'Meaty plum variety ideal for canning, paste, and sauces.',
                'Determinate bush habit.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_carrot',
                'Carrot',
                'Daucus carota', 'Daucus', 'carota', 'Apiaceae',
                'biennial', 'full_sun', 'moderate', 'cool_season',
                'tolerant', 'moderate', 'moderate', 'very_low',
                'none', 'low', 'cross_pollination_required',
                1, 'moderate', 'moderate', 'mid_season',
                'Crisp, sweet root vegetable that prefers deep, loose, stone-free soil with consistent moisture.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO cultivar (
                id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
            ) VALUES (
                'cultivar_nantes_carrot',
                'plant_carrot',
                'Early Nantes',
                'Cylindrical, sweet, fine-grained roots with minimal core.',
                'Great for direct succession sowing.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_lettuce',
                'Lettuce',
                'Lactuca sativa', 'Lactuca', 'sativa', 'Asteraceae',
                'annual', 'partial_shade', 'high', 'cool_season',
                'moderately_sensitive', 'sensitive', 'low', 'moderate',
                'none', 'low', 'self_fertile',
                1, 'moderate', 'fast', 'early',
                'Fast-growing cool-season leafy green that appreciates afternoon shade during warmer weather.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO cultivar (
                id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
            ) VALUES (
                'cultivar_butterhead_lettuce',
                'plant_lettuce',
                'Butterhead',
                'Tender, soft green leaves forming loose velvety heads with mild flavor.',
                'Cut-and-come-again harvest method.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_bell_pepper',
                'Bell Pepper',
                'Capsicum annuum', 'Capsicum', 'annuum', 'Solanaceae',
                'annual', 'full_sun', 'very_low', 'warm_season',
                'very_sensitive', 'tolerant', 'moderate', 'low',
                'optional', 'moderate', 'self_fertile',
                1, 'high', 'moderate', 'late',
                'Warm-season sweet pepper requiring long sunny periods and steady soil moisture.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_basil',
                'Sweet Basil',
                'Ocimum basilicum', 'Ocimum', 'basilicum', 'Lamiaceae',
                'annual', 'full_sun', 'low', 'warm_season',
                'very_sensitive', 'tolerant', 'moderate', 'low',
                'none', 'low', 'partially_self_fertile',
                1, 'moderate', 'fast', 'early',
                'Highly aromatic culinary herb that loves warmth and pairs exceptionally well alongside tomatoes.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO cultivar (
                id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
            ) VALUES (
                'cultivar_genovese_basil',
                'plant_basil',
                'Genovese Basil',
                'Classic Italian pesto basil with large fragrant leaves.',
                'Pinch flower heads to prolong harvest.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_strawberry',
                'Strawberry',
                'Fragaria ananassa', 'Fragaria', 'ananassa', 'Rosaceae',
                'perennial', 'full_sun', 'moderate', 'intermediate',
                'tolerant', 'moderate', 'moderate', 'low',
                'none', 'moderate', 'partially_self_fertile',
                1, 'moderate', 'moderate', 'mid_season',
                'Popular perennial berry plant that spreads via runners and yields sweet berries in spring.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_spinach',
                'Spinach',
                'Spinacia oleracea', 'Spinacia', 'oleracea', 'Amaranthaceae',
                'annual', 'partial_shade', 'high', 'cool_season',
                'tolerant', 'very_sensitive', 'low', 'moderate',
                'none', 'low', 'cross_pollination_required',
                1, 'high', 'fast', 'early',
                'Nutrient-dense cool-weather leafy green that thrives in rich, moist soil.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_cucumber',
                'Cucumber',
                'Cucumis sativus', 'Cucumis', 'sativus', 'Cucurbitaceae',
                'annual', 'full_sun', 'low', 'warm_season',
                'very_sensitive', 'tolerant', 'low', 'low',
                'recommended', 'moderate', 'cross_pollination_required',
                1, 'high', 'fast', 'mid_season',
                'Fast-growing climbing vine producing crisp refreshing slicing cucumbers.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_pea',
                'Garden Pea',
                'Pisum sativum', 'Pisum', 'sativum', 'Fabaceae',
                'annual', 'full_sun', 'moderate', 'cool_season',
                'tolerant', 'sensitive', 'moderate', 'low',
                'recommended', 'low', 'self_fertile',
                1, 'low', 'fast', 'early',
                'Cool-season legume that fixes atmospheric nitrogen in the soil and climbs light trellises.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
            """
            INSERT INTO plant (
                id, canonical_name, scientific_name, genus, species, family,
                lifecycle, light_requirement, shade_tolerance, temperature_class,
                frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
                support_requirement, maintenance_demand, pollination_requirement,
                container_suitable, fertility_requirement, growth_rate, maturity,
                description, data_origin, status, created_at, updated_at
            ) VALUES (
                'plant_zucchini',
                'Zucchini',
                'Cucurbita pepo', 'Cucurbita', 'pepo', 'Cucurbitaceae',
                'annual', 'full_sun', 'low', 'warm_season',
                'very_sensitive', 'tolerant', 'moderate', 'low',
                'none', 'low', 'cross_pollination_required',
                0, 'high', 'fast', 'early',
                'Generous bushy summer squash producing tender fruits through warm summer months.',
                'built_in', 'active', 0, 0
            )
            """.trimIndent(),
        )

    val traitBackfillUpdates: List<String> =
        listOf(
            """
            UPDATE plant SET
                shade_tolerance = 'low', temperature_class = 'warm_season', frost_sensitivity = 'very_sensitive',
                heat_tolerance = 'tolerant', drought_tolerance = 'moderate', waterlogging_tolerance = 'low',
                support_requirement = 'recommended', maintenance_demand = 'moderate', pollination_requirement = 'self_fertile',
                container_suitable = 1, fertility_requirement = 'high', growth_rate = 'fast', maturity = 'mid_season'
            WHERE id = 'plant_tomato' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'moderate', temperature_class = 'cool_season', frost_sensitivity = 'tolerant',
                heat_tolerance = 'moderate', drought_tolerance = 'moderate', waterlogging_tolerance = 'very_low',
                support_requirement = 'none', maintenance_demand = 'low', pollination_requirement = 'cross_pollination_required',
                container_suitable = 1, fertility_requirement = 'moderate', growth_rate = 'moderate', maturity = 'mid_season'
            WHERE id = 'plant_carrot' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'high', temperature_class = 'cool_season', frost_sensitivity = 'moderately_sensitive',
                heat_tolerance = 'sensitive', drought_tolerance = 'low', waterlogging_tolerance = 'moderate',
                support_requirement = 'none', maintenance_demand = 'low', pollination_requirement = 'self_fertile',
                container_suitable = 1, fertility_requirement = 'moderate', growth_rate = 'fast', maturity = 'early'
            WHERE id = 'plant_lettuce' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'very_low', temperature_class = 'warm_season', frost_sensitivity = 'very_sensitive',
                heat_tolerance = 'tolerant', drought_tolerance = 'moderate', waterlogging_tolerance = 'low',
                support_requirement = 'optional', maintenance_demand = 'moderate', pollination_requirement = 'self_fertile',
                container_suitable = 1, fertility_requirement = 'high', growth_rate = 'moderate', maturity = 'late'
            WHERE id = 'plant_bell_pepper' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'low', temperature_class = 'warm_season', frost_sensitivity = 'very_sensitive',
                heat_tolerance = 'tolerant', drought_tolerance = 'moderate', waterlogging_tolerance = 'low',
                support_requirement = 'none', maintenance_demand = 'low', pollination_requirement = 'partially_self_fertile',
                container_suitable = 1, fertility_requirement = 'moderate', growth_rate = 'fast', maturity = 'early'
            WHERE id = 'plant_basil' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'moderate', temperature_class = 'intermediate', frost_sensitivity = 'tolerant',
                heat_tolerance = 'moderate', drought_tolerance = 'moderate', waterlogging_tolerance = 'low',
                support_requirement = 'none', maintenance_demand = 'moderate', pollination_requirement = 'partially_self_fertile',
                container_suitable = 1, fertility_requirement = 'moderate', growth_rate = 'moderate', maturity = 'mid_season'
            WHERE id = 'plant_strawberry' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'high', temperature_class = 'cool_season', frost_sensitivity = 'tolerant',
                heat_tolerance = 'very_sensitive', drought_tolerance = 'low', waterlogging_tolerance = 'moderate',
                support_requirement = 'none', maintenance_demand = 'low', pollination_requirement = 'cross_pollination_required',
                container_suitable = 1, fertility_requirement = 'high', growth_rate = 'fast', maturity = 'early'
            WHERE id = 'plant_spinach' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
            """
            UPDATE plant SET
                shade_tolerance = 'low', temperature_class = 'warm_season', frost_sensitivity = 'very_sensitive',
                heat_tolerance = 'tolerant', drought_tolerance = 'low', waterlogging_tolerance = 'low',
                support_requirement = 'recommended', maintenance_demand = 'moderate',
                pollination_requirement = 'cross_pollination_required',
                container_suitable = 1, fertility_requirement = 'high', growth_rate = 'fast', maturity = 'mid_season'
            WHERE id = 'plant_cucumber' AND temperature_class IS NULL AND status = 'active' AND updated_at = 0
            """.trimIndent(),
        )

    val repairInvalidVocabularyIds: List<String> =
        listOf(
            "UPDATE plant SET heat_tolerance = 'tolerant' WHERE heat_tolerance = 'high'",
            "UPDATE plant SET heat_tolerance = 'sensitive' WHERE heat_tolerance = 'low'",
            "UPDATE plant SET heat_tolerance = 'very_sensitive' WHERE heat_tolerance = 'very_low'",
            "UPDATE plant SET pollination_requirement = 'cross_pollination_required' " +
                "WHERE pollination_requirement IN ('cross_pollinated', 'wind_pollinated')",
            "UPDATE plant SET pollination_requirement = 'partially_self_fertile' " +
                "WHERE pollination_requirement = 'insect_pollinated' AND id IN ('plant_basil', 'plant_strawberry')",
            "UPDATE plant SET pollination_requirement = 'cross_pollination_required' " +
                "WHERE pollination_requirement = 'insect_pollinated'",
            "UPDATE plant SET maturity = 'early' WHERE maturity = 'quick'",
            "UPDATE plant SET maturity = 'mid_season' WHERE maturity = 'moderate'",
            "UPDATE plant SET maturity = 'late' WHERE maturity = 'slow'",
            "UPDATE plant SET data_origin = 'built_in' WHERE id IN (" +
                "'plant_tomato', 'plant_carrot', 'plant_lettuce', 'plant_bell_pepper', 'plant_basil', " +
                "'plant_strawberry', 'plant_spinach', 'plant_cucumber', 'plant_pea', 'plant_zucchini'" +
                ") AND data_origin IS NULL",
        )

    val rotationGroups: List<String> =
        listOf(
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_solanaceae', 'Nightshades (Solanaceae)', 'system', 'active', 0, 0, NULL, " +
                "'Heavy fruiting crops including tomatoes and peppers.')",
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_apiaceae', 'Roots & Umbels (Apiaceae)', 'system', 'active', 0, 0, NULL, " +
                "'Taproot crops such as carrots.')",
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_leafy', 'Leafy Greens', 'system', 'active', 0, 0, NULL, " +
                "'Fast leafy crops such as lettuce and spinach.')",
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_cucurbitaceae', 'Cucurbits', 'system', 'active', 0, 0, NULL, " +
                "'Vining or bush squash and cucumbers.')",
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_fabaceae', 'Legumes (Fabaceae)', 'system', 'active', 0, 0, NULL, " +
                "'Nitrogen-fixing peas and beans.')",
        )

    val multiValues: List<String> =
        listOf(
            mv("plant_tomato", "plant_role", "food_crop"),
            mv("plant_tomato", "food_production_category", "fruit"),
            mv("plant_tomato", "water_requirement", "high"),
            mv("plant_tomato", "preferred_soil", "loam"),
            mv("plant_tomato", "soil_drainage", "moderate"),
            mv("plant_tomato", "rotation_group", "rotationgroup_solanaceae"),
            mv("plant_tomato", "support_type", "stake"),
            mv("plant_tomato", "support_type", "cage"),
            mv("plant_tomato", "growing_method", "raised_bed"),
            mv("plant_tomato", "growing_method", "container"),
            mv("plant_tomato", "growing_method", "greenhouse"),
            mv("plant_carrot", "plant_role", "root_crop"),
            mv("plant_carrot", "food_production_category", "root"),
            mv("plant_carrot", "water_requirement", "moderate"),
            mv("plant_carrot", "preferred_soil", "sandy_loam"),
            mv("plant_carrot", "soil_drainage", "fast"),
            mv("plant_carrot", "rotation_group", "rotationgroup_apiaceae"),
            mv("plant_carrot", "growing_method", "direct_sow"),
            mv("plant_carrot", "growing_method", "raised_bed"),
            mv("plant_lettuce", "plant_role", "leafy_green"),
            mv("plant_lettuce", "food_production_category", "leaf"),
            mv("plant_lettuce", "water_requirement", "high"),
            mv("plant_lettuce", "preferred_soil", "loam"),
            mv("plant_lettuce", "soil_drainage", "moderate"),
            mv("plant_lettuce", "rotation_group", "rotationgroup_leafy"),
            mv("plant_lettuce", "growing_method", "raised_bed"),
            mv("plant_lettuce", "growing_method", "container"),
            mv("plant_bell_pepper", "plant_role", "food_crop"),
            mv("plant_bell_pepper", "food_production_category", "fruit"),
            mv("plant_bell_pepper", "water_requirement", "moderate"),
            mv("plant_bell_pepper", "preferred_soil", "loam"),
            mv("plant_bell_pepper", "soil_drainage", "moderate"),
            mv("plant_bell_pepper", "rotation_group", "rotationgroup_solanaceae"),
            mv("plant_bell_pepper", "growing_method", "greenhouse"),
            mv("plant_bell_pepper", "growing_method", "container"),
            mv("plant_basil", "plant_role", "herb"),
            mv("plant_basil", "plant_role", "companion"),
            mv("plant_basil", "plant_role", "pollinator_support"),
            mv("plant_basil", "food_production_category", "leaf"),
            mv("plant_basil", "water_requirement", "moderate"),
            mv("plant_basil", "preferred_soil", "loam"),
            mv("plant_basil", "soil_drainage", "fast"),
            mv("plant_basil", "growing_method", "container"),
            mv("plant_basil", "growing_method", "raised_bed"),
            mv("plant_strawberry", "plant_role", "fruit_crop"),
            mv("plant_strawberry", "plant_role", "pollinator_support"),
            mv("plant_strawberry", "food_production_category", "fruit"),
            mv("plant_strawberry", "water_requirement", "moderate"),
            mv("plant_strawberry", "preferred_soil", "sandy_loam"),
            mv("plant_strawberry", "soil_drainage", "fast"),
            mv("plant_strawberry", "growing_method", "raised_bed"),
            mv("plant_strawberry", "growing_method", "container"),
            mv("plant_spinach", "plant_role", "leafy_green"),
            mv("plant_spinach", "food_production_category", "leaf"),
            mv("plant_spinach", "water_requirement", "high"),
            mv("plant_spinach", "preferred_soil", "loam"),
            mv("plant_spinach", "soil_drainage", "moderate"),
            mv("plant_spinach", "rotation_group", "rotationgroup_leafy"),
            mv("plant_spinach", "growing_method", "direct_sow"),
            mv("plant_cucumber", "plant_role", "food_crop"),
            mv("plant_cucumber", "food_production_category", "fruit"),
            mv("plant_cucumber", "water_requirement", "high"),
            mv("plant_cucumber", "preferred_soil", "loam"),
            mv("plant_cucumber", "soil_drainage", "moderate"),
            mv("plant_cucumber", "rotation_group", "rotationgroup_cucurbitaceae"),
            mv("plant_cucumber", "support_type", "trellis"),
            mv("plant_cucumber", "growing_method", "greenhouse"),
            mv("plant_pea", "plant_role", "legume"),
            mv("plant_pea", "plant_role", "nitrogen_fixer"),
            mv("plant_pea", "food_production_category", "pod"),
            mv("plant_pea", "water_requirement", "moderate"),
            mv("plant_pea", "preferred_soil", "loam"),
            mv("plant_pea", "soil_drainage", "moderate"),
            mv("plant_pea", "rotation_group", "rotationgroup_fabaceae"),
            mv("plant_pea", "support_type", "trellis"),
            mv("plant_pea", "growing_method", "direct_sow"),
            mv("plant_zucchini", "plant_role", "food_crop"),
            mv("plant_zucchini", "food_production_category", "fruit"),
            mv("plant_zucchini", "water_requirement", "moderate"),
            mv("plant_zucchini", "preferred_soil", "loam"),
            mv("plant_zucchini", "soil_drainage", "moderate"),
            mv("plant_zucchini", "rotation_group", "rotationgroup_cucurbitaceae"),
            mv("plant_zucchini", "growing_method", "raised_bed"),
            mv("plant_tomato", "propagation_method", "seed"),
            mv("plant_tomato", "propagation_method", "cutting"),
            mv("plant_tomato", "preservation_method", "canning"),
            mv("plant_tomato", "preservation_method", "freezing"),
            mv("plant_tomato", "preservation_method", "drying"),
            mv("plant_tomato", "preservation_method", "fermenting"),
            mv("plant_carrot", "propagation_method", "seed"),
            mv("plant_carrot", "preservation_method", "storing"),
            mv("plant_carrot", "preservation_method", "freezing"),
            mv("plant_carrot", "preservation_method", "pickling"),
            mv("plant_carrot", "preservation_method", "canning"),
            mv("plant_lettuce", "propagation_method", "seed"),
            mv("plant_lettuce", "preservation_method", "storing"),
            mv("plant_bell_pepper", "propagation_method", "seed"),
            mv("plant_bell_pepper", "preservation_method", "freezing"),
            mv("plant_bell_pepper", "preservation_method", "drying"),
            mv("plant_bell_pepper", "preservation_method", "pickling"),
            mv("plant_bell_pepper", "preservation_method", "canning"),
            mv("plant_basil", "propagation_method", "seed"),
            mv("plant_basil", "propagation_method", "cutting"),
            mv("plant_basil", "preservation_method", "drying"),
            mv("plant_basil", "preservation_method", "freezing"),
            mv("plant_strawberry", "propagation_method", "runner"),
            mv("plant_strawberry", "propagation_method", "division"),
            mv("plant_strawberry", "propagation_method", "seed"),
            mv("plant_strawberry", "preservation_method", "freezing"),
            mv("plant_strawberry", "preservation_method", "canning"),
            mv("plant_strawberry", "preservation_method", "drying"),
            mv("plant_spinach", "propagation_method", "seed"),
            mv("plant_spinach", "preservation_method", "freezing"),
            mv("plant_spinach", "preservation_method", "drying"),
            mv("plant_cucumber", "propagation_method", "seed"),
            mv("plant_cucumber", "preservation_method", "pickling"),
            mv("plant_cucumber", "preservation_method", "fermenting"),
            mv("plant_cucumber", "preservation_method", "storing"),
            mv("plant_pea", "propagation_method", "seed"),
            mv("plant_pea", "preservation_method", "freezing"),
            mv("plant_pea", "preservation_method", "drying"),
            mv("plant_pea", "preservation_method", "canning"),
            mv("plant_zucchini", "propagation_method", "seed"),
            mv("plant_zucchini", "preservation_method", "freezing"),
            mv("plant_zucchini", "preservation_method", "pickling"),
            mv("plant_zucchini", "preservation_method", "drying"),
        )

    val numericFacts: List<String> =
        listOf(
            nf("plant_tomato", "preferred_ph", 6.0, 6.8, 6.5, "ph"),
            nf("plant_tomato", "spacing", 45.0, 60.0, 50.0, "centimetre"),
            nf("plant_tomato", "days_to_maturity", 60.0, 85.0, 72.0, "day"),
            nf("plant_tomato", "minimum_temperature", 12.0, null, 15.0, "celsius"),
            nf("plant_carrot", "preferred_ph", 6.0, 7.0, 6.5, "ph"),
            nf("plant_carrot", "spacing", 5.0, 8.0, 6.0, "centimetre"),
            nf("plant_carrot", "days_to_maturity", 60.0, 80.0, 70.0, "day"),
            nf("plant_lettuce", "preferred_ph", 6.0, 7.0, 6.5, "ph"),
            nf("plant_lettuce", "spacing", 20.0, 30.0, 25.0, "centimetre"),
            nf("plant_lettuce", "days_to_maturity", 35.0, 60.0, 45.0, "day"),
            nf("plant_bell_pepper", "preferred_ph", 6.0, 6.8, 6.4, "ph"),
            nf("plant_bell_pepper", "spacing", 40.0, 50.0, 45.0, "centimetre"),
            nf("plant_bell_pepper", "days_to_maturity", 70.0, 95.0, 80.0, "day"),
            nf("plant_basil", "preferred_ph", 6.0, 7.2, 6.5, "ph"),
            nf("plant_basil", "spacing", 20.0, 30.0, 25.0, "centimetre"),
            nf("plant_basil", "days_to_maturity", 30.0, 60.0, 45.0, "day"),
            nf("plant_strawberry", "preferred_ph", 5.5, 6.5, 6.0, "ph"),
            nf("plant_strawberry", "spacing", 30.0, 40.0, 35.0, "centimetre"),
            nf("plant_spinach", "preferred_ph", 6.5, 7.5, 6.8, "ph"),
            nf("plant_spinach", "spacing", 10.0, 15.0, 12.0, "centimetre"),
            nf("plant_spinach", "days_to_maturity", 35.0, 50.0, 42.0, "day"),
            nf("plant_cucumber", "preferred_ph", 6.0, 7.0, 6.5, "ph"),
            nf("plant_cucumber", "spacing", 35.0, 50.0, 40.0, "centimetre"),
            nf("plant_cucumber", "days_to_maturity", 55.0, 70.0, 62.0, "day"),
            nf("plant_pea", "preferred_ph", 6.0, 7.5, 6.5, "ph"),
            nf("plant_pea", "spacing", 8.0, 12.0, 10.0, "centimetre"),
            nf("plant_pea", "days_to_maturity", 55.0, 70.0, 60.0, "day"),
            nf("plant_zucchini", "preferred_ph", 6.0, 7.2, 6.5, "ph"),
            nf("plant_zucchini", "spacing", 75.0, 100.0, 90.0, "centimetre"),
            nf("plant_zucchini", "days_to_maturity", 45.0, 60.0, 52.0, "day"),
        )

    val temporalFacts: List<String> =
        listOf(
            tf("plant_tomato", "planting_period", 4, 6, "spring", "northern"),
            tf("plant_tomato", "harvest_period", 7, 9, "summer", "northern"),
            tf("plant_carrot", "sowing_period", 3, 7, "spring", "northern"),
            tf("plant_carrot", "harvest_period", 6, 10, "summer", "northern"),
            tf("plant_lettuce", "sowing_period", 3, 5, "spring", "northern"),
            tf("plant_lettuce", "planting_period", 3, 9, "spring", "northern"),
            tf("plant_bell_pepper", "planting_period", 5, 6, "spring", "northern"),
            tf("plant_basil", "planting_period", 5, 7, "summer", "northern"),
            tf("plant_strawberry", "planting_period", 3, 5, "spring", "northern"),
            tf("plant_spinach", "sowing_period", 3, 5, "spring", "northern"),
            tf("plant_spinach", "planting_period", 8, 10, "autumn", "northern"),
            tf("plant_cucumber", "planting_period", 5, 6, "spring", "northern"),
            tf("plant_pea", "sowing_period", 3, 5, "spring", "northern"),
            tf("plant_zucchini", "planting_period", 5, 6, "spring", "northern"),
        )

    val relationships: List<String> =
        listOf(
            rel("plant_tomato", "plant_basil", "companion", "Basils are commonly grown near tomatoes and may deter pests."),
            rel("plant_basil", "plant_tomato", "companion", "Pairs well with tomatoes in warm sunny beds."),
            rel("plant_tomato", "plant_carrot", "companion", "Shallow-rooted herbs and roots use separate soil layers."),
            rel("plant_bell_pepper", "plant_basil", "companion", "Supports warm-bed companions with good airflow."),
            rel("plant_cucumber", "plant_pea", "companion", "Nitrogen-fixing legumes support heavy feeders."),
            rel("plant_tomato", "plant_cucumber", "avoid", "Both require heavy feeding and airflow; avoid crowding closely."),
            rel("plant_carrot", "plant_lettuce", "companion", "Cool-season root and leafy greens share moisture needs well."),
        )

    private fun mv(
        plantId: String,
        kind: String,
        valueId: String,
    ): String =
        "INSERT OR IGNORE INTO plant_multi_value (plant_id, kind, value_id) " +
            "VALUES ('$plantId', '$kind', '$valueId')"

    private fun nf(
        plantId: String,
        kind: String,
        min: Double?,
        max: Double?,
        typical: Double?,
        unit: String,
    ): String =
        "INSERT OR IGNORE INTO plant_numeric_fact (plant_id, fact_kind, min_value, max_value, typical_value, unit) " +
            "VALUES ('$plantId', '$kind', ${min ?: "NULL"}, ${max ?: "NULL"}, ${typical ?: "NULL"}, '$unit')"

    private fun tf(
        plantId: String,
        kind: String,
        startMonth: Int,
        endMonth: Int,
        season: String,
        hemisphere: String,
    ): String =
        "INSERT OR IGNORE INTO plant_temporal_fact (plant_id, fact_kind, start_month, end_month, season, hemisphere) " +
            "VALUES ('$plantId', '$kind', $startMonth, $endMonth, '$season', '$hemisphere')"

    private fun rel(
        plantId: String,
        relatedPlantId: String,
        type: String,
        reason: String,
    ): String =
        "INSERT OR IGNORE INTO plant_relationship (plant_id, related_plant_id, relationship_type, reason, confidence) " +
            "VALUES ('$plantId', '$relatedPlantId', '$type', '$reason', 'moderate')"
}
