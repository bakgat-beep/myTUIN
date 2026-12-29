package com.mytuin.gardenplanner.ui.weather

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.weather.DailyWeatherForecast
import com.mytuin.gardenplanner.domain.weather.WeatherAlert
import com.mytuin.gardenplanner.domain.weather.WeatherAlertKind
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeatherSummaryCard(
    modifier: Modifier = Modifier,
    viewModel: WeatherCardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (!state.enabled) return

    Card(
        modifier = modifier.fillMaxWidth().testTag("home_weather_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Icon(Icons.Outlined.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.weather_card_title), style = MaterialTheme.typography.titleSmall)
                }
                if (state.hasCoordinates) {
                    IconButton(
                        onClick = viewModel::refreshWeather,
                        enabled = !state.isRefreshing,
                        modifier = Modifier.testTag("weather_refresh_button"),
                    ) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.weather_refresh_action))
                        }
                    }
                }
            }

            if (!state.hasCoordinates) {
                Text(
                    text = stringResource(R.string.weather_missing_coords_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }

            state.alerts.forEach { alert ->
                WeatherAlertPill(alert, state.unitSystem)
            }

            val snapshot = state.snapshot
            if (snapshot != null && snapshot.daily.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    snapshot.daily.forEach { day ->
                        DailyForecastTile(day, state.unitSystem)
                    }
                }
                val context = LocalContext.current
                val timePattern = if (DateFormat.is24HourFormat(context)) "d MMM HH:mm" else "d MMM h:mm a"
                val updatedStr =
                    Instant
                        .ofEpochMilli(snapshot.fetchedAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
                Text(
                    text = stringResource(R.string.weather_attribution_updated, snapshot.attribution, updatedStr),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(state.errorRes ?: R.string.weather_loading_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val errRes = state.errorRes
            if (errRes != null && snapshot != null) {
                Text(
                    text = stringResource(errRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun WeatherAlertPill(
    alert: WeatherAlert,
    unitSystem: UnitSystem,
) {
    val (container, icon, text) =
        when (alert.kind) {
            WeatherAlertKind.FROST_RISK ->
                Triple(
                    MaterialTheme.colorScheme.errorContainer,
                    Icons.Outlined.AcUnit,
                    stringResource(
                        R.string.weather_alert_frost,
                        formatTemp(alert.triggerValue, unitSystem),
                        alert.affectedCropCount,
                    ),
                )
            WeatherAlertKind.HEATWAVE_RISK ->
                Triple(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    Icons.Outlined.WbSunny,
                    stringResource(
                        R.string.weather_alert_heat,
                        formatTemp(alert.triggerValue, unitSystem),
                        alert.affectedCropCount,
                    ),
                )
            WeatherAlertKind.RAIN_DELAY_WATERING -> {
                val rainLabel =
                    if (alert.triggerIsPercent) {
                        String.format(Locale.getDefault(), "%.0f%%", alert.triggerValue)
                    } else if (unitSystem == UnitSystem.IMPERIAL) {
                        String.format(Locale.getDefault(), "%.2f in", alert.triggerValue / 25.4)
                    } else {
                        String.format(Locale.getDefault(), "%.0f mm", alert.triggerValue)
                    }
                Triple(
                    MaterialTheme.colorScheme.primaryContainer,
                    Icons.Outlined.WaterDrop,
                    stringResource(R.string.weather_alert_rain_delay, rainLabel),
                )
            }
        }
    Surface(color = container, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DailyForecastTile(
    day: DailyWeatherForecast,
    unitSystem: UnitSystem,
) {
    val dayName = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    val highStr = formatTemp(day.tempMaxC, unitSystem)
    val lowStr = formatTemp(day.tempMinC, unitSystem)
    val soilStr = day.soilTempC?.let { formatTemp(it, unitSystem) }
    val precipText = day.precipitationProbabilityPercent?.let { "$it%" } ?: "—"
    val cdText =
        when {
            day.precipitationProbabilityPercent != null && soilStr != null ->
                stringResource(R.string.weather_tile_soil_cd, dayName, highStr, lowStr, day.precipitationProbabilityPercent, soilStr)
            day.precipitationProbabilityPercent != null ->
                stringResource(R.string.weather_tile_cd, dayName, highStr, lowStr, day.precipitationProbabilityPercent)
            soilStr != null ->
                stringResource(R.string.weather_tile_no_precip_soil_cd, dayName, highStr, lowStr, soilStr)
            else ->
                stringResource(R.string.weather_tile_no_precip_cd, dayName, highStr, lowStr)
        }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = cdText },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dayName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = highStr,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = lowStr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = precipText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            soilStr?.let { soil ->
                Text(
                    text = stringResource(R.string.weather_soil_temp_short, soil),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatTemp(
    tempC: Double,
    unitSystem: UnitSystem,
): String =
    if (unitSystem == UnitSystem.IMPERIAL) {
        String.format(Locale.getDefault(), "%.0f°F", tempC * 9.0 / 5.0 + 32.0)
    } else {
        String.format(Locale.getDefault(), "%.0f°C", tempC)
    }
