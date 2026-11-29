package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UnifiedHistoryViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val activityRepository: ActivityRepository,
        private val observationRepository: ObservationRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val measurementRepository: MeasurementRepository,
        private val planRepository: PlanRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val filterState = MutableStateFlow(FilterParams())

        val uiState: StateFlow<UnifiedHistoryUiState> =
            observeActiveGarden()
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf(UnifiedHistoryUiState.NoGarden)
                    } else {
                        observeGardenHistory(garden)
                    }
                }.catch { emit(UnifiedHistoryUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UnifiedHistoryUiState.Loading,
                )

        fun selectCategory(category: UnifiedHistoryCategory) {
            filterState.update { it.copy(category = category) }
        }

        fun selectYear(year: Int?) {
            filterState.update { it.copy(year = year) }
        }

        fun selectSpace(spaceId: String?) {
            filterState.update { it.copy(spaceId = spaceId) }
        }

        fun selectPlant(plantId: String?) {
            filterState.update { it.copy(plantId = plantId) }
        }

        fun setSearchQuery(query: String) {
            filterState.update { it.copy(searchQuery = query) }
        }

        fun setIncludeArchived(include: Boolean) {
            filterState.update { it.copy(includeArchived = include) }
        }

        private fun observeGardenHistory(garden: Garden): Flow<UnifiedHistoryUiState> =
            filterState.flatMapLatest { filters ->
                val includeArchived = filters.includeArchived
                val gardenRecordsFlow =
                    combine(
                        growingSpaceRepository.observeGrowingSpacesInGarden(garden.id, includeArchived),
                        plantInstanceRepository.observePlantInstancesInGarden(garden.id, includeArchived),
                        plantRepository.observePlants(),
                        planRepository.observePlansInGarden(garden.id, includeArchived),
                    ) { spaces, instances, plants, plans ->
                        StructureBundle(spaces, instances, plants, plans)
                    }
                val logRecordsFlow =
                    combine(
                        activityRepository.observeActivitiesInGarden(garden.id, includeArchived),
                        observationRepository.observeObservationsInGarden(garden.id, includeArchived),
                        harvestRepository.observeHarvestsInGarden(garden.id, includeArchived),
                        harvestLossRepository.observeHarvestLossesInGarden(garden.id),
                        measurementRepository.observeMeasurementsInGarden(garden.id),
                    ) { activities, observations, harvests, losses, measurements ->
                        LogBundle(activities, observations, harvests, losses, measurements)
                    }
                combine(
                    gardenRecordsFlow,
                    logRecordsFlow,
                    displayPreferencesRepository.preferences,
                ) { structure, logs, prefs ->
                    buildReadyState(garden, structure, logs, prefs.unitSystem, filters)
                }
            }

        private fun buildReadyState(
            garden: Garden,
            structure: StructureBundle,
            logs: LogBundle,
            unitSystem: UnitSystem,
            filters: FilterParams,
        ): UnifiedHistoryUiState.Ready {
            val zoneId = garden.resolvedZoneId()
            val spaceMap = structure.spaces.associateBy { it.id }
            val plantMap = structure.plants.associateBy { it.id }
            val instanceMap = structure.instances.associateBy { it.id }

            val allItems =
                buildAllItems(
                    structure = structure,
                    logs = logs,
                    spaceMap = spaceMap,
                    plantMap = plantMap,
                    instanceMap = instanceMap,
                    unitSystem = unitSystem,
                    zoneId = zoneId,
                )

            val availableYears = allItems.map { it.year }.distinct().sortedDescending()
            val plantOptions =
                structure.instances
                    .map { inst -> inst.plantId }
                    .distinct()
                    .mapNotNull { plantId ->
                        plantMap[plantId]?.let { plant ->
                            UnifiedHistoryPlantFilterOption(plantId = plantId, displayName = plant.canonicalName)
                        }
                    }.sortedBy { it.displayName }

            val filtered = applyFilters(allItems, filters)
            val yearGroups =
                filtered
                    .groupBy { it.year }
                    .entries
                    .sortedByDescending { it.key }
                    .map { (year, items) ->
                        UnifiedHistoryYearGroup(
                            year = year,
                            items = items.sortedByDescending { it.timestampMillis },
                        )
                    }

            return UnifiedHistoryUiState.Ready(
                garden = garden,
                spaces = structure.spaces.sortedBy { it.name },
                plantFilterOptions = plantOptions,
                availableYears = availableYears,
                selectedCategory = filters.category,
                selectedYear = filters.year,
                selectedSpaceId = filters.spaceId,
                selectedPlantId = filters.plantId,
                searchQuery = filters.searchQuery,
                includeArchived = filters.includeArchived,
                totalCount = filtered.size,
                yearGroups = yearGroups,
            )
        }

        @Suppress("LongMethod")
        private fun buildAllItems(
            structure: StructureBundle,
            logs: LogBundle,
            spaceMap: Map<String, GrowingSpace>,
            plantMap: Map<String, Plant>,
            instanceMap: Map<String, PlantInstance>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ): List<UnifiedHistoryItem> {
            val context = MappingContext(spaceMap, plantMap, instanceMap, unitSystem, zoneId)
            val linkedActivityIds =
                (logs.observations.map { it.activityId } + logs.harvests.mapNotNull { it.activityId }).toHashSet()

            val plantingItems = structure.instances.map { mapPlanting(it, context) }
            val activityItems =
                logs.activities
                    .filter { it.id !in linkedActivityIds }
                    .map { mapActivity(it, context) }
            val observationItems = logs.observations.map { mapObservation(it, context) }
            val harvestItems = logs.harvests.map { mapHarvest(it, context) }
            val lossItems = logs.losses.map { mapHarvestLoss(it, context) }
            val measurementItems = logs.measurements.map { mapMeasurement(it, context) }
            val planItems = structure.plans.map { mapPlan(it, context) }

            return plantingItems + activityItems + observationItems + harvestItems + lossItems + measurementItems + planItems
        }

        private fun mapPlanting(
            instance: PlantInstance,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val timestamp =
                (instance.plantedDate ?: instance.plannedDate)?.toEpochMillis(ctx.zoneId) ?: instance.createdAt
            val plantName = ctx.plantMap[instance.plantId]?.canonicalName ?: instance.name ?: instance.plantId
            val displayLabel = instance.name?.takeIf { it.isNotBlank() && it != plantName }?.let { "$plantName ($it)" } ?: plantName
            return UnifiedHistoryItem(
                id = "plant_${instance.id}",
                primaryCategory = UnifiedHistoryCategory.PLANTINGS,
                isSoilRelated = false,
                year = yearFromMillis(timestamp, ctx.zoneId),
                timestampMillis = timestamp,
                kind = UnifiedHistoryKind.Planting(displayLabel, instance.lifecycle, instance.quantity),
                spaceId = instance.growingSpaceId,
                spaceName = instance.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = instance.id,
                plantId = instance.plantId,
                plantLabel = displayLabel,
                planId = null,
                notes = instance.notes,
                isArchived = instance.status == RecordStatus.ARCHIVED,
                editableRecord = null,
            )
        }

        private fun mapActivity(
            activity: Activity,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val inst = activity.plantInstanceId?.let { ctx.instanceMap[it] }
            val plantId = inst?.plantId
            val plantLabel = inst?.let { ctx.plantLabel(it) }
            val qtyText =
                if (activity.quantity != null && activity.unit != null) {
                    UnitConverter.formatMeasurement(activity.quantity, activity.unit, ctx.unitSystem)
                } else {
                    null
                }
            return UnifiedHistoryItem(
                id = "act_${activity.id}",
                primaryCategory = UnifiedHistoryCategory.ACTIVITIES,
                isSoilRelated = activity.activityType == com.mytuin.gardenplanner.domain.vocabulary.ActivityType.SOIL_WORK,
                year = yearFromMillis(activity.occurredAt, ctx.zoneId),
                timestampMillis = activity.occurredAt,
                kind = UnifiedHistoryKind.ActivityEntry(activity.activityType, qtyText),
                spaceId = activity.growingSpaceId,
                spaceName = activity.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = activity.plantInstanceId,
                plantId = plantId,
                plantLabel = plantLabel,
                planId = activity.planId,
                notes = activity.notes,
                isArchived = activity.status == RecordStatus.ARCHIVED,
                editableRecord = EditableLogRecord.ActivityRecord(activity),
            )
        }

        private fun mapObservation(
            observation: Observation,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val inst = observation.plantInstanceId?.let { ctx.instanceMap[it] }
            return UnifiedHistoryItem(
                id = "obs_${observation.id}",
                primaryCategory = UnifiedHistoryCategory.OBSERVATIONS,
                isSoilRelated = observation.observationType in SOIL_OBSERVATION_TYPES,
                year = yearFromMillis(observation.observedAt, ctx.zoneId),
                timestampMillis = observation.observedAt,
                kind = UnifiedHistoryKind.ObservationEntry(observation.observationType, observation.confidence),
                spaceId = observation.growingSpaceId,
                spaceName = observation.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = observation.plantInstanceId,
                plantId = inst?.plantId,
                plantLabel = inst?.let { ctx.plantLabel(it) },
                planId = null,
                notes = observation.notes,
                isArchived = false,
                editableRecord = EditableLogRecord.ObservationRecord(observation),
            )
        }

        private fun mapHarvest(
            harvest: Harvest,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val inst = harvest.plantInstanceId?.let { ctx.instanceMap[it] }
            val timestamp = harvest.date.toEpochMillis(ctx.zoneId)
            val qtyText = UnitConverter.formatMeasurement(harvest.quantity, harvest.unit, ctx.unitSystem)
            return UnifiedHistoryItem(
                id = "harv_${harvest.id}",
                primaryCategory = UnifiedHistoryCategory.HARVESTS_AND_LOSSES,
                isSoilRelated = false,
                year = harvest.date.date.year,
                timestampMillis = timestamp,
                kind = UnifiedHistoryKind.HarvestEntry(qtyText, harvest.sizeCategory),
                spaceId = harvest.growingSpaceId,
                spaceName = harvest.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = harvest.plantInstanceId,
                plantId = inst?.plantId,
                plantLabel = inst?.let { ctx.plantLabel(it) },
                planId = null,
                notes = harvest.notes,
                isArchived = false,
                editableRecord = EditableLogRecord.HarvestRecord(harvest),
            )
        }

        private fun mapHarvestLoss(
            loss: HarvestLoss,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val inst = loss.plantInstanceId?.let { ctx.instanceMap[it] }
            val timestamp = loss.date.toEpochMillis(ctx.zoneId)
            val qtyText = UnitConverter.formatMeasurement(loss.quantity, loss.unit, ctx.unitSystem)
            return UnifiedHistoryItem(
                id = "loss_${loss.id}",
                primaryCategory = UnifiedHistoryCategory.HARVESTS_AND_LOSSES,
                isSoilRelated = false,
                year = loss.date.date.year,
                timestampMillis = timestamp,
                kind = UnifiedHistoryKind.HarvestLossEntry(qtyText, loss.cause, loss.severity),
                spaceId = loss.growingSpaceId,
                spaceName = loss.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = loss.plantInstanceId,
                plantId = inst?.plantId,
                plantLabel = inst?.let { ctx.plantLabel(it) },
                planId = null,
                notes = loss.notes,
                isArchived = false,
                editableRecord = EditableLogRecord.HarvestLossRecord(loss),
            )
        }

        private fun mapMeasurement(
            measurement: Measurement,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val inst = measurement.plantInstanceId?.let { ctx.instanceMap[it] }
            val timestamp = measurement.measuredAt.toEpochMillis(ctx.zoneId)
            val valueText = UnitConverter.formatMeasurement(measurement.value, measurement.unit, ctx.unitSystem)
            return UnifiedHistoryItem(
                id = "meas_${measurement.id}",
                primaryCategory = UnifiedHistoryCategory.SOIL,
                isSoilRelated = measurement.property in SOIL_MEASUREMENT_PROPERTIES,
                year = measurement.measuredAt.date.year,
                timestampMillis = timestamp,
                kind = UnifiedHistoryKind.MeasurementEntry(measurement.property, valueText, measurement.confidence),
                spaceId = measurement.growingSpaceId,
                spaceName = measurement.growingSpaceId?.let { ctx.spaceMap[it]?.name },
                plantInstanceId = measurement.plantInstanceId,
                plantId = inst?.plantId,
                plantLabel = inst?.let { ctx.plantLabel(it) },
                planId = null,
                notes = measurement.notes,
                isArchived = false,
                editableRecord = EditableLogRecord.MeasurementRecord(measurement),
            )
        }

        private fun mapPlan(
            plan: Plan,
            ctx: MappingContext,
        ): UnifiedHistoryItem {
            val timestamp = (plan.plannedStart ?: plan.plannedEnd)?.toEpochMillis(ctx.zoneId) ?: plan.updatedAt
            return UnifiedHistoryItem(
                id = "plan_${plan.id}",
                primaryCategory = UnifiedHistoryCategory.PLANS,
                isSoilRelated = false,
                year = yearFromMillis(timestamp, ctx.zoneId),
                timestampMillis = timestamp,
                kind = UnifiedHistoryKind.PlanEntry(plan.planType, plan.status, plan.recurrence),
                spaceId = null,
                spaceName = null,
                plantInstanceId = null,
                plantId = null,
                plantLabel = null,
                planId = plan.id,
                notes = plan.notes,
                isArchived = plan.recordStatus == RecordStatus.ARCHIVED,
                editableRecord = null,
            )
        }

        private fun applyFilters(
            items: List<UnifiedHistoryItem>,
            filters: FilterParams,
        ): List<UnifiedHistoryItem> {
            val trimmedQuery = filters.searchQuery.trim().lowercase()
            return items.filter { item ->
                matchesCategory(item, filters.category) &&
                    (filters.year == null || item.year == filters.year) &&
                    (filters.spaceId == null || item.spaceId == filters.spaceId) &&
                    (filters.plantId == null || item.plantId == filters.plantId) &&
                    matchesSearchQuery(item, trimmedQuery)
            }
        }

        private fun matchesCategory(
            item: UnifiedHistoryItem,
            category: UnifiedHistoryCategory,
        ): Boolean =
            when (category) {
                UnifiedHistoryCategory.ALL -> true
                UnifiedHistoryCategory.SOIL -> item.primaryCategory == UnifiedHistoryCategory.SOIL || item.isSoilRelated
                else -> item.primaryCategory == category
            }

        private fun matchesSearchQuery(
            item: UnifiedHistoryItem,
            trimmedQuery: String,
        ): Boolean =
            trimmedQuery.isEmpty() ||
                item.notes
                    .orEmpty()
                    .lowercase()
                    .contains(trimmedQuery) ||
                item.spaceName
                    .orEmpty()
                    .lowercase()
                    .contains(trimmedQuery) ||
                item.plantLabel
                    .orEmpty()
                    .lowercase()
                    .contains(trimmedQuery)

        private fun yearFromMillis(
            millis: Long,
            zoneId: ZoneId,
        ): Int = Instant.ofEpochMilli(millis).atZone(zoneId).year

        private fun KnownDate.toEpochMillis(zoneId: ZoneId): Long = date.atStartOfDay(zoneId).toInstant().toEpochMilli()

        private data class FilterParams(
            val category: UnifiedHistoryCategory = UnifiedHistoryCategory.ALL,
            val year: Int? = null,
            val spaceId: String? = null,
            val plantId: String? = null,
            val searchQuery: String = "",
            val includeArchived: Boolean = false,
        )

        private data class StructureBundle(
            val spaces: List<GrowingSpace>,
            val instances: List<PlantInstance>,
            val plants: List<Plant>,
            val plans: List<Plan>,
        )

        private data class LogBundle(
            val activities: List<Activity>,
            val observations: List<Observation>,
            val harvests: List<Harvest>,
            val losses: List<HarvestLoss>,
            val measurements: List<Measurement>,
        )

        private data class MappingContext(
            val spaceMap: Map<String, GrowingSpace>,
            val plantMap: Map<String, Plant>,
            val instanceMap: Map<String, PlantInstance>,
            val unitSystem: UnitSystem,
            val zoneId: ZoneId,
        ) {
            fun plantLabel(instance: PlantInstance): String = plantMap[instance.plantId]?.canonicalName ?: instance.name ?: instance.plantId
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            val SOIL_OBSERVATION_TYPES = setOf(ObservationType.SOIL, ObservationType.WATER, ObservationType.ENVIRONMENT)
            val SOIL_MEASUREMENT_PROPERTIES =
                setOf(
                    MeasurementProperty.PH,
                    MeasurementProperty.MOISTURE,
                    MeasurementProperty.TEMPERATURE,
                    MeasurementProperty.SUNLIGHT_HOURS,
                    MeasurementProperty.DRAINAGE_TIME,
                    MeasurementProperty.ELECTRICAL_CONDUCTIVITY,
                    MeasurementProperty.ORGANIC_MATTER,
                )
        }
    }
