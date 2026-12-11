package com.mytuin.gardenplanner.domain.vocabulary

/**
 * Controlled vocabulary for corrective garden or plant interventions.
 */
enum class InterventionType(
    override val id: String,
) : VocabularyValue {
    PEST_CONTROL("pest_control"),
    DISEASE_MANAGEMENT("disease_management"),
    WEED_CONTROL("weed_control"),
    PHYSICAL_PROTECTION("physical_protection"),
    SHADE_OR_FROST_COVER("shade_or_frost_cover"),
    SUPPORT_OR_STAKING("support_or_staking"),
    SOIL_AMENDMENT("soil_amendment"),
    CORRECTIVE_TREATMENT("corrective_treatment"),
    OTHER("other"),
    UNKNOWN("unknown"),
    ;

    companion object {
        fun fromId(id: String): InterventionType? = entries.firstOrNull { it.id == id }
    }
}
