package com.mytuin.gardenplanner.platform.files

import android.content.Context
import android.net.Uri
import com.mytuin.gardenplanner.domain.files.FileAccess
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android implementation of FileAccess.
 *
 * A115=b: supports content:// (SAF output) and file:// restricted to the
 * app's internal files/cache directories (used by tests and internal staging).
 *
 * A114=a: dispatches to Dispatchers.IO. Interface methods are
 * suspend; callers do not choose a dispatcher.
 */
class AndroidFileAccess private constructor(
    private val context: Context,
    private val maxReadBytes: Long,
) : FileAccess {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(context, DEFAULT_MAX_READ_BYTES)

    internal constructor(
        context: Context,
        maxReadBytes: Int,
    ) : this(context, maxReadBytes.toLong())

    override suspend fun readText(uri: String): String =
        withContext(Dispatchers.IO) {
            val parsed = Uri.parse(uri)
            val stream =
                when (parsed.scheme) {
                    "content" -> context.contentResolver.openInputStream(parsed)
                    "file" -> resolveAppStorageFile(parsed)?.let(::FileInputStream)
                    else -> null
                } ?: throw IOException("Cannot open URI for reading: $uri")

            stream.use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                val out = ByteArrayOutputStream()
                var totalRead = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count <= 0) break
                    totalRead += count
                    if (totalRead > maxReadBytes) {
                        throw IOException("File exceeds maximum supported size of ${maxReadBytes / BYTES_PER_MIB} MiB.")
                    }
                    out.write(buffer, 0, count)
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
        }

    override suspend fun writeText(
        uri: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        val stream =
            when (parsed.scheme) {
                "content" -> context.contentResolver.openOutputStream(parsed, "wt")
                "file" -> resolveAppStorageFile(parsed)?.let { FileOutputStream(it, false) }
                else -> null
            } ?: throw IOException("Cannot open URI for writing: $uri")

        stream.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
    }

    private fun resolveAppStorageFile(uri: Uri): File? {
        val rawPath = uri.path?.takeIf { it.isNotBlank() } ?: return null
        val canonicalTarget = File(rawPath).canonicalFile
        val allowedRoots =
            listOfNotNull(context.filesDir, context.cacheDir)
                .map { it.canonicalFile }
        val isWithinAppStorage =
            allowedRoots.any { root ->
                canonicalTarget == root || canonicalTarget.path.startsWith(root.path + File.separator)
            }
        if (!isWithinAppStorage) {
            throw IOException("Access denied for file URI outside app storage")
        }
        return canonicalTarget
    }

    companion object {
        internal const val DEFAULT_MAX_READ_BYTES: Long = 16L * 1024L * 1024L
        private const val BYTES_PER_MIB: Long = 1024L * 1024L
    }
}
