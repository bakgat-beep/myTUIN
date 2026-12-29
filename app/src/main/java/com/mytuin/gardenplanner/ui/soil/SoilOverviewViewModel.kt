package com.mytuin.gardenplanner.ui.soil

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SoilOverviewViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val measurementRepository: MeasurementRepository,
        private val observationRepository: ObservationRepository,
        private val activityRepository: ActivityRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val soilProfileEstimator: SoilProfileEstimator,
        private val clock: Clock,
        private val sourceRepository: SourceRepository,
    ) : ViewModel() {
        constructor(
            observeActiveGarden: ObserveActiveGarden,
            growingSpaceRepository: GrowingSpaceRepository,
            measurementRepository: MeasurementRepository,
            observationRepository: ObservationRepository,
            activityRepository: ActivityRepository,
            soilRecordRepository: SoilRecordRepository,
            displayPreferencesRepository: DisplayPreferencesRepository,
            soilProfileEstimator: SoilProfileEstimator,
            clock: Clock,
            sourceRepository: SourceRepository,
        ) : this(
            savedStateHandle = SavedStateHandle(),
            observeActiveGarden = observeActiveGarden,
            growingSpaceRepository = growingSpaceRepository,
            measurementRepository = measurementRepository,
            observationRepository = observationRepository,
            activityRepository = activityRepository,
            soilRecordRepository = soilRecordRepository,
            displayPreferencesRepository = displayPreferencesRepository,
            soilProfileEstimator = soilProfileEstimator,
            clock = clock,
            sourceRepository = sourceRepository,
        )

        private val selectedSpaceId = MutableStateFlow(savedStateHandle.get<String>(KEY_SELECTED_SPACE_ID))
        private val entryFilter =
            MutableStateFlow(
                savedStateHandle
                    .get<String>(KEY_ENTRY_FILTER)
                    ?.let { name -> SoilOverviewEntryFilter.entries.firstOrNull { it.name == name } }
                    ?: SoilOverviewEntryFilter.ALL,
            )
        private val reloadTrigger = MutableStateFlow(0)
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

        val uiState: StateFlow<SoilOverviewUiState> =
            reloadTrigger
                .flatMapLatest {
                    observeActiveGarden()
                        .flatMapLatest { garden ->
                            if (garden == null) {
                                flowOf(SoilOverviewUiState.NoGarden)
                            } else {
                                observeGardenSoil(garden)
                            }
                        }.catch { e ->
                            if (e is CancellationException) throw e
                            Log.w(TAG, "Failed to observe soil overview", e)
                            emit(SoilOverviewUiState.Error)
                        }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = SoilOverviewUiState.Loading,
                )

        fun retry() {
            reloadTrigger.value += 1
        }

        fun selectSpaceFilter(spaceId: String?) {
            savedStateHandle[KEY_SELECTED_SPACE_ID] = spaceId
            selectedSpaceId.value = spaceId
        }

        fun selectEntryFilter(filter: SoilOverviewEntryFilter) {
            savedStateHandle[KEY_ENTRY_FILTER] = filter.name
            entryFilter.value = filter
        }

        fun dismissTestingPrompt() {
            viewModelScope.launch {
                try {
                    displayPreferencesRepository.setDismissedSoilTestingPrompt(true)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to dismiss soil testing prompt", e)
                }
            }
        }

        fun restoreTestingPrompt() {
            viewModelScope.launch {
                try {
                    displayPreferencesRepository.setDismissedSoilTestingPrompt(false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to restore soil testing prompt", e)
                }
            }
        }

        private fun observeGardenSoil(garden: Garden): Flow<SoilOverviewUiState> {
            val gardenSignals =
                combine(
                    growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                    measurementRepository.observeMeasurementsInGarden(garden.id),
                    observationRepository.observeObservationsInGarden(garden.id),
                    activityRepository.observeActivitiesInGarden(garden.id),
                    soilRecordRepository.observeSoilRecordsInGarden(garden.id),
                ) { spaces, measurements, observations, activities, soilRecords ->
                    GardenSoilSignals(spaces, measurements, observations, activities, soilRecords)
                }

            return combine(
                gardenSignals,
                sourceRepository.observeAllSources(),
                displayPreferencesRepository.preferences,
                selectedSpaceId,
                entryFilter,
            ) { gardenData, sources, prefs, spaceFilter, currentFilter ->
                val signals =
                    SoilSignals(
                        spaces = gardenData.spaces,
                        measurements = gardenData.measurements,
                        observations = gardenData.observations,
                        activities = gardenData.activities,
                        soilRecords = gardenData.soilRecords,
                        sourcesById = sources.associateBy { it.id },
                    )
                buildReadyState(
                    garden = garden,
                    signals = signals,
                    unitSystem = prefs.unitSystem,
                    promptDismissed = prefs.dismissedSoilTestingPrompt,
                    spaceFilter = spaceFilter,
                    currentFilter = currentFilter,
                )
            }.flowOn(computeDispatcher)
        }

        private fun buildReadyState(
            garden: Garden,
            signals: SoilSignals,
            unitSystem: UnitSystem,
            promptDismissed: Boolean,
            spaceFilter: String?,
            currentFilter: SoilOverviewEntryFilter,
        ): SoilOverviewUiState.Ready {
            val activeSpaces = signals.spaces.filter { it.status == RecordStatus.ACTIVE }
            val activeSpaceNames = activeSpaces.associate { it.id to it.name }
            val validSpaceFilter = spaceFilter?.takeIf { id -> activeSpaces.any { it.id == id } }
            val siteMeasurements = signals.measurements.filter { it.property in SITE_MEASUREMENT_PROPERTIES }
            val siteObservations = signals.observations.filter { it.observationType in SITE_OBSERVATION_TYPES }
            val activeSoilRecords = signals.soilRecords.filter { it.status == RecordStatus.ACTIVE }

            val allProfiles =
                buildSpaceProfiles(
                    garden = garden,
                    activeSpaces = activeSpaces,
                    measurements = siteMeasurements,
                    observations = siteObservations,
                    soilRecords = activeSoilRecords,
                    activities = signals.activities,
                )
            val visibleProfiles =
                if (validSpaceFilter == null) allProfiles else allProfiles.filter { it.space.id == validSpaceFilter }
            val entries =
                buildLogEntries(
                    measurements = siteMeasurements,
                    observations = siteObservations,
                    soilRecords = activeSoilRecords,
                    spaceNames = activeSpaceNames,
                    sourcesById = signals.sourcesById,
                    unitSystem = unitSystem,
                    zoneId = garden.resolvedZoneId(),
                    spaceFilter = validSpaceFilter,
                    entryFilter = currentFilter,
                )

            return SoilOverviewUiState.Ready(
                garden = garden,
                spaces = activeSpaces,
                selectedSpaceId = validSpaceFilter,
                entryFilter = currentFilter,
                unitSystem = unitSystem,
                showTestingPrompt = needsSoilTesting(allProfiles, siteMeasurements) && !promptDismissed,
                testingPromptDismissed = promptDismissed,
                spaceProfiles = visibleProfiles,
                entries = entries,
                gardenWideSoilRecordCount = activeSoilRecords.count { it.growingSpaceId == null },
            )
        }

        @Suppress("LongParameterList")
        private fun buildSpaceProfiles(
            garden: Garden,
            activeSpaces: List<GrowingSpace>,
            measurements: List<Measurement>,
            observations: List<Observation>,
            soilRecords: List<SoilRecord>,
            activities: List<Activity>,
        ): List<SoilSpaceProfileItem> {
            val nowMillis = clock.nowMillis()
            val zoneId = garden.resolvedZoneId()
            return activeSpaces.map { space ->
                val summary =
                    soilProfileEstimator.summarize(
                        space = space,
                        measurements = measurements,
                        observations = observations,
                        soilRecords = soilRecords,
                        hemisphere = garden.hemisphere,
                        nowMillis = nowMillis,
                        activities = activities,
                        zoneId = zoneId,
                    )
                SoilSpaceProfileItem(
                    space = space,
                    summary = summary,
                    measurementCount = measurements.count { it.growingSpaceId == space.id },
                    observationCount = observations.count { it.growingSpaceId == space.id },
                    soilRecordNames =
                        soilRecords
                            .filter { it.growingSpaceId == space.id }
                            .mapNotNull { it.name?.takeIf(String::isNotBlank) },
                )
            }
        }

        private fun needsSoilTesting(
            allProfiles: List<SoilSpaceProfileItem>,
            siteMeasurements: List<Measurement>,
        ): Boolean =
            (allProfiles.isEmpty() && siteMeasurements.isEmpty()) ||
                allProfiles.any { profile ->
                    profile.summary.hasConflict ||
                        profile.summary.ph.provenance != ValueProvenance.MEASURED ||
                        profile.summary.drainage.provenance != ValueProvenance.MEASURED
                }

        @Suppress("LongParameterList")
        private fun buildLogEntries(
            measurements: List<Measurement>,
            observations: List<Observation>,
            soilRecords: List<SoilRecord>,
            spaceNames: Map<String, String>,
            sourcesById: Map<String, Source>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
            spaceFilter: String?,
            entryFilter: SoilOverviewEntryFilter,
        ): List<SoilOverviewLogEntry> {
            val measurementEntries =
                if (entryFilter == SoilOverviewEntryFilter.OBSERVATIONS) {
                    emptyList()
                } else {
                    measurements
                        .filter { spaceFilter == null || it.growingSpaceId == spaceFilter }
                        .map { meas ->
                            val millis =
                                meas.measuredAt.date
                                    .atStartOfDay(zoneId)
                                    .toInstant()
                                    .toEpochMilli()
                            val linkedSource = meas.sourceId?.let { sourcesById[it] }
                            SoilOverviewLogEntry.MeasurementItem(
                                measurement = meas,
                                formattedValue = UnitConverter.formatMeasurement(meas.value, meas.unit, unitSystem),
                                spaceName = meas.growingSpaceId?.let { spaceNames[it] },
                                timestampMillis = millis,
                                sourceTitle = linkedSource?.let { it.title ?: it.authorOrOrganisation ?: it.id },
                                sourceStatus = linkedSource?.status,
                            )
                        }
                }

            val observationEntries =
                if (entryFilter == SoilOverviewEntryFilter.MEASUREMENTS) {
                    emptyList()
                } else {
                    observations
                        .filter { spaceFilter == null || it.growingSpaceId == spaceFilter }
                        .map { obs ->
                            SoilOverviewLogEntry.ObservationItem(
                                observation = obs,
                                spaceName = obs.growingSpaceId?.let { spaceNames[it] },
                            )
                        }
                }

            val containerEntries =
                if (entryFilter == SoilOverviewEntryFilter.ALL) {
                    soilRecords
                        .filter { spaceFilter == null || it.growingSpaceId == spaceFilter }
                        .map { rec ->
                            SoilOverviewLogEntry.SoilContainerItem(
                                soilRecord = rec,
                                spaceName = rec.growingSpaceId?.let { spaceNames[it] },
                            )
                        }
                } else {
                    emptyList()
                }

            return (measurementEntries + observationEntries + containerEntries)
                .sortedByDescending { it.timestampMillis }
        }

        private data class GardenSoilSignals(
            val spaces: List<GrowingSpace>,
            val measurements: List<Measurement>,
            val observations: List<Observation>,
            val activities: List<Activity>,
            val soilRecords: List<SoilRecord>,
        )

        private data class SoilSignals(
            val spaces: List<GrowingSpace>,
            val measurements: List<Measurement>,
            val observations: List<Observation>,
            val activities: List<Activity>,
            val soilRecords: List<SoilRecord>,
            val sourcesById: Map<String, Source>,
        )

        private companion object {
            const val TAG = "SoilOverviewVM"
            const val KEY_SELECTED_SPACE_ID = "soil_selected_space_id"
            const val KEY_ENTRY_FILTER = "soil_entry_filter"
            const val STOP_TIMEOUT_MS = 5_000L
            val SITE_MEASUREMENT_PROPERTIES =
                setOf(
                    MeasurementProperty.PH,
                    MeasurementProperty.MOISTURE,
                    MeasurementProperty.TEMPERATURE,
                    MeasurementProperty.SUNLIGHT_HOURS,
                    MeasurementProperty.LIGHT_INTENSITY,
                    MeasurementProperty.DRAINAGE_TIME,
                    MeasurementProperty.ELECTRICAL_CONDUCTIVITY,
                    MeasurementProperty.ORGANIC_MATTER,
                    MeasurementProperty.NITROGEN,
                    MeasurementProperty.PHOSPHORUS,
                    MeasurementProperty.POTASSIUM,
                    MeasurementProperty.CALCIUM,
                    MeasurementProperty.MAGNESIUM,
                    MeasurementProperty.SULFUR,
                )
            val SITE_OBSERVATION_TYPES =
                setOf(
                    ObservationType.SOIL,
                    ObservationType.WATER,
                    ObservationType.ENVIRONMENT,
                    ObservationType.WEATHER,
                )
        }
    }
