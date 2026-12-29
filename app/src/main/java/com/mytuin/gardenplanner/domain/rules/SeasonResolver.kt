package com.mytuin.gardenplanner.domain.rules

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.Season
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

enum class TemporalApplicability {
    DIRECT,
    ADAPTABLE,
    PARTIAL,
    INAPPLICABLE,
    UNKNOWN,
}

data class AdaptedTemporalWindow(
    val startMonth: Int?,
    val endMonth: Int?,
    val season: Season,
    val wasHemisphereAdapted: Boolean,
    val adaptationSummary: String?,
    val sourceHemisphere: Hemisphere? = null,
    val targetHemisphere: Hemisphere? = null,
    val applicability: TemporalApplicability = TemporalApplicability.DIRECT,
    val applicabilityReason: String? = null,
    val derivedFromSeasonOnly: Boolean = false,
)

object SeasonResolver {
    private const val MONTHS_IN_YEAR = 12
    private const val HEMISPHERE_MONTH_OFFSET = 6
    private const val SPRING_START_NORTH = 3
    private const val SPRING_END_NORTH = 5
    private const val SUMMER_START_NORTH = 6
    private const val SUMMER_END_NORTH = 8
    private const val AUTUMN_START_NORTH = 9
    private const val AUTUMN_END_NORTH = 11
    private const val TROPICAL_MAX_LAT = 23.5
    private const val SUBTROPICAL_MAX_LAT = 35.0
    private const val TEMPERATE_MAX_LAT = 66.5

    private enum class ClimateBand {
        TROPICAL,
        SUBTROPICAL,
        TEMPERATE,
        POLAR,
    }

    private val RESTRICTED_SCOPES =
        setOf(
            GeographicScope.COUNTRY,
            GeographicScope.REGION,
            GeographicScope.LOCALITY,
            GeographicScope.GARDEN,
        )

    fun currentMonth(
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Int = Instant.ofEpochMilli(nowMillis).atZone(zoneId).monthValue

    fun resolveSeason(
        month: Int,
        hemisphere: Hemisphere,
    ): Season =
        when (hemisphere) {
            Hemisphere.NORTHERN -> northernSeasonForMonth(month)
            Hemisphere.SOUTHERN -> southernSeasonForMonth(month)
            Hemisphere.EQUATORIAL -> Season.YEAR_ROUND
            Hemisphere.GLOBAL, Hemisphere.UNKNOWN -> Season.UNKNOWN
        }

    fun monthsForSeason(
        season: Season,
        hemisphere: Hemisphere,
    ): Pair<Int, Int>? =
        when (season) {
            Season.YEAR_ROUND -> 1 to MONTHS_IN_YEAR
            Season.UNKNOWN -> null
            Season.SPRING ->
                when (hemisphere) {
                    Hemisphere.NORTHERN -> SPRING_START_NORTH to SPRING_END_NORTH
                    Hemisphere.SOUTHERN -> AUTUMN_START_NORTH to AUTUMN_END_NORTH
                    else -> null
                }
            Season.SUMMER ->
                when (hemisphere) {
                    Hemisphere.NORTHERN -> SUMMER_START_NORTH to SUMMER_END_NORTH
                    Hemisphere.SOUTHERN -> MONTHS_IN_YEAR to 2
                    else -> null
                }
            Season.AUTUMN ->
                when (hemisphere) {
                    Hemisphere.NORTHERN -> AUTUMN_START_NORTH to AUTUMN_END_NORTH
                    Hemisphere.SOUTHERN -> SPRING_START_NORTH to SPRING_END_NORTH
                    else -> null
                }
            Season.WINTER ->
                when (hemisphere) {
                    Hemisphere.NORTHERN -> MONTHS_IN_YEAR to 2
                    Hemisphere.SOUTHERN -> SUMMER_START_NORTH to SUMMER_END_NORTH
                    else -> null
                }
        }

    fun adaptWindow(
        fact: PlantTemporalFact,
        targetHemisphere: Hemisphere,
        garden: Garden? = null,
    ): AdaptedTemporalWindow {
        val factHemisphere = fact.hemisphere
        val shouldShift = shouldShiftHemisphere(factHemisphere, targetHemisphere)
        val hasExplicitMonths = fact.startMonth != null && fact.endMonth != null
        val seasonOnlyPair =
            if (!hasExplicitMonths && fact.season != null && fact.season != Season.UNKNOWN) {
                monthsForSeason(fact.season, targetHemisphere)
            } else {
                null
            }
        val adaptedStart =
            if (hasExplicitMonths) {
                adaptMonth(fact.startMonth, shouldShift)
            } else {
                seasonOnlyPair?.first
            }
        val adaptedEnd =
            if (hasExplicitMonths) {
                adaptMonth(fact.endMonth, shouldShift)
            } else {
                seasonOnlyPair?.second
            }
        val derivedFromSeasonOnly = !hasExplicitMonths && seasonOnlyPair != null
        val (applicability, applicabilityReason) =
            evaluateApplicability(fact, targetHemisphere, garden, shouldShift)
        val note =
            buildAdaptationNote(
                shouldShift = shouldShift,
                source = factHemisphere,
                target = targetHemisphere,
                adaptedStart = adaptedStart,
                adaptedEnd = adaptedEnd,
                derivedFromSeasonOnly = derivedFromSeasonOnly,
                season = fact.season,
                applicabilityReason = applicabilityReason,
            )
        return AdaptedTemporalWindow(
            startMonth = adaptedStart,
            endMonth = adaptedEnd,
            season = fact.season ?: Season.UNKNOWN,
            wasHemisphereAdapted = shouldShift,
            adaptationSummary = note,
            sourceHemisphere = factHemisphere.takeIf { shouldShift },
            targetHemisphere = targetHemisphere.takeIf { shouldShift },
            applicability = applicability,
            applicabilityReason = applicabilityReason,
            derivedFromSeasonOnly = derivedFromSeasonOnly,
        )
    }

    private fun evaluateApplicability(
        fact: PlantTemporalFact,
        targetHemisphere: Hemisphere,
        garden: Garden?,
        shouldShift: Boolean,
    ): Pair<TemporalApplicability, String?> {
        if (fact.geographicScope == GeographicScope.UNKNOWN) {
            return TemporalApplicability.UNKNOWN to "Geographic applicability of this timing window is unknown."
        }
        val factClimate = extractClimateBand(fact.notes)
        val gardenClimate = inferGardenClimate(targetHemisphere, garden)

        val climateMismatch = evaluateClimateCompatibility(factClimate, gardenClimate)
        if (climateMismatch != null) return climateMismatch

        if (targetHemisphere == Hemisphere.UNKNOWN || fact.hemisphere == Hemisphere.UNKNOWN) {
            return TemporalApplicability.UNKNOWN to "Hemisphere is unknown; cannot verify seasonal applicability."
        }
        if (targetHemisphere == Hemisphere.EQUATORIAL && fact.season != Season.YEAR_ROUND && factClimate != ClimateBand.TROPICAL) {
            if (fact.hemisphere == Hemisphere.NORTHERN || fact.hemisphere == Hemisphere.SOUTHERN || factClimate == ClimateBand.TEMPERATE) {
                return TemporalApplicability.INAPPLICABLE to
                    "Seasonal ${factClimate?.name?.lowercase() ?: fact.hemisphere?.id ?: "non-equatorial"} window does not directly apply in equatorial/tropical context."
            }
            return TemporalApplicability.UNKNOWN to "Equatorial timing applicability cannot be confirmed."
        }
        if (fact.geographicScope == GeographicScope.CLIMATE_ZONE && factClimate == null) {
            return TemporalApplicability.UNKNOWN to "Climate-zone restriction specified without verifiable zone match."
        }
        if (fact.geographicScope in RESTRICTED_SCOPES) {
            val scopeLabel = fact.geographicScope?.id?.replace('_', ' ') ?: "local"
            return TemporalApplicability.PARTIAL to "Window is scoped to a specific $scopeLabel; verify local timing."
        }
        if (shouldShift) {
            return TemporalApplicability.ADAPTABLE to "Adapted from ${fact.hemisphere?.id} to ${targetHemisphere.id} hemisphere (+6 months)."
        }
        return TemporalApplicability.DIRECT to null
    }

    private fun evaluateClimateCompatibility(
        factClimate: ClimateBand?,
        gardenClimate: ClimateBand?,
    ): Pair<TemporalApplicability, String?>? {
        if (factClimate == null || gardenClimate == null) return null
        if (factClimate == gardenClimate) return null
        val incompat =
            (factClimate == ClimateBand.TEMPERATE && gardenClimate == ClimateBand.TROPICAL) ||
                (factClimate == ClimateBand.TROPICAL && gardenClimate == ClimateBand.TEMPERATE) ||
                (factClimate == ClimateBand.TROPICAL && gardenClimate == ClimateBand.POLAR) ||
                (factClimate == ClimateBand.POLAR && gardenClimate == ClimateBand.TROPICAL)
        if (incompat) {
            return TemporalApplicability.INAPPLICABLE to
                "${factClimate.name.lowercase().replaceFirstChar { it.uppercase() }}-only window is not applicable in a ${gardenClimate.name.lowercase()} climate."
        }
        return TemporalApplicability.PARTIAL to
            "${factClimate.name.lowercase().replaceFirstChar { it.uppercase() }} window is only partially applicable in a ${gardenClimate.name.lowercase()} climate."
    }

    private fun extractClimateBand(notes: String?): ClimateBand? {
        val text = notes?.lowercase() ?: return null
        return when {
            "subtropical" in text || "sub-tropical" in text -> ClimateBand.SUBTROPICAL
            "tropical" in text || "equatorial" in text -> ClimateBand.TROPICAL
            "temperate" in text || "cool-temperate" in text -> ClimateBand.TEMPERATE
            "polar" in text || "subarctic" in text || "arctic" in text -> ClimateBand.POLAR
            else -> null
        }
    }

    private fun inferGardenClimate(
        targetHemisphere: Hemisphere,
        garden: Garden?,
    ): ClimateBand? {
        val lat = garden?.latitude?.takeIf { it.isFinite() }
        if (lat != null) {
            val absLat = abs(lat)
            return when {
                absLat < TROPICAL_MAX_LAT -> ClimateBand.TROPICAL
                absLat < SUBTROPICAL_MAX_LAT -> ClimateBand.SUBTROPICAL
                absLat < TEMPERATE_MAX_LAT -> ClimateBand.TEMPERATE
                else -> ClimateBand.POLAR
            }
        }
        return if (targetHemisphere == Hemisphere.EQUATORIAL) ClimateBand.TROPICAL else null
    }

    private fun shouldShiftHemisphere(
        source: Hemisphere?,
        target: Hemisphere,
    ): Boolean =
        (source == Hemisphere.NORTHERN && target == Hemisphere.SOUTHERN) ||
            (source == Hemisphere.SOUTHERN && target == Hemisphere.NORTHERN)

    private fun adaptMonth(
        month: Int?,
        shouldShift: Boolean,
    ): Int? =
        month?.let { value ->
            if (shouldShift) shiftMonth(value, HEMISPHERE_MONTH_OFFSET) else value
        }

    @Suppress("LongParameterList")
    private fun buildAdaptationNote(
        shouldShift: Boolean,
        source: Hemisphere?,
        target: Hemisphere,
        adaptedStart: Int?,
        adaptedEnd: Int?,
        derivedFromSeasonOnly: Boolean,
        season: Season?,
        applicabilityReason: String?,
    ): String? {
        val parts = mutableListOf<String>()
        if (derivedFromSeasonOnly && season != null && adaptedStart != null && adaptedEnd != null) {
            parts.add("Resolved ${season.id} for ${target.id} hemisphere (${monthRangeLabel(adaptedStart, adaptedEnd)})")
        } else if (shouldShift && adaptedStart != null && adaptedEnd != null) {
            parts.add(
                "Shifted +6 months from ${source?.id ?: "reference"} data for ${target.id} hemisphere " +
                    "(${monthRangeLabel(adaptedStart, adaptedEnd)})",
            )
        }
        if (!applicabilityReason.isNullOrBlank() && parts.none { applicabilityReason in it }) {
            parts.add(applicabilityReason)
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun isMonthInWindow(
        month: Int,
        startMonth: Int,
        endMonth: Int,
    ): Boolean =
        if (startMonth <= endMonth) {
            month in startMonth..endMonth
        } else {
            month >= startMonth || month <= endMonth
        }

    fun monthDistanceToWindow(
        month: Int,
        startMonth: Int,
        endMonth: Int,
    ): Int {
        if (isMonthInWindow(month, startMonth, endMonth)) return 0
        var minDistance = MONTHS_IN_YEAR
        for (candidate in 1..MONTHS_IN_YEAR) {
            if (isMonthInWindow(candidate, startMonth, endMonth)) {
                val forward = (candidate - month + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
                val backward = (month - candidate + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
                val dist = minOf(forward, backward)
                if (dist < minDistance) minDistance = dist
            }
        }
        return minDistance
    }

    fun monthName(month: Int): String =
        when (month) {
            1 -> "Jan"
            2 -> "Feb"
            MONTH_THREE -> "Mar"
            SPRING_END_NORTH - 1 -> "Apr"
            SPRING_END_NORTH -> "May"
            SUMMER_START_NORTH -> "Jun"
            SUMMER_START_NORTH + 1 -> "Jul"
            SUMMER_END_NORTH -> "Aug"
            AUTUMN_START_NORTH -> "Sep"
            AUTUMN_START_NORTH + 1 -> "Oct"
            AUTUMN_END_NORTH -> "Nov"
            MONTHS_IN_YEAR -> "Dec"
            else -> "M$month"
        }

    fun monthRangeLabel(
        startMonth: Int,
        endMonth: Int,
    ): String = "${monthName(startMonth)}–${monthName(endMonth)}"

    private fun shiftMonth(
        month: Int,
        offset: Int,
    ): Int = ((month - 1 + offset) % MONTHS_IN_YEAR) + 1

    private fun northernSeasonForMonth(month: Int): Season =
        when (month) {
            in SPRING_START_NORTH..SPRING_END_NORTH -> Season.SPRING
            in SUMMER_START_NORTH..SUMMER_END_NORTH -> Season.SUMMER
            in AUTUMN_START_NORTH..AUTUMN_END_NORTH -> Season.AUTUMN
            else -> Season.WINTER
        }

    private fun southernSeasonForMonth(month: Int): Season =
        when (northernSeasonForMonth(month)) {
            Season.SPRING -> Season.AUTUMN
            Season.SUMMER -> Season.WINTER
            Season.AUTUMN -> Season.SPRING
            Season.WINTER -> Season.SUMMER
            Season.YEAR_ROUND -> Season.YEAR_ROUND
            Season.UNKNOWN -> Season.UNKNOWN
        }

    private const val MONTH_THREE = 3
}
