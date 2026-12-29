package com.mytuin.gardenplanner.ui.journal

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.model.garden.MediaAttachment
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MediaAttachmentRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.platform.media.LocalMediaStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Instant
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

enum class JournalEntryKind {
    ACTIVITY,
    OBSERVATION,
    PROBLEM,
    HARVEST,
    PHOTO,
}

data class JournalEntry(
    val id: String,
    val kind: JournalEntryKind,
    val title: String,
    val body: String,
    val timestampMillis: Long,
    val year: Int,
    val spaceId: String?,
    val spaceName: String?,
    val photos: List<MediaAttachment> = emptyList(),
    val activityType: ActivityType? = null,
    val observationType: ObservationType? = null,
    val mediaEntityType: MediaEntityType? = null,
    val hasCustomTitle: Boolean = true,
)

data class GardenJournalUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val selectedKind: JournalEntryKind? = null,
    val selectedSpaceId: String? = null,
    val selectedYear: Int? = null,
    val photosOnly: Boolean = false,
    val availableSpaces: List<Pair<String, String>> = emptyList(),
    val availableYears: List<Int> = emptyList(),
    val entries: List<JournalEntry> = emptyList(),
) {
    val hasActiveFilters: Boolean
        get() =
            searchQuery.isNotBlank() ||
                selectedKind != null ||
                selectedSpaceId != null ||
                selectedYear != null ||
                photosOnly
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GardenJournalViewModel
    @Inject
    constructor(
        activeGardenRepository: ActiveGardenRepository,
        private val activityRepository: ActivityRepository,
        private val observationRepository: ObservationRepository,
        private val problemRepository: ProblemRepository,
        private val harvestRepository: HarvestRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val mediaAttachmentRepository: MediaAttachmentRepository,
        private val mediaStorage: LocalMediaStorage,
    ) : ViewModel() {
        private val _searchQuery = MutableStateFlow("")
        private val _selectedKind = MutableStateFlow<JournalEntryKind?>(null)
        private val _selectedSpaceId = MutableStateFlow<String?>(null)
        private val _selectedYear = MutableStateFlow<Int?>(null)
        private val _photosOnly = MutableStateFlow(false)

        private val _uiState = MutableStateFlow(GardenJournalUiState())
        val uiState: StateFlow<GardenJournalUiState> = _uiState.asStateFlow()

        init {
            val filtersFlow =
                combine(_searchQuery, _selectedKind, _selectedSpaceId, _selectedYear, _photosOnly) { q, k, s, y, p ->
                    FilterState(q, k, s, y, p)
                }

            viewModelScope.launch {
                activeGardenRepository.activeGardenId
                    .flatMapLatest { gardenId ->
                        if (gardenId.isNullOrBlank()) {
                            flowOf(GardenJournalUiState(isLoading = false))
                        } else {
                            val auxFlow =
                                combine(
                                    growingSpaceRepository.observeGrowingSpacesInGarden(gardenId),
                                    plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true),
                                    soilRecordRepository.observeSoilRecordsInGarden(gardenId, includeArchived = true),
                                    mediaAttachmentRepository.observeForGarden(gardenId),
                                    displayPreferencesRepository.preferences,
                                ) { spaces, instances, soilRecords, media, prefs ->
                                    AuxData(spaces, instances, soilRecords, media, prefs.unitSystem)
                                }
                            combine(
                                activityRepository.observeActivitiesInGarden(gardenId),
                                observationRepository.observeObservationsInGarden(gardenId),
                                problemRepository.observeProblemsInGarden(gardenId),
                                harvestRepository.observeHarvestsInGarden(gardenId),
                                combine(auxFlow, filtersFlow) { aux, filters -> aux to filters },
                            ) { activities, observations, problems, harvests, (aux, filters) ->
                                val spaceMap = aux.spaces.associate { it.id to it.name }
                                val instanceSpaceMap = aux.instances.associate { it.id to it.growingSpaceId }
                                val soilSpaceMap = aux.soilRecords.associate { it.id to it.growingSpaceId }
                                val zone = ZoneId.systemDefault()
                                val mediaByKey = aux.media.groupBy { it.entityType to it.entityId }
                                val raw = ArrayList<JournalEntry>()

                                activities.filter { it.status != RecordStatus.ARCHIVED }.forEach { a ->
                                    val yr = Instant.ofEpochMilli(a.occurredAt).atZone(zone).year
                                    raw +=
                                        JournalEntry(
                                            id = "act_${a.id}",
                                            kind = JournalEntryKind.ACTIVITY,
                                            title = a.activityType.id.replace('_', ' '),
                                            body = a.notes.orEmpty(),
                                            timestampMillis = a.occurredAt,
                                            year = yr,
                                            spaceId = a.growingSpaceId,
                                            spaceName = a.growingSpaceId?.let { spaceMap[it] },
                                            activityType = a.activityType,
                                            hasCustomTitle = false,
                                        )
                                }
                                observations.forEach { o ->
                                    val yr = Instant.ofEpochMilli(o.observedAt).atZone(zone).year
                                    raw +=
                                        JournalEntry(
                                            id = "obs_${o.id}",
                                            kind = JournalEntryKind.OBSERVATION,
                                            title = o.observationType.id.replace('_', ' '),
                                            body = o.notes.orEmpty(),
                                            timestampMillis = o.observedAt,
                                            year = yr,
                                            spaceId = o.growingSpaceId,
                                            spaceName = o.growingSpaceId?.let { spaceMap[it] },
                                            photos = mediaByKey[MediaEntityType.OBSERVATION to o.id].orEmpty(),
                                            observationType = o.observationType,
                                            hasCustomTitle = false,
                                        )
                                }
                                problems.forEach { p ->
                                    val ts = p.updatedAt
                                    val yr = Instant.ofEpochMilli(ts).atZone(zone).year
                                    raw +=
                                        JournalEntry(
                                            id = "prob_${p.id}",
                                            kind = JournalEntryKind.PROBLEM,
                                            title = p.name,
                                            body = p.description.orEmpty(),
                                            timestampMillis = ts,
                                            year = yr,
                                            spaceId = p.growingSpaceId,
                                            spaceName = p.growingSpaceId?.let { spaceMap[it] },
                                            photos = mediaByKey[MediaEntityType.PROBLEM to p.id].orEmpty(),
                                            hasCustomTitle = true,
                                        )
                                }
                                harvests.forEach { h ->
                                    val ts = h.date.date.atStartOfDay(zone).toInstant().toEpochMilli()
                                    val formattedQty = UnitConverter.formatMeasurement(h.quantity, h.unit, aux.unitSystem)
                                    raw +=
                                        JournalEntry(
                                            id = "harv_${h.id}",
                                            kind = JournalEntryKind.HARVEST,
                                            title = formattedQty,
                                            body = h.notes.orEmpty(),
                                            timestampMillis = ts,
                                            year = h.date.date.year,
                                            spaceId = h.growingSpaceId,
                                            spaceName = h.growingSpaceId?.let { spaceMap[it] },
                                            photos = mediaByKey[MediaEntityType.HARVEST to h.id].orEmpty(),
                                            hasCustomTitle = true,
                                        )
                                }
                                aux.media.forEach { m ->
                                    if (m.entityType == MediaEntityType.PLANT_INSTANCE ||
                                        m.entityType == MediaEntityType.GROWING_SPACE ||
                                        m.entityType == MediaEntityType.SOIL_RECORD
                                    ) {
                                        val ts = m.takenAt ?: m.createdAt
                                        val resolvedSpaceId =
                                            when (m.entityType) {
                                                MediaEntityType.GROWING_SPACE -> m.entityId
                                                MediaEntityType.PLANT_INSTANCE -> instanceSpaceMap[m.entityId]
                                                MediaEntityType.SOIL_RECORD -> soilSpaceMap[m.entityId]
                                                else -> null
                                            }
                                        val caption = m.caption?.takeIf { it.isNotBlank() }
                                        raw +=
                                            JournalEntry(
                                                id = "photo_${m.id}",
                                                kind = JournalEntryKind.PHOTO,
                                                title = caption ?: m.entityType.id.replace('_', ' '),
                                                body = "",
                                                timestampMillis = ts,
                                                year = Instant.ofEpochMilli(ts).atZone(zone).year,
                                                spaceId = resolvedSpaceId,
                                                spaceName = resolvedSpaceId?.let { spaceMap[it] },
                                                photos = listOf(m),
                                                mediaEntityType = m.entityType,
                                                hasCustomTitle = caption != null,
                                            )
                                    }
                                }

                                val years = raw.map { it.year }.distinct().sortedDescending()
                                val query = filters.query.trim().lowercase(java.util.Locale.ROOT)
                                val filtered =
                                    raw
                                        .filter { entry ->
                                            (filters.kind == null || entry.kind == filters.kind) &&
                                                (filters.spaceId == null || entry.spaceId == filters.spaceId) &&
                                                (filters.year == null || entry.year == filters.year) &&
                                                (!filters.photosOnly || entry.photos.isNotEmpty()) &&
                                                (
                                                    query.isEmpty() ||
                                                        entry.title.lowercase(java.util.Locale.ROOT).contains(query) ||
                                                        entry.body.lowercase(java.util.Locale.ROOT).contains(query) ||
                                                        entry.spaceName?.lowercase(java.util.Locale.ROOT)?.contains(query) == true
                                                )
                                        }.sortedByDescending { it.timestampMillis }

                                GardenJournalUiState(
                                    isLoading = false,
                                    searchQuery = filters.query,
                                    selectedKind = filters.kind,
                                    selectedSpaceId = filters.spaceId,
                                    selectedYear = filters.year,
                                    photosOnly = filters.photosOnly,
                                    availableSpaces = aux.spaces.map { it.id to it.name },
                                    availableYears = years,
                                    entries = filtered,
                                )
                            }.flowOn(Dispatchers.Default)
                        }
                    }.collect { _uiState.value = it }
            }
        }

        fun resolvePhotoFile(relativePath: String): File? = mediaStorage.resolveSafeFile(relativePath)

        fun updatePhotoCaption(
            id: String,
            caption: String?,
        ) {
            viewModelScope.launch {
                try {
                    mediaAttachmentRepository.updateCaption(id, caption?.trim()?.takeIf { it.isNotEmpty() })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update journal photo caption", e)
                }
            }
        }

        fun deletePhoto(
            attachment: MediaAttachment,
            onDeleted: () -> Unit = {},
        ) {
            viewModelScope.launch {
                try {
                    mediaAttachmentRepository.deleteById(attachment.id)
                    mediaStorage.deleteFiles(attachment.filePath, attachment.thumbnailPath)
                    onDeleted()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to delete journal photo", e)
                }
            }
        }

        fun setSearchQuery(query: String) {
            _searchQuery.value = query
        }

        fun toggleKind(kind: JournalEntryKind?) {
            _selectedKind.value = if (_selectedKind.value == kind) null else kind
        }

        fun toggleSpace(spaceId: String?) {
            _selectedSpaceId.value = if (_selectedSpaceId.value == spaceId) null else spaceId
        }

        fun toggleYear(year: Int?) {
            _selectedYear.value = if (_selectedYear.value == year) null else year
        }

        fun togglePhotosOnly() {
            _photosOnly.value = !_photosOnly.value
        }

        fun clearFilters() {
            _searchQuery.value = ""
            _selectedKind.value = null
            _selectedSpaceId.value = null
            _selectedYear.value = null
            _photosOnly.value = false
        }

        private data class AuxData(
            val spaces: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
            val instances: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
            val soilRecords: List<com.mytuin.gardenplanner.domain.model.garden.SoilRecord>,
            val media: List<MediaAttachment>,
            val unitSystem: com.mytuin.gardenplanner.domain.display.UnitSystem,
        )

        private data class FilterState(
            val query: String,
            val kind: JournalEntryKind?,
            val spaceId: String?,
            val year: Int?,
            val photosOnly: Boolean,
        )

        private companion object {
            const val TAG = "GardenJournalVM"
        }
    }
