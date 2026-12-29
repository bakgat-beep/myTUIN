package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.entities.CultivarEntity
import com.mytuin.gardenplanner.data.entities.CultivarOverrideEntity
import com.mytuin.gardenplanner.data.entities.PlantAliasEntity
import com.mytuin.gardenplanner.data.entities.PlantEntity
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin

fun PlantEntity.toDomain(): Plant =
    Plant(
        id = id,
        canonicalName = canonical_name,
        scientificName = scientific_name,
        genus = genus,
        species = species,
        family = family,
        lifecycle = lifecycle,
        description = description,
        status = status,
        createdAt = created_at,
        updatedAt = updated_at,
        growthRate = growth_rate,
        supportRequirement = support_requirement,
        lightRequirement = light_requirement,
        shadeTolerance = shade_tolerance,
        temperatureClass = temperature_class,
        frostSensitivity = frost_sensitivity,
        heatTolerance = heat_tolerance,
        droughtTolerance = drought_tolerance,
        salinityTolerance = salinity_tolerance,
        waterloggingTolerance = waterlogging_tolerance,
        maturity = maturity,
        maintenanceDemand = maintenance_demand,
        pollinationRequirement = pollination_requirement,
        containerSuitable = container_suitable,
        fertilityRequirement = fertility_requirement,
        toxicity = toxicity,
        dataOrigin = data_origin ?: DataOrigin.BUILT_IN,
        packId = pack_id,
        packVersion = pack_version,
        iconKey = icon_key,
    )

fun Plant.toEntity(): PlantEntity =
    PlantEntity(
        id = id,
        canonical_name = canonicalName,
        created_at = createdAt,
        updated_at = updatedAt,
        status = status,
        scientific_name = scientificName,
        genus = genus,
        species = species,
        family = family,
        lifecycle = lifecycle,
        description = description,
        growth_rate = growthRate,
        support_requirement = supportRequirement,
        light_requirement = lightRequirement,
        shade_tolerance = shadeTolerance,
        temperature_class = temperatureClass,
        frost_sensitivity = frostSensitivity,
        heat_tolerance = heatTolerance,
        drought_tolerance = droughtTolerance,
        salinity_tolerance = salinityTolerance,
        waterlogging_tolerance = waterloggingTolerance,
        maturity = maturity,
        maintenance_demand = maintenanceDemand,
        pollination_requirement = pollinationRequirement,
        container_suitable = containerSuitable,
        fertility_requirement = fertilityRequirement,
        toxicity = toxicity,
        data_origin = dataOrigin,
        pack_id = packId,
        pack_version = packVersion,
        icon_key = iconKey,
    )

fun PlantAliasEntity.toDomain(): PlantAlias =
    PlantAlias(
        id = id,
        plantId = plant_id,
        alias = alias,
        aliasType = alias_type,
        language = language,
    )

fun PlantAlias.toEntity(): PlantAliasEntity =
    PlantAliasEntity(
        id = id,
        plant_id = plantId,
        alias = alias,
        alias_type = aliasType,
        language = language,
    )

fun CultivarEntity.toDomain(): Cultivar =
    Cultivar(
        id = id,
        plantId = plant_id,
        name = name,
        description = description,
        notes = notes,
        status = status,
        createdAt = created_at,
        updatedAt = updated_at,
        dataOrigin = data_origin ?: DataOrigin.BUILT_IN,
        packId = pack_id,
        iconKey = icon_key,
    )

fun Cultivar.toEntity(): CultivarEntity =
    CultivarEntity(
        id = id,
        plant_id = plantId,
        name = name,
        created_at = createdAt,
        updated_at = updatedAt,
        status = status,
        description = description,
        notes = notes,
        data_origin = dataOrigin,
        pack_id = packId,
        icon_key = iconKey,
    )

fun CultivarOverrideEntity.toDomain(): CultivarTraitOverride =
    CultivarTraitOverride(
        cultivarId = cultivar_id,
        daysToMaturityMin = days_to_maturity_min,
        daysToMaturityMax = days_to_maturity_max,
        daysToMaturityTypical = days_to_maturity_typical,
        spacingCm = spacing_cm,
        matureHeightCm = mature_height_cm,
        matureWidthCm = mature_width_cm,
        frostSensitivity = frost_sensitivity,
        lightRequirement = light_requirement,
        growthHabit = growth_habit,
        containerSuitable = container_suitable,
        diseaseResistanceNotes = disease_resistance_notes,
        dataOrigin = data_origin ?: DataOrigin.USER_CREATED,
    )

fun CultivarTraitOverride.toEntity(): CultivarOverrideEntity =
    CultivarOverrideEntity(
        cultivar_id = cultivarId,
        days_to_maturity_min = daysToMaturityMin,
        days_to_maturity_max = daysToMaturityMax,
        days_to_maturity_typical = daysToMaturityTypical,
        spacing_cm = spacingCm,
        mature_height_cm = matureHeightCm,
        mature_width_cm = matureWidthCm,
        frost_sensitivity = frostSensitivity,
        light_requirement = lightRequirement,
        growth_habit = growthHabit,
        container_suitable = containerSuitable,
        disease_resistance_notes = diseaseResistanceNotes,
        data_origin = dataOrigin,
    )
