package com.mytuin.gardenplanner.ui.problem

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.NewProblem
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.CreateProblem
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
)

data class GardenProblemsUiState(
    val problems: List<Problem> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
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
    ) : ViewModel() {
        private val targetScope = MutableStateFlow<ProblemTargetScope>(ProblemTargetScope.None)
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
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe scoped problems", e)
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

        fun reportProblem(
            request: ReportProblemRequest,
            onSuccess: () -> Unit,
        ) {
            val trimmedName = request.name.trim()
            if (trimmedName.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Enter an issue title") }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null) }
                try {
                    createProblem(
                        NewProblem(
                            gardenId = request.gardenId,
                            name = trimmedName,
                            problemType = request.category,
                            status = request.status,
                            severity = request.severity,
                            growingSpaceId = request.growingSpaceId,
                            plantInstanceId = request.plantInstanceId,
                            notes = request.notes?.trim()?.ifEmpty { null },
                        ),
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                } catch (e: DomainError) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to record issue.") }
                } catch (e: IllegalArgumentException) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to record issue.") }
                }
            }
        }

        fun updateStatus(
            problemId: String,
            status: ProblemStatus,
        ) {
            viewModelScope.launch {
                try {
                    updateProblemStatus(problemId, status)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update problem status", e)
                }
            }
        }

        fun archive(problemId: String) {
            viewModelScope.launch {
                try {
                    archiveProblem(problemId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive problem", e)
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null) }
        }

        private companion object {
            const val TAG = "GardenProblemsVM"
        }
    }
