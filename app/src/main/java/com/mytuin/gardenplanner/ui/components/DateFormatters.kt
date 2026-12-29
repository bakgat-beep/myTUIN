package com.mytuin.gardenplanner.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared thread-safe cache for immutable java.time DateTimeFormatter instances
 * so list rows and interactive scrubbers do not allocate formatters per item or frame.
 */
object DateFormatters {
    private val mediumDateCache = ConcurrentHashMap<Locale, DateTimeFormatter>()

    @Composable
    fun currentLocale(): Locale {
        val config = LocalConfiguration.current
        return if (!config.locales.isEmpty) config.locales[0] else Locale.getDefault()
    }

    @Composable
    fun rememberMediumDate(
        epochMillis: Long,
        zoneId: ZoneId,
    ): String {
        val locale = currentLocale()
        return remember(epochMillis, zoneId, locale) {
            formatMediumDate(epochMillis, zoneId, locale)
        }
    }

    @Composable
    fun rememberMediumDate(date: LocalDate): String {
        val locale = currentLocale()
        return remember(date, locale) {
            formatMediumDate(date, locale)
        }
    }

    fun formatMediumDate(
        epochMillis: Long,
        zoneId: ZoneId,
        locale: Locale = Locale.getDefault(),
    ): String =
        formatMediumDate(
            date =
                Instant
                    .ofEpochMilli(epochMillis)
                    .atZone(zoneId)
                    .toLocalDate(),
            locale = locale,
        )

    fun formatMediumDate(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatter =
            mediumDateCache.getOrPut(locale) {
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            }
        return date.format(formatter)
    }
}
