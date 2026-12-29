package com.mytuin.gardenplanner.data.database.seed

/**
 * Built-in botanical reference sources, per-plant citations, and bilingual
 * English/Afrikaans aliases for all seeded plants.
 *
 * Only real public institutions and reference portals are cited. Fields that
 * are not verified from a single publication edition (such as publication_date)
 * remain NULL.
 */
@Suppress("LongMethod", "LargeClass")
internal object ProvenanceAndAliasSeedData {
    private val SLUG_SEPARATOR_REGEX = Regex("[^a-z0-9]+")

    @Suppress("LongParameterList")
    private fun sourceSql(
        id: String,
        type: String,
        status: String,
        title: String,
        org: String,
        url: String,
        scope: String,
        hemisphere: String?,
        notes: String,
    ): String =
        "INSERT OR IGNORE INTO source (" +
            "id, source_type, status, created_at, title, author_or_organisation, " +
            "publication_date_epoch_day, publication_date_time_of_day_millis, " +
            "access_date_epoch_day, access_date_time_of_day_millis, url, " +
            "geographic_scope, hemisphere, context, notes" +
            ") VALUES (" +
            "'$id', '$type', '$status', 0, '$title', '$org', " +
            "NULL, NULL, NULL, NULL, '$url', " +
            "'$scope', ${hemisphere?.let { "'$it'" } ?: "NULL"}, 'built_in_catalog', '$notes'" +
            ")"

    private fun linkSql(
        plantId: String,
        sourceId: String,
        relationship: String,
        notes: String,
    ): String =
        "INSERT OR IGNORE INTO plant_source (plant_id, source_id, source_relationship, notes) " +
            "VALUES ('$plantId', '$sourceId', '$relationship', '$notes')"

    private fun aliasSql(
        plantId: String,
        alias: String,
        type: String,
        language: String,
    ): String {
        val slug =
            alias
                .lowercase()
                .replace(SLUG_SEPARATOR_REGEX, "_")
                .trim('_')
        return "INSERT OR IGNORE INTO plant_alias (id, plant_id, alias, alias_type, language) " +
            "VALUES ('plantalias_${plantId}_$slug', '$plantId', '$alias', '$type', '$language')"
    }

    val sourceIds: List<String> =
        listOf(
            "source_builtin_fao_crops",
            "source_builtin_rhs_veg",
            "source_builtin_clemson_hgic",
            "source_builtin_arc_sa",
            "source_builtin_sanbi_plantzafrica",
            "source_builtin_usda_plants",
        )

    val sourceInserts: List<String> =
        listOf(
            sourceSql(
                id = "source_builtin_fao_crops",
                type = "institution",
                status = "partially_verified",
                title = "FAO Crop Information & Soil Suitability Guides",
                org = "Food and Agriculture Organization of the United Nations",
                url = "https://www.fao.org/land-water/databases-and-software/crop-information/en/",
                scope = "global",
                hemisphere = null,
                notes = "General reference for crop temperature classes, water demand, and broad pH ranges.",
            ),
            sourceSql(
                id = "source_builtin_rhs_veg",
                type = "institution",
                status = "partially_verified",
                title = "RHS Grow Your Own Guides",
                org = "Royal Horticultural Society",
                url = "https://www.rhs.org.uk/advice/grow-your-own",
                scope = "hemisphere",
                hemisphere = "northern",
                notes = "Northern-hemisphere sowing, planting, spacing, support, and harvest guidance adapted for seasonal display.",
            ),
            sourceSql(
                id = "source_builtin_clemson_hgic",
                type = "extension_service",
                status = "partially_verified",
                title = "Home & Garden Information Center Fact Sheets",
                org = "Clemson Cooperative Extension",
                url = "https://hgic.clemson.edu/category/gardening/",
                scope = "hemisphere",
                hemisphere = "northern",
                notes = "Extension factsheets covering vegetable/fruit spacing, soil pH, propagation, and pest/safety notes.",
            ),
            sourceSql(
                id = "source_builtin_arc_sa",
                type = "research",
                status = "partially_verified",
                title = "ARC Vegetable & Ornamental Plant Crop Guides",
                org = "Agricultural Research Council (South Africa)",
                url = "https://www.arc.agric.za/",
                scope = "country",
                hemisphere = "southern",
                notes = "South African reference for vegetable, sweet potato, and warm-season crop production.",
            ),
            sourceSql(
                id = "source_builtin_sanbi_plantzafrica",
                type = "institution",
                status = "partially_verified",
                title = "PlantZAfrica Indigenous Flora Profiles",
                org = "South African National Biodiversity Institute (SANBI)",
                url = "https://pza.sanbi.org/",
                scope = "region",
                hemisphere = "southern",
                notes = "Authoritative southern African indigenous species profiles for Spekboom and Kei Apple.",
            ),
            sourceSql(
                id = "source_builtin_usda_plants",
                type = "government",
                status = "partially_verified",
                title = "USDA PLANTS Database",
                org = "USDA Natural Resources Conservation Service",
                url = "https://plants.usda.gov/",
                scope = "global",
                hemisphere = null,
                notes = "Taxonomy, scientific names, families, and general plant growth-habit classifications.",
            ),
        )

    private const val VEG_NOTES =
        "Summarised baseline traits (spacing, pH, light, lifecycle, maturity, and northern-hemisphere windows). " +
            "Cultivar-specific values and unrecorded facts remain blank."
    private const val PERENNIAL_NOTES =
        "Summarised baseline traits (taxonomy, light, drainage, pH, and spacing). " +
            "Exact days-to-maturity and unverified thresholds remain blank."

    val plantSourceInserts: List<String> =
        listOf(
            linkSql("plant_tomato", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_tomato", "source_builtin_clemson_hgic", "summarised", "Solanine safety notes, support, and spacing ranges."),
            linkSql("plant_carrot", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_carrot", "source_builtin_fao_crops", "adapted", "Root crop drainage and temperature-class guidance."),
            linkSql("plant_lettuce", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_bell_pepper", "source_builtin_clemson_hgic", "summarised", VEG_NOTES),
            linkSql("plant_bell_pepper", "source_builtin_fao_crops", "adapted", "Warm-season soil pH and water demand."),
            linkSql("plant_basil", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_strawberry", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_strawberry", "source_builtin_clemson_hgic", "summarised", "Soil pH (5.5-6.5), runners, and spacing."),
            linkSql("plant_spinach", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_cucumber", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_pea", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_pea", "source_builtin_fao_crops", "adapted", "Nitrogen fixation and cool-season legume profile."),
            linkSql("plant_zucchini", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_rosemary", "source_builtin_rhs_veg", "summarised", PERENNIAL_NOTES),
            linkSql("plant_chives", "source_builtin_rhs_veg", "summarised", PERENNIAL_NOTES),
            linkSql("plant_mint", "source_builtin_rhs_veg", "summarised", PERENNIAL_NOTES),
            linkSql("plant_parsley", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_coriander", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_kale", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_broccoli", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_radish", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_garlic", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_beetroot", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_onion", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_bush_bean", "source_builtin_clemson_hgic", "summarised", VEG_NOTES),
            linkSql(
                "plant_crimson_clover",
                "source_builtin_usda_plants",
                "summarised",
                "Cover-crop habit, taxonomy, and nitrogen fixation.",
            ),
            linkSql("plant_blueberry", "source_builtin_clemson_hgic", "summarised", "Acidic soil pH (4.5-5.5), mulching, and spacing."),
            linkSql("plant_marigold", "source_builtin_clemson_hgic", "summarised", "Companion planting notes, sun, and spacing."),
            linkSql("plant_swiss_chard", "source_builtin_rhs_veg", "summarised", VEG_NOTES),
            linkSql("plant_butternut", "source_builtin_arc_sa", "adapted", "Warm-season squash cultivation, storage, and spacing."),
            linkSql("plant_butternut", "source_builtin_clemson_hgic", "summarised", VEG_NOTES),
            linkSql(
                "plant_sweet_potato",
                "source_builtin_arc_sa",
                "adapted",
                "Tuber crop spacing, drought tolerance, and slip propagation.",
            ),
            linkSql("plant_sweet_potato", "source_builtin_fao_crops", "summarised", "Warm-season pH and maturity range."),
            linkSql("plant_thyme", "source_builtin_rhs_veg", "summarised", PERENNIAL_NOTES),
            linkSql("plant_lemon", "source_builtin_clemson_hgic", "summarised", PERENNIAL_NOTES),
            linkSql("plant_fig", "source_builtin_clemson_hgic", "summarised", PERENNIAL_NOTES),
            linkSql("plant_spekboom", "source_builtin_sanbi_plantzafrica", "summarised", PERENNIAL_NOTES),
            linkSql("plant_kei_apple", "source_builtin_sanbi_plantzafrica", "summarised", PERENNIAL_NOTES),
        )

    val plantAliasInserts: List<String> =
        listOf(
            // Afrikaans common names
            aliasSql("plant_tomato", "Tamatie", "common_name", "af"),
            aliasSql("plant_carrot", "Wortel", "common_name", "af"),
            aliasSql("plant_lettuce", "Slaai", "common_name", "af"),
            aliasSql("plant_bell_pepper", "Soetrissie", "common_name", "af"),
            aliasSql("plant_basil", "Basiliekruid", "common_name", "af"),
            aliasSql("plant_strawberry", "Aarbei", "common_name", "af"),
            aliasSql("plant_spinach", "Spinasie", "common_name", "af"),
            aliasSql("plant_cucumber", "Komkommer", "common_name", "af"),
            aliasSql("plant_pea", "Ertjie", "common_name", "af"),
            aliasSql("plant_zucchini", "Murgpampoen", "common_name", "af"),
            aliasSql("plant_rosemary", "Roosmaryn", "common_name", "af"),
            aliasSql("plant_chives", "Grasui", "common_name", "af"),
            aliasSql("plant_mint", "Kruisement", "common_name", "af"),
            aliasSql("plant_parsley", "Pietersielie", "common_name", "af"),
            aliasSql("plant_coriander", "Koriander", "common_name", "af"),
            aliasSql("plant_kale", "Boerkool", "common_name", "af"),
            aliasSql("plant_broccoli", "Brokkoli", "common_name", "af"),
            aliasSql("plant_radish", "Radys", "common_name", "af"),
            aliasSql("plant_garlic", "Knoffel", "common_name", "af"),
            aliasSql("plant_beetroot", "Beet", "common_name", "af"),
            aliasSql("plant_onion", "Ui", "common_name", "af"),
            aliasSql("plant_bush_bean", "Bosboontjie", "common_name", "af"),
            aliasSql("plant_crimson_clover", "Bloedklawer", "common_name", "af"),
            aliasSql("plant_blueberry", "Bloubessie", "common_name", "af"),
            aliasSql("plant_marigold", "Afrikaner", "common_name", "af"),
            aliasSql("plant_swiss_chard", "Snybeet", "common_name", "af"),
            aliasSql("plant_butternut", "Botterskorsie", "common_name", "af"),
            aliasSql("plant_sweet_potato", "Patat", "common_name", "af"),
            aliasSql("plant_thyme", "Tiemie", "common_name", "af"),
            aliasSql("plant_lemon", "Suurlemoen", "common_name", "af"),
            aliasSql("plant_fig", "Vyeboom", "common_name", "af"),
            aliasSql("plant_fig", "Vy", "common_name", "af"),
            aliasSql("plant_spekboom", "Spekboom", "regional_name", "af"),
            aliasSql("plant_kei_apple", "Kei-appel", "common_name", "af"),
            // Widely used English / regional synonyms
            aliasSql("plant_bell_pepper", "Sweet Pepper", "synonym", "en"),
            aliasSql("plant_zucchini", "Courgette", "regional_name", "en"),
            aliasSql("plant_coriander", "Cilantro", "regional_name", "en"),
            aliasSql("plant_bush_bean", "Green Bean", "common_name", "en"),
            aliasSql("plant_bush_bean", "Snap Bean", "synonym", "en"),
            aliasSql("plant_beetroot", "Garden Beet", "regional_name", "en"),
            aliasSql("plant_swiss_chard", "Silverbeet", "regional_name", "en"),
            aliasSql("plant_swiss_chard", "Spinach Beet", "synonym", "en"),
            aliasSql("plant_spekboom", "Elephant Bush", "common_name", "en"),
            aliasSql("plant_spekboom", "Dwarf Jade", "regional_name", "en"),
            aliasSql("plant_kei_apple", "Umqokolo", "regional_name", "en"),
        )
}
