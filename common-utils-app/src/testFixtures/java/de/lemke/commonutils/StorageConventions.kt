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
package de.lemke.commonutils

import com.lemonappdev.konsist.api.container.KoScope

private const val CALLS =
    "getSharedPreferences|getPreferences|getDefaultSharedPreferences|databaseBuilder|openOrCreateDatabase|SQLiteOpenHelper|" +
        "KSafe|deviceProtectedDataStore|preferencesDataStore|preferencesDataStoreFile|dataStoreFile|openFileOutput|getDir|" +
        "getDatabasePath|getFileStreamPath|getExternalFilesDir|createDeviceProtectedStorageContext|createInDeviceProtectedStorage"

/** `create` and `dataStore` name too much on their own, so they count only on their type and as a delegate. */
private const val QUALIFIED_CALLS = """EncryptedSharedPreferences\s*\.\s*create|(?<=\bby\s{1,80})dataStore"""
private const val FOLDERS = "[Ff]ilesDir|[Cc]acheDir|[Cc]odeCacheDir|[Nn]oBackupFilesDir|[Dd]ataDir|[Ee]xternalCacheDir"

/** A call with its brackets (group 1), or a folder by its property or getter name (group 2). */
private val storageCall = Regex("""\b(?:($CALLS|$QUALIFIED_CALLS)\s*(?:<[^()]*>)?\s*\(|(?:get(?=[A-Z])|(?=[a-z]))($FOLDERS)\b)""")
private val importLine = Regex("""(?m)^[ \t]*import .*$""")

private data class StorageCall(
    val file: String,
    val location: String,
    val name: String,
)

/**
 * Fails unless the files of this scope hold exactly the storage calls in [known], file name to call names, so that
 * someone decides about the backup of every new store. A getter counts under its property name.
 *
 * A typed `dataStore` counts after `by`, and `create` of `EncryptedSharedPreferences` under both words.
 * Names match without type resolution, outside comments and imports. A second file written at a listed call goes unnoticed.
 * Files with the same name share an entry.
 */
public fun KoScope.assertStorageCalls(known: Map<String, Set<String>>) {
    val found =
        files.sortedBy { it.portableProjectPath }.flatMap { file ->
            val code = LaunchLatchConventions.withoutComments(file.text).replace(importLine, "")
            storageCall
                .findAll(code)
                .map { match ->
                    val (call, folder) = match.destructured
                    val name = call.filterNot(Char::isWhitespace).ifEmpty { folder.replaceFirstChar(Char::lowercaseChar) }
                    val line = 1 + code.take(match.range.first).count { it == '\n' }
                    StorageCall(file.nameWithExtension, "${file.portableProjectPath}:$line", name)
                }.toList()
        }
    val unlisted = found.filterNot { it.name in known[it.file].orEmpty() }.map { "${it.location}: ${it.name}" }
    val gone =
        known.flatMap { (file, names) ->
            names.filter { name -> found.none { it.file == file && it.name == name } }.map { "$file: $it is listed but gone" }
        }
    val differences = unlisted + gone
    if (differences.isNotEmpty()) {
        throw AssertionError(
            differences.joinToString(
                "\n",
                prefix = "The storage calls differ from the known list:\n",
                postfix = "\nDecide whether Android's backup may take the new file, then list the call.",
            ),
        )
    }
}
