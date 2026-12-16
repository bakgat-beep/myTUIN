package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeGrowingSpaceRepository : GrowingSpaceRepository {
    data class UpdateGeometryCall(
        val id: String,
        val newGeometry: Geometry?,
        val effectiveAt: Long,
        val reason: String?,
    )

    data class UpdateFieldsCall(
        val id: String,
        val fields: GrowingSpaceFields,
        val updatedAt: Long,
    )

    private val store = MutableStateFlow<List<GrowingSpace>>(emptyList())
    private val updateCalls = mutableListOf<UpdateGeometryCall>()
    private val updateFieldsCalls = mutableListOf<UpdateFieldsCall>()

    override fun observeGrowingSpacesInGarden(
        gardenId: String,
        includeArchived: Boolean,
    ): Flow<List<GrowingSpace>> =
        store.map { rows ->
            rows
                .filter { it.gardenId == gardenId }
                .let { filtered ->
                    if (includeArchived) {
                        filtered
                    } else {
                        filtered.filter { it.status != RecordStatus.ARCHIVED }
                    }
                }.sortedBy { it.name }
        }

    override fun observeGrowingSpace(id: String): Flow<GrowingSpace?> = store.map { rows -> rows.firstOrNull { it.id == id } }

    override suspend fun getGrowingSpace(id: String): GrowingSpace? = store.value.firstOrNull { it.id == id }

    override suspend fun insert(growingSpace: GrowingSpace) {
        store.value = store.value + growingSpace
    }

    override suspend fun updateGeometry(
        id: String,
        newGeometry: Geometry?,
        effectiveAt: Long,
        reason: String?,
        preserveDimensions: Boolean,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("GrowingSpace", id)
        }
        updateCalls.add(UpdateGeometryCall(id, newGeometry, effectiveAt, reason))
        store.value =
            store.value.map { space ->
                if (space.id == id) {
                    if (preserveDimensions) {
                        space.copy(geometry = newGeometry, updatedAt = effectiveAt)
                    } else {
                        val dims = newGeometry?.let(GeometryDimensionsCalculator::computeDimensions)
                        val newArea = dims?.areaSquareMetres ?: space.areaSquareMetres
                        val newVolume =
                            if (newGeometry is Geometry.Polygon && newArea != null && space.heightMetres != null) {
                                newArea * space.heightMetres
                            } else {
                                space.volumeCubicMetres
                            }
                        val newDiameter =
                            when (newGeometry) {
                                is Geometry.Polygon ->
                                    if (space.diameterMetres != null) {
                                        GeometryDimensionsCalculator.approximateDiameterMetres(newGeometry.ring)
                                    } else {
                                        null
                                    }
                                is Geometry.LineString -> null
                                is Geometry.Point, null -> space.diameterMetres
                            }
                        space.copy(
                            geometry = newGeometry,
                            lengthMetres = dims?.lengthMetres ?: space.lengthMetres,
                            widthMetres = dims?.widthMetres ?: space.widthMetres,
                            diameterMetres = newDiameter,
                            areaSquareMetres = newArea,
                            volumeCubicMetres = newVolume,
                            updatedAt = effectiveAt,
                        )
                    }
                } else {
                    space
                }
            }
    }

    override suspend fun revertGeometryWithoutHistory(
        id: String,
        geometry: Geometry?,
        updatedAt: Long,
        lengthMetres: Double?,
        widthMetres: Double?,
        diameterMetres: Double?,
        areaSquareMetres: Double?,
        volumeCubicMetres: Double?,
        preserveDimensions: Boolean,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("GrowingSpace", id)
        }
        store.value =
            store.value.map { space ->
                if (space.id == id) {
                    if (preserveDimensions) {
                        space.copy(geometry = geometry, updatedAt = updatedAt)
                    } else {
                        space.copy(
                            geometry = geometry,
                            lengthMetres = lengthMetres,
                            widthMetres = widthMetres,
                            diameterMetres = diameterMetres,
                            areaSquareMetres = areaSquareMetres,
                            volumeCubicMetres = volumeCubicMetres,
                            updatedAt = updatedAt,
                        )
                    }
                } else {
                    space
                }
            }
    }

    override suspend fun updateFields(
        id: String,
        fields: GrowingSpaceFields,
        updatedAt: Long,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("GrowingSpace", id)
        }
        updateFieldsCalls.add(UpdateFieldsCall(id, fields, updatedAt))
        store.value =
            store.value.map { space ->
                if (space.id == id) {
                    space.copy(
                        name = fields.name,
                        spaceType = fields.spaceType,
                        description = fields.description,
                        lengthMetres = fields.lengthMetres,
                        widthMetres = fields.widthMetres,
                        heightMetres = fields.heightMetres,
                        diameterMetres = fields.diameterMetres,
                        areaSquareMetres = fields.areaSquareMetres,
                        volumeCubicMetres = fields.volumeCubicMetres,
                        notes = fields.notes,
                        areaId = fields.areaId,
                        updatedAt = updatedAt,
                    )
                } else {
                    space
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

    private fun applyStatus(
        id: String,
        status: RecordStatus,
        at: Long,
    ) {
        if (store.value.none { it.id == id }) {
            throw NotFoundError("GrowingSpace", id)
        }
        store.value =
            store.value.map { space ->
                if (space.id == id) {
                    space.copy(status = status, updatedAt = at)
                } else {
                    space
                }
            }
    }

    fun snapshot(): List<GrowingSpace> = store.value

    fun updateCalls(): List<UpdateGeometryCall> = updateCalls.toList()

    fun updateFieldsCalls(): List<UpdateFieldsCall> = updateFieldsCalls.toList()
}
