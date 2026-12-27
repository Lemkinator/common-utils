/*
 * Copyright 2024-2026 Leonard Lemke
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.lemke.commonutils.backup.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val ARCHIVE_OVERHEAD_BYTES = 1L * 1024 * 1024
private const val FILES_PREFIX = "files/"
private val SECTION_NAME = Regex("sections/${SECTION_ID.pattern}\\.json")
private val FILE_SEGMENT = Regex("[A-Za-z0-9._-]+")

/** The largest zip file the import streams: the uncompressed cap plus the headers and the DEFLATE framing of an incompressible file. */
internal const val MAX_ARCHIVE_BYTES: Long = MAX_TOTAL_BYTES + ARCHIVE_OVERHEAD_BYTES

/** What [unzipBackup] found. */
public sealed interface UnzippedBackup {
    /** The accepted entries by name. Entries under `files/` are left out. [BackupEngine.read] empties the map. */
    public class Files(public val files: MutableMap<String, ByteArray>) : UnzippedBackup

    /** Not a zip, or an entry with a name the format refuses or cannot decode. */
    public data object Invalid : UnzippedBackup

    /** The uncompressed bytes of a section or of the whole backup, or the zip file itself, passed the cap. */
    public data object TooLarge : UnzippedBackup
}

/** The zip file of [files], with `manifest.json` first and every entry DEFLATE-compressed. */
public suspend fun zipBackup(files: Map<String, ByteArray>): ByteArray {
    currentCoroutineContext().ensureActive()
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
        files.entries.sortedBy { it.key != MANIFEST_ENTRY }.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name).apply { method = ZipEntry.DEFLATED })
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return output.toByteArray()
}

/** The entries of [archive], bounded by the size caps of the format. Cancellation ends the read before the next entry. */
public suspend fun unzipBackup(archive: ByteArray): UnzippedBackup =
    unzipBackup(ByteArrayInputStream(archive), currentCoroutineContext()::ensureActive)

/**
 * The entries of [input], bounded by the size caps of the format. It streams without holding the zip file and closes
 * [input]. [ensureActive] runs before each entry; a throw from it ends the read.
 *
 * @throws java.io.IOException if [input] fails.
 */
public fun unzipBackup(
    input: InputStream,
    ensureActive: () -> Unit = {},
): UnzippedBackup = unzipBounded(input, ensureActive = ensureActive)

/**
 * The uncompressed bytes of every entry, a dropped `files/` entry too, count toward [maxTotalBytes]; a section entry also
 * stays within [maxSectionBytes], and the whole of [input], trailing bytes included, within [maxArchiveBytes].
 */
internal fun unzipBounded(
    input: InputStream,
    maxTotalBytes: Long = MAX_TOTAL_BYTES,
    maxSectionBytes: Long = MAX_SECTION_BYTES,
    maxArchiveBytes: Long = MAX_ARCHIVE_BYTES,
    ensureActive: () -> Unit = {},
): UnzippedBackup =
    try {
        val limited = LimitedInputStream(input, maxArchiveBytes)
        ZipInputStream(limited).use { zip ->
            val collector = EntryCollector(maxTotalBytes, maxSectionBytes)
            val refusal =
                generateSequence { zip.nextEntry }
                    .firstNotNullOfOrNull {
                        ensureActive()
                        collector.accept(zip, it.name)
                    }
            when {
                refusal != null -> {
                    refusal
                }

                collector.files.isEmpty() -> {
                    UnzippedBackup.Invalid
                }

                else -> {
                    limited.dropAtMost(Long.MAX_VALUE)
                    UnzippedBackup.Files(collector.files)
                }
            }
        }
    } catch (_: LimitExceededException) {
        UnzippedBackup.TooLarge
    } catch (_: ZipException) {
        UnzippedBackup.Invalid
    } catch (_: EOFException) {
        UnzippedBackup.Invalid
    } catch (_: IllegalArgumentException) {
        UnzippedBackup.Invalid
    }

private class EntryCollector(
    private var remaining: Long,
    private val maxSectionBytes: Long,
) {
    val files = linkedMapOf<String, ByteArray>()
    private val seen = hashSetOf<String>()

    /** Takes the entry [name] that [zip] is positioned on; returns the refusal, or null if the entry is fine. */
    fun accept(
        zip: InputStream,
        name: String,
    ): UnzippedBackup? {
        val acceptable = isAcceptedName(name) && seen.add(name)
        val size = if (acceptable) take(zip, name) else null
        return when {
            !acceptable -> {
                UnzippedBackup.Invalid
            }

            size == null -> {
                UnzippedBackup.TooLarge
            }

            else -> {
                remaining -= size
                null
            }
        }
    }

    private fun entryCap(name: String): Long =
        when {
            name == MANIFEST_ENTRY -> MAX_MANIFEST_BYTES
            name == SIGNATURE_ENTRY -> MAX_SIGNATURE_BYTES
            SECTION_NAME.matches(name) -> maxSectionBytes
            else -> Long.MAX_VALUE
        }

    /** Keeps the bytes of the entry unless it lies under `files/`, which is counted and dropped; null once it passes its cap. */
    private fun take(
        zip: InputStream,
        name: String,
    ): Long? {
        val limit = minOf(remaining, entryCap(name))
        return if (name.startsWith(FILES_PREFIX)) {
            zip.dropAtMost(limit)
        } else {
            zip
                .readAtMost(limit)
                ?.also { files[name] = it }
                ?.size
                ?.toLong()
        }
    }
}

private fun isAcceptedName(name: String): Boolean {
    val isFileEntry =
        name.startsWith(FILES_PREFIX) && name.removePrefix(FILES_PREFIX).split('/').all { it != ".." && FILE_SEGMENT.matches(it) }
    return name == MANIFEST_ENTRY || name == SIGNATURE_ENTRY || SECTION_NAME.matches(name) || isFileEntry
}
