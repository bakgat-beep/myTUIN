package com.mytuin.gardenplanner.ui.components

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import com.mytuin.gardenplanner.domain.error.PersistenceError
import com.mytuin.gardenplanner.domain.error.UnexpectedError
import com.mytuin.gardenplanner.domain.error.ValidationError
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ViewModelSupportTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun safeUserErrorMessage_blocks_technical_and_infrastructure_errors() {
        assertNull(safeUserErrorMessage(PersistenceError("save", "disk full")))
        assertNull(safeUserErrorMessage(UnexpectedError("boom")))
        assertNull(
            safeUserErrorMessage(
                ValidationError(
                    field = "space_id",
                    reason = "FOREIGN KEY constraint failed (code 787 SQLITE_CONSTRAINT_FOREIGNKEY)",
                    cause = SQLiteException("constraint"),
                ),
            ),
        )
        assertNull(safeUserErrorMessage(ValidationError(field = "row", reason = "constraint violation")))
        assertNull(safeUserErrorMessage(IllegalArgumentException("no such table: garden")))
        assertNull(safeUserErrorMessage(IOException("ENOENT")))
        assertNull(safeUserErrorMessage(SQLiteException("SQLite error")))

        assertEquals(
            "Source store unavailable",
            safeUserErrorMessage(IllegalArgumentException("Source store unavailable")),
        )
    }

    @Test
    fun launchHandlingErrors_handles_sqlite_and_io_and_propagates_cancellation() =
        runTest(dispatcher) {
            val vm = object : ViewModel() {}
            val caught = mutableListOf<Throwable>()

            vm.launchHandlingErrors("Test", "sqlite op", onError = { caught += it }) {
                throw SQLiteException("busy")
            }
            vm.launchHandlingErrors("Test", "io op", onError = { caught += it }) {
                throw IOException("read failed")
            }
            vm.launchHandlingErrors("Test", "cancel op", onError = { caught += it }) {
                throw CancellationException("cancelled")
            }
            advanceUntilIdle()

            assertEquals(2, caught.size)
            assertTrue(caught[0] is SQLiteException)
            assertTrue(caught[1] is IOException)
        }
}
