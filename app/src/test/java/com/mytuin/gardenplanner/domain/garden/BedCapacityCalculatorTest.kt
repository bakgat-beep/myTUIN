package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BedCapacityCalculatorTest {
    private fun space(
        id: String = "bed_1",
        type: GrowingSpaceType = GrowingSpaceType.RAISED_BED,
        lengthM: Double? = 2.4,
        widthM: Double? = 1.2,
        heightM: Double? = 0.4,
        diameterM: Double? = null,
        areaSqM: Double? = null,
        volumeCuM: Double? = null,
        geometry: Geometry? = null,
    ) = GrowingSpace(
        id = id,
        gardenId = "g1",
        name = "Test Bed",
        spaceType = type,
        status = RecordStatus.ACTIVE,
        geometry = geometry,
        lengthMetres = lengthM,
        widthMetres = widthM,
        heightMetres = heightM,
        diameterMetres = diameterM,
        areaSquareMetres = areaSqM,
        volumeCubicMetres = volumeCuM,
        description = null,
        areaId = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun plant(
        id: String,
        name: String,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = null,
        lifecycle = PlantLifecycle.ANNUAL,
        description = null,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        growthRate = null,
        supportRequirement = null,
        lightRequirement = null,
        shadeTolerance = null,
        temperatureClass = null,
        frostSensitivity = null,
        heatTolerance = null,
        droughtTolerance = null,
        salinityTolerance = null,
        waterloggingTolerance = null,
        maturity = null,
        maintenanceDemand = null,
        pollinationRequirement = null,
        containerSuitable = true,
        fertilityRequirement = null,
        toxicity = null,
        dataOrigin = DataOrigin.BUILT_IN,
    )

    private fun spacingFact(
        plantId: String,
        typical: Double,
        unit: QuantityUnit = QuantityUnit.CENTIMETRE,
        kind: PlantNumericFactKind = PlantNumericFactKind.SPACING,
    ) = PlantNumericFact(
        plantId = plantId,
        factKind = kind,
        minValue = typical * 0.8,
        maxValue = typical * 1.2,
        typicalValue = typical,
        unit = unit,
        notes = null,
    )

    private fun instance(
        id: String,
        plantId: String,
        quantity: Int = 1,
        lifecycle: PlantInstanceLifecycle = PlantInstanceLifecycle.PLANTED,
        cultivarId: String? = null,
    ) = PlantInstance(
        id = id,
        gardenId = "g1",
        plantId = plantId,
        status = RecordStatus.ACTIVE,
        cultivarId = cultivarId,
        growingSpaceId = "bed_1",
        spatialObjectId = null,
        name = null,
        quantity = quantity,
        plannedDate = null,
        plantedDate = null,
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = lifecycle,
        geometry = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun `resolveDimensions computes area and volume from length width height`() {
        val dims = BedCapacityCalculator.resolveDimensions(space(lengthM = 2.4, widthM = 1.2, heightM = 0.5))
        assertEquals(2.88, dims.areaSquareMetres ?: 0.0, 1e-4)
        assertEquals(DimensionSource.EXPLICIT_RECT, dims.areaSource)
        assertEquals(1.44, dims.volumeCubicMetres ?: 0.0, 1e-4)
        assertTrue(dims.volumeIsComputed)
    }

    @Test
    fun `resolveDimensions computes circular pot area from diameter and falls back to geometry polygon`() {
        val potDims =
            BedCapacityCalculator.resolveDimensions(
                space(type = GrowingSpaceType.POT, lengthM = null, widthM = null, heightM = 0.3, diameterM = 0.4),
            )
        assertEquals(DimensionSource.DIAMETER, potDims.areaSource)
        assertEquals(Math.PI * 0.2 * 0.2, potDims.areaSquareMetres ?: 0.0, 1e-5)

        val poly =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(3.0, 0.0),
                    Coordinate(3.0, 1.0),
                    Coordinate(0.0, 1.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        val geomDims =
            BedCapacityCalculator.resolveDimensions(
                space(lengthM = null, widthM = null, heightM = null, geometry = poly),
            )
        assertEquals(DimensionSource.COMPUTED_GEOMETRY, geomDims.areaSource)
        assertEquals(3.0, geomDims.areaSquareMetres ?: 0.0, 1e-4)
    }

    @Test
    fun `estimateCropFit picks optimal grid layout and computes staggered bonus`() {
        val bed = space(lengthM = 2.4, widthM = 1.2)
        val lettuce = plant("p_lettuce", "Lettuce")
        val spec =
            BedCapacityCalculator.resolveSpacingSpec(
                plant = lettuce,
                numericFacts = listOf(spacingFact("p_lettuce", 30.0)),
            )
        val emptyCapacity =
            BedCapacityCalculator.summarizeBedCapacity(
                space = bed,
                instances = emptyList(),
                plantsById = mapOf("p_lettuce" to lettuce),
                numericFactsByPlantId = mapOf("p_lettuce" to listOf(spacingFact("p_lettuce", 30.0))),
            )
        val fit = BedCapacityCalculator.estimateCropFit(emptyCapacity, spec, candidateQuantity = 20)
        // 240cm / 30cm = 8 cols, 120cm / 30cm = 4 rows => 32
        assertEquals(32, fit.maxInEmptyBed)
        assertEquals(32, fit.additionalFitRemaining)
        assertNotNull(fit.gridLayout)
        assertNull(fit.hexFitInEmptyBed)
        assertTrue(fit.selectedQuantityFits == true)

        // At 25cm spacing in 2.4m x 1.2m: rect grid is 9x4 = 36, staggered packs 5 rows x 9 = 45
        val spec25 =
            BedCapacityCalculator.resolveSpacingSpec(
                plant = lettuce,
                numericFacts = listOf(spacingFact("p_lettuce", 25.0)),
            )
        val fit25 = BedCapacityCalculator.estimateCropFit(emptyCapacity, spec25, candidateQuantity = 40)
        assertEquals(36, fit25.maxInEmptyBed)
        assertTrue((fit25.hexFitInEmptyBed ?: 0) > (fit25.maxInEmptyBed ?: 0))
    }

    @Test
    fun `summarizeBedCapacity distinguishes active vs planned and flags overcrowding`() {
        val bed = space(lengthM = 1.0, widthM = 1.0) // 1.0 m²
        val tomato = plant("p_tomato", "Tomato")
        val tomatoFacts = listOf(spacingFact("p_tomato", 50.0)) // 0.25 m² each
        val summary =
            BedCapacityCalculator.summarizeBedCapacity(
                space = bed,
                instances =
                    listOf(
                        instance("i1", "p_tomato", quantity = 3, lifecycle = PlantInstanceLifecycle.PLANTED), // 0.75 m²
                        instance("i2", "p_tomato", quantity = 2, lifecycle = PlantInstanceLifecycle.PLANNED), // 0.50 m²
                    ),
                plantsById = mapOf("p_tomato" to tomato),
                numericFactsByPlantId = mapOf("p_tomato" to tomatoFacts),
            )
        assertEquals(0.75, summary.activeOccupiedSqM, 1e-4)
        assertEquals(0.50, summary.plannedOccupiedSqM, 1e-4)
        assertEquals(1.25, summary.totalCommittedSqM, 1e-4)
        assertEquals(0.0, summary.remainingSqM ?: -1.0, 1e-4)
        assertEquals(0.25, summary.overageSqM, 1e-4)
        assertEquals(OccupancyStatus.OVERCROWDED, summary.status)
    }

    @Test
    fun `resolveSpacingSpec uses cultivar override and converts row spacing units`() {
        val carrot = plant("p_carrot", "Carrot")
        val cv =
            Cultivar(
                id = "c1",
                plantId = "p_carrot",
                name = "Thumbelina",
                description = null,
                notes = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
            )
        val facts =
            listOf(
                spacingFact("p_carrot", 5.0),
                spacingFact("p_carrot", 12.0, unit = QuantityUnit.INCHES, kind = PlantNumericFactKind.ROW_SPACING),
            )
        val spec =
            BedCapacityCalculator.resolveSpacingSpec(
                plant = carrot,
                numericFacts = facts,
                cultivar = cv,
                cultivarOverride = CultivarTraitOverride(cultivarId = "c1", spacingCm = 4.0),
            )
        assertTrue(spec.isCultivarOverride)
        assertFalse(spec.isEstimatedFallback)
        assertEquals(4.0, spec.spacingCm, 1e-4)
        assertEquals(30.48, spec.rowSpacingCm ?: 0.0, 1e-2)
    }

    @Test
    fun `circular pot too narrow for crop spacing returns 0 max fit`() {
        val tinyPot = space(type = GrowingSpaceType.POT, lengthM = null, widthM = null, diameterM = 0.2)
        val squash = plant("p_squash", "Zucchini")
        val spec =
            BedCapacityCalculator.resolveSpacingSpec(
                plant = squash,
                numericFacts = listOf(spacingFact("p_squash", 60.0)),
            )
        val capacity =
            BedCapacityCalculator.summarizeBedCapacity(
                space = tinyPot,
                instances = emptyList(),
                plantsById = mapOf("p_squash" to squash),
                numericFactsByPlantId = mapOf("p_squash" to listOf(spacingFact("p_squash", 60.0))),
            )
        val fit = BedCapacityCalculator.estimateCropFit(capacity, spec)
        assertEquals(0, fit.maxInEmptyBed)
        assertNull(fit.gridLayout)
    }

    @Test
    fun `resolveSpacingSpec uses range midpoint instead of silently biasing to min`() {
        val pepper = plant("p_pepper", "Pepper")
        val rangeOnly =
            PlantNumericFact(
                plantId = "p_pepper",
                factKind = PlantNumericFactKind.SPACING,
                minValue = 30.0,
                maxValue = 50.0,
                typicalValue = null,
                unit = QuantityUnit.CENTIMETRE,
                notes = null,
            )

        val spec = BedCapacityCalculator.resolveSpacingSpec(plant = pepper, numericFacts = listOf(rangeOnly))
        assertEquals(40.0, spec.spacingCm, 1e-4)
        assertTrue(spec.isEstimatedFallback)
        assertEquals(SpacingResolutionSource.RANGE_MIDPOINT, spec.resolutionSource)
    }

    @Test
    fun `resolveSpacingSpec uses conservative max when only max is available`() {
        val cabbage = plant("p_cabbage", "Cabbage")
        val maxOnly =
            PlantNumericFact(
                plantId = "p_cabbage",
                factKind = PlantNumericFactKind.SPACING,
                minValue = null,
                maxValue = 55.0,
                typicalValue = null,
                unit = QuantityUnit.CENTIMETRE,
                notes = null,
            )

        val spec = BedCapacityCalculator.resolveSpacingSpec(plant = cabbage, numericFacts = listOf(maxOnly))
        assertEquals(55.0, spec.spacingCm, 1e-4)
        assertTrue(spec.isEstimatedFallback)
        assertEquals(SpacingResolutionSource.CONSERVATIVE_MAX, spec.resolutionSource)
    }

    @Test
    fun `resolveSpacingSpec prefers wider matureWidth over min-only lower bound and falls back safely`() {
        val bushBean = plant("p_bean", "Bush Bean")
        val minOnly =
            PlantNumericFact(
                plantId = "p_bean",
                factKind = PlantNumericFactKind.SPACING,
                minValue = 15.0,
                maxValue = null,
                typicalValue = null,
                unit = QuantityUnit.CENTIMETRE,
                notes = null,
            )
        val matureWidth =
            PlantNumericFact(
                plantId = "p_bean",
                factKind = PlantNumericFactKind.MATURE_WIDTH,
                minValue = null,
                maxValue = null,
                typicalValue = 30.0,
                unit = QuantityUnit.CENTIMETRE,
                notes = null,
            )

        val withWidth = BedCapacityCalculator.resolveSpacingSpec(plant = bushBean, numericFacts = listOf(minOnly, matureWidth))
        assertEquals(30.0, withWidth.spacingCm, 1e-4)
        assertTrue(withWidth.isEstimatedFallback)
        assertEquals(SpacingResolutionSource.MATURE_WIDTH, withWidth.resolutionSource)

        val minOnlySpec = BedCapacityCalculator.resolveSpacingSpec(plant = bushBean, numericFacts = listOf(minOnly))
        assertEquals(15.0, minOnlySpec.spacingCm, 1e-4)
        assertTrue(minOnlySpec.isEstimatedFallback)
        assertEquals(SpacingResolutionSource.LOWER_BOUND_FALLBACK, minOnlySpec.resolutionSource)

        val noFactsSpec = BedCapacityCalculator.resolveSpacingSpec(plant = bushBean, numericFacts = emptyList())
        assertEquals(BedCapacityCalculator.DEFAULT_SPACING_CM, noFactsSpec.spacingCm, 1e-4)
        assertTrue(noFactsSpec.isEstimatedFallback)
        assertEquals(SpacingResolutionSource.DEFAULT_FALLBACK, noFactsSpec.resolutionSource)
    }

    @Test
    fun `resolvePrimaryFactCentimetres converts units and averages min-max when typical absent`() {
        val metresRange =
            PlantNumericFact(
                plantId = "p_shrub",
                factKind = PlantNumericFactKind.SPACING,
                minValue = 0.6,
                maxValue = 1.0,
                typicalValue = null,
                unit = QuantityUnit.METRE,
                notes = null,
            )
        val inchesTypical =
            PlantNumericFact(
                plantId = "p_herb",
                factKind = PlantNumericFactKind.SPACING,
                minValue = 8.0,
                maxValue = 16.0,
                typicalValue = 10.0,
                unit = QuantityUnit.INCHES,
                notes = null,
            )

        assertEquals(80.0, BedCapacityCalculator.resolvePrimaryFactCentimetres(metresRange) ?: 0.0, 1e-4)
        assertEquals(25.4, BedCapacityCalculator.resolvePrimaryFactCentimetres(inchesTypical) ?: 0.0, 1e-2)
    }

    @Test
    fun `summarizeBedCapacity propagates resolutionSource onto occupied crop shares`() {
        val bushBean = plant(id = "p_bean", name = "Bush Bean")
        val unknownPlant = plant(id = "p_unknown", name = "Mystery Herb")
        val rangeFact =
            PlantNumericFact(
                plantId = bushBean.id,
                factKind = PlantNumericFactKind.SPACING,
                minValue = 20.0,
                maxValue = 40.0,
                typicalValue = null,
                unit = QuantityUnit.CENTIMETRE,
                notes = null,
            )
        val bed = space(id = "bed_1", lengthM = 2.0, widthM = 1.0, areaSqM = 2.0)
        val instances =
            listOf(
                instance(id = "pi_range", plantId = bushBean.id, quantity = 2, lifecycle = PlantInstanceLifecycle.PLANTED),
                instance(id = "pi_default", plantId = unknownPlant.id, quantity = 1, lifecycle = PlantInstanceLifecycle.PLANNED),
            )
        val summary =
            BedCapacityCalculator.summarizeBedCapacity(
                space = bed,
                instances = instances,
                plantsById = mapOf(bushBean.id to bushBean, unknownPlant.id to unknownPlant),
                numericFactsByPlantId = mapOf(bushBean.id to listOf(rangeFact)),
            )
        val rangeShare = summary.cropShares.first { it.instanceId == "pi_range" }
        val defaultShare = summary.cropShares.first { it.instanceId == "pi_default" }
        assertEquals(SpacingResolutionSource.RANGE_MIDPOINT, rangeShare.resolutionSource)
        assertTrue(rangeShare.isEstimatedSpacing)
        assertEquals(SpacingResolutionSource.DEFAULT_FALLBACK, defaultShare.resolutionSource)
        assertTrue(defaultShare.isEstimatedSpacing)
        assertEquals(BedCapacityCalculator.DEFAULT_SPACING_CM, defaultShare.spacingCm, 1e-4)
    }
}
