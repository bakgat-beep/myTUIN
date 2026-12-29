package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemResponse
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RootBehaviour
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.SupportType
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

/**
 * Generates an always-in-sync Markdown reference guide for compiling myTUIN
 * plant knowledge packs (JSON v2) and spreadsheets (CSV) straight from live
 * vocabulary enums and known system rotation group IDs.
 */
object PlantSchemaGuide {
    fun generateMarkdown(rotationGroupIds: List<String> = emptyList()): String =
        buildString {
            appendIntro()
            appendCsvSection()
            appendJsonRelationsExamples()
            appendRotationGroups(rotationGroupIds)
            appendVocabularies()
        }

    private fun StringBuilder.appendIntro() {
        appendLine("# myTUIN Plant & Cultivar Authoring Guide")
        appendLine()
        appendLine("Format: `$PLANT_PACK_FORMAT` (JSON v$PLANT_PACK_VERSION; v$PLANT_PACK_MIN_VERSION remains importable).")
        appendLine()
        appendLine("## Choosing a Format")
        appendLine("- **JSON Pack (`.json`)**: Full schema including all 31 plant fields (including optional `iconKey`), bilingual aliases (`en`/`af`),")
        appendLine("  sparse cultivar overrides (and optional cultivar `iconKey`), all 14 multi-value kinds, numeric ranges, temporal windows with")
        appendLine("  `hemisphere`/`season`/`geographicScope`, all note kinds, citations (`sources`/`plantSources`),")
        appendLine("  and knowledge relationships (`relationships`, `problemRelationships`).")
        appendLine("- **CSV Spreadsheet (`.csv`)**: Bulk editing of species and cultivar rows. Multiple tokens inside a cell")
        appendLine("  use `|` or `;`. Older 28-column CSV files remain supported because columns are matched by header name.")
        appendLine("- **Starter Examples**: Both starter templates contain sample **Wild Rocket** / **Wasabi Rocket** entries.")
        appendLine("  Replace or remove them before publishing a pack.")
        appendLine()
        appendLine("## Core Data Rules")
        appendLine("- Keep **unknown values blank / `null`** — do not invent data or enter `0` for unknown.")
        appendLine("- Always tag temporal windows with `hemisphere` (defaulting to `southern` for Southern Hemisphere data).")
        appendLine("- Use English canonical identifiers; place Afrikaans display names in `aliases` with `\"language\": \"af\"`")
        appendLine("  (JSON) or the `aliases_af` column (CSV).")
        appendLine("- `disease_resistance_notes` applies only to **cultivar** rows/overrides, not species rows.")
        appendLine("- Cultivar-only CSV rows can target existing catalog plants via `parent_plant` (ID, canonical name, or")
        appendLine("  scientific name).")
        appendLine()
    }

    private fun StringBuilder.appendCsvSection() {
        appendLine("## CSV Column Reference (${PlantCsvCodec.HEADERS.size} columns)")
        appendLine("```")
        appendLine(PlantCsvCodec.HEADERS.joinToString(", "))
        appendLine("```")
        appendLine()
    }

    private fun StringBuilder.appendJsonRelationsExamples() {
        appendLine("## JSON Pack v2 Provenance & Relationship Examples")
        appendLine("```json")
        appendLine("{")
        appendLine("  \"relationships\": [")
        appendLine("    {")
        appendLine("      \"relatedPlantId\": \"plant_tomato\",")
        appendLine("      \"relationshipType\": \"companion\",")
        appendLine("      \"strength\": \"moderate\",")
        appendLine("      \"reason\": \"Example only — replace with sourced evidence.\",")
        appendLine("      \"sourceId\": \"source_example_rocket_guide\",")
        appendLine("      \"confidence\": \"low\"")
        appendLine("    }")
        appendLine("  ],")
        appendLine("  \"problemRelationships\": [")
        appendLine("    {")
        appendLine("      \"problemId\": \"problem_id_here\",")
        appendLine("      \"relationshipType\": \"susceptible_to\",")
        appendLine("      \"responseCharacteristic\": \"moderately_susceptible\",")
        appendLine("      \"growthStage\": \"seedling\",")
        appendLine("      \"severity\": \"moderate\",")
        appendLine("      \"sourceId\": \"source_example_rocket_guide\",")
        appendLine("      \"confidence\": \"low\"")
        appendLine("    }")
        appendLine("  ]")
        appendLine("}")
        appendLine("```")
        appendLine()
    }

    private fun StringBuilder.appendRotationGroups(rotationGroupIds: List<String>) {
        appendLine("## Known System Rotation Group IDs")
        val ids = rotationGroupIds.sorted()
        if (ids.isEmpty()) {
            appendLine("- No system rotation groups were supplied when this guide was generated.")
        } else {
            ids.forEach { appendLine("- `$it`") }
        }
        appendLine()
    }

    private fun StringBuilder.appendVocabularies() {
        appendLine("## Allowed Controlled Vocabulary IDs")
        appendCoreVocabularies()
        appendTraitVocabularies()
        appendFactAndRelationVocabularies()
    }

    private fun StringBuilder.appendCoreVocabularies() {
        vocabLine("record_status (`status`)", RecordStatus.entries)
        vocabLine("data_origin (`dataOrigin` / `origin`)", DataOrigin.entries)
        vocabLine("plant_lifecycle (`lifecycle`)", PlantLifecycle.entries)
        vocabLine("alias_type (`aliasType`)", PlantAliasType.entries)
        vocabLine("hemisphere (`hemisphere`)", Hemisphere.entries)
        vocabLine("geographic_scope (`geographicScope`)", GeographicScope.entries)
        vocabLine("season (`season`)", Season.entries)
        vocabLine("quantity_unit (`unit`)", QuantityUnit.entries)
    }

    private fun StringBuilder.appendTraitVocabularies() {
        vocabLine("light_requirement", LightRequirement.entries)
        vocabLine("shade_tolerance", ShadeTolerance.entries)
        vocabLine("temperature_class", TemperatureClass.entries)
        vocabLine("frost_sensitivity", FrostSensitivity.entries)
        vocabLine("heat_tolerance", HeatTolerance.entries)
        vocabLine("drought_tolerance", DroughtTolerance.entries)
        vocabLine("salinity_tolerance", SalinityTolerance.entries)
        vocabLine("waterlogging_tolerance", WaterloggingTolerance.entries)
        vocabLine("growth_rate", GrowthRate.entries)
        vocabLine("support_requirement", SupportRequirement.entries)
        vocabLine("maturity", MaturityClassification.entries)
        vocabLine("maintenance_demand", MaintenanceDemand.entries)
        vocabLine("pollination_requirement", PollinationRequirement.entries)
        vocabLine("fertility_requirement", FertilityRequirement.entries)
        vocabLine("toxicity", Toxicity.entries)
        vocabLine("toxic_part", ToxicPart.entries)
        vocabLine("growth_habit", GrowthHabit.entries)
        vocabLine("water_requirement", WaterRequirement.entries)
        vocabLine("plant_role", PlantRole.entries)
        vocabLine("food_production_category", FoodProductionCategory.entries)
        vocabLine("root_behaviour", RootBehaviour.entries)
        vocabLine("growing_method", GrowingMethod.entries)
        vocabLine("propagation_method", PropagationMethod.entries)
        vocabLine("planting_stock", PlantingStockType.entries)
        vocabLine("preferred_soil", SoilTexture.entries)
        vocabLine("soil_drainage", SoilDrainage.entries)
        vocabLine("preservation_method", PreservationMethod.entries)
        vocabLine("support_type", SupportType.entries)
    }

    private fun StringBuilder.appendFactAndRelationVocabularies() {
        vocabLine("multi_value_kind (`kind`)", PlantMultiValueKind.entries)
        vocabLine("numeric_fact_kind (`factKind`)", PlantNumericFactKind.entries)
        vocabLine("temporal_fact_kind (`factKind`)", PlantTemporalFactKind.entries)
        vocabLine("note_kind (`noteKind`)", PlantNoteKind.entries)
        vocabLine("source_type (`sourceType`)", SourceType.entries)
        vocabLine("source_status (`status` on source)", SourceStatus.entries)
        vocabLine("source_relationship (`sourceRelationship`)", SourceRelationship.entries)
        vocabLine("plant_relationship_type (`relationshipType`)", PlantRelationshipType.entries)
        vocabLine("plant_problem_relationship_type (`relationshipType`)", PlantProblemRelationshipType.entries)
        vocabLine("problem_response (`responseCharacteristic`)", ProblemResponse.entries)
        vocabLine("growth_stage (`growthStage`)", GrowthStage.entries)
        vocabLine("problem_severity (`severity`)", ProblemSeverity.entries)
        vocabLine("confidence (`confidence`)", Confidence.entries)
    }

    private fun <T> StringBuilder.vocabLine(
        label: String,
        entries: List<T>,
    ) where T : Enum<T>, T : VocabularyValue {
        appendLine("- **$label**: ${entries.joinToString(", ") { "`${it.id}`" }}")
    }
}
