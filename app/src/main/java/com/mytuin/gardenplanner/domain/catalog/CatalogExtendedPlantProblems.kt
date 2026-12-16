package com.mytuin.gardenplanner.domain.catalog

import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity

/**
 * Additional pest, disease, and physiological reference entries for the remaining
 * built-in catalog plants, merged into [CatalogPlantProblems.forPlant].
 */
internal object CatalogExtendedPlantProblems {
    val entries: Map<String, List<CatalogPlantProblemGuide>> =
        mapOf(
            "plant_swiss_chard" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Leaf Miner",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Translucent blotches and winding pale tunnels inside broad leaves.",
                        prevention = "Remove affected leaves early and cover young beds with fine insect mesh.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Cercospora Leaf Spot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Circular tan spots with dark purple-red margins during humid periods.",
                        prevention = "Space plants for airflow, water at soil level, and rotate Amaranthaceae.",
                    ),
                ),
            "plant_butternut" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Powdery Mildew",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "White dusty coating across older leaves late in the warm season.",
                        prevention = "Give wide spacing for wind movement and avoid wetting foliage in the evening.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Squash Vine Borer / Fruit Rot",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Wilting runners with frass at stem bases or soft spots where fruit touches damp soil.",
                        prevention = "Rest ripening squash on boards or straw and inspect basal stems weekly.",
                    ),
                ),
            "plant_sweet_potato" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Sweet Potato Weevil",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Narrow dark tunnels and bitter odour inside swollen storage roots.",
                        prevention = "Keep soil cracked fissures hilled over tubers and rotate away from Convolvulaceae.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Storage Root Rot",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Soft water-soaked tubers in cold or waterlogged beds.",
                        prevention = "Plant on raised ridges in free-draining sandy loam and cure harvested roots warm.",
                    ),
                ),
            "plant_thyme" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Root Rot from Wet Soil",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Woody browning stems collapsing during damp winter spells.",
                        prevention = "Grow in gritty, sharp-draining soil or terracotta pots and water sparingly.",
                    ),
                ),
            "plant_lemon" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Citrus Leaf Miner",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Silvery winding trails and curled young flush leaves.",
                        prevention = "Encourage predatory wasps and avoid heavy late-summer nitrogen flushes.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Scale & Sooty Mould",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Bumpy brown or waxy scale shells on twigs with black mould on sticky honeydew.",
                        prevention = "Prune crowded inner branches for light and control ants tending sap-feeders.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Iron / Magnesium Chlorosis",
                        category = ProblemCategory.NUTRIENT_ISSUE,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Yellowing between green veins on young leaves or older foliage margins.",
                        prevention = "Feed with balanced citrus trace-element fertiliser and keep pH near 5.5-6.5.",
                    ),
                ),
            "plant_fig" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Fig Rust",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Small reddish-brown pustules on leaf undersides causing premature leaf drop.",
                        prevention = "Rake fallen infected leaves cleanly and maintain open canopy airflow.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Birds & Souring Fruit",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Pecked or fermented split figs during humid late-summer ripening.",
                        prevention = "Harvest ripe figs daily and use lightweight netting or organza bags.",
                    ),
                ),
            "plant_radish" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Flea Beetles",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Fine shot-hole pitting across cotyledons and young leaves.",
                        prevention = "Cover freshly sown rows with breathable insect mesh and keep beds moist.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Clubroot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MAJOR,
                        symptoms = "Misshapen swollen roots and stunted wilting tops in acidic damp soil.",
                        prevention = "Maintain pH near 6.5-7.0 and observe a 4-year Brassicaceae rotation.",
                    ),
                ),
            "plant_beetroot" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Cercospora Leaf Spot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Small pale spots ringed with reddish-brown margins on foliage.",
                        prevention = "Water soil level early and rotate away from spinach and Swiss chard.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Boron Deficiency (Heart Rot)",
                        category = ProblemCategory.NUTRIENT_ISSUE,
                        relationshipType = PlantProblemRelationshipType.ASSOCIATED_WITH,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Dark corky hollows inside roots and distorted growing tips in dry alkaline beds.",
                        prevention = "Keep moisture even and amend with mature compost rather than heavy lime.",
                    ),
                ),
            "plant_garlic" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "White Rot (Sclerotium)",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.CRITICAL,
                        symptoms = "Yellowing outer leaves, fluffy white mould, and tiny black sclerotia on basal plate.",
                        prevention = "Use certified disease-free seed cloves and keep a strict 4-5 year Allium rotation.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Allium Rust",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Bright orange dusty pustules streaking along leaves in cool humid weather.",
                        prevention = "Space cloves cleanly, avoid excess nitrogen, and remove infected foliage.",
                    ),
                ),
            "plant_mint" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Mint Rust",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Swollen distorted stems and orange-yellow powdery spots beneath leaves.",
                        prevention = "Thin crowded pots for airflow, water at soil level, and replace severely infected stock.",
                    ),
                ),
            "plant_parsley" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Septoria Leaf Spot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Tiny brown-grey leaf flecks speckled with dark fruiting bodies.",
                        prevention = "Harvest cleanly to thin crowns and avoid overhead watering late in the day.",
                    ),
                ),
            "plant_coriander" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Premature Bolting",
                        category = ProblemCategory.ENVIRONMENTAL_STRESS,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Rapid shift from broad leaves to feathery stem leaves and flower umbels.",
                        prevention = "Direct-sow cool-season batches in light shade and keep roots evenly moist.",
                    ),
                    CatalogPlantProblemGuide(
                        problemName = "Bacterial Leaf Spot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Angular dark water-soaked flecks spreading after wet splashy weather.",
                        prevention = "Water at soil level and give generous airflow between seedlings.",
                    ),
                ),
            "plant_chives" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Onion Thrips & Allium Rust",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Silvery stippling or small orange pustules along hollow tubular leaves.",
                        prevention = "Shear back tired clumps hard after flowering and water evenly during dry spells.",
                    ),
                ),
            "plant_marigold" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Spider Mites & Grey Mould",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MINOR,
                        symptoms = "Fine stippling in hot dry air or fuzzy grey rot on spent wet blooms.",
                        prevention = "Deadhead faded flowers promptly and avoid overhead watering in damp evenings.",
                    ),
                ),
            "plant_crimson_clover" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Crown & Root Rot",
                        category = ProblemCategory.DISEASE,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Patchy thinning and browned crowns in saturated winter beds.",
                        prevention = "Sow on well-drained beds and terminate before seed set if rotating to spring crops.",
                    ),
                ),
            "plant_spekboom" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Overwatering Root Rot & Mealybugs",
                        category = ProblemCategory.SOIL_PROBLEM,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Soft translucent dropping leaves in wet soil or fluffy white clusters in stem joints.",
                        prevention = "Plant strictly in sharp-draining soil, withhold winter irrigation, and inspect joints.",
                    ),
                ),
            "plant_kei_apple" to
                listOf(
                    CatalogPlantProblemGuide(
                        problemName = "Fruit Fly & Frost Tip Burn",
                        category = ProblemCategory.PEST,
                        relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                        severity = ProblemSeverity.MODERATE,
                        symptoms = "Soft dimpled ripening fruit or blackened young shoots after hard winter frost.",
                        prevention = "Pick ripe fruit promptly, clear dropped windfalls, and shelter young saplings from frost.",
                    ),
                ),
        )
}
