package com.mytuin.gardenplanner.data.database.seed

/**
 * Additional built-in crops, fruiting perennials, trees, and water-wise
 * South African natives closing catalogue breadth gaps while preserving
 * unknown traits as NULL.
 */
@Suppress("LongMethod", "LongParameterList", "LargeClass")
internal object CatalogExpansionSeedData {
    private fun plantSql(
        id: String,
        name: String,
        scientific: String,
        genus: String,
        species: String,
        family: String,
        lifecycle: String,
        light: String,
        shade: String?,
        tempClass: String?,
        frost: String?,
        heat: String?,
        drought: String?,
        waterlogging: String?,
        support: String,
        maintenance: String,
        pollination: String?,
        container: Int,
        fertility: String?,
        growthRate: String?,
        maturity: String?,
        toxicity: String,
        description: String,
    ): String =
        """
        INSERT INTO plant (
            id, canonical_name, scientific_name, genus, species, family,
            lifecycle, light_requirement, shade_tolerance, temperature_class,
            frost_sensitivity, heat_tolerance, drought_tolerance, waterlogging_tolerance,
            support_requirement, maintenance_demand, pollination_requirement,
            container_suitable, fertility_requirement, growth_rate, maturity, toxicity,
            description, data_origin, status, created_at, updated_at
        ) VALUES (
            '$id', '$name', '$scientific', '$genus', '$species', '$family',
            '$lifecycle', '$light', ${sqlText(shade)}, ${sqlText(tempClass)},
            ${sqlText(frost)}, ${sqlText(heat)}, ${sqlText(drought)}, ${sqlText(waterlogging)},
            '$support', '$maintenance', ${sqlText(pollination)},
            $container, ${sqlText(fertility)}, ${sqlText(growthRate)}, ${sqlText(maturity)}, '$toxicity',
            '$description', 'built_in', 'active', 0, 0
        )
        """.trimIndent()

    private fun sqlText(value: String?): String = value?.let { "'$it'" } ?: "NULL"

    private fun cultivarSql(
        id: String,
        plantId: String,
        name: String,
        description: String,
        notes: String,
    ): String =
        """
        INSERT INTO cultivar (
            id, plant_id, name, description, notes, data_origin, status, created_at, updated_at
        ) VALUES (
            '$id', '$plantId', '$name', '$description', '$notes', 'built_in', 'active', 0, 0
        )
        """.trimIndent()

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

    private fun noteSql(
        plantId: String,
        kind: String,
        text: String,
    ): String =
        "INSERT OR IGNORE INTO plant_note (plant_id, note_kind, text) " +
            "VALUES ('$plantId', '$kind', '$text')"

    private fun rel(
        plantId: String,
        relatedId: String,
        type: String,
        reason: String,
    ): String =
        "INSERT OR IGNORE INTO plant_relationship (plant_id, related_plant_id, relationship_type, reason, confidence) " +
            "VALUES ('$plantId', '$relatedId', '$type', '$reason', 'moderate')"

    val expandedPlantIds: List<String> =
        listOf(
            "plant_swiss_chard",
            "plant_butternut",
            "plant_sweet_potato",
            "plant_thyme",
            "plant_lemon",
            "plant_fig",
            "plant_spekboom",
            "plant_kei_apple",
        )

    val rotationGroupInserts: List<String> =
        listOf(
            "INSERT OR IGNORE INTO rotation_group (id, name, group_type, status, created_at, updated_at, garden_id, description) " +
                "VALUES ('rotationgroup_amaranthaceae', 'Beets & Chard (Amaranthaceae)', 'system', 'active', 0, 0, NULL, " +
                "'Beetroot, spinach, and Swiss chard; share pests and soilborne diseases so rotate away from related roots and greens.')",
        )

    val plantAndCultivarInserts: List<String> =
        listOf(
            plantSql(
                id = "plant_swiss_chard",
                name = "Swiss Chard",
                scientific = "Beta vulgaris subsp. cicla",
                genus = "Beta",
                species = "vulgaris",
                family = "Amaranthaceae",
                lifecycle = "biennial",
                light = "full_sun",
                shade = "high",
                tempClass = "intermediate",
                frost = "tolerant",
                heat = "tolerant",
                drought = "moderate",
                waterlogging = "low",
                support = "none",
                maintenance = "low",
                pollination = "cross_pollination_required",
                container = 1,
                fertility = "high",
                growthRate = "fast",
                maturity = "mid_season",
                toxicity = "non_toxic",
                description = "Resilient cut-and-come-again leafy green tolerating both light frost and warmer weather than true spinach.",
            ),
            plantSql(
                id = "plant_butternut",
                name = "Butternut Squash",
                scientific = "Cucurbita moschata",
                genus = "Cucurbita",
                species = "moschata",
                family = "Cucurbitaceae",
                lifecycle = "annual",
                light = "full_sun",
                shade = "very_low",
                tempClass = "warm_season",
                frost = "very_sensitive",
                heat = "tolerant",
                drought = "moderate",
                waterlogging = "low",
                support = "optional",
                maintenance = "low",
                pollination = "cross_pollination_required",
                container = 0,
                fertility = "high",
                growthRate = "moderate",
                maturity = "late",
                toxicity = "non_toxic",
                description = "Warm-season vining winter squash yielding sweet, long-storing tan fruit with dense orange flesh.",
            ),
            cultivarSql(
                id = "cultivar_waltham_butternut",
                plantId = "plant_butternut",
                name = "Waltham Butternut",
                description = "Uniform, nutty-flavoured winter squash with thick necks and dependable storage life.",
                notes = "Cure harvested fruit in a warm, dry, airy spot before long-term storage.",
            ),
            plantSql(
                id = "plant_sweet_potato",
                name = "Sweet Potato",
                scientific = "Ipomoea batatas",
                genus = "Ipomoea",
                species = "batatas",
                family = "Convolvulaceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "low",
                tempClass = "warm_season",
                frost = "very_sensitive",
                heat = "tolerant",
                drought = "high",
                waterlogging = "low",
                support = "none",
                maintenance = "low",
                pollination = null,
                container = 1,
                fertility = "moderate",
                growthRate = "fast",
                maturity = "late",
                toxicity = "non_toxic",
                description = "Heat-loving trailing root crop grown from slips; produces edible storage tubers and tender young leaves.",
            ),
            plantSql(
                id = "plant_thyme",
                name = "Garden Thyme",
                scientific = "Thymus vulgaris",
                genus = "Thymus",
                species = "vulgaris",
                family = "Lamiaceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "low",
                tempClass = "intermediate",
                frost = "tolerant",
                heat = "tolerant",
                drought = "high",
                waterlogging = "very_low",
                support = "none",
                maintenance = "low",
                pollination = "partially_self_fertile",
                container = 1,
                fertility = "low",
                growthRate = "moderate",
                maturity = null,
                toxicity = "non_toxic",
                description = "Low woody Mediterranean herb suited to dry sunny beds, rockeries, and containers with sharp drainage.",
            ),
            plantSql(
                id = "plant_lemon",
                name = "Lemon",
                scientific = "Citrus x limon",
                genus = "Citrus",
                species = "limon",
                family = "Rutaceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "low",
                tempClass = "warm_season",
                frost = "sensitive",
                heat = "tolerant",
                drought = "moderate",
                waterlogging = "very_low",
                support = "none",
                maintenance = "moderate",
                pollination = "self_fertile",
                container = 1,
                fertility = "high",
                growthRate = "moderate",
                maturity = null,
                toxicity = "mildly_toxic",
                description =
                    "Evergreen citrus tree yielding fragrant blossoms and tart fruit; " +
                        "thrives in full sun with free-draining soil.",
            ),
            cultivarSql(
                id = "cultivar_meyer_lemon",
                plantId = "plant_lemon",
                name = "Meyer Lemon",
                description = "Compact, sweeter lemon hybrid well suited to large sunny patio containers and sheltered gardens.",
                notes = "Protect young flush and blossoms from hard frost.",
            ),
            plantSql(
                id = "plant_fig",
                name = "Common Fig",
                scientific = "Ficus carica",
                genus = "Ficus",
                species = "carica",
                family = "Moraceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "low",
                tempClass = "warm_season",
                frost = "moderately_sensitive",
                heat = "tolerant",
                drought = "high",
                waterlogging = "low",
                support = "none",
                maintenance = "low",
                pollination = "self_fertile",
                container = 1,
                fertility = "moderate",
                growthRate = "moderate",
                maturity = null,
                toxicity = "mildly_toxic",
                description = "Deciduous fruiting tree adapted to warm dry summers; milky sap can irritate skin when pruning.",
            ),
            plantSql(
                id = "plant_spekboom",
                name = "Spekboom",
                scientific = "Portulacaria afra",
                genus = "Portulacaria",
                species = "afra",
                family = "Didiereaceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "moderate",
                tempClass = "warm_season",
                frost = "sensitive",
                heat = "tolerant",
                drought = "high",
                waterlogging = "very_low",
                support = "none",
                maintenance = "low",
                pollination = null,
                container = 1,
                fertility = "low",
                growthRate = "moderate",
                maturity = null,
                toxicity = "non_toxic",
                description = "Water-wise succulent shrub native to southern Africa; valued for hedges, habitat, and tangy edible leaves.",
            ),
            plantSql(
                id = "plant_kei_apple",
                name = "Kei Apple",
                scientific = "Dovyalis caffra",
                genus = "Dovyalis",
                species = "caffra",
                family = "Salicaceae",
                lifecycle = "perennial",
                light = "full_sun",
                shade = "low",
                tempClass = "warm_season",
                frost = "moderately_sensitive",
                heat = "tolerant",
                drought = "high",
                waterlogging = "low",
                support = "none",
                maintenance = "low",
                pollination = "cross_pollination_required",
                container = 0,
                fertility = "low",
                growthRate = "moderate",
                maturity = null,
                toxicity = "non_toxic",
                description =
                    "Hardy southern African thorny shrub or small tree bearing aromatic golden fruit; " +
                        "requires male and female plants.",
            ),
            cultivarSql(
                id = "cultivar_sugar_snap_pea",
                plantId = "plant_pea",
                name = "Sugar Snap",
                description = "Plump, crisp edible-pod pea harvested whole before seeds harden.",
                notes = "Provide light netting or trellis support early.",
            ),
            cultivarSql(
                id = "cultivar_black_beauty_zucchini",
                plantId = "plant_zucchini",
                name = "Black Beauty",
                description = "Classic open-pollinated bush zucchini with dark glossy green fruit.",
                notes = "Harvest frequently around 15-20 cm for continuous yield.",
            ),
        )

    val multiValueInserts: List<String> =
        listOf(
            mv("plant_swiss_chard", "plant_role", "leafy_green"),
            mv("plant_swiss_chard", "plant_role", "food_crop"),
            mv("plant_swiss_chard", "food_production_category", "leaf"),
            mv("plant_swiss_chard", "food_production_category", "stem"),
            mv("plant_swiss_chard", "water_requirement", "moderate"),
            mv("plant_swiss_chard", "preferred_soil", "loam"),
            mv("plant_swiss_chard", "soil_drainage", "moderate"),
            mv("plant_swiss_chard", "rotation_group", "rotationgroup_amaranthaceae"),
            mv("plant_swiss_chard", "growing_method", "direct_sow"),
            mv("plant_swiss_chard", "growing_method", "raised_bed"),
            mv("plant_swiss_chard", "growing_method", "container"),
            mv("plant_swiss_chard", "propagation_method", "seed"),
            mv("plant_swiss_chard", "preservation_method", "freezing"),
            mv("plant_butternut", "plant_role", "food_crop"),
            mv("plant_butternut", "food_production_category", "fruit"),
            mv("plant_butternut", "water_requirement", "moderate"),
            mv("plant_butternut", "preferred_soil", "loam"),
            mv("plant_butternut", "soil_drainage", "moderate"),
            mv("plant_butternut", "rotation_group", "rotationgroup_cucurbitaceae"),
            mv("plant_butternut", "growing_method", "in_ground"),
            mv("plant_butternut", "growing_method", "raised_bed"),
            mv("plant_butternut", "growth_habit", "vining"),
            mv("plant_butternut", "propagation_method", "seed"),
            mv("plant_butternut", "preservation_method", "storing"),
            mv("plant_butternut", "preservation_method", "freezing"),
            mv("plant_sweet_potato", "plant_role", "food_crop"),
            mv("plant_sweet_potato", "plant_role", "ground_cover"),
            mv("plant_sweet_potato", "food_production_category", "tuber"),
            mv("plant_sweet_potato", "food_production_category", "leaf"),
            mv("plant_sweet_potato", "water_requirement", "moderate"),
            mv("plant_sweet_potato", "preferred_soil", "sandy_loam"),
            mv("plant_sweet_potato", "soil_drainage", "fast"),
            mv("plant_sweet_potato", "growing_method", "in_ground"),
            mv("plant_sweet_potato", "growing_method", "raised_bed"),
            mv("plant_sweet_potato", "growth_habit", "trailing"),
            mv("plant_sweet_potato", "propagation_method", "cutting"),
            mv("plant_sweet_potato", "preservation_method", "storing"),
            mv("plant_thyme", "plant_role", "herb"),
            mv("plant_thyme", "plant_role", "pollinator_support"),
            mv("plant_thyme", "plant_role", "aromatic"),
            mv("plant_thyme", "food_production_category", "leaf"),
            mv("plant_thyme", "water_requirement", "low"),
            mv("plant_thyme", "preferred_soil", "sandy_loam"),
            mv("plant_thyme", "soil_drainage", "fast"),
            mv("plant_thyme", "growing_method", "container"),
            mv("plant_thyme", "growing_method", "raised_bed"),
            mv("plant_thyme", "growth_habit", "subshrub"),
            mv("plant_thyme", "propagation_method", "cutting"),
            mv("plant_thyme", "propagation_method", "division"),
            mv("plant_thyme", "propagation_method", "seed"),
            mv("plant_thyme", "preservation_method", "drying"),
            mv("plant_thyme", "preservation_method", "freezing"),
            mv("plant_lemon", "plant_role", "fruit_crop"),
            mv("plant_lemon", "plant_role", "pollinator_support"),
            mv("plant_lemon", "food_production_category", "fruit"),
            mv("plant_lemon", "water_requirement", "moderate"),
            mv("plant_lemon", "preferred_soil", "sandy_loam"),
            mv("plant_lemon", "soil_drainage", "fast"),
            mv("plant_lemon", "growing_method", "in_ground"),
            mv("plant_lemon", "growing_method", "container"),
            mv("plant_lemon", "growth_habit", "tree"),
            mv("plant_lemon", "propagation_method", "grafting"),
            mv("plant_lemon", "propagation_method", "cutting"),
            mv("plant_lemon", "preservation_method", "freezing"),
            mv("plant_lemon", "preservation_method", "canning"),
            mv("plant_fig", "plant_role", "fruit_crop"),
            mv("plant_fig", "food_production_category", "fruit"),
            mv("plant_fig", "water_requirement", "low"),
            mv("plant_fig", "preferred_soil", "loam"),
            mv("plant_fig", "soil_drainage", "fast"),
            mv("plant_fig", "growing_method", "in_ground"),
            mv("plant_fig", "growing_method", "container"),
            mv("plant_fig", "growth_habit", "tree"),
            mv("plant_fig", "propagation_method", "cutting"),
            mv("plant_fig", "propagation_method", "layering"),
            mv("plant_fig", "preservation_method", "drying"),
            mv("plant_fig", "preservation_method", "canning"),
            mv("plant_fig", "preservation_method", "freezing"),
            mv("plant_spekboom", "plant_role", "hedge"),
            mv("plant_spekboom", "plant_role", "wildlife_support"),
            mv("plant_spekboom", "plant_role", "soil_improvement"),
            mv("plant_spekboom", "food_production_category", "leaf"),
            mv("plant_spekboom", "water_requirement", "very_low"),
            mv("plant_spekboom", "preferred_soil", "sandy_loam"),
            mv("plant_spekboom", "soil_drainage", "fast"),
            mv("plant_spekboom", "growing_method", "in_ground"),
            mv("plant_spekboom", "growing_method", "container"),
            mv("plant_spekboom", "growth_habit", "shrub"),
            mv("plant_spekboom", "propagation_method", "cutting"),
            mv("plant_kei_apple", "plant_role", "fruit_crop"),
            mv("plant_kei_apple", "plant_role", "hedge"),
            mv("plant_kei_apple", "plant_role", "windbreak"),
            mv("plant_kei_apple", "plant_role", "wildlife_support"),
            mv("plant_kei_apple", "food_production_category", "fruit"),
            mv("plant_kei_apple", "water_requirement", "low"),
            mv("plant_kei_apple", "preferred_soil", "sandy_loam"),
            mv("plant_kei_apple", "soil_drainage", "fast"),
            mv("plant_kei_apple", "growing_method", "in_ground"),
            mv("plant_kei_apple", "growth_habit", "shrub"),
            mv("plant_kei_apple", "propagation_method", "seed"),
            mv("plant_kei_apple", "propagation_method", "cutting"),
            mv("plant_kei_apple", "preservation_method", "canning"),
        )

    val numericFactInserts: List<String> =
        listOf(
            nf("plant_swiss_chard", "preferred_ph", 6.0, 7.0, 6.5, "ph"),
            nf("plant_swiss_chard", "spacing", 20.0, 30.0, 25.0, "centimetre"),
            nf("plant_swiss_chard", "days_to_maturity", 50.0, 65.0, 58.0, "day"),
            nf("plant_butternut", "preferred_ph", 6.0, 6.8, 6.4, "ph"),
            nf("plant_butternut", "spacing", 90.0, 120.0, 100.0, "centimetre"),
            nf("plant_butternut", "days_to_maturity", 95.0, 120.0, 110.0, "day"),
            nf("plant_sweet_potato", "preferred_ph", 5.5, 6.5, 6.0, "ph"),
            nf("plant_sweet_potato", "spacing", 30.0, 45.0, 35.0, "centimetre"),
            nf("plant_sweet_potato", "days_to_maturity", 90.0, 150.0, 120.0, "day"),
            nf("plant_thyme", "preferred_ph", 6.0, 8.0, 7.0, "ph"),
            nf("plant_thyme", "spacing", 25.0, 35.0, 30.0, "centimetre"),
            nf("plant_lemon", "preferred_ph", 5.5, 6.5, 6.0, "ph"),
            nf("plant_lemon", "spacing", 300.0, 450.0, null, "centimetre"),
            nf("plant_fig", "preferred_ph", 6.0, 7.0, 6.5, "ph"),
            nf("plant_fig", "spacing", 300.0, 500.0, null, "centimetre"),
            nf("plant_spekboom", "spacing", 60.0, 120.0, null, "centimetre"),
            nf("plant_kei_apple", "spacing", 150.0, 250.0, null, "centimetre"),
        )

    val temporalFactInserts: List<String> =
        listOf(
            tf("plant_swiss_chard", "sowing_period", 3, 9, "spring", "northern"),
            tf("plant_butternut", "sowing_period", 5, 6, "spring", "northern"),
            tf("plant_butternut", "harvest_period", 9, 10, "autumn", "northern"),
            tf("plant_sweet_potato", "planting_period", 5, 6, "spring", "northern"),
            tf("plant_sweet_potato", "harvest_period", 9, 10, "autumn", "northern"),
            tf("plant_thyme", "planting_period", 4, 6, "spring", "northern"),
            tf("plant_spekboom", "planting_period", 9, 11, "spring", "southern"),
            tf("plant_kei_apple", "planting_period", 9, 11, "spring", "southern"),
        )

    val noteInserts: List<String> =
        listOf(
            noteSql(
                "plant_lemon",
                "safety_notes",
                "Citrus peel and leaves contain essential oils and psoralens that may cause mild stomach upset in pets if chewed.",
            ),
            noteSql(
                "plant_fig",
                "safety_notes",
                "Fresh fig sap can irritate skin and cause photosensitivity; wear gloves when pruning or picking unripe fruit.",
            ),
            noteSql(
                "plant_kei_apple",
                "other_maintenance",
                "Plants are dioecious: include at least one male plant near female plants for reliable fruit set. " +
                    "Sharp thorns suit boundary hedges.",
            ),
            noteSql(
                "plant_spekboom",
                "other_maintenance",
                "Allow stem cuttings to callus for 2-3 days before inserting into gritty, free-draining soil; " +
                    "avoid overwatering in winter.",
            ),
        )

    val relationshipInserts: List<String> =
        listOf(
            rel(
                "plant_swiss_chard",
                "plant_bush_bean",
                "companion",
                "Beans and chard share moderate fertility without crowding root zones.",
            ),
            rel("plant_butternut", "plant_marigold", "companion", "Edge marigolds draw pollinators to squash blossoms."),
            rel(
                "plant_thyme",
                "plant_broccoli",
                "companion",
                "Aromatic groundcover thyme helps deter brassica pests and conserves soil moisture.",
            ),
            rel("plant_thyme", "plant_strawberry", "companion", "Low sunny border herb attracting bees during strawberry flowering."),
        )
}
