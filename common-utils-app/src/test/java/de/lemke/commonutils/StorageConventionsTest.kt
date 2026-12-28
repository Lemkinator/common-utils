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

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

private const val DECIDE = "Decide whether Android's backup may take the new file, then list the call."

class StorageConventionsTest : ShouldSpec(
    {
        val cacheFile =
            """
            package demo

            fun file(context: Context) = File(context.cacheDir, "a")
            """.trimIndent()

        should("pass on a listed call") {
            withSourceScope(cacheFile) { scope -> shouldNotThrowAny { scope.assertStorageCalls(mapOf("Probe.kt" to setOf("cacheDir"))) } }
        }
        should("fail on a call in a file that is not listed") {
            val database =
                """
                package demo

                fun database(context: Context) = Room.databaseBuilder<AppDatabase>(context, "app")

                fun store(context: Context) = context.dataStoreFile(context.filesDir.name)
                """.trimIndent()

            withSourceScope(mapOf("Cache.kt" to cacheFile, "Database.kt" to database)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(mapOf("Cache.kt" to setOf("cacheDir"))) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Database.kt:3: databaseBuilder\n" +
                    "$directory/Database.kt:5: dataStoreFile\n" +
                    "$directory/Database.kt:5: filesDir\n" +
                    DECIDE
            }
        }
        should("fail on a listed call that is gone") {
            val known = mapOf("Probe.kt" to setOf("cacheDir", "getDir"), "Gone.kt" to setOf("KSafe"))

            withSourceScope(cacheFile) { scope ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(known) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "Probe.kt: getDir is listed but gone\n" +
                    "Gone.kt: KSafe is listed but gone\n" +
                    DECIDE
            }
        }
        should("ignore comments and imports") {
            val source =
                """
                package demo

                import android.content.Context.getCacheDir

                // context.filesDir
                /* getSharedPreferences("a", 0) */
                class Probe(private val secrets: KSafe)
                """.trimIndent()

            withSourceScope(source) { scope -> shouldNotThrowAny { scope.assertStorageCalls(emptyMap()) } }
        }
        should("find the typed DataStore delegate") {
            val source =
                """
                package demo

                private val Context.scores by dataStore("scores.pb", ScoresSerializer)
                """.trimIndent()

            withSourceScope(mapOf("Probe.kt" to source)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(emptyMap()) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Probe.kt:3: dataStore\n" +
                    DECIDE
            }
        }
        should("ignore a dataStore call that is no delegate") {
            val source =
                """
                package demo

                fun dataStore(name: String) = Store(name)

                fun read(repository: Repository) = repository.dataStore("scores.pb")

                val scores by dataStoreOf("scores.pb")
                """.trimIndent()

            withSourceScope(source) { scope -> shouldNotThrowAny { scope.assertStorageCalls(emptyMap()) } }
        }
        should("find the device protected DataStore delegate") {
            val source =
                """
                package demo

                private val Context.scores by deviceProtectedDataStore("scores.pb", ScoresSerializer)
                """.trimIndent()

            withSourceScope(mapOf("Probe.kt" to source)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(emptyMap()) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Probe.kt:3: deviceProtectedDataStore\n" +
                    DECIDE
            }
        }
        should("find a DataStore in device protected storage") {
            val source =
                """
                package demo

                fun store(context: Context) = DataStoreFactory.createInDeviceProtectedStorage(context, "a.pb", ScoresSerializer)
                """.trimIndent()

            withSourceScope(mapOf("Probe.kt" to source)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(emptyMap()) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Probe.kt:3: createInDeviceProtectedStorage\n" +
                    DECIDE
            }
        }
        should("ignore a function that only ends in createInDeviceProtectedStorage") {
            val source =
                """
                package demo

                fun store(cache: Cache) = cache.recreateInDeviceProtectedStorage()
                """.trimIndent()

            withSourceScope(source) { scope -> shouldNotThrowAny { scope.assertStorageCalls(emptyMap()) } }
        }
        should("find an EncryptedSharedPreferences file") {
            val source =
                """
                package demo

                fun secrets(context: Context, key: MasterKey) =
                    EncryptedSharedPreferences
                        .create(context, "secrets", key, AES256_SIV, AES256_GCM)
                """.trimIndent()

            withSourceScope(mapOf("Probe.kt" to source)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(emptyMap()) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Probe.kt:4: EncryptedSharedPreferences.create\n" +
                    DECIDE
            }
        }
        should("ignore create on another type") {
            val source =
                """
                package demo

                fun file(builder: EncryptedFile.Builder) = EncryptedFile.create()

                fun prefs() = FakeEncryptedSharedPreferences.create()
                """.trimIndent()

            withSourceScope(source) { scope -> shouldNotThrowAny { scope.assertStorageCalls(emptyMap()) } }
        }
        should("find a call whose type arguments span lines") {
            val source =
                """
                package demo

                fun database(context: Context) =
                    Room.databaseBuilder<
                        AppDatabase,
                    >(context, "app")
                """.trimIndent()

            withSourceScope(mapOf("Probe.kt" to source)) { scope, directory ->
                val error = shouldThrow<AssertionError> { scope.assertStorageCalls(emptyMap()) }

                error.message shouldBe
                    "The storage calls differ from the known list:\n" +
                    "$directory/Probe.kt:4: databaseBuilder\n" +
                    DECIDE
            }
        }
        should("ignore type arguments that span lines and belong to no call") {
            val source =
                """
                package demo

                fun builder(
                    databaseBuilder: Builder<
                        AppDatabase,
                    >,
                ) = createDatabaseBuilder<
                    AppDatabase,
                >()
                """.trimIndent()

            withSourceScope(source) { scope -> shouldNotThrowAny { scope.assertStorageCalls(emptyMap()) } }
        }
        should("find a getter reference") {
            val source =
                """
                package demo

                val folder = Context::getNoBackupFilesDir
                """.trimIndent()

            withSourceScope(source) { scope ->
                shouldNotThrowAny { scope.assertStorageCalls(mapOf("Probe.kt" to setOf("noBackupFilesDir"))) }
            }
        }
    },
)
