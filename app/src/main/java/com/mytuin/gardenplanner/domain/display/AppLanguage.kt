package com.mytuin.gardenplanner.domain.display

/**
 * Supported application display languages.
 *
 * Canonical database identifiers and plant taxonomy remain in English;
 * this preference controls displayed UI resources only.
 */
enum class AppLanguage(
    val code: String,
) {
    SYSTEM(""),
    ENGLISH("en"),
    AFRIKAANS("af"),
    ;

    companion object {
        fun fromCode(code: String): AppLanguage {
            val normalized = code.trim().lowercase().replace('_', '-')
            return when {
                normalized.isEmpty() || normalized == "system" -> SYSTEM
                normalized == "af" || normalized.startsWith("af-") -> AFRIKAANS
                else -> ENGLISH
            }
        }
    }
}
