package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind

/**
 * Shared JSON encoders for Plant knowledge entities, reused by both
 * [PlantPackSerializer] and [GardenBackupSerializer].
 */
internal object PlantJsonEncoder {
    fun encodePlant(p: Plant): JsonValue =
        jsonObj(
            "id" to p.id.toJson(),
            "canonicalName" to p.canonicalName.toJson(),
            "scientificName" to p.scientificName.toJson(),
            "genus" to p.genus.toJson(),
            "species" to p.species.toJson(),
            "family" to p.family.toJson(),
            "lifecycle" to p.lifecycle?.id.toJson(),
            "description" to p.description.toJson(),
            "status" to p.status.id.toJson(),
            "createdAt" to p.createdAt.toJson(),
            "updatedAt" to p.updatedAt.toJson(),
            "growthRate" to p.growthRate?.id.toJson(),
            "supportRequirement" to p.supportRequirement?.id.toJson(),
            "lightRequirement" to p.lightRequirement?.id.toJson(),
            "shadeTolerance" to p.shadeTolerance?.id.toJson(),
            "temperatureClass" to p.temperatureClass?.id.toJson(),
            "frostSensitivity" to p.frostSensitivity?.id.toJson(),
            "heatTolerance" to p.heatTolerance?.id.toJson(),
            "droughtTolerance" to p.droughtTolerance?.id.toJson(),
            "salinityTolerance" to p.salinityTolerance?.id.toJson(),
            "waterloggingTolerance" to p.waterloggingTolerance?.id.toJson(),
            "maturity" to p.maturity?.id.toJson(),
            "maintenanceDemand" to p.maintenanceDemand?.id.toJson(),
            "pollinationRequirement" to p.pollinationRequirement?.id.toJson(),
            "containerSuitable" to p.containerSuitable.toJson(),
            "fertilityRequirement" to p.fertilityRequirement?.id.toJson(),
            "toxicity" to p.toxicity?.id.toJson(),
            "dataOrigin" to p.dataOrigin.id.toJson(),
            "packId" to p.packId.toJson(),
            "packVersion" to p.packVersion.toJson(),
            "iconKey" to p.iconKey.toJson(),
        )

    fun encodeAlias(a: PlantAlias): JsonValue =
        jsonObj(
            "id" to a.id.toJson(),
            "plantId" to a.plantId.toJson(),
            "alias" to a.alias.toJson(),
            "aliasType" to a.aliasType.id.toJson(),
            "language" to a.language.toJson(),
        )

    fun encodeCultivar(c: Cultivar): JsonValue =
        jsonObj(
            "id" to c.id.toJson(),
            "plantId" to c.plantId.toJson(),
            "name" to c.name.toJson(),
            "description" to c.description.toJson(),
            "notes" to c.notes.toJson(),
            "status" to c.status.id.toJson(),
            "createdAt" to c.createdAt.toJson(),
            "updatedAt" to c.updatedAt.toJson(),
            "dataOrigin" to c.dataOrigin.id.toJson(),
            "packId" to c.packId.toJson(),
            "iconKey" to c.iconKey.toJson(),
        )

    fun encodeCultivarOverride(o: CultivarTraitOverride): JsonValue =
        jsonObj(
            "cultivarId" to o.cultivarId.toJson(),
            "daysToMaturityMin" to o.daysToMaturityMin.toJson(),
            "daysToMaturityMax" to o.daysToMaturityMax.toJson(),
            "daysToMaturityTypical" to o.daysToMaturityTypical.toJson(),
            "spacingCm" to o.spacingCm.toJson(),
            "matureHeightCm" to o.matureHeightCm.toJson(),
            "matureWidthCm" to o.matureWidthCm.toJson(),
            "frostSensitivity" to o.frostSensitivity?.id.toJson(),
            "lightRequirement" to o.lightRequirement?.id.toJson(),
            "growthHabit" to o.growthHabit?.id.toJson(),
            "containerSuitable" to o.containerSuitable.toJson(),
            "diseaseResistanceNotes" to o.diseaseResistanceNotes.toJson(),
            "dataOrigin" to o.dataOrigin.id.toJson(),
        )

    fun encodeMultiValue(v: PlantMultiValue): JsonValue {
        val (kind, valueId) = kindAndIdOf(v)
        return jsonObj(
            "plantId" to v.plantId.toJson(),
            "kind" to kind.id.toJson(),
            "valueId" to valueId.toJson(),
            "notes" to v.notes.toJson(),
        )
    }

    fun encodeNumericFact(f: PlantNumericFact): JsonValue =
        jsonObj(
            "plantId" to f.plantId.toJson(),
            "factKind" to f.factKind.id.toJson(),
            "minValue" to f.minValue.toJson(),
            "maxValue" to f.maxValue.toJson(),
            "typicalValue" to f.typicalValue.toJson(),
            "unit" to f.unit?.id.toJson(),
            "notes" to f.notes.toJson(),
        )

    fun encodeTemporalFact(f: PlantTemporalFact): JsonValue =
        jsonObj(
            "plantId" to f.plantId.toJson(),
            "factKind" to f.factKind.id.toJson(),
            "startMonth" to f.startMonth.toJson(),
            "startDay" to f.startDay.toJson(),
            "endMonth" to f.endMonth.toJson(),
            "endDay" to f.endDay.toJson(),
            "season" to f.season?.id.toJson(),
            "hemisphere" to f.hemisphere?.id.toJson(),
            "geographicScope" to f.geographicScope?.id.toJson(),
            "notes" to f.notes.toJson(),
        )

    fun encodeNote(n: PlantNote): JsonValue =
        jsonObj(
            "plantId" to n.plantId.toJson(),
            "noteKind" to n.noteKind.id.toJson(),
            "text" to n.text.toJson(),
        )

    fun encodeRotationGroup(g: RotationGroup): JsonValue =
        jsonObj(
            "id" to g.id.toJson(),
            "name" to g.name.toJson(),
            "groupType" to g.groupType.id.toJson(),
            "status" to g.status.id.toJson(),
            "gardenId" to g.gardenId.toJson(),
            "description" to g.description.toJson(),
            "createdAt" to g.createdAt.toJson(),
            "updatedAt" to g.updatedAt.toJson(),
        )

    private fun kindAndIdOf(v: PlantMultiValue): Pair<PlantMultiValueKind, String> = primaryKindAndId(v) ?: secondaryKindAndId(v)

    private fun primaryKindAndId(v: PlantMultiValue): Pair<PlantMultiValueKind, String>? =
        when (v) {
            is PlantMultiValue.Role -> PlantMultiValueKind.PLANT_ROLE to v.role.id
            is PlantMultiValue.FoodProduction -> PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY to v.category.id
            is PlantMultiValue.Habit -> PlantMultiValueKind.GROWTH_HABIT to v.habit.id
            is PlantMultiValue.Root -> PlantMultiValueKind.ROOT_BEHAVIOUR to v.behaviour.id
            is PlantMultiValue.Growing -> PlantMultiValueKind.GROWING_METHOD to v.method.id
            is PlantMultiValue.Propagation -> PlantMultiValueKind.PROPAGATION_METHOD to v.method.id
            is PlantMultiValue.Stock -> PlantMultiValueKind.PLANTING_STOCK to v.stock.id
            else -> null
        }

    private fun secondaryKindAndId(v: PlantMultiValue): Pair<PlantMultiValueKind, String> =
        when (v) {
            is PlantMultiValue.WaterRequirementLevel -> PlantMultiValueKind.WATER_REQUIREMENT to v.requirement.id
            is PlantMultiValue.PreferredSoil -> PlantMultiValueKind.PREFERRED_SOIL to v.texture.id
            is PlantMultiValue.SoilDrainagePreference -> PlantMultiValueKind.SOIL_DRAINAGE to v.drainage.id
            is PlantMultiValue.Rotation -> PlantMultiValueKind.ROTATION_GROUP to v.rotationGroupId
            is PlantMultiValue.Toxic -> PlantMultiValueKind.TOXIC_PART to v.part.id
            is PlantMultiValue.Preservation -> PlantMultiValueKind.PRESERVATION_METHOD to v.method.id
            is PlantMultiValue.Support -> PlantMultiValueKind.SUPPORT_TYPE to v.supportType.id
            else -> error("Unhandled PlantMultiValue subtype: $v")
        }
}
