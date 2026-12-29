package com.mytuin.gardenplanner.ui.harvest

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.analytics.HarvestAnalyticsAggregator
import com.mytuin.gardenplanner.domain.analytics.HarvestAnalyticsSummary
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.SeasonReportCsvBuilder
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HarvestPeriodFilter {
    THIS_SEASON,
    THIS_YEAR,
    LAST_YEAR,
    ALL_TIME,
}

data class HarvestAnalyticsUiState(
    val isLoading: Boolean = true,
    val gardenName: String = "",
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val selectedPeriod: HarvestPeriodFilter = HarvestPeriodFilter.THIS_YEAR,
    val summary: HarvestAnalyticsSummary? = null,
    val suggestedCsvFileName: String = "mytuin_season_report.csv",
    val exportFeedbackRes: Int? = null,
    val errorRes: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HarvestAnalyticsViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        activeGardenRepository: ActiveGardenRepository,
        gardenRepository: GardenRepository,
        displayPreferencesRepository: DisplayPreferencesRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val _period = MutableStateFlow(HarvestPeriodFilter.THIS_YEAR)
        private val _exportFeedbackRes = MutableStateFlow<Int?>(null)
        private val _errorRes = MutableStateFlow<Int?>(null)

        @Volatile
        private var lastExportData: ExportPayload? = null

        private val _uiState = MutableStateFlow(HarvestAnalyticsUiState())
        val uiState: StateFlow<HarvestAnalyticsUiState> = _uiState.asStateFlow()

        init {
            val activeGardenFlow =
                activeGardenRepository.activeGardenId.flatMapLatest { id ->
                    if (id.isNullOrBlank()) flowOf(null) else gardenRepository.observeGarden(id)
                }

            val dataFlow =
                combine(
                    activeGardenFlow,
                    displayPreferencesRepository.preferences,
                    _period,
                ) { garden, prefs, period ->
                    HeaderState(garden, prefs.unitSystem, period)
                }.flatMapLatest { header ->
                    val garden = header.garden
                    if (garden == null) {
                        lastExportData = null
                        flowOf(
                            HarvestAnalyticsUiState(
                                isLoading = false,
                                unitSystem = header.unitSystem,
                                selectedPeriod = header.period,
                            ),
                        )
                    } else {
                        combine(
                            harvestRepository.observeHarvestsInGarden(garden.id),
                            harvestLossRepository.observeHarvestLossesInGarden(garden.id),
                            plantInstanceRepository.observePlantInstancesInGarden(garden.id),
                            plantRepository.observePlants(),
                            growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                        ) { harvests, losses, instances, plants, spaces ->
                            val plantNames = plants.associate { it.id to it.canonicalName }
                            val instanceNames =
                                instances.associate { inst ->
                                    val baseName = plantNames[inst.plantId] ?: inst.name ?: "Plant"
                                    inst.id to (inst.name?.takeIf { it.isNotBlank() } ?: baseName)
                                }
                            val spaceNames = spaces.associate { it.id to it.name }
                            val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(garden.resolvedZoneId()).toLocalDate()
                            val (start, end) = dateBoundsFor(header.period, today, garden.hemisphere)
                            val comparisonYear = comparisonYearFor(header.period, today)
                            val cropLookup: (String?) -> String = { id ->
                                id?.let { instanceNames[it] } ?: context.getString(R.string.harvest_analytics_unlinked)
                            }
                            val spaceLookup: (String?) -> String = { id ->
                                id?.let { spaceNames[it] } ?: context.getString(R.string.harvest_analytics_unassigned_space)
                            }
                            val summary =
                                HarvestAnalyticsAggregator.aggregate(
                                    harvests = harvests,
                                    losses = losses,
                                    cropNameForInstance = cropLookup,
                                    spaceNameForId = spaceLookup,
                                    filterStart = start,
                                    filterEnd = end,
                                    comparisonYear = comparisonYear,
                                )
                            val periodSlug = header.period.name.lowercase(Locale.ROOT)
                            lastExportData =
                                ExportPayload(
                                    gardenName = garden.name,
                                    periodLabel = periodSlug,
                                    summary = summary,
                                    harvests =
                                        harvests.filter {
                                            (start == null || !it.date.date.isBefore(start)) &&
                                                (end == null || !it.date.date.isAfter(end))
                                        },
                                    losses =
                                        losses.filter {
                                            (start == null || !it.date.date.isBefore(start)) &&
                                                (end == null || !it.date.date.isAfter(end))
                                        },
                                    cropLookup = cropLookup,
                                    spaceLookup = spaceLookup,
                                )
                            HarvestAnalyticsUiState(
                                isLoading = false,
                                gardenName = garden.name,
                                unitSystem = header.unitSystem,
                                selectedPeriod = header.period,
                                summary = summary,
                                suggestedCsvFileName = buildCsvFileName(garden.name, periodSlug, today),
                            )
                        }.flowOn(Dispatchers.Default)
                    }
                }

            viewModelScope.launch {
                combine(
                    dataFlow,
                    _exportFeedbackRes,
                    _errorRes,
                ) { state, feedbackRes, errRes ->
                    state.copy(
                        exportFeedbackRes = feedbackRes,
                        errorRes = errRes,
                    )
                }.collect { _uiState.value = it }
            }
        }

        fun selectPeriod(period: HarvestPeriodFilter) {
            _period.value = period
        }

        fun exportCsvToUri(uri: Uri) {
            val payload = lastExportData ?: return
            viewModelScope.launch {
                try {
                    val csv =
                        withContext(Dispatchers.Default) {
                            SeasonReportCsvBuilder.build(
                                gardenName = payload.gardenName,
                                periodLabel = payload.periodLabel,
                                summary = payload.summary,
                                harvests = payload.harvests,
                                losses = payload.losses,
                                cropNameForInstance = payload.cropLookup,
                                spaceNameForId = payload.spaceLookup,
                            )
                        }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: throw IOException("Unable to open output stream")
                    }
                    _exportFeedbackRes.value = R.string.harvest_export_success
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to export season report CSV", e)
                    _errorRes.value = R.string.harvest_export_error
                }
            }
        }

        fun clearMessages() {
            _exportFeedbackRes.value = null
            _errorRes.value = null
        }

        private fun dateBoundsFor(
            period: HarvestPeriodFilter,
            today: LocalDate,
            hemisphere: Hemisphere,
        ): Pair<LocalDate?, LocalDate?> =
            when (period) {
                HarvestPeriodFilter.ALL_TIME -> null to null
                HarvestPeriodFilter.THIS_YEAR -> LocalDate.of(today.year, 1, 1) to LocalDate.of(today.year, 12, 31)
                HarvestPeriodFilter.LAST_YEAR -> LocalDate.of(today.year - 1, 1, 1) to LocalDate.of(today.year - 1, 12, 31)
                HarvestPeriodFilter.THIS_SEASON -> {
                    val m = today.monthValue
                    val startMonth =
                        when (m) {
                            in 3..5 -> 3
                            in 6..8 -> 6
                            in 9..11 -> 9
                            else -> 12
                        }
                    val startYear = if (startMonth == 12 && m <= 2) today.year - 1 else today.year
                    val start = LocalDate.of(startYear, startMonth, 1)
                    val end = start.plusMonths(3).minusDays(1)
                    val _unused = hemisphere
                    start to end
                }
            }

        private fun comparisonYearFor(
            period: HarvestPeriodFilter,
            today: LocalDate,
        ): Int = if (period == HarvestPeriodFilter.LAST_YEAR) today.year - 1 else today.year

        private fun buildCsvFileName(
            gardenName: String,
            periodSlug: String,
            today: LocalDate,
        ): String {
            val safeGarden =
                gardenName
                    .lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(24)
                    .ifEmpty { "garden" }
            return "mytuin_${safeGarden}_${periodSlug}_$today.csv"
        }

        private data class HeaderState(
            val garden: Garden?,
            val unitSystem: UnitSystem,
            val period: HarvestPeriodFilter,
        )

        private data class ExportPayload(
            val gardenName: String,
            val periodLabel: String,
            val summary: HarvestAnalyticsSummary,
            val harvests: List<Harvest>,
            val losses: List<HarvestLoss>,
            val cropLookup: (String?) -> String,
            val spaceLookup: (String?) -> String,
        )

        private companion object {
            const val TAG = "HarvestAnalyticsVM"
        }
    }
