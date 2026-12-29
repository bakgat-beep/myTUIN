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
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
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
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RootBehaviour
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.SupportType
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValidator
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

private typealias MultiValueFactory = (
    plantId: String,
    valueId: String,
    notes: String?,
    path: String,
    issues: MutableList<ValidationIssue>,
) -> PlantMultiValue?

/**
 * Shared JSON decoders for Plant knowledge models using [VocabularyValidator]
 * to verify all controlled vocabulary IDs explicitly.
 */
@Suppress("TooManyFunctions")
internal object PlantJsonDecoder {
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12
    private const val MIN_DAY = 1
    private const val MAX_DAY = 31

    fun parsePlant(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        fallbackOrigin: DataOrigin = DataOrigin.USER_IMPORTED,
    ): Plant? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val canonicalName = BackupParseHelpers.reqString(obj, "canonicalName", path, issues)
        val status =
            validateVocab(obj.fields["status"].asStringOrNull() ?: RecordStatus.ACTIVE.id, RecordStatus.entries, "$path.status", issues)
                ?: RecordStatus.ACTIVE
        val origin =
            validateOptionalVocab(obj, "dataOrigin", path, DataOrigin.entries, issues) ?: fallbackOrigin
        val plantTraits = parsePlantTraits(obj, path, issues)
        return if (id == null || canonicalName == null) {
            null
        } else {
            Plant(
                id = id,
                canonicalName = canonicalName,
                scientificName = obj.fields["scientificName"].asStringOrNull(),
                genus = obj.fields["genus"].asStringOrNull(),
                species = obj.fields["species"].asStringOrNull(),
                family = obj.fields["family"].asStringOrNull(),
                lifecycle = validateOptionalVocab(obj, "lifecycle", path, PlantLifecycle.entries, issues),
                description = obj.fields["description"].asStringOrNull(),
                status = status,
                createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
                updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
                growthRate = plantTraits.growthRate,
                supportRequirement = plantTraits.supportRequirement,
                lightRequirement = plantTraits.lightRequirement,
                shadeTolerance = plantTraits.shadeTolerance,
                temperatureClass = plantTraits.temperatureClass,
                frostSensitivity = plantTraits.frostSensitivity,
                heatTolerance = plantTraits.heatTolerance,
                droughtTolerance = plantTraits.droughtTolerance,
                salinityTolerance = plantTraits.salinityTolerance,
                waterloggingTolerance = plantTraits.waterloggingTolerance,
                maturity = plantTraits.maturity,
                maintenanceDemand = plantTraits.maintenanceDemand,
                pollinationRequirement = plantTraits.pollinationRequirement,
                containerSuitable = obj.fields["containerSuitable"].asBooleanOrNull(),
                fertilityRequirement = plantTraits.fertilityRequirement,
                toxicity = plantTraits.toxicity,
                dataOrigin = origin,
                packId = obj.fields["packId"].asStringOrNull(),
                packVersion = obj.fields["packVersion"].asStringOrNull(),
                iconKey = obj.fields["iconKey"].asStringOrNull(),
            )
        }
    }

    private data class DecodedTraits(
        val growthRate: GrowthRate?,
        val supportRequirement: SupportRequirement?,
        val lightRequirement: LightRequirement?,
        val shadeTolerance: ShadeTolerance?,
        val temperatureClass: TemperatureClass?,
        val frostSensitivity: FrostSensitivity?,
        val heatTolerance: HeatTolerance?,
        val droughtTolerance: DroughtTolerance?,
        val salinityTolerance: SalinityTolerance?,
        val waterloggingTolerance: WaterloggingTolerance?,
        val maturity: MaturityClassification?,
        val maintenanceDemand: MaintenanceDemand?,
        val pollinationRequirement: PollinationRequirement?,
        val fertilityRequirement: FertilityRequirement?,
        val toxicity: Toxicity?,
    )

    private fun parsePlantTraits(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): DecodedTraits =
        DecodedTraits(
            growthRate = validateOptionalVocab(obj, "growthRate", path, GrowthRate.entries, issues),
            supportRequirement = validateOptionalVocab(obj, "supportRequirement", path, SupportRequirement.entries, issues),
            lightRequirement = validateOptionalVocab(obj, "lightRequirement", path, LightRequirement.entries, issues),
            shadeTolerance = validateOptionalVocab(obj, "shadeTolerance", path, ShadeTolerance.entries, issues),
            temperatureClass = validateOptionalVocab(obj, "temperatureClass", path, TemperatureClass.entries, issues),
            frostSensitivity = validateOptionalVocab(obj, "frostSensitivity", path, FrostSensitivity.entries, issues),
            heatTolerance = validateOptionalVocab(obj, "heatTolerance", path, HeatTolerance.entries, issues),
            droughtTolerance = validateOptionalVocab(obj, "droughtTolerance", path, DroughtTolerance.entries, issues),
            salinityTolerance = validateOptionalVocab(obj, "salinityTolerance", path, SalinityTolerance.entries, issues),
            waterloggingTolerance = validateOptionalVocab(obj, "waterloggingTolerance", path, WaterloggingTolerance.entries, issues),
            maturity = validateOptionalVocab(obj, "maturity", path, MaturityClassification.entries, issues),
            maintenanceDemand = validateOptionalVocab(obj, "maintenanceDemand", path, MaintenanceDemand.entries, issues),
            pollinationRequirement = validateOptionalVocab(obj, "pollinationRequirement", path, PollinationRequirement.entries, issues),
            fertilityRequirement = validateOptionalVocab(obj, "fertilityRequirement", path, FertilityRequirement.entries, issues),
            toxicity = validateOptionalVocab(obj, "toxicity", path, Toxicity.entries, issues),
        )

    fun parseAlias(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantAlias? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val alias = BackupParseHelpers.reqString(obj, "alias", path, issues)
        val rawType = obj.fields["aliasType"].asStringOrNull() ?: PlantAliasType.COMMON_NAME.id
        val aliasType = validateVocab(rawType, PlantAliasType.entries, "$path.aliasType", issues)
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Alias is missing plantId.")
        }
        return if (plantId.isNullOrBlank() || alias == null || aliasType == null) {
            null
        } else {
            PlantAlias(
                id = obj.fields["id"].asStringOrNull() ?: "",
                plantId = plantId,
                alias = alias,
                aliasType = aliasType,
                language = obj.fields["language"].asStringOrNull(),
            )
        }
    }

    fun parseCultivar(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
        fallbackOrigin: DataOrigin = DataOrigin.USER_IMPORTED,
    ): Cultivar? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val rawStatus = obj.fields["status"].asStringOrNull() ?: RecordStatus.ACTIVE.id
        val status = validateVocab(rawStatus, RecordStatus.entries, "$path.status", issues)
        val origin = validateOptionalVocab(obj, "dataOrigin", path, DataOrigin.entries, issues) ?: fallbackOrigin
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Cultivar is missing plantId.")
        }
        val missingCore = id == null || name == null || status == null
        return if (missingCore || plantId.isNullOrBlank()) {
            null
        } else {
            Cultivar(
                id = id,
                plantId = plantId,
                name = name,
                description = obj.fields["description"].asStringOrNull(),
                notes = obj.fields["notes"].asStringOrNull(),
                status = status,
                createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
                updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
                dataOrigin = origin,
                packId = obj.fields["packId"].asStringOrNull(),
                iconKey = obj.fields["iconKey"].asStringOrNull(),
            )
        }
    }

    fun parseCultivarOverride(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultCultivarId: String? = null,
        fallbackOrigin: DataOrigin = DataOrigin.USER_IMPORTED,
    ): CultivarTraitOverride? {
        val cultivarId = obj.fields["cultivarId"].asStringOrNull() ?: defaultCultivarId
        if (cultivarId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.cultivarId", "Cultivar override requires cultivarId.")
            return null
        }
        val minDays = validatePositiveInt(obj, "daysToMaturityMin", path, issues)
        val maxDays = validatePositiveInt(obj, "daysToMaturityMax", path, issues)
        val typicalDays = validatePositiveInt(obj, "daysToMaturityTypical", path, issues)
        if (minDays != null && maxDays != null && minDays > maxDays) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.daysToMaturityMin", "daysToMaturityMin cannot exceed daysToMaturityMax.")
        }
        return CultivarTraitOverride(
            cultivarId = cultivarId,
            daysToMaturityMin = minDays,
            daysToMaturityMax = maxDays,
            daysToMaturityTypical = typicalDays,
            spacingCm = validateNonNegativeDouble(obj, "spacingCm", path, issues),
            matureHeightCm = validateNonNegativeDouble(obj, "matureHeightCm", path, issues),
            matureWidthCm = validateNonNegativeDouble(obj, "matureWidthCm", path, issues),
            frostSensitivity = validateOptionalVocab(obj, "frostSensitivity", path, FrostSensitivity.entries, issues),
            lightRequirement = validateOptionalVocab(obj, "lightRequirement", path, LightRequirement.entries, issues),
            growthHabit = validateOptionalVocab(obj, "growthHabit", path, GrowthHabit.entries, issues),
            containerSuitable = obj.fields["containerSuitable"].asBooleanOrNull(),
            diseaseResistanceNotes = obj.fields["diseaseResistanceNotes"].asStringOrNull(),
            dataOrigin = validateOptionalVocab(obj, "dataOrigin", path, DataOrigin.entries, issues) ?: fallbackOrigin,
        )
    }

    private fun validatePositiveInt(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        val value = obj.fields[key].asIntOrNull()
        if (value != null && value <= 0) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.$key", "Value $value must be a positive integer.")
        }
        return value
    }

    private fun validateNonNegativeDouble(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Double? {
        val value = obj.fields[key].asDoubleOrNull()
        if (value != null && (!value.isFinite() || value < 0.0)) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.$key", "Value $value must be a non-negative finite number.")
        }
        return value
    }

    fun parseMultiValue(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantMultiValue? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val kindId = BackupParseHelpers.reqString(obj, "kind", path, issues)
        val valueId = BackupParseHelpers.reqString(obj, "valueId", path, issues)
        val kind = kindId?.let { validateVocab(it, PlantMultiValueKind.entries, "$path.kind", issues) }
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Multi-value entry is missing plantId.")
        }
        return if (!plantId.isNullOrBlank() && kind != null && valueId != null) {
            buildMultiValue(plantId, kind, valueId, obj.fields["notes"].asStringOrNull(), "$path.valueId", issues)
        } else {
            null
        }
    }

    private val multiValueFactories: Map<PlantMultiValueKind, MultiValueFactory> =
        mapOf(
            PlantMultiValueKind.PLANT_ROLE to { pid, vid, notes, path, issues ->
                validateVocab(vid, PlantRole.entries, path, issues)?.let { PlantMultiValue.Role(pid, it, notes) }
            },
            PlantMultiValueKind.FOOD_PRODUCTION_CATEGORY to { pid, vid, notes, path, issues ->
                validateVocab(vid, FoodProductionCategory.entries, path, issues)?.let { PlantMultiValue.FoodProduction(pid, it, notes) }
            },
            PlantMultiValueKind.GROWTH_HABIT to { pid, vid, notes, path, issues ->
                validateVocab(vid, GrowthHabit.entries, path, issues)?.let { PlantMultiValue.Habit(pid, it, notes) }
            },
            PlantMultiValueKind.ROOT_BEHAVIOUR to { pid, vid, notes, path, issues ->
                validateVocab(vid, RootBehaviour.entries, path, issues)?.let { PlantMultiValue.Root(pid, it, notes) }
            },
            PlantMultiValueKind.GROWING_METHOD to { pid, vid, notes, path, issues ->
                validateVocab(vid, GrowingMethod.entries, path, issues)?.let { PlantMultiValue.Growing(pid, it, notes) }
            },
            PlantMultiValueKind.PROPAGATION_METHOD to { pid, vid, notes, path, issues ->
                validateVocab(vid, PropagationMethod.entries, path, issues)?.let { PlantMultiValue.Propagation(pid, it, notes) }
            },
            PlantMultiValueKind.PLANTING_STOCK to { pid, vid, notes, path, issues ->
                validateVocab(vid, PlantingStockType.entries, path, issues)?.let { PlantMultiValue.Stock(pid, it, notes) }
            },
            PlantMultiValueKind.WATER_REQUIREMENT to { pid, vid, notes, path, issues ->
                validateVocab(vid, WaterRequirement.entries, path, issues)?.let { PlantMultiValue.WaterRequirementLevel(pid, it, notes) }
            },
            PlantMultiValueKind.PREFERRED_SOIL to { pid, vid, notes, path, issues ->
                validateVocab(vid, SoilTexture.entries, path, issues)?.let { PlantMultiValue.PreferredSoil(pid, it, notes) }
            },
            PlantMultiValueKind.SOIL_DRAINAGE to { pid, vid, notes, path, issues ->
                validateVocab(vid, SoilDrainage.entries, path, issues)?.let { PlantMultiValue.SoilDrainagePreference(pid, it, notes) }
            },
            PlantMultiValueKind.ROTATION_GROUP to { pid, vid, notes, _, _ ->
                PlantMultiValue.Rotation(pid, vid, notes)
            },
            PlantMultiValueKind.TOXIC_PART to { pid, vid, notes, path, issues ->
                validateVocab(vid, ToxicPart.entries, path, issues)?.let { PlantMultiValue.Toxic(pid, it, notes) }
            },
            PlantMultiValueKind.PRESERVATION_METHOD to { pid, vid, notes, path, issues ->
                validateVocab(vid, PreservationMethod.entries, path, issues)?.let { PlantMultiValue.Preservation(pid, it, notes) }
            },
            PlantMultiValueKind.SUPPORT_TYPE to { pid, vid, notes, path, issues ->
                validateVocab(vid, SupportType.entries, path, issues)?.let { PlantMultiValue.Support(pid, it, notes) }
            },
        )

    fun buildMultiValue(
        plantId: String,
        kind: PlantMultiValueKind,
        valueId: String,
        notes: String?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): PlantMultiValue? = multiValueFactories[kind]?.invoke(plantId, valueId, notes, path, issues)

    fun parseNumericFact(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantNumericFact? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val kindId = BackupParseHelpers.reqString(obj, "factKind", path, issues)
        val kind = kindId?.let { validateVocab(it, PlantNumericFactKind.entries, "$path.factKind", issues) }
        val minVal = obj.fields["minValue"].asDoubleOrNull()
        val maxVal = obj.fields["maxValue"].asDoubleOrNull()
        val typicalVal = obj.fields["typicalValue"].asDoubleOrNull()
        val unit = validateOptionalVocab(obj, "unit", path, QuantityUnit.entries, issues)
        val valid = validateNumericBounds(plantId, minVal, maxVal, typicalVal, path, issues)
        return if (valid && !plantId.isNullOrBlank() && kind != null) {
            PlantNumericFact(plantId, kind, minVal, maxVal, typicalVal, unit, obj.fields["notes"].asStringOrNull())
        } else {
            null
        }
    }

    private fun validateNumericBounds(
        plantId: String?,
        minVal: Double?,
        maxVal: Double?,
        typicalVal: Double?,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Boolean {
        var valid = true
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Numeric fact missing plantId.")
            valid = false
        }
        if (minVal == null && maxVal == null && typicalVal == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Numeric fact requires at least one of min/max/typical.")
            valid = false
        }
        if (minVal != null && maxVal != null && minVal > maxVal) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.minValue", "minValue cannot exceed maxValue.")
            valid = false
        }
        return valid
    }

    fun parseTemporalFact(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantTemporalFact? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val kindId = BackupParseHelpers.reqString(obj, "factKind", path, issues) ?: return null
        val kind = validateVocab(kindId, PlantTemporalFactKind.entries, "$path.factKind", issues) ?: return null
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Temporal fact missing plantId.")
            return null
        }
        val startMonth = validateBound(obj.fields["startMonth"].asIntOrNull(), MIN_MONTH, MAX_MONTH, "$path.startMonth", issues)
        val endMonth = validateBound(obj.fields["endMonth"].asIntOrNull(), MIN_MONTH, MAX_MONTH, "$path.endMonth", issues)
        val startDay = validateBound(obj.fields["startDay"].asIntOrNull(), MIN_DAY, MAX_DAY, "$path.startDay", issues)
        val endDay = validateBound(obj.fields["endDay"].asIntOrNull(), MIN_DAY, MAX_DAY, "$path.endDay", issues)
        if (startDay != null && startMonth == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.startDay", "startDay requires startMonth.")
        }
        if (endDay != null && endMonth == null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.endDay", "endDay requires endMonth.")
        }
        return PlantTemporalFact(
            plantId = plantId,
            factKind = kind,
            startMonth = startMonth,
            startDay = startDay,
            endMonth = endMonth,
            endDay = endDay,
            season = validateOptionalVocab(obj, "season", path, Season.entries, issues),
            hemisphere = validateOptionalVocab(obj, "hemisphere", path, Hemisphere.entries, issues),
            geographicScope = validateOptionalVocab(obj, "geographicScope", path, GeographicScope.entries, issues),
            notes = obj.fields["notes"].asStringOrNull(),
        )
    }

    fun parseNote(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
        defaultPlantId: String? = null,
    ): PlantNote? {
        val plantId = obj.fields["plantId"].asStringOrNull() ?: defaultPlantId
        val kindId = BackupParseHelpers.reqString(obj, "noteKind", path, issues)
        val kind = kindId?.let { validateVocab(it, PlantNoteKind.entries, "$path.noteKind", issues) }
        val text = BackupParseHelpers.reqString(obj, "text", path, issues)
        if (plantId.isNullOrBlank()) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.plantId", "Note is missing plantId.")
        }
        return if (!plantId.isNullOrBlank() && kind != null && text != null) {
            PlantNote(plantId = plantId, noteKind = kind, text = text)
        } else {
            null
        }
    }

    fun parseRotationGroup(
        obj: JsonValue.JsonObject,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): RotationGroup? {
        val id = BackupParseHelpers.reqString(obj, "id", path, issues)
        val name = BackupParseHelpers.reqString(obj, "name", path, issues)
        val groupType =
            BackupParseHelpers.reqVocabField(obj, "groupType", path, RotationGroupType::fromId, issues)
        val status =
            validateVocab(obj.fields["status"].asStringOrNull() ?: RecordStatus.ACTIVE.id, RecordStatus.entries, "$path.status", issues)
        val gardenId = obj.fields["gardenId"].asStringOrNull()
        if (groupType == RotationGroupType.SYSTEM && gardenId != null) {
            issues += ValidationIssue(IssueSeverity.ERROR, "$path.gardenId", "System rotation group must have null gardenId.")
            return null
        }
        if (groupType == RotationGroupType.USER_DEFINED && gardenId.isNullOrBlank()) {
            issues +=
                ValidationIssue(IssueSeverity.ERROR, "$path.gardenId", "User-defined rotation group requires gardenId.")
            return null
        }
        return buildRotationGroup(id, name, groupType, status, gardenId, obj)
    }

    @Suppress("LongParameterList")
    private fun buildRotationGroup(
        id: String?,
        name: String?,
        groupType: RotationGroupType?,
        status: RecordStatus?,
        gardenId: String?,
        obj: JsonValue.JsonObject,
    ): RotationGroup? {
        if (id == null || name == null) return null
        if (groupType == null || status == null) return null
        return RotationGroup(
            id = id,
            name = name,
            groupType = groupType,
            status = status,
            gardenId = gardenId,
            description = obj.fields["description"].asStringOrNull(),
            createdAt = obj.fields["createdAt"].asLongOrNull() ?: 0L,
            updatedAt = obj.fields["updatedAt"].asLongOrNull() ?: 0L,
        )
    }

    private fun validateBound(
        value: Int?,
        min: Int,
        max: Int,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): Int? {
        if (value != null && value !in min..max) {
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Value $value must be between $min and $max.")
        }
        return value
    }

    private fun <T> validateOptionalVocab(
        obj: JsonValue.JsonObject,
        key: String,
        path: String,
        entries: List<T>,
        issues: MutableList<ValidationIssue>,
    ): T? where T : Enum<T>, T : VocabularyValue {
        val raw = obj.fields[key].asStringOrNull() ?: return null
        return validateVocab(raw, entries, "$path.$key", issues)
    }

    fun <T> validateVocab(
        rawId: String,
        entries: List<T>,
        path: String,
        issues: MutableList<ValidationIssue>,
    ): T? where T : Enum<T>, T : VocabularyValue {
        if (!VocabularyValidator.isValid(entries, rawId)) {
            val expected = entries.joinToString(", ") { it.id }
            issues += ValidationIssue(IssueSeverity.ERROR, path, "Invalid value '$rawId'. Expected one of: $expected.")
            return null
        }
        return entries.firstOrNull { it.id == rawId }
    }
}
