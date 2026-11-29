package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GardenLocationReferenceTest {
    @Test
    fun `regionsForCountry returns curated list for known countries and empty otherwise`() {
        val auRegions = GardenLocationReference.regionsForCountry("au")
        assertTrue(auRegions.contains("Victoria"))

        val usRegions = GardenLocationReference.regionsForCountry("US")
        assertTrue(usRegions.contains("California"))

        assertTrue(GardenLocationReference.regionsForCountry("XX").isEmpty())
    }

    @Test
    fun `hemisphereForCountry infers northern southern and equatorial zones`() {
        assertEquals(Hemisphere.SOUTHERN, GardenLocationReference.hemisphereForCountry("nz"))
        assertEquals(Hemisphere.NORTHERN, GardenLocationReference.hemisphereForCountry("NL"))
        assertEquals(Hemisphere.EQUATORIAL, GardenLocationReference.hemisphereForCountry("SG"))
        assertEquals(Hemisphere.UNKNOWN, GardenLocationReference.hemisphereForCountry(""))
    }

    @Test
    fun `defaultTimezoneForCountry returns primary IANA zone when mapped`() {
        assertEquals("Europe/Amsterdam", GardenLocationReference.defaultTimezoneForCountry("NL"))
        assertEquals("Europe/London", GardenLocationReference.defaultTimezoneForCountry("GB"))
        assertNull(GardenLocationReference.defaultTimezoneForCountry("XX"))
    }

    @Test
    fun `timezoneOptions puts preferred country zones first and formatTimezoneOption includes UTC`() {
        val usZones = GardenLocationReference.timezoneOptions("US")
        assertEquals("America/New_York", usZones.first())
        assertTrue(GardenLocationReference.formatTimezoneOption("Europe/Amsterdam").contains("UTC"))
    }
}
