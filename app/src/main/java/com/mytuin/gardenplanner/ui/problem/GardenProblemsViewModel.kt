package com.mytuin.gardenplanner.ui.problem

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import com.mytuin.gardenplanner.domain.model.garden.NewProblem
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.CreateProblem
import com.mytuin.gardenplanner.domain.usecases.problem.RestoreProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ProblemTargetScope {
    data object None : ProblemTargetScope

    data class Space(
        val spaceId: String,
    ) : ProblemTargetScope

    data class Plant(
        val plantInstanceId: String,
    ) : ProblemTargetScope

    data class Area(
        val gardenId: String,
        val areaId: String,
    ) : ProblemTargetScope
}

data class ReportProblemRequest(
    val gardenId: String,
    val growingSpaceId: String?,
    val plantInstanceId: String?,
    val name: String,
    val category: ProblemCategory,
    val severity: ProblemSeverity,
    val status: ProblemStatus,
    val notes: String?,
    val areaId: String? = null,
)

data class GardenProblemsUiState(
    val problems: List<Problem> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GardenProblemsViewModel
    @Inject
    constructor(
        private val problemRepository: ProblemRepository,
        private val createProblem: CreateProblem,
        private val updateProblemStatus: UpdateProblemStatus,
        private val archiveProblem: ArchiveProblem,
        private val restoreProblem: RestoreProblem,
    ) : ViewModel() {
        private val targetScope = MutableStateFlow<ProblemTargetScope>(ProblemTargetScope.None)
        private val inFlightActionIds = mutableSetOf<String>()
        private val _uiState = MutableStateFlow(GardenProblemsUiState())
        val uiState: StateFlow<GardenProblemsUiState> = _uiState.asStateFlow()

        init {
            observeScopedProblems()
        }

        private fun observeScopedProblems() {
            viewModelScope.launch {
                targetScope
                    .flatMapLatest { scope ->
                        when (scope) {
                            ProblemTargetScope.None -> flowOf(emptyList())
                            is ProblemTargetScope.Space -> problemRepository.observeProblemsInGrowingSpace(scope.spaceId)
                            is ProblemTargetScope.Plant -> problemRepository.observeProblemsForPlantInstance(scope.plantInstanceId)
                            is ProblemTargetScope.Area ->
                                problemRepository
                                    .observeProblemsInGarden(scope.gardenId)
                                    .map { problems -> problems.filter { it.areaId == scope.areaId } }
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe scoped problems", e)
                        _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.problems_error_load) }
                    }.collect { problems ->
                        _uiState.update { it.copy(problems = problems) }
                    }
            }
        }

        fun setSpaceScope(spaceId: String) {
            if (targetScope.value != ProblemTargetScope.Space(spaceId)) {
                targetScope.value = ProblemTargetScope.Space(spaceId)
            }
        }

        fun setPlantScope(plantInstanceId: String) {
            if (targetScope.value != ProblemTargetScope.Plant(plantInstanceId)) {
                targetScope.value = ProblemTargetScope.Plant(plantInstanceId)
            }
        }

        fun setAreaScope(
            gardenId: String,
            areaId: String,
        ) {
            val next = ProblemTargetScope.Area(gardenId = gardenId, areaId = areaId)
            if (targetScope.value != next) {
                targetScope.value = next
            }
        }

        fun reportProblem(
            request: ReportProblemRequest,
            onSuccess: () -> Unit,
        ) {
            if (_uiState.value.isSaving) return
            val trimmedName = request.name.trim()
            if (trimmedName.isEmpty()) {
                _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.problems_name_error) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    createProblem(
                        NewProblem(
                            gardenId = request.gardenId,
                            name = trimmedName,
                            problemType = request.category,
                            status = request.status,
                            severity = request.severity,
                            areaId = request.areaId,
                            growingSpaceId = request.growingSpaceId,
                            plantInstanceId = request.plantInstanceId,
                            notes = request.notes?.trim()?.ifEmpty { null },
                        ),
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                } catch (e: DomainError) {
                    setError(e, R.string.problems_error_save, clearSaving = true)
                } catch (e: IllegalArgumentException) {
                    setError(e, R.string.problems_error_save, clearSaving = true)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to record issue", e)
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = null, errorMessageRes = R.string.problems_error_save)
                    }
                }
            }
        }

        fun updateStatus(
            problemId: String,
            status: ProblemStatus,
            onSuccess: () -> Unit = {},
        ) {
            val actionKey = "status_$problemId"
            if (!inFlightActionIds.add(actionKey)) return
            viewModelScope.launch {
                try {
                    updateProblemStatus(problemId, status)
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update problem status", e)
                    setError(e, R.string.problems_error_update)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update problem status", e)
                    setError(e, R.string.problems_error_update)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update problem status", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.problems_error_update) }
                } finally {
                    inFlightActionIds.remove(actionKey)
                }
            }
        }

        fun archive(
            problemId: String,
            onSuccess: () -> Unit = {},
        ) {
            val actionKey = "archive_$problemId"
            if (!inFlightActionIds.add(actionKey)) return
            viewModelScope.launch {
                try {
                    archiveProblem(problemId)
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive problem", e)
                    setError(e, R.string.problems_error_archive)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to archive problem", e)
                    setError(e, R.string.problems_error_archive)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to archive problem", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.problems_error_archive) }
                } finally {
                    inFlightActionIds.remove(actionKey)
                }
            }
        }

        fun restore(
            problemId: String,
            onSuccess: () -> Unit = {},
        ) {
            val actionKey = "restore_$problemId"
            if (!inFlightActionIds.add(actionKey)) return
            viewModelScope.launch {
                try {
                    restoreProblem(problemId)
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to restore problem", e)
                    setError(e, R.string.problems_error_update)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to restore problem", e)
                    setError(e, R.string.problems_error_update)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to restore problem", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.problems_error_update) }
                } finally {
                    inFlightActionIds.remove(actionKey)
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null, errorMessageRes = null) }
        }

        private fun setError(
            error: Throwable,
            @StringRes fallbackRes: Int,
            clearSaving: Boolean = false,
        ) {
            val safe = safeUserErrorMessage(error)
            _uiState.update {
                it.copy(
                    isSaving = if (clearSaving) false else it.isSaving,
                    errorMessage = safe,
                    errorMessageRes = if (safe == null) fallbackRes else null,
                )
            }
        }

        private companion object {
            const val TAG = "GardenProblemsVM"
        }
    }
