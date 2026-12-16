package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension

enum class RuleStatus {
    ACTIVE,
    DEPRECATED,
    EXPERIMENTAL,
    DISABLED,
}

data class RecommendationRuleSpec(
    val ruleId: String,
    val dimension: SuitabilityDimension,
    val status: RuleStatus,
    val version: String,
    val description: String,
)

object RecommendationRuleRegistry {
    const val RULE_LIGHT_MATCH = "rule_light_match"
    const val RULE_GROWING_METHOD = "rule_growing_method"
    const val RULE_DRAINAGE_FIT = "rule_drainage_fit"
    const val RULE_WATER_DEMAND = "rule_water_demand"
    const val RULE_SOIL_TEXTURE = "rule_soil_texture"
    const val RULE_SOIL_FERTILITY = "rule_soil_fertility"
    const val RULE_SOIL_PH = "rule_soil_ph"
    const val RULE_SALINITY_TOLERANCE = "rule_salinity_tolerance"
    const val RULE_HEAT_TOLERANCE = "rule_heat_tolerance"
    const val RULE_FROST_RISK = "rule_frost_risk"
    const val RULE_TEMPERATURE_RANGE = "rule_temperature_range"
    const val RULE_SEASONAL_TIMING = "rule_seasonal_timing"
    const val RULE_CONTAINER_FIT = "rule_container_fit"
    const val RULE_SPACE_OCCUPANCY = "rule_space_occupancy"
    const val RULE_SUPPORT_INFRASTRUCTURE = "rule_support_infrastructure"
    const val RULE_POLLINATION_PARTNER = "rule_pollination_partner"
    const val RULE_PERENNIAL_MATURITY = "rule_perennial_maturity"
    const val RULE_ROTATION_HISTORY = "rule_rotation_history"
    const val RULE_ACTIVE_NEIGHBOR = "rule_active_neighbor"
    const val RULE_PERSONAL_HISTORY = "rule_personal_history"
    const val RULE_GARDEN_PROBLEMS = "rule_garden_problems"
    const val RULE_EXPERIMENT_FINDING = "rule_experiment_finding"
    const val RULE_GROWTH_STAGE = "rule_growth_stage"
    const val RULE_SUCCESSION_FIT = "rule_succession_fit"
    const val RULE_MATURITY_WINDOW = "rule_maturity_window"
    const val RULE_SOILBORNE_DISEASE_HISTORY = "rule_soilborne_disease_history"
    const val RULE_MICROCLIMATE_DISEASE_RISK = "rule_microclimate_disease_risk"
    const val RULE_NEARBY_ADJACENCY = "rule_nearby_adjacency"
    const val RULE_STRUCTURE_EFFECT = "rule_structure_effect"

    val specs: Map<String, RecommendationRuleSpec> =
        listOf(
            spec(RULE_LIGHT_MATCH, SuitabilityDimension.LIGHT, "Sunlight and shade tolerance compatibility"),
            spec(RULE_GROWING_METHOD, SuitabilityDimension.SPACE, "Growing method compatibility with space type"),
            spec(RULE_DRAINAGE_FIT, SuitabilityDimension.WATER, "Soil drainage and waterlogging compatibility"),
            spec(RULE_WATER_DEMAND, SuitabilityDimension.WATER, "Soil moisture, irrigation, and plant water demand"),
            spec(RULE_SOIL_TEXTURE, SuitabilityDimension.SOIL, "Soil texture preference alignment"),
            spec(RULE_SOIL_FERTILITY, SuitabilityDimension.FERTILITY, "Soil fertility and feeding demand"),
            spec(RULE_SOIL_PH, SuitabilityDimension.PH, "Preferred soil pH range evaluation"),
            spec(RULE_SALINITY_TOLERANCE, SuitabilityDimension.SOIL, "Salinity tolerance warning for coastal/saline soils"),
            spec(RULE_HEAT_TOLERANCE, SuitabilityDimension.TEMPERATURE, "Summer heat tolerance and bolting risk"),
            spec(RULE_FROST_RISK, SuitabilityDimension.FROST, "Frost sensitivity vs seasonal and measured temperatures"),
            spec(RULE_TEMPERATURE_RANGE, SuitabilityDimension.TEMPERATURE, "Minimum, maximum, and germination temperature bounds"),
            spec(RULE_SEASONAL_TIMING, SuitabilityDimension.TIMING, "Hemisphere-adjusted sowing, planting, and transplanting windows"),
            spec(RULE_CONTAINER_FIT, SuitabilityDimension.SPACE, "Container suitability, root depth, and volume check"),
            spec(RULE_SPACE_OCCUPANCY, SuitabilityDimension.SPACE, "Spacing, mature width, and remaining bed area capacity"),
            spec(RULE_SUPPORT_INFRASTRUCTURE, SuitabilityDimension.INFRASTRUCTURE, "Space-scoped trellis or support availability"),
            spec(RULE_POLLINATION_PARTNER, SuitabilityDimension.RELATIONSHIPS, "Cross-pollination partner presence in garden"),
            spec(RULE_PERENNIAL_MATURITY, SuitabilityDimension.TIMING, "Perennial establishment horizon vs bed/container type"),
            spec(RULE_ROTATION_HISTORY, SuitabilityDimension.ROTATION, "Time-decayed rotation group and family history"),
            spec(RULE_ACTIVE_NEIGHBOR, SuitabilityDimension.RELATIONSHIPS, "Companion and antagonistic active bedmates"),
            spec(RULE_PERSONAL_HISTORY, SuitabilityDimension.HISTORY, "Same-space, cultivar, and garden-wide harvest/loss outcomes"),
            spec(RULE_GARDEN_PROBLEMS, SuitabilityDimension.HISTORY, "Unresolved pests and diseases linked to space or crop"),
            spec(
                RULE_EXPERIMENT_FINDING,
                SuitabilityDimension.HISTORY,
                "Experimental trial findings and active trials",
                status = RuleStatus.EXPERIMENTAL,
            ),
            spec(RULE_GROWTH_STAGE, SuitabilityDimension.TIMING, "Growth-stage sensitivity, dormancy, and stage uncertainty"),
            spec(RULE_SUCCESSION_FIT, SuitabilityDimension.ROTATION, "Succession planting fit after recent or planned crops"),
            spec(RULE_MATURITY_WINDOW, SuitabilityDimension.TIMING, "Germination and maturity days vs remaining safe season"),
            spec(
                RULE_SOILBORNE_DISEASE_HISTORY,
                SuitabilityDimension.HISTORY,
                "Historical soil-borne disease persistence beyond resolution",
            ),
            spec(
                RULE_MICROCLIMATE_DISEASE_RISK,
                SuitabilityDimension.HISTORY,
                "Elevated fungal/blight risk from humidity, wet soil, or crowding",
            ),
            spec(
                RULE_NEARBY_ADJACENCY,
                SuitabilityDimension.RELATIONSHIPS,
                "Cross-bed companion, antagonist, disease-spread, and shade interactions",
            ),
            spec(
                RULE_STRUCTURE_EFFECT,
                SuitabilityDimension.LIGHT,
                "Shading and shelter effects from nearby mapped structures",
            ),
        ).associateBy { it.ruleId }

    fun statusOf(ruleId: String?): RuleStatus = specs[ruleId]?.status ?: RuleStatus.ACTIVE

    private fun spec(
        ruleId: String,
        dimension: SuitabilityDimension,
        description: String,
        status: RuleStatus = RuleStatus.ACTIVE,
    ): RecommendationRuleSpec =
        RecommendationRuleSpec(
            ruleId = ruleId,
            dimension = dimension,
            status = status,
            version = RECOMMENDATION_RULE_VERSION,
            description = description,
        )
}
