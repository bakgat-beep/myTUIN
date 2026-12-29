package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.domain.model.garden.Garden

/**
 * Mapping between GardenEntity (snake_case, schema-aligned) and
 * Garden (camelCase, idiomatic Kotlin). Bidirectional because the
 * write path now exists.
 */

fun GardenEntity.toDomain(): Garden =
    Garden(
        id = id,
        name = name,
        description = description,
        countryCode = country_code,
        region = region,
        locality = locality,
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        hemisphere = hemisphere,
        status = status,
        createdAt = created_at,
        updatedAt = updated_at,
        lastSpringFrostMonth = last_spring_frost_month,
        lastSpringFrostDay = last_spring_frost_day,
        firstAutumnFrostMonth = first_autumn_frost_month,
        firstAutumnFrostDay = first_autumn_frost_day,
        hardinessZone = hardiness_zone,
        frostDatesUserConfirmed = frost_dates_user_confirmed,
    )

fun Garden.toEntity(): GardenEntity =
    GardenEntity(
        id = id,
        name = name,
        description = description,
        country_code = countryCode,
        region = region,
        locality = locality,
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        hemisphere = hemisphere,
        status = status,
        created_at = createdAt,
        updated_at = updatedAt,
        last_spring_frost_month = lastSpringFrostMonth,
        last_spring_frost_day = lastSpringFrostDay,
        first_autumn_frost_month = firstAutumnFrostMonth,
        first_autumn_frost_day = firstAutumnFrostDay,
        hardiness_zone = hardinessZone,
        frost_dates_user_confirmed = frostDatesUserConfirmed,
    )
