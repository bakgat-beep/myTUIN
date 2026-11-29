package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere

private const val MAX_FILTERED_DROPDOWN_ITEMS = 40
private val DROPDOWN_MAX_HEIGHT = 280.dp

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryDropdownField(
    countryCode: String,
    countries: List<Country>,
    onCountrySelected: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorText: String? = null,
    onRawCodeChange: ((String) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedCountry = remember(countryCode, countries) { countries.firstOrNull { it.code.equals(countryCode, ignoreCase = true) } }
    val initialText = formatCountryDisplay(countryCode, selectedCountry)
    var searchText by remember(countryCode, selectedCountry) { mutableStateOf(initialText) }

    LaunchedEffect(initialText) {
        searchText = initialText
    }

    val filtered = remember(searchText, countries, selectedCountry) { filterCountryList(searchText, countries, selectedCountry) }

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = searchText,
            onValueChange = { typed ->
                searchText = typed
                expanded = true
                notifyRawCountryCodeIfValid(typed, onRawCodeChange)
            },
            label = { Text(stringResource(R.string.garden_detail_country_label)) },
            placeholder = { Text(stringResource(R.string.location_country_placeholder)) },
            isError = isError,
            supportingText = errorText?.let { msg -> { Text(msg) } },
            singleLine = true,
            enabled = enabled,
            trailingIcon = {
                CountryTrailingIcon(
                    hasText = searchText.isNotEmpty(),
                    enabled = enabled,
                    expanded = expanded,
                    onClear = {
                        searchText = ""
                        onCountrySelected("")
                    },
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .testTag("garden_country_dropdown"),
        )
        CountryMenuDropdown(
            expanded = expanded && filtered.isNotEmpty(),
            filtered = filtered,
            onSelect = { country ->
                searchText = formatCountryLabel(country)
                onCountrySelected(country.code)
                expanded = false
            },
            onDismiss = { expanded = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryTrailingIcon(
    hasText: Boolean,
    enabled: Boolean,
    expanded: Boolean,
    onClear: () -> Unit,
) {
    if (hasText && enabled) {
        IconButton(onClick = onClear) {
            Icon(
                imageVector = Icons.Filled.Clear,
                contentDescription = stringResource(R.string.location_clear_selection),
            )
        }
    } else {
        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun androidx.compose.material3.ExposedDropdownMenuBoxScope.CountryMenuDropdown(
    expanded: Boolean,
    filtered: List<Country>,
    onSelect: (Country) -> Unit,
    onDismiss: () -> Unit,
) {
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = DROPDOWN_MAX_HEIGHT),
    ) {
        filtered.forEach { country ->
            DropdownMenuItem(
                text = { Text(formatCountryLabel(country)) },
                onClick = { onSelect(country) },
            )
        }
    }
}

private fun formatCountryLabel(country: Country): String = "${country.name} (${country.code})"

private fun formatCountryDisplay(
    countryCode: String,
    selectedCountry: Country?,
): String =
    when {
        selectedCountry != null -> formatCountryLabel(selectedCountry)
        countryCode.isNotBlank() -> countryCode
        else -> ""
    }

private fun filterCountryList(
    searchText: String,
    countries: List<Country>,
    selectedCountry: Country?,
): List<Country> {
    val selectedLabel = selectedCountry?.let(::formatCountryLabel)
    val query = if (searchText == selectedLabel) "" else searchText.trim()
    val matches =
        if (query.isBlank()) {
            countries
        } else {
            countries.filter { it.name.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true) }
        }
    return matches.take(MAX_FILTERED_DROPDOWN_ITEMS)
}

private fun notifyRawCountryCodeIfValid(
    typed: String,
    onRawCodeChange: ((String) -> Unit)?,
) {
    if (onRawCodeChange == null) return
    val trimmed = typed.trim()
    if (trimmed.isEmpty() || (trimmed.length == 2 && trimmed.all { it.isLetter() })) {
        onRawCodeChange(trimmed.uppercase())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegionDropdownField(
    region: String,
    countryCode: String,
    onRegionChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val suggestions = remember(countryCode) { GardenLocationReference.regionsForCountry(countryCode) }
    var expanded by remember { mutableStateOf(false) }
    val filtered = remember(region, suggestions) { filterSuggestions(region, suggestions) }

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { if (enabled && filtered.isNotEmpty()) expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = region,
            onValueChange = { typed ->
                onRegionChange(typed)
                if (suggestions.isNotEmpty()) expanded = true
            },
            label = { Text(stringResource(R.string.garden_detail_region_label)) },
            placeholder = { Text(stringResource(R.string.location_region_placeholder)) },
            singleLine = true,
            enabled = enabled,
            trailingIcon = {
                if (suggestions.isNotEmpty()) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .testTag("garden_region_dropdown"),
        )
        RegionSuggestionsMenu(
            expanded = expanded && filtered.isNotEmpty(),
            options = filtered,
            onSelect = { option ->
                onRegionChange(option)
                expanded = false
            },
            onDismiss = { expanded = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun androidx.compose.material3.ExposedDropdownMenuBoxScope.RegionSuggestionsMenu(
    expanded: Boolean,
    options: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = DROPDOWN_MAX_HEIGHT),
    ) {
        options.forEach { option ->
            DropdownMenuItem(
                text = { Text(option) },
                onClick = { onSelect(option) },
            )
        }
    }
}

private fun filterSuggestions(
    query: String,
    suggestions: List<String>,
): List<String> =
    if (query.isBlank() || query in suggestions) {
        suggestions
    } else {
        suggestions.filter { it.contains(query.trim(), ignoreCase = true) }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimezoneDropdownField(
    timezone: String,
    countryCode: String,
    onTimezoneChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val allZones = remember(countryCode) { GardenLocationReference.timezoneOptions(countryCode) }
    var expanded by remember { mutableStateOf(false) }
    val filtered =
        remember(timezone, allZones) {
            val query = timezone.trim()
            val matches =
                if (query.isBlank() || query in allZones) {
                    allZones
                } else {
                    allZones.filter { it.contains(query, ignoreCase = true) }
                }
            matches.take(MAX_FILTERED_DROPDOWN_ITEMS)
        }

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = timezone,
            onValueChange = { typed ->
                onTimezoneChange(typed)
                expanded = true
            },
            label = { Text(stringResource(R.string.garden_detail_timezone_label)) },
            placeholder = { Text(stringResource(R.string.location_timezone_placeholder)) },
            singleLine = true,
            enabled = enabled,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .testTag("garden_timezone_dropdown"),
        )
        ExposedDropdownMenu(
            expanded = expanded && filtered.isNotEmpty(),
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = DROPDOWN_MAX_HEIGHT),
        ) {
            filtered.forEach { zoneId ->
                DropdownMenuItem(
                    text = { Text(GardenLocationReference.formatTimezoneOption(zoneId)) },
                    onClick = {
                        onTimezoneChange(zoneId)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HemisphereDropdownField(
    selected: Hemisphere,
    onSelect: (Hemisphere) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = stringResource(hemisphereDropdownLabelRes(selected)),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.garden_detail_hemisphere_label)) },
            placeholder = { Text(stringResource(R.string.location_hemisphere_placeholder)) },
            enabled = enabled,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("garden_hemisphere_dropdown"),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Hemisphere.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(hemisphereDropdownLabelRes(option))) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun hemisphereDropdownLabelRes(hemisphere: Hemisphere): Int =
    when (hemisphere) {
        Hemisphere.NORTHERN -> R.string.hemisphere_northern
        Hemisphere.SOUTHERN -> R.string.hemisphere_southern
        Hemisphere.EQUATORIAL -> R.string.hemisphere_equatorial
        Hemisphere.GLOBAL -> R.string.hemisphere_global
        Hemisphere.UNKNOWN -> R.string.hemisphere_unknown
    }
