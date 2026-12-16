package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstanceLocation
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceDetailsUpdate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ArchivePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceDetails
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLocation
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList")
@HiltViewModel
class PlantInstanceDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val observePlantInstance: ObservePlantInstance,
        private val plantRepository: PlantRepository,
        private val gardenRepository: GardenRepository,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val archivePlantInstance: ArchivePlantInstance,
        private val updatePlantInstanceLocation: UpdatePlantInstanceLocation,
        private val updatePlantInstanceLifecycle: UpdatePlantInstanceLifecycle,
        private val updatePlantInstanceDetails: UpdatePlantInstanceDetails,
        private val historyRepository: PlantInstanceHistoryRepository,
        private val activityRepository: ActivityRepository,
        private val observationRepository: ObservationRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) : ViewModel() {
        private val instanceId: String =
            checkNotNull(savedStateHandle[Routes.PLANT_INSTANCE_DETAIL_ARG_ID]) {
                "PlantInstanceDetailViewModel requires plantInstanceId nav argument"
            }

        private val _uiState =
            MutableStateFlow(
                PlantInstanceDetailUiState(
                    defaultDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate(),
                ),
            )
        val uiState: StateFlow<PlantInstanceDetailUiState> = _uiState.asStateFlow()

        init {
            loadInstance()
            observeHistoryFeed()
        }

        private fun loadInstance() {
            viewModelScope.launch {
                observePlantInstance(instanceId)
                    .catch { e ->
                        Log.w(TAG, "Failed to load plant instance $instanceId", e)
                        _uiState.update { it.copy(isLoading = false, loadError = true) }
                    }.collect { instance ->
                        if (instance == null) {
                            _uiState.update { it.copy(isLoading = false, loadError = true) }
                            return@collect
                        }
                        val plant = runCatching { plantRepository.getPlant(instance.plantId) }.getOrNull()
                        val allCultivarsForPlant =
                            runCatching {
                                plantRepository
                                    .observeCultivarsForPlant(instance.plantId)
                                    .firstOrNull()
                                    .orEmpty()
                            }.getOrElse { emptyList() }
                        val cultivars = allCultivarsForPlant.filter { it.isCatalogVisible() }
                        val cultivar = allCultivarsForPlant.firstOrNull { it.id == instance.cultivarId }
                        val spaces =
                            runCatching {
                                observeGrowingSpacesInGarden(instance.gardenId).firstOrNull().orEmpty()
                            }.getOrElse { emptyList() }
                        val space = spaces.firstOrNull { it.id == instance.growingSpaceId }

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                instance = instance,
                                plant = plant,
                                cultivar = cultivar,
                                availableCultivars = cultivars,
                                space = space,
                                availableSpaces = spaces,
                            )
                        }
                    }
            }
        }

        private fun observeHistoryFeed() {
            viewModelScope.launch {
                val gardenZoneFlow =
                    observePlantInstance(instanceId).flatMapLatest { instance ->
                        if (instance == null) {
                            flowOf(ZoneOffset.UTC)
                        } else {
                            gardenRepository.observeGarden(instance.gardenId).map { garden ->
                                garden?.resolvedZoneId() ?: ZoneOffset.UTC
                            }
                        }
                    }
                combine(
                    historyRepository.observeHistoryFor(instanceId),
                    activityRepository.observeActivitiesForPlantInstance(instanceId),
                    observationRepository.observeObservationsForPlantInstance(instanceId),
                    harvestRepository.observeHarvestsForPlantInstance(instanceId),
                    harvestLossRepository.observeHarvestLossesForPlantInstance(instanceId),
                    displayPreferencesRepository.preferences,
                    gardenZoneFlow,
                ) { array ->
                    @Suppress("UNCHECKED_CAST")
                    val locationHistory = array[IDX_LOC] as List<PlantInstanceHistory>

                    @Suppress("UNCHECKED_CAST")
                    val activities = array[IDX_ACT] as List<Activity>

                    @Suppress("UNCHECKED_CAST")
                    val observations = array[IDX_OBS] as List<Observation>

                    @Suppress("UNCHECKED_CAST")
                    val harvests = array[IDX_HAR] as List<Harvest>

                    @Suppress("UNCHECKED_CAST")
                    val losses = array[IDX_LOSS] as List<HarvestLoss>

                    val prefs = array[IDX_PREFS] as DisplayPreferences
                    val zoneId = array[IDX_ZONE] as ZoneId
                    val defaultDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
                    Triple(
                        prefs.unitSystem,
                        defaultDate,
                        buildHistoryItems(locationHistory, activities, observations, harvests, losses, prefs.unitSystem, zoneId),
                    )
                }.catch { e ->
                    Log.w(TAG, "Failed to observe history for $instanceId", e)
                }.collect { (unitSystem, defaultDate, items) ->
                    _uiState.update { it.copy(unitSystem = unitSystem, defaultDate = defaultDate, historyItems = items) }
                }
            }
        }

        @Suppress("LongParameterList")
        private fun buildHistoryItems(
            locations: List<PlantInstanceHistory>,
            activities: List<Activity>,
            observations: List<Observation>,
            harvests: List<Harvest>,
            losses: List<HarvestLoss>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ): List<PlantInstanceHistoryItem> {
            val out = mutableListOf<PlantInstanceHistoryItem>()
            locations.forEach { loc ->
                val sub = listOfNotNull(formatDate(loc.recordedAt, zoneId), loc.reason).joinToString(" · ")
                out += PlantInstanceHistoryItem("loc_${loc.id}", "", sub, loc.recordedAt, PlantHistoryKind.MovedSpot)
            }
            activities.forEach { act ->
                val sub = listOfNotNull(formatDate(act.occurredAt, zoneId), act.notes).joinToString(" · ")
                out +=
                    PlantInstanceHistoryItem(
                        id = "act_${act.id}",
                        title = act.activityType.id,
                        subtitle = sub,
                        timestampMillis = act.occurredAt,
                        kind = PlantHistoryKind.ActivityEvent(act.activityType, act.detail),
                        editableRecord = EditableLogRecord.ActivityRecord(act),
                    )
            }
            observations.forEach { obs ->
                val sub = listOfNotNull(formatDate(obs.observedAt, zoneId), obs.notes).joinToString(" · ")
                out +=
                    PlantInstanceHistoryItem(
                        id = "obs_${obs.id}",
                        title = obs.observationType.id,
                        subtitle = sub,
                        timestampMillis = obs.observedAt,
                        kind = PlantHistoryKind.ObservationEvent(obs.observationType),
                        editableRecord = EditableLogRecord.ObservationRecord(obs),
                    )
            }
            out += mapHarvestAndLossHistory(harvests, losses, unitSystem)
            return out.sortedByDescending { it.timestampMillis }.take(MAX_HISTORY_ITEMS)
        }

        private fun mapHarvestAndLossHistory(
            harvests: List<Harvest>,
            losses: List<HarvestLoss>,
            unitSystem: UnitSystem,
        ): List<PlantInstanceHistoryItem> {
            val harvestItems =
                harvests.map { har ->
                    val qty = UnitConverter.formatMeasurement(har.quantity, har.unit, unitSystem)
                    PlantInstanceHistoryItem(
                        id = "har_${har.id}",
                        title = qty,
                        subtitle = listOfNotNull(har.date.date.toString(), har.notes).joinToString(" · "),
                        timestampMillis = har.createdAt,
                        kind = PlantHistoryKind.HarvestEvent(qty, har.sizeCategory, har.preservationMethod),
                        editableRecord = EditableLogRecord.HarvestRecord(har),
                    )
                }
            val lossItems =
                losses.map { loss ->
                    val qty = UnitConverter.formatMeasurement(loss.quantity, loss.unit, unitSystem)
                    PlantInstanceHistoryItem(
                        id = "loss_${loss.id}",
                        title = qty,
                        subtitle = listOfNotNull(loss.date.date.toString(), loss.notes).joinToString(" · "),
                        timestampMillis = loss.createdAt,
                        kind = PlantHistoryKind.LossEvent(loss.cause, qty),
                        editableRecord = EditableLogRecord.HarvestLossRecord(loss),
                    )
                }
            return harvestItems + lossItems
        }

        private fun formatDate(
            millis: Long,
            zoneId: ZoneId,
        ): String =
            Instant
                .ofEpochMilli(millis)
                .atZone(zoneId)
                .toLocalDate()
                .toString()

        fun clearDetailError() {
            _uiState.update { it.copy(detailError = null) }
        }

        fun clearActionError() {
            _uiState.update { it.copy(actionError = null) }
        }

        @Suppress("LongParameterList")
        fun saveDetails(
            name: String,
            quantityText: String,
            cultivarId: String?,
            isPlanted: Boolean,
            date: LocalDate,
            stock: PlantingStockType?,
            notes: String,
            onSuccess: () -> Unit,
        ) {
            if (_uiState.value.isSavingDetails) return
            val trimmedQty = quantityText.trim()
            val parsedQty =
                if (trimmedQty.isEmpty()) {
                    null
                } else {
                    val qty = NumberInputParser.parsePositiveInt(trimmedQty)
                    if (qty == null) {
                        _uiState.update { it.copy(detailError = "Quantity must be a positive whole number.") }
                        return
                    }
                    qty
                }
            _uiState.update { it.copy(isSavingDetails = true, detailError = null) }
            viewModelScope.launch {
                try {
                    val knownDate = KnownDate(date)
                    transactionRunner.runInTransaction {
                        updatePlantInstanceDetails(
                            plantInstanceId = instanceId,
                            details =
                                PlantInstanceDetailsUpdate(
                                    name = name.trim().takeIf { it.isNotEmpty() },
                                    quantity = parsedQty,
                                    cultivarId = cultivarId?.takeIf { it.isNotBlank() },
                                    plannedDate = if (!isPlanted) knownDate else null,
                                    plantedDate = if (isPlanted) knownDate else null,
                                    plantingStock = stock,
                                    notes = notes.trim().takeIf { it.isNotEmpty() },
                                ),
                        )
                        syncLifecycleForTiming(isPlanted)
                    }
                    _uiState.update { it.copy(isSavingDetails = false, detailError = null) }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update plant instance details", e)
                    _uiState.update { it.copy(isSavingDetails = false, detailError = e.message ?: "Failed to save changes.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update plant instance details", e)
                    _uiState.update { it.copy(isSavingDetails = false, detailError = e.message ?: "Failed to save changes.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update plant instance details", e)
                    _uiState.update { it.copy(isSavingDetails = false, detailError = "Failed to save changes.") }
                }
            }
        }

        private suspend fun syncLifecycleForTiming(isPlanted: Boolean) {
            val currentLifecycle = _uiState.value.instance?.lifecycle
            when {
                isPlanted && (currentLifecycle == null || currentLifecycle == PlantInstanceLifecycle.PLANNED) ->
                    updatePlantInstanceLifecycle(instanceId, PlantInstanceLifecycle.PLANTED)
                !isPlanted && currentLifecycle == PlantInstanceLifecycle.PLANTED ->
                    updatePlantInstanceLifecycle(instanceId, PlantInstanceLifecycle.PLANNED)
            }
        }

        fun updateLifecycle(lifecycle: PlantInstanceLifecycle) {
            viewModelScope.launch {
                try {
                    updatePlantInstanceLifecycle(instanceId, lifecycle)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update lifecycle", e)
                    _uiState.update { it.copy(actionError = e.message) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update lifecycle", e)
                    _uiState.update { it.copy(actionError = e.message ?: "Failed to update lifecycle.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update lifecycle", e)
                    _uiState.update { it.copy(actionError = "Failed to update lifecycle.") }
                }
            }
        }

        fun updateLocation(
            newSpaceId: String?,
            clearCoordinates: Boolean = false,
        ) {
            viewModelScope.launch {
                try {
                    val current = _uiState.value.instance
                    val sameSpace = newSpaceId != null && newSpaceId == current?.growingSpaceId
                    val preservedGeometry = if (sameSpace && !clearCoordinates) current.geometry else null
                    val reason = if (sameSpace && clearCoordinates) "Cleared bed spot" else "User moved plant"
                    updatePlantInstanceLocation(
                        plantInstanceId = instanceId,
                        location =
                            NewPlantInstanceLocation(
                                growingSpaceId = newSpaceId,
                                geometry = preservedGeometry,
                            ),
                        reason = reason,
                    )
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update { it.copy(actionError = e.message) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update { it.copy(actionError = e.message ?: "Failed to update location.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update location", e)
                    _uiState.update { it.copy(actionError = "Failed to update location.") }
                }
            }
        }

        fun archive() {
            viewModelScope.launch {
                try {
                    archivePlantInstance(instanceId)
                    _uiState.update { it.copy(isArchived = true) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive plant instance", e)
                    _uiState.update { it.copy(actionError = e.message) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to archive plant instance", e)
                    _uiState.update { it.copy(actionError = e.message ?: "Failed to archive plant.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to archive plant instance", e)
                    _uiState.update { it.copy(actionError = "Failed to archive plant.") }
                }
            }
        }

        private companion object {
            const val TAG = "PlantInstanceDetailVM"
            const val MAX_HISTORY_ITEMS = 25
            const val IDX_LOC = 0
            const val IDX_ACT = 1
            const val IDX_OBS = 2
            const val IDX_HAR = 3
            const val IDX_LOSS = 4
            const val IDX_PREFS = 5
            const val IDX_ZONE = 6
        }
    }
