package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy

internal class ExistenceCache(
    private val lookup: suspend (String) -> Boolean,
) {
    private val present = HashSet<String>()
    private val absent = HashSet<String>()

    fun markPresent(id: String) {
        present.add(id)
        absent.remove(id)
    }

    suspend fun exists(id: String): Boolean {
        if (id in present) return true
        if (id in absent) return false
        return if (lookup(id)) {
            present.add(id)
            true
        } else {
            absent.add(id)
            false
        }
    }
}

@Suppress("LongParameterList")
internal class BackupImportContext(
    val knownPlantIds: MutableSet<String>,
    val knownCultivarIds: MutableSet<String>,
    val knownRotationGroupIds: MutableSet<String> = mutableSetOf(),
    val plantIdRemaps: MutableMap<String, String> = mutableMapOf(),
    val cultivarIdRemaps: MutableMap<String, String> = mutableMapOf(),
    val rotationGroupIdRemaps: MutableMap<String, String> = mutableMapOf(),
    val areaCache: ExistenceCache,
    val spaceCache: ExistenceCache,
    val objectCache: ExistenceCache,
    val instanceCache: ExistenceCache,
    val sourceCache: ExistenceCache,
    val activityCache: ExistenceCache,
    val measurementCache: ExistenceCache,
    val planCache: ExistenceCache,
    val recommendationCache: ExistenceCache,
    val problemCache: ExistenceCache,
    val observationCache: ExistenceCache,
    val experimentCache: ExistenceCache,
    val harvestCache: ExistenceCache = ExistenceCache { false },
    val harvestLossCache: ExistenceCache = ExistenceCache { false },
    val imported: MutableMap<String, Int>,
    val skipped: MutableMap<String, Int>,
    val warnings: MutableList<String>,
) {
    fun recordImported(key: String) {
        imported[key] = (imported[key] ?: 0) + 1
    }

    fun recordSkipped(key: String) {
        skipped[key] = (skipped[key] ?: 0) + 1
    }

    suspend fun validateOptionalRef(
        id: String?,
        cache: ExistenceCache,
        label: String,
    ): String? {
        if (id == null) return null
        if (cache.exists(id)) return id
        warnings += "Cleared missing $label reference '$id' during restore."
        return null
    }

    suspend inline fun importCached(
        id: String,
        label: String,
        policy: ConflictPolicy,
        cache: ExistenceCache,
        write: () -> Unit,
    ) {
        if (policy == ConflictPolicy.SKIP_EXISTING && cache.exists(id)) {
            recordSkipped(label)
        } else {
            write()
            cache.markPresent(id)
            recordImported(label)
        }
    }
}
