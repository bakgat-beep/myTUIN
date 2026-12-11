package com.mytuin.gardenplanner.platform.files

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class AndroidFileAccessTest {
    private lateinit var context: Context
    private lateinit var fileAccess: AndroidFileAccess
    private lateinit var internalTestFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        fileAccess = AndroidFileAccess(context, maxReadBytes = 32)
        internalTestFile = File(context.cacheDir, "android_file_access_test.txt")
        internalTestFile.delete()
    }

    @After
    fun tearDown() {
        internalTestFile.delete()
    }

    @Test
    fun readAndWriteText_allowFilesWithinAppCacheDirectory() =
        runBlocking {
            val uri = Uri.fromFile(internalTestFile).toString()
            fileAccess.writeText(uri, "hello garden")
            assertEquals("hello garden", fileAccess.readText(uri))
        }

    @Test
    fun readText_enforcesMaximumSupportedSize() =
        runBlocking {
            internalTestFile.writeText("0123456789abcdef0123456789abcdef_overflow")
            val uri = Uri.fromFile(internalTestFile).toString()
            val error =
                assertThrows(IOException::class.java) {
                    runBlocking { fileAccess.readText(uri) }
                }
            assertEquals(true, error.message?.contains("maximum supported size", ignoreCase = true))
        }

    @Test
    fun readAndWriteText_rejectsUnsupportedSchemesAndOutsideAppStorage() {
        assertThrows(IOException::class.java) {
            runBlocking { fileAccess.readText("https://example.com/backup.json") }
        }
        assertThrows(IOException::class.java) {
            runBlocking { fileAccess.writeText("https://example.com/backup.json", "{}") }
        }
        assertThrows(IOException::class.java) {
            runBlocking { fileAccess.readText("file:///etc/passwd") }
        }
        val escapedPath = File(context.filesDir, "../outside_escape.txt")
        assertThrows(IOException::class.java) {
            runBlocking { fileAccess.writeText("file://${escapedPath.absolutePath}", "secret") }
        }
        assertFalse(escapedPath.canonicalFile.exists())
    }
}
