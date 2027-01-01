package com.harelco.kesher.data

import android.content.Context
import android.net.Uri

/**
 * Writes a backup to the file the user picked, and proves it landed.
 *
 * Two things this exists for, both learned from a 0-byte backup on a real phone:
 *
 * - A document created through the system file picker is not always truncated by mode `w`. Some
 *   providers hand back a stream that accepts the bytes and leaves the file empty; mode `wt` asks
 *   for truncate-then-write, which is what a fresh document needs. So `wt` first, `w` as a fallback.
 * - The write is read back before it is called a success. A toast that says "saved" over an empty
 *   file is worse than an error, because it is the moment he stops checking.
 */
object BackupFile {

    fun write(context: Context, uri: Uri, json: String): Boolean {
        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return false
        for (mode in listOf("wt", "w")) {
            val opened = runCatching {
                context.contentResolver.openOutputStream(uri, mode)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } != null
            }.getOrDefault(false)
            if (!opened) continue
            if (readBack(context, uri)?.contentEquals(bytes) == true) return true
        }
        return false
    }

    private fun readBack(context: Context, uri: Uri): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()
}
