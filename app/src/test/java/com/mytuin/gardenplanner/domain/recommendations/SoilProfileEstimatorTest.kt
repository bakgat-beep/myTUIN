package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoilProfileEstimatorTest {
    private val estimator = SoilProfileEstimator()
    private val mayMillis =
        LocalDate
            .of(2026, 5, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    @Test
    fun no_measurements_or_observations_yields_unknown_provenance() {
        val summary =
            estimator.summarize(
                space = sampleSpace(GrowingSpaceType.IN_GROUND_BED),
                measurements = emptyList(),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(Season.SPRING, summary.currentSeason)
        assertEquals(ValueProvenance.UNKNOWN, summary.ph.provenance)
        assertEquals(ValueProvenance.UNKNOWN, summary.lightCondition.provenance)
        assertEquals(ValueProvenance.UNKNOWN, summary.drainage.provenance)
        assertNull(summary.ph.value)
        assertFalse(summary.hasConflict)
    }

    @Test
    fun direct_measurements_keep_measured_provenance() {
        val measurements =
            listOf(
                sampleMeasurement("m1", MeasurementProperty.PH, 6.4, QuantityUnit.PH),
                sampleMeasurement("m2", MeasurementProperty.SUNLIGHT_HOURS, 7.5, QuantityUnit.HOUR),
                sampleMeasurement("m3", MeasurementProperty.MOISTURE, 52.0, QuantityUnit.PERCENT),
            )
        val summary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = measurements,
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.SOUTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(Season.AUTUMN, summary.currentSeason)
        assertEquals(ValueProvenance.MEASURED, summary.ph.provenance)
        assertEquals(6.4, summary.ph.value ?: 0.0, 0.01)
        assertEquals(ValueProvenance.MEASURED, summary.sunlightHours.provenance)
        assertEquals(LightRequirement.FULL_SUN, summary.lightCondition.value)
        assertEquals(ValueProvenance.MEASURED, summary.lightCondition.provenance)
        assertEquals(52.0, summary.moisturePercent.value ?: 0.0, 0.01)
    }

    @Test
    fun observations_estimate_light_texture_and_flag_conflicting_drainage() {
        val observations =
            listOf(
                sampleObservation("o1", ObservationType.GENERAL, "Partial shade sandy bed"),
                sampleObservation("o2", ObservationType.SOIL, "Water pools after rain"),
                sampleObservation("o3", ObservationType.WATER, "Dry fast and well-drained today"),
            )
        val summary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = emptyList(),
                observations = observations,
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(ValueProvenance.ESTIMATED, summary.lightCondition.provenance)
        assertEquals(LightRequirement.PARTIAL_SHADE, summary.lightCondition.value)
        assertEquals(ValueProvenance.ESTIMATED, summary.soilTexture.provenance)
        assertEquals(SoilTexture.SAND, summary.soilTexture.value)
        assertTrue(summary.hasConflict)
        assertEquals(SoilDrainage.VERY_SLOW, summary.drainage.value)
    }

    @Test
    fun structuredValues_drive_soil_profile_estimation_without_english_keywords() {
        val structured =
            ObservationStructuredValues(
                lightCondition = LightRequirement.FULL_SUN,
                soilTexture = SoilTexture.CLAY_LOAM,
                soilDrainage = SoilDrainage.SLOW,
                soilFertility = FertilityRequirement.HIGH,
                frostRisk = true,
            ).toJsonString()
        val obs =
            Observation(
                id = "o-structured",
                activityId = "act-structured",
                gardenId = "garden-1",
                observedAt = mayMillis,
                observationType = ObservationType.SOIL,
                confidence = Confidence.MODERATE,
                createdAt = mayMillis,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                structuredValues = structured,
                notes = "Volle zon kleileem met natte plekken",
            )

        val summary =
            estimator.summarize(
                space = sampleSpace(GrowingSpaceType.IN_GROUND_BED),
                measurements = emptyList(),
                observations = listOf(obs),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(LightRequirement.FULL_SUN, summary.lightCondition.value)
        assertEquals(SoilTexture.CLAY_LOAM, summary.soilTexture.value)
        assertEquals(SoilDrainage.SLOW, summary.drainage.value)
        assertEquals(FertilityRequirement.HIGH, summary.soilFertility.value)
        assertTrue(summary.frostRiskActive)
    }

    @Test
    fun space_scoped_measurements_override_area_measurements_and_recency_decays_confidence() {
        val space = sampleSpace().copy(areaId = "area-1")
        val areaPh =
            sampleMeasurement("m-area", MeasurementProperty.PH, 5.0, QuantityUnit.PH).copy(
                growingSpaceId = null,
                areaId = "area-1",
            )
        val staleSpacePh =
            Measurement(
                id = "m-space-stale",
                gardenId = "garden-1",
                property = MeasurementProperty.PH,
                value = 6.8,
                unit = QuantityUnit.PH,
                measuredAt = KnownDate(LocalDate.of(2025, 10, 1)),
                confidence = Confidence.HIGH,
                createdAt = 3000L,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = null,
                notes = null,
            )
        val yearOldMoisture =
            Measurement(
                id = "m-moisture-old",
                gardenId = "garden-1",
                property = MeasurementProperty.MOISTURE,
                value = 45.0,
                unit = QuantityUnit.PERCENT,
                measuredAt = KnownDate(LocalDate.of(2024, 1, 1)),
                confidence = Confidence.HIGH,
                createdAt = 1000L,
                areaId = "area-1",
                growingSpaceId = null,
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = null,
                notes = null,
            )

        val summary =
            estimator.summarize(
                space = space,
                measurements = listOf(areaPh, staleSpacePh, yearOldMoisture),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(6.8, summary.ph.value ?: 0.0, 0.01)
        assertEquals(Confidence.MODERATE, summary.ph.confidence)
        assertEquals(Confidence.LOW, summary.moisturePercent.confidence)
    }

    @Test
    fun fertility_amendments_decay_over_time_and_multi_dimension_conflicts_are_collected() {
        val freshCompost =
            Activity(
                id = "act-fresh",
                gardenId = "garden-1",
                activityType = ActivityType.FEEDING,
                occurredAt = mayMillis - 15L * 86_400_000L,
                createdAt = mayMillis,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                planId = null,
                quantity = null,
                unit = null,
                detail = ActivityDetail.Plain,
                dataOrigin = DataOrigin.USER_CREATED,
                status = RecordStatus.ACTIVE,
                notes = "Aged compost feeding",
            )
        val expiredCompost =
            freshCompost.copy(
                id = "act-old",
                occurredAt = mayMillis - 320L * 86_400_000L,
            )
        val freshSummary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = emptyList(),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
                activities = listOf(freshCompost),
            )
        assertEquals(FertilityRequirement.HIGH, freshSummary.soilFertility.value)

        val expiredSummary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = emptyList(),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
                activities = listOf(expiredCompost),
            )
        assertEquals(ValueProvenance.UNKNOWN, expiredSummary.soilFertility.provenance)

        val conflictSummary =
            estimator.summarize(
                space = sampleSpace(),
                measurements =
                    listOf(
                        sampleMeasurement("m-ph1", MeasurementProperty.PH, 5.2, QuantityUnit.PH),
                        Measurement(
                            id = "m-ph2",
                            gardenId = "garden-1",
                            property = MeasurementProperty.PH,
                            value = 7.4,
                            unit = QuantityUnit.PH,
                            measuredAt = KnownDate(LocalDate.of(2026, 5, 1)),
                            confidence = Confidence.HIGH,
                            createdAt = 1500L,
                            areaId = null,
                            growingSpaceId = "space-1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            sourceId = null,
                            notes = null,
                        ),
                        sampleMeasurement("m-sun", MeasurementProperty.SUNLIGHT_HOURS, 8.0, QuantityUnit.HOUR),
                        sampleMeasurement("m-moist", MeasurementProperty.MOISTURE, 15.0, QuantityUnit.PERCENT),
                        sampleMeasurement("m-moist-wet", MeasurementProperty.MOISTURE, 90.0, QuantityUnit.PERCENT),
                    ),
                observations =
                    listOf(
                        sampleObservation("o-shade", ObservationType.GENERAL, "Full shade under wall"),
                        sampleObservation("o-wet", ObservationType.WATER, "Standing puddles and boggy"),
                    ),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )
        assertTrue(conflictSummary.hasConflict)
        assertTrue(conflictSummary.conflictNotes.size >= 3)
    }

    @Test
    fun newer_measuredAt_date_wins_over_older_date_with_larger_epoch_millis_createdAt() {
        val olderBackdatedButCreatedLater =
            Measurement(
                id = "m-old-date",
                gardenId = "garden-1",
                property = MeasurementProperty.PH,
                value = 5.2,
                unit = QuantityUnit.PH,
                measuredAt = KnownDate(LocalDate.of(2026, 4, 1)),
                confidence = Confidence.HIGH,
                createdAt = 1_790_000_000_000L,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = null,
                notes = null,
            )
        val newerDateCreatedEarlier =
            olderBackdatedButCreatedLater.copy(
                id = "m-new-date",
                value = 6.9,
                measuredAt = KnownDate(LocalDate.of(2026, 5, 10)),
                createdAt = 1_780_000_000_000L,
            )

        val summary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = listOf(olderBackdatedButCreatedLater, newerDateCreatedEarlier),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertEquals(6.9, summary.ph.value ?: 0.0, 0.01)
    }

    @Test
    fun summarize_uses_garden_zoneId_when_computing_measurement_age_decay() {
        val measuredDate = LocalDate.of(2026, 1, 1)
        val measurement =
            sampleMeasurement("m-tz", MeasurementProperty.PH, 6.5, QuantityUnit.PH).copy(
                measuredAt = KnownDate(measuredDate),
                confidence = Confidence.HIGH,
            )
        // 180 days after Jan 1 is June 30 UTC; at 2026-06-30T14:00Z it is June 30 in UTC (180d -> HIGH)
        // and July 1 in Pacific/Auckland UTC+12 (181d > 180 -> decayed to MODERATE).
        val boundaryMillis =
            LocalDate
                .of(2026, 6, 30)
                .atTime(14, 0)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()

        val utcSummary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = listOf(measurement),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = boundaryMillis,
                zoneId = ZoneOffset.UTC,
            )
        val nzSummary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = listOf(measurement),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.SOUTHERN,
                nowMillis = boundaryMillis,
                zoneId = ZoneId.of("Pacific/Auckland"),
            )

        assertEquals(Confidence.HIGH, utcSummary.ph.confidence)
        assertEquals(Confidence.MODERATE, nzSummary.ph.confidence)
    }

    @Test
    fun partial_shade_and_full_sun_light_signals_flag_light_conflict() {
        val fullSunMeasurement = sampleMeasurement("m-sun", MeasurementProperty.SUNLIGHT_HOURS, 7.5, QuantityUnit.HOUR)
        val partialShadeObservation = sampleObservation("o-partial", ObservationType.GENERAL, "Partial shade after noon")

        val summary =
            estimator.summarize(
                space = sampleSpace(),
                measurements = listOf(fullSunMeasurement),
                observations = listOf(partialShadeObservation),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = mayMillis,
            )

        assertTrue(summary.hasConflict)
        assertTrue(summary.conflictNotes.any { it.contains("light", ignoreCase = true) })
    }

    private fun sampleSpace(spaceType: GrowingSpaceType = GrowingSpaceType.RAISED_BED): GrowingSpace =
        GrowingSpace(
            id = "space-1",
            gardenId = "garden-1",
            name = "Bed 1",
            spaceType = spaceType,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = 2.0,
            widthMetres = 1.0,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = 2.0,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleMeasurement(
        id: String,
        property: MeasurementProperty,
        value: Double,
        unit: QuantityUnit,
    ): Measurement =
        Measurement(
            id = id,
            gardenId = "garden-1",
            property = property,
            value = value,
            unit = unit,
            measuredAt = KnownDate(LocalDate.of(2026, 5, 10)),
            confidence = Confidence.HIGH,
            createdAt = 2000L,
            areaId = null,
            growingSpaceId = "space-1",
            spatialObjectId = null,
            plantInstanceId = null,
            sourceId = null,
            notes = null,
        )

    private fun sampleObservation(
        id: String,
        type: ObservationType,
        notes: String,
    ): Observation =
        Observation(
            id = id,
            activityId = "act-$id",
            gardenId = "garden-1",
            observedAt = mayMillis,
            observationType = type,
            confidence = Confidence.MODERATE,
            createdAt = mayMillis,
            areaId = null,
            growingSpaceId = "space-1",
            spatialObjectId = null,
            plantInstanceId = null,
            structuredValues = null,
            notes = notes,
        )
}
