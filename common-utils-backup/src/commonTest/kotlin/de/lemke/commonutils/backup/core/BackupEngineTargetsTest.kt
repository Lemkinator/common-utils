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

import de.lemke.commonutils.backup.testsupport.InPlaceTransaction
import de.lemke.commonutils.backup.testsupport.Item
import de.lemke.commonutils.backup.testsupport.MemorySection
import de.lemke.commonutils.backup.testsupport.SectionHeader
import de.lemke.commonutils.backup.testsupport.app
import de.lemke.commonutils.backup.testsupport.backupFilesOf
import de.lemke.commonutils.backup.testsupport.entriesJson
import de.lemke.commonutils.backup.testsupport.exportFiles
import de.lemke.commonutils.backup.testsupport.item
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

private const val MANIFEST =
    """{"kind":"backup","format":1,"app":"oneurl","appVersionCode":100,"createdAt":"2026-10-27T14:30:00+01:00",""" +
        """"sections":[{"id":"items","version":1,"entries":2}]}"""

private const val ITEMS = """{"entries":[{"key":"a","value":1},{"key":"ü","value":2}]}"""

private val items = listOf(Item("a", 1), Item("ü", 2))

private fun engine(store: MutableList<Item>) =
    BackupEngine(setOf(MemorySection(store = store)), InPlaceTransaction, app, { "2026-10-27T14:30:00+01:00" })

class BackupEngineTargetsTest {
    @Test
    fun replaceRestoresTheEntriesOfTheTwoFiles() =
        runTest {
            val store = mutableListOf<Item>()
            val engine = engine(store)
            val files = mutableMapOf("manifest.json" to MANIFEST.encodeToByteArray(), "sections/items.json" to ITEMS.encodeToByteArray())

            val ready = assertIs<BackupReadResult.Ready>(engine.read(files))
            engine.restore(ready, ImportMode.REPLACE)

            assertEquals(items, store)
        }

    @Test
    fun exportWritesTheTwoFiles() =
        runTest {
            val files = engine(items.toMutableList()).exportFiles()

            assertEquals(
                mapOf("manifest.json" to MANIFEST, "sections/items.json" to ITEMS),
                files.mapValues { it.value.decodeToString() },
            )
        }

    @Test
    fun previewCountsTheSkippedEntry() =
        runTest {
            val broken = """{"key":"b","value":"x"}"""
            val files = backupFilesOf(SectionHeader("items", 1, 2) to entriesJson(item("a"), broken))

            val ready = assertIs<BackupReadResult.Ready>(engine(mutableListOf()).read(files.toMutableMap()))

            assertEquals(
                1,
                ready.preview.sections
                    .single()
                    .skipped,
            )
        }
}
