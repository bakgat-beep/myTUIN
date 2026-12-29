package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.analytics.HarvestAnalyticsSummary
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import java.util.Locale

object SeasonReportCsvBuilder {
    fun build(
        gardenName: String,
        periodLabel: String,
        summary: HarvestAnalyticsSummary,
        harvests: List<Harvest>,
        losses: List<HarvestLoss>,
        cropNameForInstance: (String?) -> String,
        spaceNameForId: (String?) -> String,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("section,label,date,quantity,unit,category,notes")
        sb.appendLine(row("Summary", gardenName, periodLabel, fmt(summary.totalMassKg), "kg", "total_mass", ""))
        sb.appendLine(row("Summary", gardenName, periodLabel, fmt(summary.totalVolumeLitres), "L", "total_volume", ""))
        sb.appendLine(row("Summary", gardenName, periodLabel, fmt(summary.totalCountItems), "count", "total_count", ""))
        sb.appendLine(row("Summary", gardenName, periodLabel, fmt(summary.totalLossMassKg), "kg", "total_loss_mass", ""))

        summary.topCrops.forEach { crop ->
            val extras = formatExtras(crop.volumeLitres, crop.countTotal)
            sb.appendLine(row("TopCrop", crop.label, periodLabel, fmt(crop.massKg), "kg", "entries:${crop.entryCount}", extras))
        }
        summary.topSpaces.forEach { space ->
            val extras = formatExtras(space.volumeLitres, space.countTotal)
            sb.appendLine(row("TopSpace", space.label, periodLabel, fmt(space.massKg), "kg", "entries:${space.entryCount}", extras))
        }
        summary.preservationBreakdown.forEach { (method, count) ->
            val mass = summary.preservationMassKg[method] ?: 0.0
            val vol = summary.preservationVolumeLitres[method] ?: 0.0
            val cnt = summary.preservationCountTotal[method] ?: 0.0
            sb.appendLine(row("Preservation", method.id, periodLabel, fmt(mass), "kg", "entries:$count", formatExtras(vol, cnt)))
        }
        summary.lossCauseBreakdown.forEach { (cause, count) ->
            val mass = summary.lossCauseMassKg[cause] ?: 0.0
            val vol = summary.lossCauseVolumeLitres[cause] ?: 0.0
            val cnt = summary.lossCauseCountTotal[cause] ?: 0.0
            sb.appendLine(row("LossCause", cause.id, periodLabel, fmt(mass), "kg", "entries:$count", formatExtras(vol, cnt)))
        }

        harvests.sortedBy { it.date.date }.forEach { h ->
            sb.appendLine(
                row(
                    "Harvest",
                    "${cropNameForInstance(h.plantInstanceId)} (${spaceNameForId(h.growingSpaceId)})",
                    h.date.date.toString(),
                    fmt(h.quantity),
                    h.unit.id,
                    h.preservationMethod?.id.orEmpty(),
                    h.notes.orEmpty(),
                ),
            )
        }
        losses.sortedBy { it.date.date }.forEach { l ->
            sb.appendLine(
                row(
                    "Loss",
                    "${cropNameForInstance(l.plantInstanceId)} (${spaceNameForId(l.growingSpaceId)})",
                    l.date.date.toString(),
                    l.quantity?.let { fmt(it) }.orEmpty(),
                    l.unit?.id.orEmpty(),
                    l.cause?.id.orEmpty(),
                    l.notes.orEmpty(),
                ),
            )
        }
        return sb.toString()
    }

    private fun formatExtras(
        volumeLitres: Double,
        countTotal: Double,
    ): String {
        val parts = mutableListOf<String>()
        if (volumeLitres > 0.0) parts += "${fmt(volumeLitres)} L"
        if (countTotal > 0.0) parts += "${String.format(Locale.ROOT, "%.0f", countTotal)} count"
        return parts.joinToString("; ")
    }

    private fun fmt(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    private fun row(vararg cells: String): String = cells.joinToString(",") { escapeCell(it) }

    private fun escapeCell(raw: String): String {
        val trimmed = raw.trimStart { it == ' ' || it == '\u00A0' }
        val leadingChar = trimmed.firstOrNull()
        val isDangerousPrefix =
            (raw.isNotEmpty() && (raw[0] == '\t' || raw[0] == '\r')) ||
                (leadingChar != null && leadingChar in FORMULA_PREFIX_CHARS)
        val safe =
            if (isDangerousPrefix && trimmed.toDoubleOrNull()?.isFinite() != true) {
                "'$raw"
            } else {
                raw
            }
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private val FORMULA_PREFIX_CHARS = setOf('=', '+', '-', '@', '\t', '\r')
}
