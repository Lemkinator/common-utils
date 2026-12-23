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
package de.lemke.commonutils.backup.testsupport

import de.lemke.commonutils.backup.core.BackupApp
import de.lemke.commonutils.backup.core.BackupEngine
import de.lemke.commonutils.backup.core.BackupExport
import de.lemke.commonutils.backup.core.BackupFileExtension
import de.lemke.commonutils.backup.core.BackupSection
import de.lemke.commonutils.backup.core.BackupTransaction
import de.lemke.commonutils.backup.core.EntryCheck
import de.lemke.commonutils.backup.core.MergeableSection
import de.lemke.commonutils.backup.core.newerWins
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Serializable
data class Item(val key: String, val value: Int = 0)

open class MemorySection(
    override val id: String = "items",
    override val version: Int = 1,
    override val minReadableVersion: Int = 1,
    val store: MutableList<Item> = mutableListOf(),
    private val upgradeStep: (Int, JsonObject) -> JsonObject = { _, entry -> entry },
    private val insertFailsFor: String? = null,
) : BackupSection<Item> {
    override val serializer: KSerializer<Item> = Item.serializer()

    override fun upgrade(
        fromVersion: Int,
        entry: JsonObject,
    ): JsonObject = upgradeStep(fromVersion, entry)

    override fun validate(entry: Item): EntryCheck = if (entry.value < 0) EntryCheck.Invalid("negative") else EntryCheck.Valid

    override suspend fun exportEntries(): List<Item> = store.toList()

    override suspend fun clear() {
        store.clear()
    }

    override suspend fun insert(entries: List<Item>) {
        store.addAll(entries)
        check(entries.none { it.key == insertFailsFor }) { "insert failed" }
    }
}

class MergeableMemorySection(
    id: String = "items",
    version: Int = 1,
    minReadableVersion: Int = 1,
    store: MutableList<Item> = mutableListOf(),
    upgradeStep: (Int, JsonObject) -> JsonObject = { _, entry -> entry },
    insertFailsFor: String? = null,
) : MemorySection(id, version, minReadableVersion, store, upgradeStep, insertFailsFor),
    MergeableSection<Item, String> {
    private val rule = newerWins<Item, Int>({ it.value }, compareBy { it.key })

    override fun key(entry: Item): String = entry.key

    override fun resolve(
        local: Item,
        incoming: Item,
    ): Item = rule(local, incoming)

    override suspend fun localEntries(keys: Set<String>): Map<String, Item> = store.filter { it.key in keys }.associateBy { it.key }

    override suspend fun replace(
        local: Item,
        merged: Item,
    ) {
        store[store.indexOf(local)] = merged
    }
}

object InPlaceTransaction : BackupTransaction {
    override suspend fun <R> run(block: suspend () -> R): R = block()
}

val app: BackupApp = BackupApp("oneurl", versionCode = 100, BackupFileExtension(".oneurl"))

fun entriesJson(vararg entries: String): String = """{"entries":[${entries.joinToString(",")}]}"""

fun item(
    key: String,
    value: Int = 0,
): String = """{"key":"$key","value":$value}"""

data class SectionHeader(val id: String, val version: Int, val entries: Int)

fun backupFilesOf(
    vararg sections: Pair<SectionHeader, String>,
    appId: String = "oneurl",
    kind: String = "backup",
    format: Int = 1,
): Map<String, ByteArray> {
    val manifest =
        buildJsonObject {
            put("kind", kind)
            put("format", format)
            put("app", appId)
            put("appVersionCode", 7)
            put("createdAt", "2026-10-27T14:30:00+01:00")
            putJsonArray("sections") {
                sections.forEach { (header) ->
                    addJsonObject {
                        put("id", header.id)
                        put("version", header.version)
                        put("entries", header.entries)
                    }
                }
            }
        }
    return buildMap {
        put("manifest.json", manifest.toString().encodeToByteArray())
        sections.forEach { (header, text) -> put("sections/${header.id}.json", text.encodeToByteArray()) }
    }
}

/** The files of the export; fails the test if the export is [BackupExport.TooLarge]. */
suspend fun BackupEngine.exportFiles(): Map<String, ByteArray> =
    when (val export = export()) {
        is BackupExport.Files -> export.files
        BackupExport.TooLarge -> error("The export exceeds a limit of the import")
    }
