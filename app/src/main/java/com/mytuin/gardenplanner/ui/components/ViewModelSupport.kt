package com.mytuin.gardenplanner.ui.components

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.error.PersistenceError
import com.mytuin.gardenplanner.domain.error.UnexpectedError
import com.mytuin.gardenplanner.domain.error.ValidationError
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DEFAULT_STOP_TIMEOUT_MILLIS = 5_000L

private val TECHNICAL_ERROR_MARKERS =
    listOf(
        "sqlite",
        "constraint failed",
        "constraint violation",
        "(code ",
        "no such table",
        "no such column",
        "foreign key",
        "unique constraint",
        "syntax error",
        "java.lang.",
        "android.",
    )

private fun Throwable.hasInfrastructureCause(): Boolean {
    var current: Throwable? = this.cause
    var depth = 0
    while (current != null && depth < 8) {
        if (current is SQLiteException || current is IOException || current is SecurityException) {
            return true
        }
        current = current.cause
        depth++
    }
    return false
}

/**
 * Returns a user-safe error message for expected validation/domain failures, or `null`
 * so unexpected internal or database exception details are never surfaced directly in the UI.
 */
fun safeUserErrorMessage(error: Throwable): String? {
    if (error is PersistenceError || error is UnexpectedError) return null
    if (error !is DomainError && error !is IllegalArgumentException) return null
    if (error.hasInfrastructureCause()) return null
    val rawMessage = error.message?.takeIf { it.isNotBlank() } ?: return null
    val lower = rawMessage.lowercase(java.util.Locale.ROOT)
    if (TECHNICAL_ERROR_MARKERS.any { marker -> marker in lower }) return null
    if (error is ValidationError && error.reason.lowercase(java.util.Locale.ROOT).let { reason ->
            reason.isBlank() || TECHNICAL_ERROR_MARKERS.any { marker -> marker in reason }
        }
    ) {
        return null
    }
    return rawMessage
}

/**
 * Launches a coroutine on [ViewModel.viewModelScope] that logs and delegates expected
 * domain/argument/state/IO/SQLite failures to [onError] while always propagating [CancellationException].
 */
inline fun ViewModel.launchHandlingErrors(
    tag: String,
    logMessage: String,
    crossinline onError: (Throwable) -> Unit,
    crossinline block: suspend CoroutineScope.() -> Unit,
) {
    viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: DomainError) {
            Log.w(tag, logMessage, e)
            onError(e)
        } catch (e: IllegalArgumentException) {
            Log.w(tag, logMessage, e)
            onError(e)
        } catch (e: IllegalStateException) {
            Log.w(tag, logMessage, e)
            onError(e)
        } catch (e: SQLiteException) {
            Log.w(tag, logMessage, e)
            onError(e)
        } catch (e: IOException) {
            Log.w(tag, logMessage, e)
            onError(e)
        }
    }
}

/**
 * Converts a cold [Flow] to a hot [StateFlow] using `WhileSubscribed(5_000)`, logging any
 * upstream error before emitting [fallbackValue].
 */
fun <T> Flow<T>.stateInWhileSubscribed(
    scope: CoroutineScope,
    initialValue: T,
    fallbackValue: T = initialValue,
    logTag: String? = null,
    logMessage: String = "Flow emission failed",
): StateFlow<T> =
    catch { error ->
        if (error is CancellationException) throw error
        if (logTag != null) {
            Log.w(logTag, logMessage, error)
        }
        emit(fallbackValue)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(DEFAULT_STOP_TIMEOUT_MILLIS),
        initialValue = initialValue,
    )
