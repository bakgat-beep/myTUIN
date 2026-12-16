package com.mytuin.gardenplanner.domain.catalog

import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity

data class CatalogPlantProblemGuide(
    val problemName: String,
    val category: ProblemCategory,
    val relationshipType: PlantProblemRelationshipType,
    val severity: ProblemSeverity,
    val symptoms: String,
    val prevention: String,
)

/**
 * Horticultural reference guide of common pest, disease, and physiological issues
 * keyed by catalog plant ID. Supplements live garden Problem & PlantProblemRelationship records.
 */
object CatalogPlantProblems {
    private val entries: Map<String, List<CatalogPlantProblemGuide>> =
        mapOf(
            "plant_tomato" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Late Blight",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Dark water-soaked lesions on leaves and stems with white fungal edge in damp weather.",
                        prevention = "Water at soil level in the morning, space for airflow, and rotate Solanaceae yearly.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Blossom End Rot",
                        category = ProblemCategory.NUTRIENT_ISSUE,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Leathery sunken dark patch on the blossom end of developing fruit.",
                        prevention =
                            "Maintain steady even moisture, mulch deeply, and keep soil pH " +
                                "between 6.2 and 6.8 for calcium uptake.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Aphids & Whitefly",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Sticky honeydew, curled new shoots, and undersides stippled with small sap-feeders.",
                        prevention = "Interplant aromatic basil or marigolds nearby and spray water jets beneath leaves.",
                    ),
                ),
            "plant_carrot" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Carrot Rust Fly",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Rust-coloured tunnels in root tips accompanied by purplish-red stunted foliage.",
                        prevention = "Use fine insect mesh at sowing, thin in calm evening air, or companion-plant onions/chives.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Root Forking",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Split or twisted taproots formed around stones or fresh rich manure.",
                        prevention = "Loosen soil deeply before direct sowing and avoid fresh manure; use well-rotted compost instead.",
                    ),
                ),
            "plant_lettuce" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Downy Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Pale yellow angular leaf blotches with whitish fuzz underneath in cool wet periods.",
                        prevention = "Avoid evening overhead watering, harvest outer leaves promptly, and give generous spacing.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Bolting / Heat Bitterness",
                        category = ProblemCategory.ENVIRONMENTAL_STRESS,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Sudden tall flower stalk elongation and milky bitter sap during warm spells.",
                        prevention = "Site in partial afternoon shade during summer and sow succession batches regularly.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Slugs & Snails",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Ragged holes chewed overnight in tender outer leaves with silvery slime trails.",
                        prevention = "Water early morning so soil surface dries by dusk and clear damp hiding debris around beds.",
                    ),
                ),
            "plant_bell_pepper" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Blossom End Rot",
                        category = ProblemCategory.NUTRIENT_ISSUE,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Soft papery brown-black patches near the base of fruit.",
                        prevention = "Keep pot and bed moisture consistent during fruit set and avoid excess high-nitrogen feed.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Aphids",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Distorted young pepper shoots coated in honeydew or cast skins.",
                        prevention = "Encourage hoverflies and ladybirds with flowering herbs and inspect greenhouse foliage weekly.",
                    ),
                ),
            "plant_basil" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Basil Downy Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Yellowing between leaf veins and dark grey-purple spores beneath leaves.",
                        prevention = "Provide full morning sun to dry dew quickly and water at root level rather than foliage.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Cold Chilling Injury",
                        category = ProblemCategory.ENVIRONMENTAL_STRESS,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Blackened limp leaves after nights below 10 C even without frost.",
                        prevention = "Wait for settled warm nights before planting outdoors or shelter pots indoors.",
                    ),
                ),
            "plant_strawberry" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Grey Mould (Botrytis)",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Soft brownish rot on ripening berries covered in velvety grey spores.",
                        prevention = "Tuck clean straw under fruiting trusses so berries stay off damp soil.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Slugs & Bird Damage",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Scooped cavities in reddening fruit close to soil level.",
                        prevention = "Elevate clusters on straw or grow trailing runners in hanging planters with light netting.",
                    ),
                ),
            "plant_spinach" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Rapid Bolting",
                        category = ProblemCategory.ENVIRONMENTAL_STRESS,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Early central flower stem shoot-up as days lengthen past 14 hours or heat rises.",
                        prevention = "Focus sowings in cool spring and autumn windows and keep soil moisture steady.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Leaf Miner",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Translucent blotches or winding tunnels inside broad leaves.",
                        prevention = "Pinch affected leaves promptly before larvae drop to pupate and cover beds with fleece.",
                    ),
                ),
            "plant_cucumber" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Powdery Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Chalky white circular patches dusting upper leaves in mid-to-late summer.",
                        prevention = "Train vines vertically on a trellis for airflow and keep roots evenly watered.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Spider Mites",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Fine bronze stippling on upper leaves and delicate webbing under hot dry glass.",
                        prevention = "Avoid drought stress, vent greenhouses daily, and mist under-leaves during heatwaves.",
                    ),
                ),
            "plant_pea" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Powdery Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "White dusty coating appearing on late-season leaves and pods.",
                        prevention = "Sow early in cool spring soil in sunny open beds with good air movement.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Pre-Emergence Rot",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Sown seeds fail to sprout in cold, waterlogged spring beds.",
                        prevention = "Drain soggy beds before sowing or start peas in shallow gutters indoors to transplant.",
                    ),
                ),
            "plant_zucchini" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Powdery Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Powdery white spots spreading across older lower leaves later in summer.",
                        prevention = "Remove heavily dusted older leaves, mulch well, and water only at the base.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Incomplete Pollination",
                        category = ProblemCategory.GROWTH_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Young fruits yellow and shrivel at the tip after flowering.",
                        prevention = "Plant pollinator herbs nearby (borage/basil) or hand-pollinate female blooms in the morning.",
                    ),
                ),
            "plant_rosemary" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Root Rot from Overwatering",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Brown woody tips and musty roots when planted in heavy poorly drained soil.",
                        prevention = "Amend beds with coarse grit, plant in raised terracotta pots, and let soil dry between waterings.",
                    ),
                ),
            "plant_kale" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Cabbage White Caterpillars",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Ragged holes chewed rapidly across brassica leaves with green droppings in leaf axils.",
                        prevention =
                            "Cover beds with fine insect mesh immediately after transplanting and check undersides for yellow eggs.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Clubroot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Swollen distorted roots and midday wilting despite damp soil.",
                        prevention = "Maintain soil pH near 6.8-7.2 and follow a strict 4-year Brassicaceae crop rotation.",
                    ),
                ),
            "plant_broccoli" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Cabbage White Caterpillars",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Skeletonized leaves and caterpillars camouflaged inside developing flower heads.",
                        prevention = "Use breathable insect netting from planting day and interplant aromatic rosemary.",
                    ),
                ),
            "plant_blueberry" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Iron Chlorosis (High pH)",
                        category = ProblemCategory.NUTRIENT_ISSUE,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Pale yellow young leaves with dark green veins when soil pH rises above 5.8.",
                        prevention = "Grow in ericaceous peat-free mix at pH 4.5-5.5 and irrigate with stored rainwater.",
                    ),
                ),
            "plant_onion" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Onion Downy Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Pale oval patches turning violet-grey on tubular leaves during humid spells.",
                        prevention = "Space bulbs cleanly for wind movement, avoid overhead evening watering, and rotate Alliums.",
                    ),
                ),
            "plant_bush_bean" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Bean Rust & Halo Blight",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Rusty pustules or water-soaked spots with yellow haloes on leaves and pods.",
                        prevention = "Avoid brushing wet foliage during morning dew and rotate Fabaceae beds yearly.",
                    ),
                ),
        )

    fun forPlant(plantId: String): List<CatalogPlantProblemGuide> =
        entries[plantId] ?: CatalogExtendedPlantProblems.entries[plantId].orEmpty()

    fun allEntries(): Map<String, List<CatalogPlantProblemGuide>> = CatalogExtendedPlantProblems.entries + entries
}
