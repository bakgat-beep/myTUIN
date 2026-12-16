package com.mytuin.gardenplanner.platform.locale

import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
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
    fun defaultLanguageCode_is_system() {
        assertEquals("", DisplayPreferences.DEFAULT_LANGUAGE_CODE)
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode(DisplayPreferences.DEFAULT_LANGUAGE_CODE))
    }

    @Test
    fun resolveSupportedLanguageTag_falls_back_to_english_when_unsupported() {
        assertEquals("af", AppLocaleController.resolveSupportedLanguageTag("af"))
        assertEquals("af", AppLocaleController.resolveSupportedLanguageTag("af-ZA"))
        assertEquals("en", AppLocaleController.resolveSupportedLanguageTag("en"))
        assertEquals("en", AppLocaleController.resolveSupportedLanguageTag("en-GB"))
        assertEquals("en", AppLocaleController.resolveSupportedLanguageTag("fr-FR"))
        assertEquals("en", AppLocaleController.resolveSupportedLanguageTag("de"))
        assertEquals("en", AppLocaleController.resolveSupportedLanguageTag(""))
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
                "garden_history_scope_note",
                "garden_history_lifecycle_current_format",
                "notification_fallback_action",
                "notification_fallback_warning",
                "notification_fallback_observation",
                "notification_fallback_information",
                "notification_fallback_experiment",
                "notification_fallback_knowledge",
                "finding_in_spaces_suffix",
                "finding_stmt_crop_success",
                "finding_stmt_crop_mixed",
                "finding_main_loss_cause_suffix",
                "finding_stmt_crop_struggle",
                "finding_detail_observed_in",
                "finding_detail_logged_yield",
                "finding_soil_ph_acidic",
                "finding_soil_ph_neutral",
                "finding_soil_ph_alkaline",
                "finding_stmt_soil_ph_trend",
                "finding_detail_most_recent_ph",
                "finding_stmt_space_recurring_problem",
                "finding_stmt_space_severe_problem",
                "finding_reason_suffix",
                "finding_stmt_decision_override",
                "finding_stmt_decision_declined",
                "finding_detail_spaces_list",
                "finding_support_harvest",
                "finding_support_loss",
                "finding_value_unknown",
                "finding_support_failed_planting",
                "finding_support_ph_reading",
                "finding_support_experiment",
                "finding_support_linked_record",
                "finding_support_decision",
                "bed_capacity_source_cultivar_override",
                "bed_capacity_source_midpoint",
                "bed_capacity_source_max_bound",
                "bed_capacity_source_mature_width",
                "bed_capacity_source_lower_bound",
                "bed_capacity_source_default_fallback",
                "bed_capacity_generic_fallback_warning",
                "plant_detail_sources_scope_note",
                "map_editor_mode_move",
                "map_editor_edit_geometry_toggle",
                "map_editor_geometry_locked_hint",
                "map_editor_done_action",
                "map_editor_rotate_left_90",
                "map_editor_rotate_left_15",
                "map_editor_rotate_right_15",
                "map_editor_rotate_right_90",
                "map_editor_rotate_left_90_cd",
                "map_editor_rotate_left_15_cd",
                "map_editor_rotate_right_15_cd",
                "map_editor_rotate_right_90_cd",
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
