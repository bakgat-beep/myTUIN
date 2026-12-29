package com.mytuin.gardenplanner.ui.calendar

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewPlan
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.planning.FrostAndSuccessionPlanner
import com.mytuin.gardenplanner.domain.planning.FrostCountdown
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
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

data class CalendarCropRow(
    val plantId: String,
    val name: String,
    val frostSensitivity: FrostSensitivity?,
    val daysToMaturity: Int?,
    val sowingMonths: Set<Int>,
    val transplantingMonths: Set<Int>,
    val harvestMonths: Set<Int>,
) {
    val isFrostHardy: Boolean
        get() = frostSensitivity == FrostSensitivity.TOLERANT || frostSensitivity == FrostSensitivity.VERY_TOLERANT

    fun canSowInMonth(month: Int): Boolean = month in sowingMonths || month in transplantingMonths
}

data class PlantingCalendarUiState(
    val isLoading: Boolean = true,
    val garden: Garden? = null,
    val frostCountdown: FrostCountdown? = null,
    val currentMonth: Int = LocalDate.now().monthValue,
    val today: LocalDate = LocalDate.now(),
    val sowNowOnly: Boolean = false,
    val frostHardyOnly: Boolean = false,
    val crops: List<CalendarCropRow> = emptyList(),
    val feedbackRes: Int? = null,
    val errorRes: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlantingCalendarViewModel
    @Inject
    constructor(
        activeGardenRepository: ActiveGardenRepository,
        private val gardenRepository: GardenRepository,
        private val plantRepository: PlantRepository,
        private val createPlan: CreatePlan,
        private val planRepository: PlanRepository,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) : ViewModel() {
        private val _sowNowOnly = MutableStateFlow(false)
        private val _frostHardyOnly = MutableStateFlow(false)
        private val _feedbackRes = MutableStateFlow<Int?>(null)
        private val _errorRes = MutableStateFlow<Int?>(null)

        private val _uiState = MutableStateFlow(PlantingCalendarUiState())
        val uiState: StateFlow<PlantingCalendarUiState> = _uiState.asStateFlow()

        init {
            val activeGardenFlow =
                activeGardenRepository.activeGardenId.flatMapLatest { id ->
                    if (id.isNullOrBlank()) flowOf(null) else gardenRepository.observeGarden(id)
                }

            val dataFlow =
                combine(
                    activeGardenFlow,
                    plantRepository.observePlants(),
                    plantRepository.observeAllTemporalFacts(),
                    plantRepository.observeAllNumericFacts(),
                    combine(_sowNowOnly, _frostHardyOnly) { s, f -> s to f },
                ) { garden, plants, temporalFacts, numericFacts, (sowNowOnly, frostHardyOnly) ->
                    val zoneId = garden?.resolvedZoneId() ?: ZoneId.systemDefault()
                    val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
                    val temporalByPlant = temporalFacts.groupBy { it.plantId }
                    val maturityByPlant =
                        numericFacts
                            .filter { it.factKind == PlantNumericFactKind.DAYS_TO_MATURITY }
                            .groupBy { it.plantId }
                            .mapValues { (_, facts) ->
                                facts
                                    .sortedWith(
                                        compareByDescending<com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact> {
                                            it.typicalValue != null
                                        }.thenByDescending { it.minValue != null },
                                    ).firstNotNullOfOrNull { (it.typicalValue ?: it.minValue ?: it.maxValue)?.toInt() }
                            }

                    val rows =
                        plants
                            .filter { it.isCatalogVisible() }
                            .map { plant ->
                                val facts = temporalByPlant[plant.id].orEmpty()
                                CalendarCropRow(
                                    plantId = plant.id,
                                    name = plant.canonicalName,
                                    frostSensitivity = plant.frostSensitivity,
                                    daysToMaturity = maturityByPlant[plant.id],
                                    sowingMonths = expandMonths(facts.filter { it.factKind == PlantTemporalFactKind.SOWING_PERIOD }),
                                    transplantingMonths =
                                        expandMonths(
                                            facts.filter {
                                                it.factKind == PlantTemporalFactKind.TRANSPLANTING_PERIOD ||
                                                    it.factKind == PlantTemporalFactKind.PLANTING_PERIOD
                                            },
                                        ),
                                    harvestMonths = expandMonths(facts.filter { it.factKind == PlantTemporalFactKind.HARVEST_PERIOD }),
                                )
                            }.filter {
                                it.sowingMonths.isNotEmpty() ||
                                    it.transplantingMonths.isNotEmpty() ||
                                    it.harvestMonths.isNotEmpty()
                            }.filter { !sowNowOnly || it.canSowInMonth(today.monthValue) }
                            .filter { !frostHardyOnly || it.isFrostHardy }
                            .sortedBy { it.name }

                    PlantingCalendarUiState(
                        isLoading = false,
                        garden = garden,
                        frostCountdown = garden?.let { FrostAndSuccessionPlanner.frostCountdown(it, today) },
                        currentMonth = today.monthValue,
                        today = today,
                        sowNowOnly = sowNowOnly,
                        frostHardyOnly = frostHardyOnly,
                        crops = rows,
                    )
                }.flowOn(Dispatchers.Default)

            viewModelScope.launch {
                combine(dataFlow, _feedbackRes, _errorRes) { state, feedbackRes, errorRes ->
                    state.copy(feedbackRes = feedbackRes, errorRes = errorRes)
                }.collect { _uiState.value = it }
            }
        }

        fun toggleSowNow() {
            _sowNowOnly.value = !_sowNowOnly.value
        }

        fun toggleFrostHardy() {
            _frostHardyOnly.value = !_frostHardyOnly.value
        }

        fun saveFrostDates(
            springMonth: Int?,
            springDay: Int?,
            autumnMonth: Int?,
            autumnDay: Int?,
            zone: String?,
        ) {
            if (!isValidFrostProfile(springMonth, springDay, autumnMonth, autumnDay)) {
                _errorRes.value = R.string.frost_validation_error
                return
            }
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                try {
                    gardenRepository.updateFrostProfile(
                        id = gardenId,
                        lastSpringFrostMonth = springMonth,
                        lastSpringFrostDay = springDay,
                        firstAutumnFrostMonth = autumnMonth,
                        firstAutumnFrostDay = autumnDay,
                        hardinessZone = zone?.trim()?.takeIf { it.isNotEmpty() },
                        userConfirmed = true,
                        updatedAt = clock.nowMillis(),
                    )
                    _feedbackRes.value = R.string.frost_saved_feedback
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update frost profile", e)
                    _errorRes.value = R.string.frost_error_save
                }
            }
        }

        fun createSuccessionSeries(
            crop: CalendarCropRow,
            startDate: LocalDate,
            intervalWeeks: Int,
            batchCount: Int,
            noteFormat: String = "%1\$s #%2\$d/%3\$d",
            noteWithHarvestFormat: String = "%1\$s #%2\$d/%3\$d (%4\$s)",
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                try {
                    val batches =
                        FrostAndSuccessionPlanner.generateSuccessionSeries(
                            startDate = startDate,
                            intervalWeeks = intervalWeeks,
                            batchCount = batchCount,
                            daysToMaturity = crop.daysToMaturity,
                        )
                    transactionRunner.runInTransaction {
                        batches.forEach { batch ->
                            val note =
                                if (batch.expectedHarvestDate != null) {
                                    String.format(
                                        noteWithHarvestFormat,
                                        crop.name,
                                        batch.batchIndex,
                                        batches.size,
                                        batch.expectedHarvestDate.toString(),
                                    )
                                } else {
                                    String.format(
                                        noteFormat,
                                        crop.name,
                                        batch.batchIndex,
                                        batches.size,
                                    )
                                }
                            val planId =
                                createPlan(
                                    NewPlan(
                                        gardenId = gardenId,
                                        planType = ActivityType.PLANTING,
                                        status = PlanningStatus.PLANNED,
                                        plannedStart = KnownDate(date = batch.sowDate, time = null),
                                        plannedEnd = batch.expectedHarvestDate?.let { KnownDate(date = it, time = null) },
                                        priority = PlanningPriority.NORMAL,
                                        notes = note,
                                    ),
                                )
                            planRepository.addTarget(
                                planId = planId,
                                targetType = PlanTargetType.PLANT,
                                targetId = crop.plantId,
                                notes = null,
                            )
                        }
                    }
                    _feedbackRes.value = R.string.succession_created_feedback
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to create succession series", e)
                    _errorRes.value = R.string.succession_error_create
                }
            }
        }

        fun clearMessages() {
            _feedbackRes.value = null
            _errorRes.value = null
        }

        private fun expandMonths(facts: List<com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact>): Set<Int> {
            val months = mutableSetOf<Int>()
            facts.forEach { f ->
                val start = f.startMonth ?: return@forEach
                val end = f.endMonth ?: start
                if (start in 1..12 && end in 1..12) {
                    for (m in 1..12) {
                        if (FrostAndSuccessionPlanner.monthInWrappedRange(m, start, end)) {
                            months += m
                        }
                    }
                }
            }
            return months
        }

        companion object {
            private const val TAG = "PlantingCalendarVM"
            private const val LEAP_REFERENCE_YEAR = 2024

            fun isValidFrostDatePair(
                month: Int?,
                day: Int?,
            ): Boolean {
                if (month == null && day == null) return true
                if (month == null || day == null) return false
                if (month !in 1..12) return false
                val maxDay = YearMonth.of(LEAP_REFERENCE_YEAR, month).lengthOfMonth()
                return day in 1..maxDay
            }

            fun isValidFrostProfile(
                springMonth: Int?,
                springDay: Int?,
                autumnMonth: Int?,
                autumnDay: Int?,
            ): Boolean =
                isValidFrostDatePair(springMonth, springDay) &&
                    isValidFrostDatePair(autumnMonth, autumnDay)
        }
    }
