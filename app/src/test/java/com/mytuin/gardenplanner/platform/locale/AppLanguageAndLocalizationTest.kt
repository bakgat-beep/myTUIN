package com.mytuin.gardenplanner.platform.locale

import com.mytuin.gardenplanner.domain.display.AppLanguage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageAndLocalizationTest {
    @Test
    fun appLanguage_fromCode_maps_system_english_and_afrikaans_safely() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("system"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("SYSTEM"))
        assertEquals(AppLanguage.AFRIKAANS, AppLanguage.fromCode("af"))
        assertEquals(AppLanguage.AFRIKAANS, AppLanguage.fromCode("af-ZA"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))
    }

    @Test
    fun normalizeLanguageTags_returns_canonical_bcp47_codes() {
        assertEquals("", AppLocaleController.normalizeLanguageTags(""))
        assertEquals("", AppLocaleController.normalizeLanguageTags("system"))
        assertEquals("af", AppLocaleController.normalizeLanguageTags("af-ZA"))
        assertEquals("en", AppLocaleController.normalizeLanguageTags("en"))
    }

    @Test
    fun afrikaans_strings_cover_all_new_map_filter_language_and_error_keys() {
        val enKeys = readStringKeys("src/main/res/values/strings.xml")
        val afKeys = readStringKeys("src/main/res/values-af/strings.xml")
        val requiredKeys =
            listOf(
                "map_layers_plant_filter_header",
                "map_layers_family_filter_header",
                "map_layers_cultivar_filter_header",
                "map_layers_season_filter_header",
                "map_filter_any",
                "map_season_filter_any",
                "map_season_filter_active",
                "map_season_filter_upcoming",
                "map_filter_plant_chip_format",
                "map_filter_family_chip_format",
                "map_filter_cultivar_chip_format",
                "preferences_language_label",
                "preferences_language_system",
                "preferences_language_english",
                "preferences_language_afrikaans",
                "preferences_error_check_reminders",
                "preferences_error_update",
                "plant_detail_error_save_cultivar",
            )
        val missingInEn = requiredKeys.filterNot { it in enKeys }
        val missingInAf = requiredKeys.filterNot { it in afKeys }
        assertTrue("Missing EN string keys: $missingInEn", missingInEn.isEmpty())
        assertTrue("Missing AF string keys: $missingInAf", missingInAf.isEmpty())
    }

    private fun readStringKeys(relativePath: String): Set<String> {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        val file = candidates.firstOrNull { it.exists() } ?: error("Could not locate $relativePath")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return buildSet {
            for (i in 0 until nodes.length) {
                val name =
                    nodes
                        .item(i)
                        .attributes
                        ?.getNamedItem("name")
                        ?.nodeValue
                if (!name.isNullOrBlank()) add(name)
            }
        }
    }
}
