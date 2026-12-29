package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind

internal object PlantCsvSerializer {
    fun starterTemplateCsv(): String {
        val header = PlantCsvColumns.HEADERS.joinToString(",")
        return listOf(header, formatRow(starterPlantMap()), formatRow(starterCultivarMap())).joinToString("\n")
    }

    fun serialize(entries: List<PlantPackEntry>): String {
        val rows = mutableListOf(PlantCsvColumns.HEADERS.joinToString(","))
        entries.forEach { entry ->
            rows += formatRow(serializePlantMap(entry))
            val overrideByCultivar = entry.cultivarOverrides.associateBy { it.cultivarId }
            entry.cultivars.forEach { cultivar ->
                rows += formatRow(serializeCultivarMap(cultivar, overrideByCultivar[cultivar.id]))
            }
        }
        return rows.joinToString("\n")
    }

    private fun formatRow(values: Map<String, String>): String =
        PlantCsvColumns.HEADERS.joinToString(",") { escapeCsvField(values[it].orEmpty()) }

    private fun starterPlantMap(): Map<String, String> = starterPlantTraitsMap() + starterPlantMetricsMap()

    private fun starterPlantTraitsMap(): Map<String, String> =
        mapOf(
            "row_type" to "plant",
            "id" to "plant_custom_rocket",
            "canonical_name" to "Wild Rocket",
            "scientific_name" to "Diplotaxis tenuifolia",
            "genus" to "Diplotaxis",
            "species" to "tenuifolia",
            "family" to "Brassicaceae",
            "lifecycle" to "perennial",
            "description" to "Sample entry: peppery salad greens with long harvest window. Replace before publishing.",
            "aliases_en" to "Wild Rucola|Arugula",
            "aliases_af" to "Wilde Roeket",
            "light_requirement" to "full_sun",
            "shade_tolerance" to "moderate",
            "temperature_class" to "cool_season",
            "frost_sensitivity" to "tolerant",
            "heat_tolerance" to "moderate",
            "drought_tolerance" to "moderate",
            "waterlogging_tolerance" to "low",
            "growth_rate" to "fast",
            "support_requirement" to "none",
            "maturity" to "early",
            "maintenance_demand" to "low",
            "pollination_requirement" to "unknown",
            "fertility_requirement" to "moderate",
            "container_suitable" to "true",
            "toxicity" to "non_toxic",
            "plant_roles" to "leafy_green|culinary",
            "food_production_categories" to "leaf",
            "growth_habits" to "bushy",
            "root_behaviours" to "shallow",
            "growing_methods" to "direct_sow",
            "propagation_methods" to "seed",
            "planting_stock" to "seed",
            "water_requirement" to "moderate",
            "preferred_soils" to "loam",
            "soil_drainage" to "moderate",
            "rotation_group" to "rotationgroup_brassicaceae",
        )

    private fun starterPlantMetricsMap(): Map<String, String> =
        mapOf(
            "spacing_cm" to "20",
            "spacing_min_cm" to "15",
            "spacing_max_cm" to "25",
            "row_spacing_cm" to "30",
            "mature_height_cm" to "35",
            "mature_height_min_cm" to "25",
            "mature_height_max_cm" to "45",
            "mature_width_cm" to "30",
            "seed_depth_cm" to "0.5",
            "preferred_ph_min" to "6.0",
            "preferred_ph_max" to "7.0",
            "days_to_maturity_min" to "35",
            "days_to_maturity_max" to "45",
            "days_to_maturity_typical" to "40",
            "hemisphere" to "southern",
            "geographic_scope" to "hemisphere",
            "sowing_start_month" to "3",
            "sowing_end_month" to "9",
            "sowing_season" to "autumn",
            "transplanting_start_month" to "4",
            "transplanting_end_month" to "9",
            "transplanting_season" to "autumn",
            "harvest_start_month" to "5",
            "harvest_end_month" to "11",
            "harvest_season" to "winter",
            "culinary_uses" to "Use fresh leaves in salads and garnishes.",
            "watering_notes" to "Keep evenly moist to slow bolting.",
            "notes" to "Cut outer leaves regularly.",
        )

    private fun starterCultivarMap(): Map<String, String> =
        mapOf(
            "row_type" to "cultivar",
            "id" to "cultivar_rocket_wasabi",
            "parent_plant" to "plant_custom_rocket",
            "canonical_name" to "Wasabi Rocket",
            "description" to "Extra pungent serrated leaves.",
            "light_requirement" to "full_sun",
            "frost_sensitivity" to "tolerant",
            "container_suitable" to "true",
            "growth_habits" to "rosette",
            "spacing_cm" to "18",
            "mature_height_cm" to "30",
            "mature_width_cm" to "25",
            "days_to_maturity_min" to "30",
            "days_to_maturity_max" to "40",
            "days_to_maturity_typical" to "35",
            "disease_resistance_notes" to "Tolerates flea beetle moderately well.",
            "notes" to "Great for cool-season containers.",
        )

    private fun serializePlantMap(entry: PlantPackEntry): Map<String, String> {
        val out = linkedMapOf<String, String>()
        putPlantIdentityAndTraits(entry, out)
        putPlantMultiValues(entry, out)
        putPlantMetricsAndCalendar(entry, out)
        putPlantNotes(entry, out)
        return out
    }

    private fun putPlantIdentityAndTraits(
        entry: PlantPackEntry,
        out: MutableMap<String, String>,
    ) {
        val p = entry.plant
        out["row_type"] = "plant"
        out["id"] = p.id
        out["canonical_name"] = p.canonicalName
        out["scientific_name"] = p.scientificName.orEmpty()
        out["genus"] = p.genus.orEmpty()
        out["species"] = p.species.orEmpty()
        out["family"] = p.family.orEmpty()
        out["lifecycle"] = p.lifecycle?.id.orEmpty()
        out["description"] = p.description.orEmpty()
        out["icon_key"] = p.iconKey.orEmpty()
        out["aliases"] = entry.aliases.filter { it.language == null }.joinToString("|") { it.alias }
        out["aliases_en"] = entry.aliases.filter { it.language.equals("en", ignoreCase = true) }.joinToString("|") { it.alias }
        out["aliases_af"] = entry.aliases.filter { it.language.equals("af", ignoreCase = true) }.joinToString("|") { it.alias }
        out["light_requirement"] = p.lightRequirement?.id.orEmpty()
        out["shade_tolerance"] = p.shadeTolerance?.id.orEmpty()
        out["temperature_class"] = p.temperatureClass?.id.orEmpty()
        out["frost_sensitivity"] = p.frostSensitivity?.id.orEmpty()
        out["heat_tolerance"] = p.heatTolerance?.id.orEmpty()
        out["drought_tolerance"] = p.droughtTolerance?.id.orEmpty()
        out["salinity_tolerance"] = p.salinityTolerance?.id.orEmpty()
        out["waterlogging_tolerance"] = p.waterloggingTolerance?.id.orEmpty()
        out["growth_rate"] = p.growthRate?.id.orEmpty()
        out["support_requirement"] = p.supportRequirement?.id.orEmpty()
        out["maturity"] = p.maturity?.id.orEmpty()
        out["maintenance_demand"] = p.maintenanceDemand?.id.orEmpty()
        out["pollination_requirement"] = p.pollinationRequirement?.id.orEmpty()
        out["fertility_requirement"] = p.fertilityRequirement?.id.orEmpty()
        out["container_suitable"] = p.containerSuitable?.toString().orEmpty()
        out["toxicity"] = p.toxicity?.id.orEmpty()
    }

    private fun putPlantMultiValues(
        entry: PlantPackEntry,
        out: MutableMap<String, String>,
    ) {
        val mvs = entry.multiValues
        out["toxic_parts"] = mvs.filterIsInstance<PlantMultiValue.Toxic>().joinToString("|") { it.part.id }
        out["plant_roles"] = mvs.filterIsInstance<PlantMultiValue.Role>().joinToString("|") { it.role.id }
        out["food_production_categories"] = mvs.filterIsInstance<PlantMultiValue.FoodProduction>().joinToString("|") { it.category.id }
        out["growth_habits"] = mvs.filterIsInstance<PlantMultiValue.Habit>().joinToString("|") { it.habit.id }
        out["root_behaviours"] = mvs.filterIsInstance<PlantMultiValue.Root>().joinToString("|") { it.behaviour.id }
        out["growing_methods"] = mvs.filterIsInstance<PlantMultiValue.Growing>().joinToString("|") { it.method.id }
        out["propagation_methods"] = mvs.filterIsInstance<PlantMultiValue.Propagation>().joinToString("|") { it.method.id }
        out["planting_stock"] = mvs.filterIsInstance<PlantMultiValue.Stock>().joinToString("|") { it.stock.id }
        out["water_requirement"] =
            mvs
                .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
                .firstOrNull()
                ?.requirement
                ?.id
                .orEmpty()
        out["preferred_soils"] = mvs.filterIsInstance<PlantMultiValue.PreferredSoil>().joinToString("|") { it.texture.id }
        out["soil_drainage"] = mvs.filterIsInstance<PlantMultiValue.SoilDrainagePreference>().joinToString("|") { it.drainage.id }
        out["rotation_group"] =
            mvs
                .filterIsInstance<PlantMultiValue.Rotation>()
                .firstOrNull()
                ?.rotationGroupId
                .orEmpty()
        out["preservation_methods"] = mvs.filterIsInstance<PlantMultiValue.Preservation>().joinToString("|") { it.method.id }
        out["support_types"] = mvs.filterIsInstance<PlantMultiValue.Support>().joinToString("|") { it.supportType.id }
    }

    private fun putPlantMetricsAndCalendar(
        entry: PlantPackEntry,
        out: MutableMap<String, String>,
    ) {
        val facts = entry.numericFacts.associateBy { it.factKind }
        facts[PlantNumericFactKind.SPACING]?.let {
            out["spacing_cm"] = it.typicalValue?.toString().orEmpty()
            out["spacing_min_cm"] = it.minValue?.toString().orEmpty()
            out["spacing_max_cm"] = it.maxValue?.toString().orEmpty()
        }
        out["row_spacing_cm"] = facts[PlantNumericFactKind.ROW_SPACING]?.typicalValue?.toString().orEmpty()
        facts[PlantNumericFactKind.MATURE_HEIGHT]?.let {
            out["mature_height_cm"] = it.typicalValue?.toString().orEmpty()
            out["mature_height_min_cm"] = it.minValue?.toString().orEmpty()
            out["mature_height_max_cm"] = it.maxValue?.toString().orEmpty()
        }
        out["mature_width_cm"] = facts[PlantNumericFactKind.MATURE_WIDTH]?.typicalValue?.toString().orEmpty()
        out["seed_depth_cm"] = facts[PlantNumericFactKind.SEED_DEPTH]?.typicalValue?.toString().orEmpty()
        facts[PlantNumericFactKind.PREFERRED_PH]?.let {
            out["preferred_ph_min"] = it.minValue?.toString().orEmpty()
            out["preferred_ph_max"] = it.maxValue?.toString().orEmpty()
        }
        facts[PlantNumericFactKind.DAYS_TO_MATURITY]?.let {
            out["days_to_maturity_min"] =
                it.minValue
                    ?.toInt()
                    ?.toString()
                    .orEmpty()
            out["days_to_maturity_max"] =
                it.maxValue
                    ?.toInt()
                    ?.toString()
                    .orEmpty()
            out["days_to_maturity_typical"] =
                it.typicalValue
                    ?.toInt()
                    ?.toString()
                    .orEmpty()
        }
        putTemporal(entry, out)
    }

    private fun putTemporal(
        entry: PlantPackEntry,
        out: MutableMap<String, String>,
    ) {
        val temporal = entry.temporalFacts.associateBy { it.factKind }
        val sow = temporal[PlantTemporalFactKind.SOWING_PERIOD]
        val transplant = temporal[PlantTemporalFactKind.TRANSPLANTING_PERIOD]
        val harv = temporal[PlantTemporalFactKind.HARVEST_PERIOD]
        val contextSource = sow ?: transplant ?: harv
        out["hemisphere"] = contextSource?.hemisphere?.id.orEmpty()
        out["geographic_scope"] = contextSource?.geographicScope?.id.orEmpty()
        out["sowing_start_month"] = sow?.startMonth?.toString().orEmpty()
        out["sowing_end_month"] = sow?.endMonth?.toString().orEmpty()
        out["sowing_season"] = sow?.season?.id.orEmpty()
        out["transplanting_start_month"] = transplant?.startMonth?.toString().orEmpty()
        out["transplanting_end_month"] = transplant?.endMonth?.toString().orEmpty()
        out["transplanting_season"] = transplant?.season?.id.orEmpty()
        out["harvest_start_month"] = harv?.startMonth?.toString().orEmpty()
        out["harvest_end_month"] = harv?.endMonth?.toString().orEmpty()
        out["harvest_season"] = harv?.season?.id.orEmpty()
    }

    private fun putPlantNotes(
        entry: PlantPackEntry,
        out: MutableMap<String, String>,
    ) {
        val byKind = entry.notes.associateBy { it.noteKind }
        out["culinary_uses"] = byKind[PlantNoteKind.CULINARY_USES]?.text.orEmpty()
        out["watering_notes"] = byKind[PlantNoteKind.WATERING]?.text.orEmpty()
        out["safety_notes"] = byKind[PlantNoteKind.SAFETY_NOTES]?.text.orEmpty()
        out["regional_notes"] = byKind[PlantNoteKind.REGIONAL_NOTES]?.text.orEmpty()
        out["notes"] = byKind[PlantNoteKind.OTHER_MAINTENANCE]?.text.orEmpty()
    }

    private fun serializeCultivarMap(
        cultivar: Cultivar,
        override: CultivarTraitOverride?,
    ): Map<String, String> =
        mapOf(
            "row_type" to "cultivar",
            "id" to cultivar.id,
            "parent_plant" to cultivar.plantId,
            "canonical_name" to cultivar.name,
            "description" to cultivar.description.orEmpty(),
            "icon_key" to cultivar.iconKey.orEmpty(),
            "light_requirement" to override?.lightRequirement?.id.orEmpty(),
            "frost_sensitivity" to override?.frostSensitivity?.id.orEmpty(),
            "container_suitable" to override?.containerSuitable?.toString().orEmpty(),
            "growth_habits" to override?.growthHabit?.id.orEmpty(),
            "spacing_cm" to override?.spacingCm?.toString().orEmpty(),
            "mature_height_cm" to override?.matureHeightCm?.toString().orEmpty(),
            "mature_width_cm" to override?.matureWidthCm?.toString().orEmpty(),
            "days_to_maturity_min" to override?.daysToMaturityMin?.toString().orEmpty(),
            "days_to_maturity_max" to override?.daysToMaturityMax?.toString().orEmpty(),
            "days_to_maturity_typical" to override?.daysToMaturityTypical?.toString().orEmpty(),
            "disease_resistance_notes" to override?.diseaseResistanceNotes.orEmpty(),
            "notes" to cultivar.notes.orEmpty(),
        )

    private fun escapeCsvField(field: String): String {
        val safeField = neutralizeFormulaPrefix(field)
        val needsQuotes =
            safeField.contains(',') || safeField.contains('"') || safeField.contains('\n') || safeField.contains('\r')
        return if (needsQuotes) "\"${safeField.replace("\"", "\"\"")}\"" else safeField
    }

    private fun neutralizeFormulaPrefix(field: String): String {
        if (field.isEmpty()) return field
        val first = field[0]
        val isDangerousPrefix =
            first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r'
        if (!isDangerousPrefix) return field
        if ((first == '-' || first == '+') && field.toDoubleOrNull()?.isFinite() == true) return field
        return "'$field"
    }
}
