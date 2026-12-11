package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement

private val LIGHT_REQUIREMENT_LABELS: Map<LightRequirement, Int> =
    mapOf(
        LightRequirement.FULL_SUN to R.string.light_full_sun,
        LightRequirement.PARTIAL_SHADE to R.string.light_partial_shade,
        LightRequirement.FULL_SHADE to R.string.light_full_shade,
        LightRequirement.VARIABLE to R.string.light_variable,
        LightRequirement.UNKNOWN to R.string.light_unknown,
    )

private val PLANT_INSTANCE_LIFECYCLE_LABELS: Map<PlantInstanceLifecycle, Int> =
    mapOf(
        PlantInstanceLifecycle.PLANNED to R.string.plant_lifecycle_planned,
        PlantInstanceLifecycle.PLANTED to R.string.plant_lifecycle_planted,
        PlantInstanceLifecycle.ESTABLISHED to R.string.plant_lifecycle_established,
        PlantInstanceLifecycle.DORMANT to R.string.plant_lifecycle_dormant,
        PlantInstanceLifecycle.HARVESTED to R.string.plant_lifecycle_harvested,
        PlantInstanceLifecycle.REMOVED to R.string.plant_lifecycle_removed,
        PlantInstanceLifecycle.FAILED to R.string.plant_lifecycle_failed,
        PlantInstanceLifecycle.COMPLETED to R.string.plant_lifecycle_completed,
    )

private val PLANTING_STOCK_TYPE_LABELS: Map<PlantingStockType, Int> =
    mapOf(
        PlantingStockType.SEED to R.string.stock_type_seed,
        PlantingStockType.SEEDLING to R.string.stock_type_seedling,
        PlantingStockType.PLUG to R.string.stock_type_plug,
        PlantingStockType.BARE_ROOT to R.string.stock_type_bare_root,
        PlantingStockType.BULB to R.string.stock_type_bulb,
        PlantingStockType.TUBER to R.string.stock_type_tuber,
        PlantingStockType.RHIZOME to R.string.stock_type_rhizome,
        PlantingStockType.CUTTING to R.string.stock_type_cutting,
        PlantingStockType.DIVISION to R.string.stock_type_division,
        PlantingStockType.GRAFTED_PLANT to R.string.stock_type_grafted_plant,
        PlantingStockType.ESTABLISHED_PLANT to R.string.stock_type_established_plant,
        PlantingStockType.UNKNOWN to R.string.vocab_common_unknown,
    )

private val PLANT_LIFECYCLE_LABELS: Map<PlantLifecycle, Int> =
    mapOf(
        PlantLifecycle.ANNUAL to R.string.plant_life_annual,
        PlantLifecycle.BIENNIAL to R.string.plant_life_biennial,
        PlantLifecycle.PERENNIAL to R.string.plant_life_perennial,
        PlantLifecycle.UNKNOWN to R.string.vocab_common_unknown,
    )

private val TEMPERATURE_CLASS_LABELS: Map<TemperatureClass, Int> =
    mapOf(
        TemperatureClass.COOL_SEASON to R.string.temp_class_cool_season,
        TemperatureClass.WARM_SEASON to R.string.temp_class_warm_season,
        TemperatureClass.INTERMEDIATE to R.string.temp_class_intermediate,
        TemperatureClass.VARIABLE to R.string.temp_class_variable,
        TemperatureClass.UNKNOWN to R.string.vocab_common_unknown,
    )

private val FROST_SENSITIVITY_LABELS: Map<FrostSensitivity, Int> =
    mapOf(
        FrostSensitivity.VERY_SENSITIVE to R.string.frost_very_sensitive,
        FrostSensitivity.SENSITIVE to R.string.frost_sensitive,
        FrostSensitivity.MODERATELY_SENSITIVE to R.string.frost_moderately_sensitive,
        FrostSensitivity.TOLERANT to R.string.frost_tolerant,
        FrostSensitivity.VERY_TOLERANT to R.string.frost_very_tolerant,
        FrostSensitivity.UNKNOWN to R.string.vocab_common_unknown,
    )

private val WATER_REQUIREMENT_LABELS: Map<WaterRequirement, Int> =
    mapOf(
        WaterRequirement.VERY_LOW to R.string.water_req_very_low,
        WaterRequirement.LOW to R.string.water_req_low,
        WaterRequirement.MODERATE to R.string.water_req_moderate,
        WaterRequirement.HIGH to R.string.water_req_high,
        WaterRequirement.VERY_HIGH to R.string.water_req_very_high,
        WaterRequirement.UNKNOWN to R.string.vocab_common_unknown,
    )

private val SOIL_TEXTURE_LABELS: Map<SoilTexture, Int> =
    mapOf(
        SoilTexture.SAND to R.string.soil_tex_sand,
        SoilTexture.SANDY_LOAM to R.string.soil_tex_sandy_loam,
        SoilTexture.LOAM to R.string.soil_tex_loam,
        SoilTexture.SILT_LOAM to R.string.soil_tex_silt_loam,
        SoilTexture.SILT to R.string.soil_tex_silt,
        SoilTexture.CLAY_LOAM to R.string.soil_tex_clay_loam,
        SoilTexture.SANDY_CLAY to R.string.soil_tex_sandy_clay,
        SoilTexture.SILTY_CLAY to R.string.soil_tex_silty_clay,
        SoilTexture.CLAY to R.string.soil_tex_clay,
        SoilTexture.UNKNOWN to R.string.vocab_common_unknown,
    )

private val SOIL_DRAINAGE_LABELS: Map<SoilDrainage, Int> =
    mapOf(
        SoilDrainage.VERY_FAST to R.string.soil_drain_very_fast,
        SoilDrainage.FAST to R.string.soil_drain_fast,
        SoilDrainage.MODERATE to R.string.soil_drain_moderate,
        SoilDrainage.SLOW to R.string.soil_drain_slow,
        SoilDrainage.VERY_SLOW to R.string.soil_drain_very_slow,
        SoilDrainage.UNKNOWN to R.string.vocab_common_unknown,
    )

private val NUMERIC_FACT_KIND_LABELS: Map<PlantNumericFactKind, Int> =
    mapOf(
        PlantNumericFactKind.MATURE_HEIGHT to R.string.plant_num_mature_height,
        PlantNumericFactKind.MATURE_WIDTH to R.string.plant_num_mature_width,
        PlantNumericFactKind.ROOT_DEPTH to R.string.plant_num_root_depth,
        PlantNumericFactKind.MINIMUM_TEMPERATURE to R.string.plant_num_min_temp,
        PlantNumericFactKind.MAXIMUM_TEMPERATURE to R.string.plant_num_max_temp,
        PlantNumericFactKind.PREFERRED_PH to R.string.plant_num_preferred_ph,
        PlantNumericFactKind.SPACING to R.string.plant_num_spacing,
        PlantNumericFactKind.ROW_SPACING to R.string.plant_num_row_spacing,
        PlantNumericFactKind.SEED_DEPTH to R.string.plant_num_seed_depth,
        PlantNumericFactKind.GERMINATION_TEMPERATURE to R.string.plant_num_germ_temp,
        PlantNumericFactKind.GERMINATION_TIME to R.string.plant_num_germ_time,
        PlantNumericFactKind.DAYS_TO_MATURITY to R.string.plant_num_days_maturity,
        PlantNumericFactKind.YIELD to R.string.plant_num_yield,
        PlantNumericFactKind.CONTAINER_SIZE to R.string.plant_num_container_size,
        PlantNumericFactKind.HARVEST_FREQUENCY to R.string.plant_num_harvest_freq,
    )

private val TEMPORAL_FACT_KIND_LABELS: Map<PlantTemporalFactKind, Int> =
    mapOf(
        PlantTemporalFactKind.SOWING_PERIOD to R.string.plant_temp_sowing,
        PlantTemporalFactKind.TRANSPLANTING_PERIOD to R.string.plant_temp_transplanting,
        PlantTemporalFactKind.PLANTING_PERIOD to R.string.plant_temp_planting,
        PlantTemporalFactKind.FLOWERING_PERIOD to R.string.plant_temp_flowering,
        PlantTemporalFactKind.FRUITING_PERIOD to R.string.plant_temp_fruiting,
        PlantTemporalFactKind.HARVEST_PERIOD to R.string.plant_temp_harvest,
    )

private val PLANT_RELATIONSHIP_TYPE_LABELS: Map<PlantRelationshipType, Int> =
    mapOf(
        PlantRelationshipType.COMPANION to R.string.plant_rel_companion,
        PlantRelationshipType.COMPETITIVE to R.string.plant_rel_competitive,
        PlantRelationshipType.POLLINATION_PARTNER to R.string.plant_rel_pollination_partner,
        PlantRelationshipType.ROTATION_RELATED to R.string.plant_rel_rotation_related,
        PlantRelationshipType.SUCCESSION to R.string.plant_rel_succession,
        PlantRelationshipType.SUPPORTS to R.string.plant_rel_supports,
        PlantRelationshipType.AVOID to R.string.plant_rel_avoid,
        PlantRelationshipType.UNKNOWN to R.string.vocab_common_unknown,
    )

private val SOURCE_TYPE_LABELS: Map<SourceType, Int> =
    mapOf(
        SourceType.RESEARCH to R.string.source_type_research,
        SourceType.INSTITUTION to R.string.source_type_institution,
        SourceType.GOVERNMENT to R.string.source_type_government,
        SourceType.EXTENSION_SERVICE to R.string.source_type_extension_service,
        SourceType.EXPERT to R.string.source_type_expert,
        SourceType.COMMUNITY to R.string.source_type_community,
        SourceType.USER to R.string.source_type_user,
        SourceType.DATASET to R.string.source_type_dataset,
        SourceType.APPLICATION_GENERATED to R.string.source_type_app_generated,
        SourceType.OTHER to R.string.vocab_common_other,
    )

private val SOURCE_RELATIONSHIP_LABELS: Map<SourceRelationship, Int> =
    mapOf(
        SourceRelationship.DIRECT to R.string.source_rel_direct,
        SourceRelationship.ADAPTED to R.string.source_rel_adapted,
        SourceRelationship.DERIVED to R.string.source_rel_derived,
        SourceRelationship.SUMMARISED to R.string.source_rel_summarised,
        SourceRelationship.INFERRED to R.string.source_rel_inferred,
        SourceRelationship.UNKNOWN to R.string.vocab_common_unknown,
    )

private val SEASON_LABELS: Map<Season, Int> =
    mapOf(
        Season.SPRING to R.string.season_spring,
        Season.SUMMER to R.string.season_summer,
        Season.AUTUMN to R.string.season_autumn,
        Season.WINTER to R.string.season_winter,
        Season.YEAR_ROUND to R.string.season_year_round,
        Season.UNKNOWN to R.string.vocab_common_unknown,
    )

@StringRes
fun lightRequirementLabelRes(light: LightRequirement): Int = LIGHT_REQUIREMENT_LABELS[light] ?: R.string.light_unknown

@StringRes
fun plantInstanceLifecycleLabelRes(lifecycle: PlantInstanceLifecycle): Int =
    PLANT_INSTANCE_LIFECYCLE_LABELS[lifecycle] ?: R.string.vocab_common_unknown

@StringRes
fun plantingStockTypeLabelRes(stockType: PlantingStockType): Int = PLANTING_STOCK_TYPE_LABELS[stockType] ?: R.string.vocab_common_unknown

@StringRes
fun plantLifecycleLabelRes(lifecycle: PlantLifecycle): Int = PLANT_LIFECYCLE_LABELS[lifecycle] ?: R.string.vocab_common_unknown

@StringRes
fun temperatureClassLabelRes(temperatureClass: TemperatureClass): Int =
    TEMPERATURE_CLASS_LABELS[temperatureClass] ?: R.string.vocab_common_unknown

@StringRes
fun frostSensitivityLabelRes(frostSensitivity: FrostSensitivity): Int =
    FROST_SENSITIVITY_LABELS[frostSensitivity] ?: R.string.vocab_common_unknown

@StringRes
fun waterRequirementLabelRes(waterRequirement: WaterRequirement): Int =
    WATER_REQUIREMENT_LABELS[waterRequirement] ?: R.string.vocab_common_unknown

@StringRes
fun soilTextureLabelRes(texture: SoilTexture): Int = SOIL_TEXTURE_LABELS[texture] ?: R.string.vocab_common_unknown

@StringRes
fun soilDrainageLabelRes(drainage: SoilDrainage): Int = SOIL_DRAINAGE_LABELS[drainage] ?: R.string.vocab_common_unknown

@StringRes
fun numericFactKindLabelRes(kind: PlantNumericFactKind): Int = NUMERIC_FACT_KIND_LABELS[kind] ?: R.string.vocab_common_unknown

@StringRes
fun temporalFactKindLabelRes(kind: PlantTemporalFactKind): Int = TEMPORAL_FACT_KIND_LABELS[kind] ?: R.string.vocab_common_unknown

@StringRes
fun plantRelationshipTypeLabelRes(type: PlantRelationshipType): Int = PLANT_RELATIONSHIP_TYPE_LABELS[type] ?: R.string.vocab_common_unknown

@StringRes
fun sourceTypeLabelRes(type: SourceType): Int = SOURCE_TYPE_LABELS[type] ?: R.string.vocab_common_unknown

@StringRes
fun sourceRelationshipLabelRes(relationship: SourceRelationship): Int =
    SOURCE_RELATIONSHIP_LABELS[relationship] ?: R.string.vocab_common_unknown

private val GROWTH_STAGE_LABELS: Map<GrowthStage, Int> =
    mapOf(
        GrowthStage.SEED to R.string.growth_stage_seed,
        GrowthStage.GERMINATION to R.string.growth_stage_germination,
        GrowthStage.SEEDLING to R.string.growth_stage_seedling,
        GrowthStage.ESTABLISHMENT to R.string.growth_stage_establishment,
        GrowthStage.VEGETATIVE to R.string.growth_stage_vegetative,
        GrowthStage.BUD_FORMATION to R.string.growth_stage_bud_formation,
        GrowthStage.FLOWERING to R.string.growth_stage_flowering,
        GrowthStage.FRUITING to R.string.growth_stage_fruiting,
        GrowthStage.SEED_DEVELOPMENT to R.string.growth_stage_seed_development,
        GrowthStage.MATURITY to R.string.growth_stage_maturity,
        GrowthStage.DORMANCY to R.string.growth_stage_dormancy,
        GrowthStage.SENESCENCE to R.string.growth_stage_senescence,
        GrowthStage.HARVESTABLE to R.string.growth_stage_harvestable,
        GrowthStage.UNKNOWN to R.string.vocab_common_unknown,
    )

@StringRes
fun seasonLabelRes(season: Season): Int = SEASON_LABELS[season] ?: R.string.vocab_common_unknown

@StringRes
fun growthStageLabelRes(stage: GrowthStage): Int = GROWTH_STAGE_LABELS[stage] ?: R.string.vocab_common_unknown

private val SOURCE_STATUS_LABELS: Map<SourceStatus, Int> =
    mapOf(
        SourceStatus.UNVERIFIED to R.string.source_status_unverified,
        SourceStatus.VERIFIED to R.string.source_status_verified,
        SourceStatus.PARTIALLY_VERIFIED to R.string.source_status_partially_verified,
        SourceStatus.OUTDATED to R.string.source_status_outdated,
        SourceStatus.SUPERSEDED to R.string.source_status_superseded,
        SourceStatus.DISPUTED to R.string.source_status_disputed,
        SourceStatus.UNAVAILABLE to R.string.source_status_unavailable,
    )

private val GEOGRAPHIC_SCOPE_LABELS: Map<GeographicScope, Int> =
    mapOf(
        GeographicScope.GLOBAL to R.string.geo_scope_global,
        GeographicScope.HEMISPHERE to R.string.geo_scope_hemisphere,
        GeographicScope.COUNTRY to R.string.geo_scope_country,
        GeographicScope.REGION to R.string.geo_scope_region,
        GeographicScope.CLIMATE_ZONE to R.string.geo_scope_climate_zone,
        GeographicScope.LOCALITY to R.string.geo_scope_locality,
        GeographicScope.GARDEN to R.string.geo_scope_garden,
        GeographicScope.UNKNOWN to R.string.vocab_common_unknown,
    )

@StringRes
fun sourceStatusLabelRes(status: SourceStatus): Int = SOURCE_STATUS_LABELS[status] ?: R.string.vocab_common_unknown

@StringRes
fun geographicScopeLabelRes(scope: GeographicScope): Int = GEOGRAPHIC_SCOPE_LABELS[scope] ?: R.string.vocab_common_unknown

@StringRes
fun hemisphereLabelRes(hemisphere: Hemisphere): Int =
    when (hemisphere) {
        Hemisphere.NORTHERN -> R.string.hemisphere_northern
        Hemisphere.SOUTHERN -> R.string.hemisphere_southern
        Hemisphere.EQUATORIAL -> R.string.hemisphere_equatorial
        Hemisphere.GLOBAL -> R.string.hemisphere_global
        Hemisphere.UNKNOWN -> R.string.hemisphere_unknown
    }
