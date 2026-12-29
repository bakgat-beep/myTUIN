package com.mytuin.gardenplanner.domain.display

/**
 * Background map imagery options for the garden map.
 */
enum class MapBasemap(
    val id: String,
) {
    NONE("none"),
    SATELLITE("satellite"),
    STREET("street"),
    ;

    companion object {
        val DEFAULT: MapBasemap = SATELLITE

        fun fromId(id: String?): MapBasemap = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
