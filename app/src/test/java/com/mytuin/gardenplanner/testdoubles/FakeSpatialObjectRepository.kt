package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectFields
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSpatialObjectRepository : SpatialObjectRepository {
    data class StatusChangeCall(
        val id: String,
        val status: RecordStatus,
        val at: Long,
    )

    data class FieldsUpdateCall(
        val id: String,
        val fields: SpatialObjectFields,
        val at: Long,
    )

    data class GeometryUpdateCall(
        val id: String,
        val geometry: Geometry,
        val at: Long,
        val reason: String?,
    )

    private val store = MutableStateFlow<List<SpatialObject>>(emptyList())
    private val statusChangeCalls = mutableListOf<StatusChangeCall>()
    private val fieldsUpdateCalls = mutableListOf<FieldsUpdateCall>()
    private val geometryUpdateCalls = mutableListOf<GeometryUpdateCall>()

    override fun observeSpatialObjectsInGarden(
        gardenId: String,
        includeArchived: Boolean,
    ): Flow<List<SpatialObject>> =
        store.map { rows ->
            rows
                .filter { it.gardenId == gardenId }
                .let { filtered ->
                    if (includeArchived) {
                        filtered
                    } else {
                        filtered.filter { it.status != RecordStatus.ARCHIVED }
                    }
                }.sortedBy { it.name ?: "" }
        }

    override fun observeSpatialObject(id: String): Flow<SpatialObject?> = store.map { rows -> rows.firstOrNull { it.id == id } }

    override suspend fun getSpatialObject(id: String): SpatialObject? = store.value.firstOrNull { it.id == id }

    override suspend fun insert(spatialObject: SpatialObject) {
        store.value = store.value + spatialObject
    }

    override suspend fun updateGeometry(
        id: String,
        newGeometry: Geometry,
        effectiveAt: Long,
        reason: String?,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("SpatialObject", id)
        }
        geometryUpdateCalls.add(GeometryUpdateCall(id, newGeometry, effectiveAt, reason))
        store.value =
            store.value.map { obj ->
                if (obj.id == id) {
                    obj.copy(geometry = newGeometry, updatedAt = effectiveAt)
                } else {
                    obj
                }
            }
    }

    override suspend fun revertGeometryWithoutHistory(
        id: String,
        geometry: Geometry,
        updatedAt: Long,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("SpatialObject", id)
        }
        store.value =
            store.value.map { obj ->
                if (obj.id == id) {
                    obj.copy(geometry = geometry, updatedAt = updatedAt)
                } else {
                    obj
                }
            }
    }

    override suspend fun archive(
        id: String,
        archivedAt: Long,
    ) {
        applyStatus(id, RecordStatus.ARCHIVED, archivedAt)
    }

    override suspend fun restore(
        id: String,
        restoredAt: Long,
    ) {
        applyStatus(id, RecordStatus.ACTIVE, restoredAt)
    }

    override suspend fun updateFields(
        id: String,
        fields: SpatialObjectFields,
        updatedAt: Long,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("SpatialObject", id)
        }
        fieldsUpdateCalls.add(FieldsUpdateCall(id, fields, updatedAt))
        store.value =
            store.value.map { existing ->
                if (existing.id == id) {
                    existing.copy(
                        objectType = fields.objectType,
                        name = fields.name,
                        description = fields.description,
                        areaId = fields.areaId,
                        notes = fields.notes,
                        updatedAt = updatedAt,
                    )
                } else {
                    existing
                }
            }
    }

    private fun applyStatus(
        id: String,
        status: RecordStatus,
        at: Long,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("SpatialObject", id)
        }
        statusChangeCalls.add(StatusChangeCall(id, status, at))
        store.value =
            store.value.map { spatialObject ->
                if (spatialObject.id == id) {
                    spatialObject.copy(status = status, updatedAt = at)
                } else {
                    spatialObject
                }
            }
    }

    fun snapshot(): List<SpatialObject> = store.value

    fun statusChangeCalls(): List<StatusChangeCall> = statusChangeCalls.toList()

    fun fieldsUpdateCalls(): List<FieldsUpdateCall> = fieldsUpdateCalls.toList()

    fun geometryUpdateCalls(): List<GeometryUpdateCall> = geometryUpdateCalls.toList()
}
