package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.transfer.JsonValue
import com.mytuin.gardenplanner.domain.transfer.SimpleJson
import com.mytuin.gardenplanner.domain.transfer.asArrayOrNull
import com.mytuin.gardenplanner.domain.transfer.asBooleanOrNull
import com.mytuin.gardenplanner.domain.transfer.asObjectOrNull
import com.mytuin.gardenplanner.domain.transfer.asStringOrNull
import com.mytuin.gardenplanner.domain.transfer.toJson
import com.mytuin.gardenplanner.domain.transfer.toJsonArray
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture

/**
 * Canonical structured payload persisted in Observation.structuredValues so
 * downstream evaluators and Inbox scans read vocabulary values directly rather
 * than relying on English substring matching.
 */
data class ObservationStructuredValues(
    val lightCondition: LightRequirement? = null,
    val soilTexture: SoilTexture? = null,
    val soilDrainage: SoilDrainage? = null,
    val soilFertility: FertilityRequirement? = null,
    val frostRisk: Boolean? = null,
    val findings: List<String> = emptyList(),
) {
    fun isEmpty(): Boolean =
        lightCondition == null &&
            soilTexture == null &&
            soilDrainage == null &&
            soilFertility == null &&
            frostRisk == null &&
            findings.isEmpty()

    fun toJsonString(): String? {
        if (isEmpty()) return null
        val fields = linkedMapOf<String, JsonValue>()
        lightCondition?.let { fields[KEY_LIGHT_CONDITION] = it.id.toJson() }
        soilTexture?.let { fields[KEY_SOIL_TEXTURE] = it.id.toJson() }
        soilDrainage?.let { fields[KEY_SOIL_DRAINAGE] = it.id.toJson() }
        soilFertility?.let { fields[KEY_SOIL_FERTILITY] = it.id.toJson() }
        frostRisk?.let { fields[KEY_FROST_RISK] = it.toJson() }
        if (findings.isNotEmpty()) {
            fields[KEY_FINDINGS] = findings.toJsonArray { it.toJson() }
        }
        return SimpleJson.encode(JsonValue.JsonObject(fields), pretty = false)
    }

    companion object {
        private const val KEY_LIGHT_CONDITION = "light_condition"
        private const val KEY_SOIL_TEXTURE = "soil_texture"
        private const val KEY_SOIL_DRAINAGE = "soil_drainage"
        private const val KEY_SOIL_FERTILITY = "soil_fertility"
        private const val KEY_FROST_RISK = "frost_risk"
        private const val KEY_FINDINGS = "findings"

        fun fromJson(raw: String?): ObservationStructuredValues? {
            val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val obj =
                runCatching { SimpleJson.parse(trimmed).asObjectOrNull() }
                    .getOrNull() ?: return null
            val fields = obj.fields
            val parsed =
                ObservationStructuredValues(
                    lightCondition = fields[KEY_LIGHT_CONDITION].asStringOrNull()?.let { LightRequirement.fromId(it) },
                    soilTexture = fields[KEY_SOIL_TEXTURE].asStringOrNull()?.let { SoilTexture.fromId(it) },
                    soilDrainage = fields[KEY_SOIL_DRAINAGE].asStringOrNull()?.let { SoilDrainage.fromId(it) },
                    soilFertility = fields[KEY_SOIL_FERTILITY].asStringOrNull()?.let { FertilityRequirement.fromId(it) },
                    frostRisk = fields[KEY_FROST_RISK].asBooleanOrNull(),
                    findings =
                        fields[KEY_FINDINGS]
                            .asArrayOrNull()
                            ?.items
                            ?.mapNotNull { it.asStringOrNull() }
                            .orEmpty(),
                )
            return if (parsed.isEmpty()) null else parsed
        }
    }
}
