package com.mytuin.gardenplanner.platform.locale

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.mytuin.gardenplanner.domain.display.AppLanguage
import java.util.Locale

/**
 * Applies persisted EN / AF / System language preferences without adding AppCompat.
 *
 * Uses Android's native [LocaleManager] on API 33+ and updates the process
 * configuration on API 26–32. Guarded against redundant updates to avoid
 * Activity recreation loops.
 */
object AppLocaleController {
    fun normalizeLanguageTags(languageCode: String): String = AppLanguage.fromCode(languageCode).code

    /**
     * Resolves a system BCP-47 language tag to a language supported by the app.
     * Falls back to English ("en") when the system language isn't supported.
     */
    fun resolveSupportedLanguageTag(systemLanguageTag: String): String {
        val normalized = systemLanguageTag.trim().lowercase(Locale.ROOT)
        return if (normalized == "af" || normalized.startsWith("af-")) {
            AppLanguage.AFRIKAANS.code
        } else {
            AppLanguage.ENGLISH.code
        }
    }

    /**
     * Reads the OS-managed per-app language code on API 33+, or null on older APIs
     * (or if LocaleManager is unavailable).
     */
    fun readSystemAppLanguageCode(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val manager = context.getSystemService(LocaleManager::class.java) ?: return null
        val currentTags = manager.applicationLocales.toLanguageTags()
        return normalizeLanguageTags(currentTags)
    }

    fun applyLocale(
        context: Context,
        languageCode: String,
        recreateOnLegacyChange: Boolean = false,
    ) {
        val targetTags = normalizeLanguageTags(languageCode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = context.getSystemService(LocaleManager::class.java) ?: return
            val currentTags = manager.applicationLocales.toLanguageTags()
            if (currentTags != targetTags) {
                manager.applicationLocales =
                    if (targetTags.isEmpty()) {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(targetTags)
                    }
            }
        } else {
            val changed = applyLegacyConfiguration(context, targetTags)
            if (changed && recreateOnLegacyChange) {
                (context as? Activity)?.recreate()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun applyLegacyConfiguration(
        context: Context,
        targetTags: String,
    ): Boolean {
        val currentLocale =
            context.resources.configuration.locales
                .get(0)
        val targetLocale =
            if (targetTags.isEmpty()) {
                val systemLocale =
                    Resources
                        .getSystem()
                        .configuration.locales
                        .get(0) ?: Locale.getDefault()
                Locale.forLanguageTag(resolveSupportedLanguageTag(systemLocale.toLanguageTag()))
            } else {
                Locale.forLanguageTag(targetTags)
            }
        if (currentLocale?.language == targetLocale.language) return false
        Locale.setDefault(targetLocale)
        val config = context.resources.configuration
        config.setLocale(targetLocale)
        config.setLocales(LocaleList(targetLocale))
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
        return true
    }
}
