package com.mytuin.gardenplanner.ui.components

/**
 * Distinct botanical visual categories for plants on the map and in lists.
 */
enum class PlantIconKind {
    TOMATO,
    CARROT,
    LETTUCE,
    BELL_PEPPER,
    BASIL,
    STRAWBERRY,
    SPINACH,
    CUCUMBER,
    PEA,
    ZUCCHINI,
    ONION_GARLIC,
    BRASSICA,
    FLOWER,
    GENERIC,
}

object PlantIconResolver {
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
            listOf("carrot", "parsnip", "radish", "beet") to PlantIconKind.CARROT,
            listOf("lettuce", "butterhead", "romaine", "endive") to PlantIconKind.LETTUCE,
            listOf("pepper", "capsicum", "chili", "chilli", "paprika") to PlantIconKind.BELL_PEPPER,
            listOf("basil", "mint", "rosemary", "thyme", "oregano", "parsley", "cilantro", "coriander", "sage") to
                PlantIconKind.BASIL,
            listOf("strawberry", "berry", "raspberry", "blueberry", "blackberry") to PlantIconKind.STRAWBERRY,
            listOf("spinach", "chard", "silverbeet", "rocket", "arugula", "greens") to PlantIconKind.SPINACH,
            listOf("cucumber", "gherkin") to PlantIconKind.CUCUMBER,
            listOf("pea", "bean", "legume", "snowpea", "snap") to PlantIconKind.PEA,
            listOf("zucchini", "courgette", "squash", "pumpkin", "marrow", "melon") to PlantIconKind.ZUCCHINI,
            listOf("onion", "garlic", "leek", "shallot", "chive", "scallion") to PlantIconKind.ONION_GARLIC,
            listOf("broccoli", "cabbage", "kale", "cauliflower", "brussels") to PlantIconKind.BRASSICA,
            listOf("sunflower", "flower", "marigold", "lavender", "cosmos", "daisy") to PlantIconKind.FLOWER,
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
        )

    fun resolve(
        plantId: String? = null,
        plantName: String? = null,
        canonicalName: String? = null,
        family: String? = null,
    ): PlantIconKind =
        plantId?.let { idLookup[it.lowercase()] }
            ?: matchKeywords(canonicalName)
            ?: matchKeywords(plantName)
            ?: family?.lowercase()?.let { familyRules[it] }
            ?: PlantIconKind.GENERIC

    private fun matchKeywords(text: String?): PlantIconKind? {
        val lower = text?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return keywordRules.firstOrNull { (terms, _) -> terms.any { term -> lower.contains(term) } }?.second
    }

    fun mapLibreImageId(
        kind: PlantIconKind,
        isPlanned: Boolean,
    ): String = "plant_marker_${kind.name.lowercase()}_${if (isPlanned) "planned" else "active"}"
}
