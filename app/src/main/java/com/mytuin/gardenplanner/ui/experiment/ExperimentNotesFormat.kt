package com.mytuin.gardenplanner.ui.experiment

data class ParsedExperimentNotes(
    val setupNotes: String,
    val observedResult: String,
    val conclusion: String,
)

object ExperimentNotesFormat {
    private const val OBSERVED_HEADER = "Observed result:"
    private const val CONCLUSION_HEADER = "Garden conclusion:"

    private val OBSERVED_REGEX = Regex("(?m)^${Regex.escape(OBSERVED_HEADER)}")
    private val CONCLUSION_REGEX = Regex("(?m)^${Regex.escape(CONCLUSION_HEADER)}")

    fun parse(raw: String?): ParsedExperimentNotes {
        if (raw.isNullOrBlank()) {
            return ParsedExperimentNotes("", "", "")
        }
        val obsMatch = OBSERVED_REGEX.find(raw)
        val concMatch = CONCLUSION_REGEX.find(raw)
        val obsIdx = obsMatch?.range?.first ?: -1
        val concIdx = concMatch?.range?.first ?: -1
        if (obsIdx == -1 && concIdx == -1) {
            return ParsedExperimentNotes(setupNotes = raw.trim(), observedResult = "", conclusion = "")
        }
        val firstMarker = listOf(obsIdx, concIdx).filter { it >= 0 }.minOrNull() ?: raw.length
        val setup = raw.substring(0, firstMarker).trim()
        val observed =
            if (obsIdx >= 0) {
                val start = obsIdx + OBSERVED_HEADER.length
                val end = if (concIdx > obsIdx) concIdx else raw.length
                raw.substring(start, end).trim()
            } else {
                ""
            }
        val conclusion =
            if (concIdx >= 0) {
                val start = concIdx + CONCLUSION_HEADER.length
                val end = if (obsIdx > concIdx) obsIdx else raw.length
                raw.substring(start, end).trim()
            } else {
                ""
            }
        return ParsedExperimentNotes(setupNotes = setup, observedResult = observed, conclusion = conclusion)
    }

    fun format(
        setupNotes: String,
        observedResult: String,
        conclusion: String,
    ): String? {
        val parts = mutableListOf<String>()
        setupNotes.trim().takeIf { it.isNotEmpty() }?.let { parts += it }
        observedResult.trim().takeIf { it.isNotEmpty() }?.let {
            parts += "$OBSERVED_HEADER\n$it"
        }
        conclusion.trim().takeIf { it.isNotEmpty() }?.let {
            parts += "$CONCLUSION_HEADER\n$it"
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("\n\n")
    }
}
