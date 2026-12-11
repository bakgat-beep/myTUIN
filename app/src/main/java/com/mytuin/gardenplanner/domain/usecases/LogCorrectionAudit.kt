package com.mytuin.gardenplanner.domain.usecases

import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal fun Long.toLocalDate(zoneId: ZoneId = ZoneOffset.UTC): LocalDate =
    Instant
        .ofEpochMilli(this)
        .atZone(zoneId)
        .toLocalDate()

private const val TIME_PREFIX_LEN = 5

internal fun KnownDate.toIsoString(): String = time?.let { "${date}T${it.toString().take(TIME_PREFIX_LEN)}" } ?: date.toString()

internal fun appendHistoricalCorrectionNote(
    baseNotes: String?,
    correctedAtMillis: Long,
    priorSummary: String?,
    reason: String?,
    zoneId: ZoneId = ZoneOffset.UTC,
): String? {
    val cleanNotes = baseNotes?.trim()?.ifBlank { null }
    val cleanPrior = priorSummary?.trim()?.ifBlank { null }
    val cleanReason = reason?.trim()?.ifBlank { null }
    if (cleanPrior == null && cleanReason == null) {
        return cleanNotes
    }
    val dateLabel = correctedAtMillis.toLocalDate(zoneId).toString()
    val detail = listOfNotNull(cleanPrior, cleanReason).joinToString(" — ")
    val auditLine = "[Corrected $dateLabel: $detail]"
    return if (cleanNotes == null) auditLine else "$cleanNotes\n$auditLine"
}
