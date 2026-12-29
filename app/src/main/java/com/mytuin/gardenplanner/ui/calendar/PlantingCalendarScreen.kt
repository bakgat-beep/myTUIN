package com.mytuin.gardenplanner.ui.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.planning.FrostAndSuccessionPlanner
import com.mytuin.gardenplanner.domain.planning.FrostCountdown
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.monthShortLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantingCalendarScreen(
    onBack: () -> Unit,
    viewModel: PlantingCalendarViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showFrostDialog by rememberSaveable { mutableStateOf(false) }
    var selectedCropId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCrop = selectedCropId?.let { id -> uiState.crops.firstOrNull { it.plantId == id } }

    LaunchedEffect(uiState.feedbackRes, uiState.errorRes) {
        val msgRes = uiState.feedbackRes ?: uiState.errorRes ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(context.getString(msgRes))
        } finally {
            viewModel.clearMessages()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(stringResource(R.string.calendar_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("calendar_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("calendar_crop_list"),
            contentPadding = PaddingValues(Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            item {
                FrostProfileCard(
                    frost = uiState.frostCountdown,
                    onEdit = { showFrostDialog = true },
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    FilterChip(
                        selected = uiState.sowNowOnly,
                        onClick = viewModel::toggleSowNow,
                        label = { Text(stringResource(R.string.calendar_filter_sow_now)) },
                        modifier = Modifier.testTag("calendar_filter_sow_now"),
                    )
                    FilterChip(
                        selected = uiState.frostHardyOnly,
                        onClick = viewModel::toggleFrostHardy,
                        label = { Text(stringResource(R.string.calendar_filter_frost_hardy)) },
                        modifier = Modifier.testTag("calendar_filter_frost_hardy"),
                    )
                }
            }
            item {
                CalendarLegendRow()
            }
            item {
                MonthHeaderRow(currentMonth = uiState.currentMonth)
            }
            if (uiState.crops.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.calendar_empty_title),
                        description = stringResource(R.string.calendar_empty_desc),
                        icon = Icons.Outlined.CalendarMonth,
                    )
                }
            } else {
                items(uiState.crops, key = { it.plantId }) { crop ->
                    CalendarCropGanttCard(
                        crop = crop,
                        garden = uiState.garden,
                        currentMonth = uiState.currentMonth,
                        onClick = { selectedCropId = crop.plantId },
                    )
                }
            }
        }
    }

    val currentGarden = uiState.garden
    if (showFrostDialog && currentGarden != null) {
        EditFrostProfileDialog(
            garden = currentGarden,
            onDismiss = { showFrostDialog = false },
            onSave = { sm, sd, am, ad, zone ->
                showFrostDialog = false
                viewModel.saveFrostDates(sm, sd, am, ad, zone)
            },
        )
    }

    if (selectedCrop != null) {
        val noteFormat = stringResource(R.string.succession_plan_note_format)
        val noteWithHarvestFormat = stringResource(R.string.succession_plan_note_harvest_format)
        SuccessionSeriesDialog(
            crop = selectedCrop,
            defaultStartDate = uiState.today,
            onDismiss = { selectedCropId = null },
            onConfirm = { start, intervalWeeks, batches ->
                viewModel.createSuccessionSeries(
                    crop = selectedCrop,
                    startDate = start,
                    intervalWeeks = intervalWeeks,
                    batchCount = batches,
                    noteFormat = noteFormat,
                    noteWithHarvestFormat = noteWithHarvestFormat,
                )
                selectedCropId = null
            },
        )
    }
}

@Composable
private fun FrostProfileCard(
    frost: FrostCountdown?,
    onEdit: () -> Unit,
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("calendar_frost_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.frost_card_title), style = MaterialTheme.typography.titleSmall)
                }
                if (frost?.lastSpringFrostDate != null || frost?.firstAutumnFrostDate != null) {
                    val springText = frost.lastSpringFrostDate?.format(dateFmt) ?: "—"
                    val autumnText = frost.firstAutumnFrostDate?.format(dateFmt) ?: "—"
                    Text(
                        text = stringResource(R.string.frost_dates_summary, springText, autumnText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val countdownParts =
                        buildList {
                            frost.daysUntilLastSpringFrost?.let {
                                add(stringResource(R.string.frost_days_until_spring, it))
                            }
                            frost.daysUntilFirstAutumnFrost?.let {
                                add(stringResource(R.string.frost_days_until_autumn, it))
                            }
                        }
                    if (countdownParts.isNotEmpty()) {
                        Text(
                            text = countdownParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        if (!frost.hardinessZone.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.frost_zone_label_format, frost.hardinessZone),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!frost.isUserConfirmed) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.frost_unconfirmed_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.frost_not_set_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("calendar_edit_frost_button")) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.frost_edit_action))
            }
        }
    }
}

@Composable
private fun CalendarLegendRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        GanttLegendDot(MaterialTheme.colorScheme.primary, stringResource(R.string.calendar_legend_sow))
        GanttLegendDot(MaterialTheme.colorScheme.tertiary, stringResource(R.string.calendar_legend_transplant))
        GanttLegendDot(MaterialTheme.colorScheme.secondary, stringResource(R.string.calendar_legend_harvest))
    }
}

@Composable
private fun GanttLegendDot(
    color: androidx.compose.ui.graphics.Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(color = color, shape = RoundedCornerShape(4.dp), modifier = Modifier.size(10.dp)) {}
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthHeaderRow(currentMonth: Int) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s)) {
        for (m in 1..12) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val monthText = monthShortLabelRes(m)?.let { stringResource(it).take(1) } ?: m.toString()
                Text(
                    text = monthText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (m == currentMonth) FontWeight.Bold else FontWeight.Normal,
                    color = if (m == currentMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalendarCropGanttCard(
    crop: CalendarCropRow,
    garden: Garden?,
    currentMonth: Int,
    onClick: () -> Unit,
) {
    val sowColor = MaterialTheme.colorScheme.primary
    val transplantColor = MaterialTheme.colorScheme.tertiary
    val harvestColor = MaterialTheme.colorScheme.secondary
    val frostBgColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val todayLineColor = MaterialTheme.colorScheme.error

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("calendar_crop_${crop.plantId}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = crop.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Spacing.s))
                crop.daysToMaturity?.let { days ->
                    Text(
                        text = stringResource(R.string.calendar_dtm_format, days),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val cellWidth = size.width / 12f
                for (m in 1..12) {
                    val x = (m - 1) * cellWidth
                    if (FrostAndSuccessionPlanner.isFrostRiskMonth(m, garden)) {
                        drawRect(color = frostBgColor, topLeft = Offset(x, 0f), size = Size(cellWidth, size.height))
                    }
                    if (m in crop.sowingMonths) {
                        drawRoundRect(
                            color = sowColor,
                            topLeft = Offset(x + 1f, 2f),
                            size = Size((cellWidth - 2f).coerceAtLeast(2f), 6.dp.toPx()),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                    if (m in crop.transplantingMonths) {
                        drawRoundRect(
                            color = transplantColor,
                            topLeft = Offset(x + 1f, 10.dp.toPx()),
                            size = Size((cellWidth - 2f).coerceAtLeast(2f), 6.dp.toPx()),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                    if (m in crop.harvestMonths) {
                        drawRoundRect(
                            color = harvestColor,
                            topLeft = Offset(x + 1f, 18.dp.toPx()),
                            size = Size((cellWidth - 2f).coerceAtLeast(2f), 6.dp.toPx()),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
                val todayX = (currentMonth - 0.5f) * cellWidth
                drawLine(
                    color = todayLineColor,
                    start = Offset(todayX, 0f),
                    end = Offset(todayX, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

@Composable
private fun EditFrostProfileDialog(
    garden: Garden,
    onDismiss: () -> Unit,
    onSave: (Int?, Int?, Int?, Int?, String?) -> Unit,
) {
    var springMonth by rememberSaveable { mutableStateOf(garden.lastSpringFrostMonth?.toString().orEmpty()) }
    var springDay by rememberSaveable { mutableStateOf(garden.lastSpringFrostDay?.toString().orEmpty()) }
    var autumnMonth by rememberSaveable { mutableStateOf(garden.firstAutumnFrostMonth?.toString().orEmpty()) }
    var autumnDay by rememberSaveable { mutableStateOf(garden.firstAutumnFrostDay?.toString().orEmpty()) }
    var zone by rememberSaveable { mutableStateOf(garden.hardinessZone.orEmpty()) }
    var showValidationError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.frost_edit_action)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(stringResource(R.string.frost_last_spring_label), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    OutlinedTextField(
                        value = springMonth,
                        onValueChange = {
                            springMonth = it.filter(Char::isDigit).take(2)
                            showValidationError = false
                        },
                        label = { Text(stringResource(R.string.frost_month_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = springDay,
                        onValueChange = {
                            springDay = it.filter(Char::isDigit).take(2)
                            showValidationError = false
                        },
                        label = { Text(stringResource(R.string.frost_day_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(stringResource(R.string.frost_first_autumn_label), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    OutlinedTextField(
                        value = autumnMonth,
                        onValueChange = {
                            autumnMonth = it.filter(Char::isDigit).take(2)
                            showValidationError = false
                        },
                        label = { Text(stringResource(R.string.frost_month_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = autumnDay,
                        onValueChange = {
                            autumnDay = it.filter(Char::isDigit).take(2)
                            showValidationError = false
                        },
                        label = { Text(stringResource(R.string.frost_day_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it.take(12) },
                    label = { Text(stringResource(R.string.frost_zone_input_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showValidationError) {
                    Text(
                        text = stringResource(R.string.frost_validation_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sm = springMonth.toIntOrNull()
                    val sd = springDay.toIntOrNull()
                    val am = autumnMonth.toIntOrNull()
                    val ad = autumnDay.toIntOrNull()
                    val rawPartialSpring = springMonth.isNotBlank() != springDay.isNotBlank()
                    val rawPartialAutumn = autumnMonth.isNotBlank() != autumnDay.isNotBlank()
                    val valid =
                        !rawPartialSpring &&
                            !rawPartialAutumn &&
                            PlantingCalendarViewModel.isValidFrostProfile(sm, sd, am, ad)
                    if (!valid) {
                        showValidationError = true
                    } else {
                        onSave(sm, sd, am, ad, zone)
                    }
                },
                modifier = Modifier.testTag("frost_save_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuccessionSeriesDialog(
    crop: CalendarCropRow,
    defaultStartDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, Int, Int) -> Unit,
) {
    var startDateEpochDay by rememberSaveable { mutableStateOf(defaultStartDate.toEpochDay()) }
    val startDate = remember(startDateEpochDay) { LocalDate.ofEpochDay(startDateEpochDay) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var intervalWeeks by rememberSaveable { mutableIntStateOf(2) }
    var batchCount by rememberSaveable { mutableIntStateOf(3) }
    val batches =
        remember(startDate, intervalWeeks, batchCount, crop.daysToMaturity) {
            FrostAndSuccessionPlanner.generateSuccessionSeries(startDate, intervalWeeks, batchCount, crop.daysToMaturity)
        }
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.succession_dialog_title, crop.name)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().testTag("succession_start_date_button"),
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.succession_start_date_label, startDate.format(fmt)))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.succession_interval_label, intervalWeeks), style = MaterialTheme.typography.bodyMedium)
                    Row {
                        IconButton(
                            onClick = { intervalWeeks = (intervalWeeks - 1).coerceAtLeast(1) },
                            enabled = intervalWeeks > 1,
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.stepper_decrease_cd))
                        }
                        IconButton(
                            onClick = { intervalWeeks = (intervalWeeks + 1).coerceAtMost(16) },
                            enabled = intervalWeeks < 16,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.stepper_increase_cd))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.succession_batches_label, batchCount), style = MaterialTheme.typography.bodyMedium)
                    Row {
                        IconButton(
                            onClick = { batchCount = (batchCount - 1).coerceAtLeast(1) },
                            enabled = batchCount > 1,
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.stepper_decrease_cd))
                        }
                        IconButton(
                            onClick = { batchCount = (batchCount + 1).coerceAtMost(12) },
                            enabled = batchCount < 12,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.stepper_increase_cd))
                        }
                    }
                }
                Text(stringResource(R.string.succession_preview_title), style = MaterialTheme.typography.labelMedium)
                batches.forEach { b ->
                    val harvestSuffix =
                        b.expectedHarvestDate?.let { " → ${it.format(fmt)}" }.orEmpty()
                    Text(
                        text = "#${b.batchIndex}: ${b.sowDate.format(fmt)}$harvestSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(startDate, intervalWeeks, batchCount) },
                modifier = Modifier.testTag("succession_confirm_button"),
            ) {
                Text(stringResource(R.string.succession_create_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )

    if (showDatePicker) {
        val initialMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            startDateEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.form_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
