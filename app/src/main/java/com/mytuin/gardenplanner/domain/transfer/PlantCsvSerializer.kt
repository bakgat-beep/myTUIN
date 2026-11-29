package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind

internal object PlantCsvSerializer {
    fun starterTemplateCsv(): String {
        val header = PlantCsvCodec.HEADERS.joinToString(",")
        return listOf(header, starterPlantRow(), starterCultivarRow()).joinToString("\n")
    }

    fun serialize(entries: List<PlantPackEntry>): String {
        val rows = mutableListOf(PlantCsvCodec.HEADERS.joinToString(","))
        entries.forEach { entry ->
            rows += serializePlantRow(entry).joinToString(",", transform = ::escapeCsvField)
            val overrideByCultivar = entry.cultivarOverrides.associateBy { it.cultivarId }
            entry.cultivars.forEach { cultivar ->
                rows +=
                    serializeCultivarRow(
                        cultivar = cultivar,
                        override = overrideByCultivar[cultivar.id],
                    ).joinToString(",", transform = ::escapeCsvField)
            }
        }
        return rows.joinToString("\n")
    }

    private fun starterPlantRow(): String =
        listOf(
            "plant",
            "plant_custom_rocket",
            "",
            "Wild Rocket",
            "Diplotaxis tenuifolia",
            "Brassicaceae",
            "perennial",
            "Peppery salad greens with long harvest window.",
            "Wild Rucola|Arugula",
            "full_sun",
            "cool_season",
            "tolerant",
            "true",
            "non_toxic",
            "",
            "bushy",
            "moderate",
            "brassicas",
            "20",
            "35",
            "35",
            "45",
            "3",
            "9",
            "5",
            "11",
            "",
            "Cut outer leaves regularly.",
        ).joinToString(",", transform = ::escapeCsvField)

    private fun starterCultivarRow(): String =
        listOf(
            "cultivar",
            "cultivar_rocket_wasabi",
            "plant_custom_rocket",
            "Wasabi Rocket",
            "",
            "",
            "",
            "Extra pungent serrated leaves.",
            "",
            "full_sun",
            "",
            "tolerant",
            "true",
            "",
            "",
            "rosette",
            "",
            "",
            "18",
            "30",
            "30",
            "40",
            "",
            "",
            "",
            "",
            "Tolerates flea beetle moderately well.",
            "Great for containers.",
        ).joinToString(",", transform = ::escapeCsvField)

    private fun serializePlantRow(entry: PlantPackEntry): List<String> =
        serializePlantIdentityAndTraits(entry) + serializePlantMetricsAndCalendar(entry)

    private fun serializePlantIdentityAndTraits(entry: PlantPackEntry): List<String> {
        val p = entry.plant
        val toxicParts = entry.multiValues.filterIsInstance<PlantMultiValue.Toxic>().joinToString("|") { it.part.id }
        val habits = entry.multiValues.filterIsInstance<PlantMultiValue.Habit>().joinToString("|") { it.habit.id }
        val water =
            entry.multiValues
                .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
                .firstOrNull()
                ?.requirement
                ?.id
                .orEmpty()
        val rotation =
            entry.multiValues
                .filterIsInstance<PlantMultiValue.Rotation>()
                .firstOrNull()
                ?.rotationGroupId
                .orEmpty()
        return listOf(
            "plant",
            p.id,
            "",
            p.canonicalName,
            p.scientificName.orEmpty(),
            p.family.orEmpty(),
            p.lifecycle?.id.orEmpty(),
            p.description.orEmpty(),
            entry.aliases.joinToString("|") { it.alias },
            p.lightRequirement?.id.orEmpty(),
            p.temperatureClass?.id.orEmpty(),
            p.frostSensitivity?.id.orEmpty(),
            p.containerSuitable?.toString().orEmpty(),
            p.toxicity?.id.orEmpty(),
            toxicParts,
            habits,
            water,
            rotation,
        )
    }

    private fun serializePlantMetricsAndCalendar(entry: PlantPackEntry): List<String> {
        val facts = entry.numericFacts.associateBy { it.factKind }
        val temporal = entry.temporalFacts.associateBy { it.factKind }
        val dtm = facts[PlantNumericFactKind.DAYS_TO_MATURITY]
        val sow = temporal[PlantTemporalFactKind.SOWING_PERIOD]
        val harv = temporal[PlantTemporalFactKind.HARVEST_PERIOD]
        return listOf(
            facts[PlantNumericFactKind.SPACING]?.let { it.typicalValue ?: it.minValue }?.toString().orEmpty(),
            facts[PlantNumericFactKind.MATURE_HEIGHT]?.let { it.typicalValue ?: it.maxValue }?.toString().orEmpty(),
            dtm
                ?.minValue
                ?.toInt()
                ?.toString()
                .orEmpty(),
            dtm
                ?.maxValue
                ?.toInt()
                ?.toString()
                .orEmpty(),
            sow?.startMonth?.toString().orEmpty(),
            sow?.endMonth?.toString().orEmpty(),
            harv?.startMonth?.toString().orEmpty(),
            harv?.endMonth?.toString().orEmpty(),
            "",
            entry.notes
                .firstOrNull()
                ?.text
                .orEmpty(),
        )
    }

    private fun serializeCultivarRow(
        cultivar: Cultivar,
        override: CultivarTraitOverride?,
    ): List<String> =
        listOf(
            "cultivar",
            cultivar.id,
            cultivar.plantId,
            cultivar.name,
            "",
            "",
            "",
            cultivar.description.orEmpty(),
            "",
            override?.lightRequirement?.id.orEmpty(),
            "",
            override?.frostSensitivity?.id.orEmpty(),
            override?.containerSuitable?.toString().orEmpty(),
            "",
            "",
            override?.growthHabit?.id.orEmpty(),
            "",
            "",
            override?.spacingCm?.toString().orEmpty(),
            override?.matureHeightCm?.toString().orEmpty(),
            override?.daysToMaturityMin?.toString().orEmpty(),
            override?.daysToMaturityMax?.toString().orEmpty(),
            "",
            "",
            "",
            "",
            override?.diseaseResistanceNotes.orEmpty(),
            cultivar.notes.orEmpty(),
        )

    private fun escapeCsvField(field: String): String {
        val needsQuotes = field.contains(',') || field.contains('"') || field.contains('\n') || field.contains('\r')
        return if (needsQuotes) "\"${field.replace("\"", "\"\"")}\"" else field
    }
}
