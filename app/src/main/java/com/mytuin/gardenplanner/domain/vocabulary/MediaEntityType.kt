package com.mytuin.gardenplanner.domain.vocabulary

enum class MediaEntityType(
    override val id: String,
) : VocabularyValue {
    PLANT_INSTANCE("plant_instance"),
    OBSERVATION("observation"),
    PROBLEM("problem"),
    HARVEST("harvest"),
    SOIL_RECORD("soil_record"),
    GROWING_SPACE("growing_space"),
    ;

    companion object {
        fun fromId(id: String): MediaEntityType? = entries.firstOrNull { it.id == id }
    }
}
