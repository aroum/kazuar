// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import io.github.aroum.android.common.BackupArchive as SharedBackupArchive
import io.github.aroum.android.common.BackupStreams
import java.io.InputStream
import java.io.OutputStream

/** Reads bounded portable entries; archive bytes are never extracted as native dictionaries. */
internal object BackupArchive {
    const val MAX_BYTES = 32 * 1024 * 1024
    const val MAX_ENTRY_BYTES = 16 * 1024 * 1024
    private val allowedNames = setOf("settings.json", "dictionary.json", "history.json", "metadata.json")

    private val limits = SharedBackupArchive.Limits(32, MAX_BYTES.toLong()) { name ->
        if (name in allowedNames) MAX_ENTRY_BYTES.toLong()
        else throw IllegalArgumentException("Unsupported archive entry: $name. Binary history backups are not accepted.")
    }

    fun read(input: InputStream): Map<String, ByteArray> {
        val entries = SharedBackupArchive.readBytes(input, limits)
        require(entries.isNotEmpty()) { "Empty backup" }
        return entries
    }

    fun write(output: OutputStream, entries: Map<String, ByteArray>) {
        SharedBackupArchive.write(output, limits) { writer ->
            entries.forEach { (name, bytes) -> writer.write(name, bytes.inputStream()) }
        }
    }

    fun readBounded(input: InputStream, limit: Int = MAX_ENTRY_BYTES): ByteArray =
        BackupStreams.readBounded(input, limit, "Backup entry is too large")
}
