package com.mytuin.gardenplanner.ui.components

/**
 * Botanical categories used to organize the plant icon picker.
 */
enum class PlantIconCategory {
    ALL,
    FRUITING_VEGGIE,
    ROOT_TUBER,
    LEAFY_BRASSICA,
    ALLIUM_LEGUME,
    HERB,
    FRUIT_FLOWER_OTHER,
}

/**
 * Distinct botanical visual categories for plants on the map and in lists.
 *
 * All enum names are persisted verbatim as optional `icon_key` values in Room,
 * so existing entries must never be renamed.
 */
enum class PlantIconKind(
    val category: PlantIconCategory,
) {
    // Fruiting veggies (8)
    TOMATO(PlantIconCategory.FRUITING_VEGGIE),
    BELL_PEPPER(PlantIconCategory.FRUITING_VEGGIE),
    CHILI_PEPPER(PlantIconCategory.FRUITING_VEGGIE),
    EGGPLANT(PlantIconCategory.FRUITING_VEGGIE),
    CUCUMBER(PlantIconCategory.FRUITING_VEGGIE),
    ZUCCHINI(PlantIconCategory.FRUITING_VEGGIE),
    PUMPKIN(PlantIconCategory.FRUITING_VEGGIE),
    CORN(PlantIconCategory.FRUITING_VEGGIE),

    // Roots & tubers (6)
    CARROT(PlantIconCategory.ROOT_TUBER),
    POTATO(PlantIconCategory.ROOT_TUBER),
    BEETROOT(PlantIconCategory.ROOT_TUBER),
    RADISH(PlantIconCategory.ROOT_TUBER),
    TURNIP(PlantIconCategory.ROOT_TUBER),
    GINGER(PlantIconCategory.ROOT_TUBER),

    // Leafy & brassicas (6)
    LETTUCE(PlantIconCategory.LEAFY_BRASSICA),
    SPINACH(PlantIconCategory.LEAFY_BRASSICA),
    CABBAGE(PlantIconCategory.LEAFY_BRASSICA),
    BRASSICA(PlantIconCategory.LEAFY_BRASSICA),
    KALE(PlantIconCategory.LEAFY_BRASSICA),
    CELERY(PlantIconCategory.LEAFY_BRASSICA),

    // Alliums & legumes (4)
    ONION_GARLIC(PlantIconCategory.ALLIUM_LEGUME),
    LEEK(PlantIconCategory.ALLIUM_LEGUME),
    PEA(PlantIconCategory.ALLIUM_LEGUME),
    BEAN(PlantIconCategory.ALLIUM_LEGUME),

    // Herbs (5)
    BASIL(PlantIconCategory.HERB),
    MINT(PlantIconCategory.HERB),
    ROSEMARY(PlantIconCategory.HERB),
    PARSLEY(PlantIconCategory.HERB),
    LAVENDER(PlantIconCategory.HERB),

    // Fruits, flowers & other (5)
    STRAWBERRY(PlantIconCategory.FRUIT_FLOWER_OTHER),
    CITRUS(PlantIconCategory.FRUIT_FLOWER_OTHER),
    GRAPE(PlantIconCategory.FRUIT_FLOWER_OTHER),
    FLOWER(PlantIconCategory.FRUIT_FLOWER_OTHER),
    GENERIC(PlantIconCategory.FRUIT_FLOWER_OTHER),
}

object PlantIconResolver {
    private const val MAX_BADGE_DISPLAY = 99
    private const val SCALE_SINGLE = 1.0f
    private const val SCALE_SMALL = 1.08f
    private const val SCALE_MEDIUM = 1.16f
    private const val SCALE_LARGE = 1.24f
    private const val TIER_SMALL_MIN = 2
    private const val TIER_MEDIUM_MIN = 5
    private const val TIER_LARGE_MIN = 10

    private val idLookup: Map<String, PlantIconKind> =
        mapOf(
            "plant_tomato" to PlantIconKind.TOMATO,
            "plant_carrot" to PlantIconKind.CARROT,
            "plant_lettuce" to PlantIconKind.LETTUCE,
            "plant_bell_pepper" to PlantIconKind.BELL_PEPPER,
            "plant_basil" to PlantIconKind.BASIL,
            "plant_strawberry" to PlantIconKind.STRAWBERRY,
            "plant_spinach" to PlantIconKind.SPINACH,
            "plant_cucumber" to PlantIconKind.CUCUMBER,
            "plant_pea" to PlantIconKind.PEA,
            "plant_zucchini" to PlantIconKind.ZUCCHINI,
        )

    private val keywordRules: List<Pair<List<String>, PlantIconKind>> =
        listOf(
            listOf("tomato") to PlantIconKind.TOMATO,
            listOf("chili", "chilli", "jalapeno", "habanero", "cayenne", "serrano") to PlantIconKind.CHILI_PEPPER,
            listOf("pepper", "capsicum", "paprika") to PlantIconKind.BELL_PEPPER,
            listOf("eggplant", "aubergine", "brinjal") to PlantIconKind.EGGPLANT,
            listOf("cucumber", "gherkin") to PlantIconKind.CUCUMBER,
            listOf("pumpkin", "butternut", "winter squash", "hubbard") to PlantIconKind.PUMPKIN,
            listOf("zucchini", "courgette", "squash", "marrow", "melon") to PlantIconKind.ZUCCHINI,
            listOf("corn", "maize", "sweetcorn", "mealie", "mielie") to PlantIconKind.CORN,
            listOf("potato", "kumara", "yam", "sweet potato") to PlantIconKind.POTATO,
            listOf("beet", "beetroot") to PlantIconKind.BEETROOT,
            listOf("radish", "daikon") to PlantIconKind.RADISH,
            listOf("turnip", "parsnip", "swede", "rutabaga", "celeriac") to PlantIconKind.TURNIP,
            listOf("ginger", "turmeric", "galangal") to PlantIconKind.GINGER,
            listOf("carrot") to PlantIconKind.CARROT,
            listOf("cabbage", "savoy", "bok choy", "pak choi") to PlantIconKind.CABBAGE,
            listOf("kale", "collard") to PlantIconKind.KALE,
            listOf("celery", "fennel") to PlantIconKind.CELERY,
            listOf("broccoli", "cauliflower", "brussels", "romanesco") to PlantIconKind.BRASSICA,
            listOf("lettuce", "butterhead", "romaine", "endive", "radicchio") to PlantIconKind.LETTUCE,
            listOf("spinach", "chard", "silverbeet", "rocket", "arugula", "greens") to PlantIconKind.SPINACH,
            listOf("leek", "scallion", "spring onion", "chive") to PlantIconKind.LEEK,
            listOf("onion", "garlic", "shallot") to PlantIconKind.ONION_GARLIC,
            listOf("bean", "edamame", "soybean", "lentil", "chickpea") to PlantIconKind.BEAN,
            listOf("pea", "legume", "snowpea", "snap") to PlantIconKind.PEA,
            listOf("mint", "peppermint", "spearmint", "lemon balm") to PlantIconKind.MINT,
            listOf("rosemary", "thyme", "sage", "oregano", "marjoram") to PlantIconKind.ROSEMARY,
            listOf("parsley", "cilantro", "coriander", "dill", "chervil") to PlantIconKind.PARSLEY,
            listOf("lavender") to PlantIconKind.LAVENDER,
            listOf("basil") to PlantIconKind.BASIL,
            listOf("strawberry", "berry", "raspberry", "blueberry", "blackberry") to PlantIconKind.STRAWBERRY,
            listOf("lemon", "lime", "orange", "citrus", "mandarin", "grapefruit", "kumquat") to PlantIconKind.CITRUS,
            listOf("grape", "vine") to PlantIconKind.GRAPE,
            listOf("sunflower", "flower", "marigold", "cosmos", "daisy", "zinnia", "nasturtium") to PlantIconKind.FLOWER,
        )

    private val familyRules: Map<String, PlantIconKind> =
        mapOf(
            "lamiaceae" to PlantIconKind.BASIL,
            "rosaceae" to PlantIconKind.STRAWBERRY,
            "fabaceae" to PlantIconKind.PEA,
            "cucurbitaceae" to PlantIconKind.CUCUMBER,
            "asteraceae" to PlantIconKind.LETTUCE,
            "apiaceae" to PlantIconKind.CARROT,
            "amaryllidaceae" to PlantIconKind.ONION_GARLIC,
            "brassicaceae" to PlantIconKind.BRASSICA,
            "amaranthaceae" to PlantIconKind.SPINACH,
            "rutaceae" to PlantIconKind.CITRUS,
            "vitaceae" to PlantIconKind.GRAPE,
            "poaceae" to PlantIconKind.CORN,
            "zingiberaceae" to PlantIconKind.GINGER,
        )

    fun fromKey(key: String?): PlantIconKind? {
        val normalized = key?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
        return PlantIconKind.entries.firstOrNull { it.name == normalized }
    }

    /**
     * Resolves a botanical icon using precedence:
     * 1. Explicit per-planting [instanceIconKey]
     * 2. Explicit cultivar override [cultivarIconKey]
     * 3. Explicit species default [plantIconKey]
     * 4. Known built-in plant ID lookup
     * 5. Keyword match on canonical name, then display name
     * 6. Botanical family fallback
     * 7. [PlantIconKind.GENERIC]
     */
    fun resolve(
        plantId: String? = null,
        plantName: String? = null,
        canonicalName: String? = null,
        family: String? = null,
        plantIconKey: String? = null,
        cultivarIconKey: String? = null,
        instanceIconKey: String? = null,
    ): PlantIconKind =
        fromKey(instanceIconKey)
            ?: fromKey(cultivarIconKey)
            ?: fromKey(plantIconKey)
            ?: plantId?.let { idLookup[it.lowercase()] }
            ?: matchKeywords(canonicalName)
            ?: matchKeywords(plantName)
            ?: family?.lowercase()?.let { familyRules[it] }
            ?: PlantIconKind.GENERIC

    /**
     * Resolves the automatic icon (ignoring explicit overrides) so the picker can preview
     * what "Reset to auto" will show.
     */
    fun resolveAutomatic(
        plantId: String? = null,
        plantName: String? = null,
        canonicalName: String? = null,
        family: String? = null,
    ): PlantIconKind =
        resolve(
            plantId = plantId,
            plantName = plantName,
            canonicalName = canonicalName,
            family = family,
            plantIconKey = null,
            cultivarIconKey = null,
            instanceIconKey = null,
        )

    private fun matchKeywords(text: String?): PlantIconKind? {
        val lower = text?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return keywordRules.firstOrNull { (terms, _) -> terms.any { term -> lower.contains(term) } }?.second
    }

    fun quantityScaleFor(quantity: Int?): Float {
        val q = quantity ?: 1
        return when {
            q >= TIER_LARGE_MIN -> SCALE_LARGE
            q >= TIER_MEDIUM_MIN -> SCALE_MEDIUM
            q >= TIER_SMALL_MIN -> SCALE_SMALL
            else -> SCALE_SINGLE
        }
    }

    fun badgeLabelFor(quantity: Int?): String? {
        val q = quantity ?: return null
        if (q <= 1) return null
        return if (q > MAX_BADGE_DISPLAY) "$MAX_BADGE_DISPLAY+" else "×$q"
    }

    fun badgeKeyFor(quantity: Int?): Int {
        val q = quantity ?: return 1
        return when {
            q <= 1 -> 1
            q > MAX_BADGE_DISPLAY -> MAX_BADGE_DISPLAY + 1
            else -> q
        }
    }

    fun mapLibreImageId(
        kind: PlantIconKind,
        isPlanned: Boolean,
        isHistorical: Boolean = false,
        quantity: Int? = null,
    ): String {
        val state =
            when {
                isHistorical -> "historical"
                isPlanned -> "planned"
                else -> "active"
            }
        val badge = badgeKeyFor(quantity)
        val suffix = if (badge > 1) "_q$badge" else ""
        return "plant_marker_${kind.name.lowercase()}_$state$suffix"
    }
}
