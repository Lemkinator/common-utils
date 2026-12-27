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
package de.lemke.commonutils.gradle

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File
import java.util.Properties
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

/**
 * Runs the four published plugins on the fixture app in `src/test/resources/fixture`, with the version catalog and the
 * check configuration of this repository. A check that a plugin drops or weakens shows as a task that is missing or
 * that passes a planted fault.
 */
class BuildPluginsTest :
    ShouldSpec({
        val repository = File(System.getProperty("repository.root"))

        fun fixture(): File {
            val directory = tempdir()
            File(checkNotNull(javaClass.getResource("/fixture")).toURI()).copyRecursively(directory, overwrite = true)
            repository.resolve("gradle/libs.versions.toml").copyTo(directory.resolve("gradle/libs.versions.toml"))
            repository.resolve("config").copyRecursively(directory.resolve("config"))
            repository.resolve(".editorconfig").copyTo(directory.resolve(".editorconfig"))
            // Without it Spotless expects the line endings of the platform in a folder outside Git.
            repository.resolve(".gitattributes").copyTo(directory.resolve(".gitattributes"))
            // CI sets ANDROID_HOME; a workstation names its SDK in local.properties.
            val localProperties = repository.resolve("local.properties")
            if (localProperties.exists()) {
                val sdk = Properties().apply { localProperties.inputStream().use(::load) }.getProperty("sdk.dir")
                // Written through Properties, which escapes the drive colon as lint demands.
                val written = directory.resolve("local.properties")
                written.outputStream().use { Properties().apply { setProperty("sdk.dir", sdk) }.store(it, null) }
            }
            return directory
        }

        fun runner(
            directory: File,
            vararg arguments: String,
        ) = GradleRunner
            .create()
            .withProjectDir(directory)
            .withTestKitDir(File(System.getProperty("testkit.directory")))
            .withArguments(*arguments, "-PpluginRepository=${System.getProperty("plugin.repository")}", "--stacktrace")
            .forwardOutput()

        should("run every check of every module") {
            val output = runner(fixture(), "check", "koverVerifyDebug", "buildHealth", "--dry-run").build().output
            val tasks =
                output
                    .lineSequence()
                    .filter { it.endsWith(" SKIPPED") }
                    .map { it.removeSuffix(" SKIPPED") }
                    .toSet()

            tasks shouldContainAll
                listOf(":app", ":benchmarks", ":engine").flatMap {
                    listOf("$it:detektMain", "$it:detektTest", "$it:spotlessKotlinCheck")
                }
            tasks shouldContainAll
                listOf(":benchmarks:detektBenchmarkRelease", ":app:lintDebug", ":app:koverVerifyDebug", ":app:spotlessXmlCheck")
            tasks.filter { it.endsWith(":spotlessXmlCheck") } shouldBe listOf(":app:spotlessXmlCheck")
            tasks.filter { it == ":app:detektBenchmarkRelease" || it == ":app:detektNonMinifiedRelease" } shouldBe emptyList()
        }

        should("pass the unchanged fixture") {
            runner(fixture(), *APP_CHECKS).build()
        }

        should("fail every check of the app on a planted fault") {
            val directory = fixture()
            val sources = directory.resolve("app/src/main/kotlin/de/lemke/fixture")
            val header = sources.resolve("Parity.kt").readText().substringBefore("package ")
            // Only type resolution knows that `text` is nullable.
            sources.resolve("Initial.kt").writeText(
                header + "package de.lemke.fixture\n\nfun initialOf(text: String?): Char = if (text == \"\") ' ' else text!!.first()\n",
            )
            sources.resolve("Unformatted.kt").writeText(header + "package de.lemke.fixture\n\nclass   Unformatted\n")
            val strings = directory.resolve("app/src/main/res/values/strings.xml")
            strings.writeText(strings.readText().replace("</resources>", "    <string name=\"unused\">Unused</string>\n</resources>"))

            val result = runner(directory, *APP_CHECKS, "--continue").buildAndFail()

            listOf(":app:lintDebug", ":app:detektDebug", ":app:spotlessKotlinCheck", ":app:koverVerifyDebug")
                .associateWith { result.task(it)?.outcome } shouldBe
                listOf(":app:lintDebug", ":app:detektDebug", ":app:spotlessKotlinCheck", ":app:koverVerifyDebug")
                    .associateWith { TaskOutcome.FAILED }
            directory.resolve("app/build/reports/lint-results-debug.html").readText() shouldContain "UnusedResources"
            result.output shouldContain "UnsafeCallOnNullableType"
            Regex("(\\w+) covered percentage is \\S+, but expected minimum is 100")
                .findAll(result.output)
                .map { it.groupValues[1] }
                .toSet() shouldBe setOf("instructions", "branches")
        }

        should("take the coverage floor that the app sets") {
            val directory = fixture()
            directory.resolve("app/build.gradle.kts").appendText("\nandroidApp {\n    coverageFloor = 101\n}\n")

            val result = runner(directory, ":app:koverVerifyDebug").buildAndFail()

            result.output shouldContain "but expected minimum is 101"
        }
    }) {
    private companion object {
        val APP_CHECKS =
            arrayOf(":app:lintDebug", ":app:detektMain", ":app:detektTest", ":app:spotlessCheck", ":app:koverVerifyDebug")
    }
}
