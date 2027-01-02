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

import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File
import java.util.Properties
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome

/**
 * Runs the four published plugins on the fixture app in `src/test/resources/fixture`, with the version catalog and the
 * check configuration of this repository. Planted faults cover lint, typed detekt (every module), Spotless (Kotlin,
 * XML, build scripts), the Kover floor and exclusions, dependency analysis and the unit tests. Release signing, the R8
 * rules of the release and the SESL core have their own expectations.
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
            val directory = fixture()
            directory.resolve("app/build.gradle.kts").appendText(
                "\nandroid.buildTypes.getByName(\"release\").proguardFiles.forEach { println(\"release R8 rules: \${it.name}\") }\n",
            )
            val output = runner(directory, "check", "buildHealth", "assembleRelease", "--dry-run").build().output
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
                listOf(
                    ":benchmarks:detektBenchmarkRelease",
                    ":app:lintDebug",
                    ":app:lintVitalRelease",
                    ":app:minifyReleaseWithR8",
                    ":app:convertShrunkResourcesToBinaryRelease",
                    ":app:spotlessXmlCheck",
                    ":spotlessKotlinGradleCheck",
                )
            tasks.filter { it.endsWith(":spotlessXmlCheck") } shouldBe listOf(":app:spotlessXmlCheck")
            tasks.filter { it == ":app:detektBenchmarkRelease" || it == ":app:detektNonMinifiedRelease" } shouldBe emptyList()
            // AGP appends its version to the name of the default file.
            val rules = output.lines().filter { it.startsWith("release R8 rules: ") }.map { it.substringAfter(": ") }
            val names = rules.map { it.substringBefore(".txt-") }
            names shouldContainExactlyInAnyOrder listOf("proguard-android-optimize", "proguard-rules.pro")
        }

        context("signing") {
            val storeFile = "-PreleaseStoreFile=missing.jks"
            val credentials = listOf("StorePassword=any", "KeyAlias=any", "KeyPassword=any").map { "-Prelease$it" }.toTypedArray()
            val variables = setOf("RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD")
            val debugSigned = "This release is signed with the debug key. A real release needs -PreleaseSigning."

            // AGP creates the debug keystore in ANDROID_USER_HOME.
            fun signingRunner(
                directory: File,
                vararg arguments: String,
                environment: Map<String, String> = emptyMap(),
            ) = runner(directory, *arguments)
                .withEnvironment(
                    System.getenv() - variables + ("ANDROID_USER_HOME" to directory.resolve("android").path) + environment,
                )

            fun signingKeys(vararg arguments: String): Map<String, String> {
                val directory = fixture()
                directory.resolve("app/build.gradle.kts").appendText(
                    "\nafterEvaluate { android.buildTypes.forEach { println(\"key of ${'$'}{it.name}: ${'$'}{it.signingConfig?.name}\") } }\n",
                )
                val lines =
                    signingRunner(directory, ":app:help", *arguments)
                        .build()
                        .output
                        .lines()
                return lines
                    .filter { it.startsWith("key of ") }
                    .associate { it.removePrefix("key of ").substringBefore(": ") to it.substringAfter(": ") }
            }

            should("use the debug key for every build type while a release key is only set up") {
                signingKeys(storeFile, *credentials) shouldBe
                    mapOf("debug" to "debug", "release" to "debug", "nonMinifiedRelease" to "debug", "benchmarkRelease" to "debug")
            }

            should("use the debug key for the release when release signing is switched off") {
                signingKeys("-PreleaseSigning=false", storeFile, *credentials)["release"] shouldBe "debug"
            }

            should("use the release key only for the release of a real release") {
                signingKeys("-PreleaseSigning", storeFile, *credentials) shouldBe
                    mapOf("debug" to "debug", "release" to "release", "nonMinifiedRelease" to "debug", "benchmarkRelease" to "debug")
            }

            should("say on each build that a release carries the debug key") {
                val directory = fixture()

                repeat(2) {
                    val result = signingRunner(directory, ":app:validateSigningRelease", storeFile, *credentials).build()

                    result.output.lines().count { it == debugSigned } shouldBe 1
                }
            }

            should("check the signing of a release package and a release bundle") {
                listOf(":app:assembleRelease", ":app:bundleRelease").forEach { task ->
                    signingRunner(fixture(), task, "--dry-run").build().output shouldContain ":app:validateSigningRelease SKIPPED"
                }
            }

            should("fail a real release whose keystore is missing") {
                val byProperty =
                    signingRunner(fixture(), ":app:validateSigningRelease", "-PreleaseSigning", storeFile, *credentials).buildAndFail()
                val byVariable =
                    signingRunner(
                        fixture(),
                        ":app:validateSigningRelease",
                        environment =
                            mapOf(
                                "RELEASE_STORE_FILE" to "missing.jks",
                                "RELEASE_STORE_PASSWORD" to "any",
                                "RELEASE_KEY_ALIAS" to "any",
                                "RELEASE_KEY_PASSWORD" to "any",
                            ),
                    ).buildAndFail()

                byProperty.output shouldContain "missing.jks' not found for signing config 'release'"
                byVariable.output shouldContain "missing.jks' not found for signing config 'release'"
            }

            should("fail a real release without the key or one of its values") {
                val withoutKey = signingRunner(fixture(), ":app:validateSigningRelease", "-PreleaseSigning").buildAndFail()
                val emptySecret =
                    signingRunner(fixture(), ":app:validateSigningRelease", environment = mapOf("RELEASE_STORE_FILE" to "")).buildAndFail()
                val withoutPassword =
                    signingRunner(fixture(), ":app:validateSigningRelease", "-PreleaseSigning", storeFile).buildAndFail()

                val noStore = "A real release needs the property releaseStoreFile or the variable RELEASE_STORE_FILE."
                withoutKey.output shouldContain noStore
                emptySecret.output shouldContain noStore
                withoutPassword.output shouldContain
                    "A real release needs the property releaseStorePassword or the variable RELEASE_STORE_PASSWORD."
            }
        }

        should("take the SESL core for the core-ktx that a library asks for") {
            val directory = fixture()

            // Only the module graph is read, so a POM stands in for each artifact and none needs to exist.
            fun stub(
                module: String,
                vararg dependencies: String,
            ) {
                fun coordinates(notation: String): String {
                    val (group, name, version) = notation.split(':')
                    return "<groupId>$group</groupId><artifactId>$name</artifactId><version>$version</version>"
                }
                val (group, name, version) = module.split(':')
                val pom = directory.resolve("stubs/${group.replace('.', '/')}/$name/$version/$name-$version.pom")
                pom.parentFile.mkdirs()
                pom.writeText(
                    "<project><modelVersion>4.0.0</modelVersion>${coordinates(module)}<dependencies>" +
                        dependencies.joinToString("") { "<dependency>${coordinates(it)}</dependency>" } +
                        "</dependencies></project>",
                )
            }
            stub("sesl.androidx.core:core:2-fixture")
            stub("fixture:third-party:1", "androidx.core:core:1-fixture", "androidx.core:core-ktx:1-fixture")
            directory
                .resolve("settings.gradle.kts")
                .appendText("\ndependencyResolutionManagement.repositories.maven { url = uri(\"stubs\") }\n")
            directory.resolve("app/build.gradle.kts").appendText(
                """

                val cores = configurations.create("cores")
                dependencies {
                    "cores"("sesl.androidx.core:core:2-fixture")
                    "cores"("fixture:third-party:1")
                }
                cores.incoming.resolutionResult.allComponents { println("resolved: ${'$'}id") }
                cores.incoming.resolutionResult.allDependencies {
                    if (this is org.gradle.api.artifacts.result.UnresolvedDependencyResult) println("unresolved: ${'$'}attempted")
                }
                cores.incoming.resolutionResult.allComponents {
                    variants.flatMap { it.capabilities }.forEach { println("provided: ${'$'}{it.group}:${'$'}{it.name}") }
                }
                """.trimIndent(),
            )

            val lines = runner(directory, ":app:help").build().output.lines()

            lines.filter { it.startsWith("resolved: ") && "core" in it } shouldBe listOf("resolved: sesl.androidx.core:core:2-fixture")
            lines shouldContain "resolved: fixture:third-party:1"
            lines.filter { it.startsWith("unresolved: ") } shouldBe emptyList()
            lines.filter { it.startsWith("provided: androidx.core:") }.distinct() shouldContainExactlyInAnyOrder
                listOf("provided: androidx.core:core", "provided: androidx.core:core-ktx")
        }

        should("pass the unchanged fixture") {
            runner(fixture(), *CHECKS).build()
        }

        should("fail every check on a planted fault") {
            val directory = fixture()
            val sources = directory.resolve("app/src/main/kotlin/de/lemke/fixture")
            val header = sources.resolve("Parity.kt").readText().substringBefore("package ")

            fun plant(
                path: String,
                code: String,
            ) {
                val file = directory.resolve(path)
                file.parentFile.mkdirs()
                val name = path.substringAfter("/kotlin/").substringBeforeLast('/').replace('/', '.')
                file.writeText(header + "package $name\n\n" + code)
            }

            // Only type resolution knows that `text` is not nullable. Unlike `UnsafeCallOnNullableType`, the rule runs on tests.
            fun nullAssertion(function: String) = "fun $function(text: String): Char = if (text == \"\") ' ' else text!!.first()\n"

            val app = "app/src/main/kotlin/de/lemke/fixture"
            val typed =
                mapOf(
                    "$app/MainInitial.kt" to nullAssertion("mainInitial"),
                    "app/src/debug/kotlin/de/lemke/fixture/DebugInitial.kt" to nullAssertion("debugInitial"),
                    "app/src/release/kotlin/de/lemke/fixture/ReleaseInitial.kt" to nullAssertion("releaseInitial"),
                    "app/src/testShared/kotlin/de/lemke/fixture/SharedInitial.kt" to nullAssertion("sharedInitial"),
                    "app/src/test/kotlin/de/lemke/fixture/TestInitial.kt" to nullAssertion("testInitial"),
                    // Plain detekt, which the pre-commit hook runs, reports the empty block.
                    "app/src/androidTest/kotlin/de/lemke/fixture/DeviceInitial.kt" to
                        nullAssertion("deviceInitial") + "\nfun deviceIdle() {}\n",
                    "app/src/testFixtures/kotlin/de/lemke/fixture/FixtureInitial.kt" to
                        nullAssertion("fixtureInitial") + "\nfun fixtureIdle() {}\n",
                    "engine/src/main/kotlin/de/lemke/fixture/engine/EngineInitial.kt" to nullAssertion("engineInitial"),
                    "engine/src/test/kotlin/de/lemke/fixture/engine/EngineTestInitial.kt" to nullAssertion("engineTestInitial"),
                    "benchmarks/src/main/kotlin/de/lemke/fixture/benchmarks/BenchmarkInitial.kt" to nullAssertion("benchmarkInitial"),
                )
            typed.forEach { (path, code) -> plant(path, code) }
            // Only the shared detekt.yml switches `UnnecessaryLet` on.
            plant("engine/src/main/kotlin/de/lemke/fixture/engine/Same.kt", "fun same(text: String): String = text.let { it }\n")
            plant("$app/Unformatted.kt", "class   Unformatted\n")
            sources.resolve("Unlicensed.kt").writeText("package de.lemke.fixture\n\nclass Unlicensed\n")
            // Each name sits next to a Kover exclusion of generated code.
            val handWritten =
                listOf(
                    "HiltParity",
                    "ParityBuildConfig",
                    "ParityFactory",
                    "ParityHiltModules",
                    "ParityImpl",
                    "ParityInstanceHolder",
                    "ParityMembersInjector",
                    "ParityProvider",
                )
            plant("$app/HandWritten.kt", handWritten.joinToString("\n") { "class $it {\n    fun one(): Int = 1\n}\n" })

            val strings = directory.resolve("app/src/main/res/values/strings.xml")
            val xmlHeader = strings.readText().substringBefore("<resources")
            directory.resolve("app/src/main/res/values/unlicensed.xml").writeText("<resources />\n")
            directory.resolve("app/src/main/res/values/trailing.xml").writeText("$xmlHeader<resources />   \n")
            directory.resolve("app/src/main/res/values/unterminated.xml").writeText("$xmlHeader<resources />")
            strings.writeText(strings.readText().replace("</resources>", "    <string name=\"unused\">Unused</string>\n</resources>"))

            directory.resolve("engine/build.gradle.kts").let { script ->
                val plugin = "id(\"io.github.lemkinator.code-quality\")"
                script.writeText(script.readText().replace(plugin, "$plugin\n    alias(libs.plugins.android.lint)"))
                script.appendText("\nval   unformatted = 1\n")
                // Only a test uses it.
                script.appendText("\ndependencies {\n    implementation(libs.junit4)\n}\n")
            }
            plant(
                "engine/src/test/kotlin/de/lemke/fixture/engine/Asserting.kt",
                "import org.junit.Assert.assertEquals\n\nfun assertDoubled() = assertEquals(2, doubled(1))\n",
            )
            // Lint of :app reports this only through `checkDependencies`.
            plant("engine/src/main/kotlin/de/lemke/fixture/engine/Storage.kt", "const val STORAGE = \"/sdcard/fixture\"\n")
            directory.resolve("engine/unlicensed.gradle.kts").writeText("val unlicensed = 1\n")
            directory
                .resolve("app/build.gradle.kts")
                .appendText("\ndependencies {\n    implementation(libs.turbine)\n    implementation(project(\":engine\"))\n}\n")
            val shared = "kotlin.directories += \"src/testShared/kotlin\""
            directory.resolve("app/build.gradle.kts").appendText(
                "\nandroid {\n    sourceSets {\n        getByName(\"test\").$shared\n" +
                    "        getByName(\"androidTest\").$shared\n    }\n}\n",
            )
            directory
                .resolve("benchmarks/build.gradle.kts")
                .appendText("\ndependencies {\n    annotationProcessor(libs.hilt.compiler)\n}\n")

            val result = runner(directory, *CHECKS, "--continue").buildAndFail()

            assertSoftly {
                val failing =
                    listOf(
                        ":app:lintDebug",
                        ":app:detekt",
                        ":app:detektDebug",
                        ":app:detektRelease",
                        ":app:detektDebugUnitTest",
                        ":app:detektDebugAndroidTest",
                        ":app:detektDebugTestFixtures",
                        ":app:spotlessKotlinCheck",
                        ":app:spotlessXmlCheck",
                        ":app:koverVerifyDebug",
                        ":engine:detektMain",
                        ":engine:detektTest",
                        ":benchmarks:detektBenchmarkRelease",
                        ":spotlessKotlinGradleCheck",
                        ":buildHealth",
                    )
                failing.associateWith { result.task(it)?.outcome } shouldBe failing.associateWith { TaskOutcome.FAILED }

                val outputLines = result.output.lines().map { it.replace('\\', '/') }
                typed.keys.filterNot { path ->
                    outputLines.any { "/${path.substringAfterLast('/')}:" in it && "[UnnecessaryNotNullOperator]" in it }
                } shouldBe emptyList()
                result.output shouldContain "UnnecessaryLet"
                val plainDetekt = directory.resolve("app/build/reports/detekt/detekt.sarif").readText()
                plainDetekt shouldContain "DeviceInitial.kt"
                plainDetekt shouldContain "FixtureInitial.kt"

                // The unlicensed files fail the same tasks, so each ktlint fault needs its own line.
                result.output shouldContain "Unformatted.kt"
                result.output shouldContain "+val·unformatted·=·1"
                listOf("Unlicensed.kt", "unlicensed.xml", "trailing.xml", "unterminated.xml", "unlicensed.gradle.kts")
                    .filterNot { it in result.output } shouldBe emptyList()

                val lint = directory.resolve("app/build/reports/lint-results-debug.html").readText()
                lint shouldContain "UnusedResources"
                lint shouldContain "SdCardPath"

                val coverage = directory.resolve("app/build/reports/kover/reportDebug.xml").readText()
                handWritten.filterNot { "\"de/lemke/fixture/$it\"" in coverage } shouldBe emptyList()
                Regex("(\\w+) covered percentage is \\S+, but expected minimum is 100")
                    .findAll(result.output)
                    .map { it.groupValues[1] }
                    .toSet() shouldBe setOf("instructions", "branches")

                // Each project holds one kind of advice, and only a failing severity marks its project.
                val health = directory.resolve("build/reports/dependency-analysis/build-health-report.txt").readText()
                health shouldContain "implementation(libs.turbine)"
                health shouldContain "testImplementation(libs.junit4) (was implementation)"
                val advice = directory.resolve("build/reports/dependency-analysis/build-health-report.json").readText()
                Regex("\"projectPath\":\"([^\"]+)\"(?:(?!\"shouldFail\").)*\"shouldFail\":true")
                    .findAll(advice)
                    .map { it.groupValues[1] }
                    .toSet() shouldBe setOf(":app", ":benchmarks", ":engine")
            }
        }

        should("run the unit tests on the JUnit Platform, again only after a source edit, and fail on a red one") {
            val directory = fixture()

            fun unitTests() = runner(directory, ":app:testDebugUnitTest").build().task(":app:testDebugUnitTest")?.outcome
            unitTests()

            directory.resolve("README.md").writeText("Notes\n")
            unitTests() shouldBe TaskOutcome.UP_TO_DATE
            // No dependency of :app, so only the scanned sources can tell the task about the edit.
            val source = directory.resolve("benchmarks/src/main/kotlin/de/lemke/fixture/benchmarks/TargetPackage.kt")
            source.appendText("// ${System.nanoTime()}\n")
            unitTests() shouldBe TaskOutcome.SUCCESS

            // JUnit 4 alone never finds a Kotest spec.
            val parity = directory.resolve("app/src/test/kotlin/de/lemke/fixture/ParityTest.kt")
            val red =
                "import io.kotest.core.spec.style.ShouldSpec\n\n" +
                    "class RedSpec : ShouldSpec({ should(\"be red\") { error(\"planted red test\") } })\n"
            parity.resolveSibling("RedSpec.kt").writeText(parity.readText().substringBefore("import ") + red)
            directory
                .resolve("app/build.gradle.kts")
                .appendText("\ndependencies {\n    testImplementation(libs.kotest.runner.junit5)\n}\n")
            val result = runner(directory, ":app:testDebugUnitTest").buildAndFail()

            result.task(":app:testDebugUnitTest")?.outcome shouldBe TaskOutcome.FAILED
            result.output shouldContain "planted red test"
        }

        should("draw the store pictures only on the release build and only on request") {
            val directory = fixture()
            val parity = directory.resolve("app/src/test/kotlin/de/lemke/fixture/ParityTest.kt")
            val pictures =
                "import java.io.File\nimport org.junit.Test\n\n" +
                    "class StoreScreenshots {\n    @Test\n    fun picture() {\n" +
                    "        File(\"build/store\").mkdirs()\n" +
                    "        File(\"build/store/picture.txt\").writeText(BuildConfig.BUILD_TYPE)\n    }\n}\n"
            parity.resolveSibling("StoreScreenshots.kt").writeText(parity.readText().substringBefore("import ") + pictures)
            val picture = directory.resolve("app/build/store/picture.txt")
            val release = arrayOf(":app:testReleaseUnitTest", "-PstorePictures")

            runner(directory, ":app:testDebugUnitTest").build()
            picture.exists() shouldBe false
            runner(directory, ":app:testReleaseUnitTest").buildAndFail().output shouldContain "testReleaseUnitTest"

            runner(directory, ":app:testDebugUnitTest", "-PstorePictures").build()
            picture.exists() shouldBe false

            runner(directory, *release).build()
            picture.readText() shouldBe "release"
            val results = directory.resolve("app/build/test-results")
            results
                .resolve("testReleaseUnitTest")
                .list { _, name -> name.endsWith(".xml") }
                .orEmpty()
                .toList() shouldBe
                listOf("TEST-de.lemke.fixture.StoreScreenshots.xml")

            // Gradle brings a deleted picture back only because the task declares the folder.
            picture.delete()
            runner(directory, *release).build()
            picture.readText() shouldBe "release"
        }

        should("take the coverage floor that the app sets") {
            val directory = fixture()
            directory.resolve("app/build.gradle.kts").appendText("\nandroidApp {\n    coverageFloor = 101\n}\n")

            val result = runner(directory, ":app:koverVerifyDebug").buildAndFail()

            result.output shouldContain "but expected minimum is 101"
        }
    }) {
    private companion object {
        val CHECKS =
            arrayOf(
                ":app:lintDebug",
                ":app:detekt",
                ":app:detektMain",
                ":app:detektTest",
                ":app:spotlessCheck",
                ":app:koverXmlReportDebug",
                ":app:koverVerifyDebug",
                ":engine:detektMain",
                ":engine:detektTest",
                ":benchmarks:detektMain",
                ":spotlessKotlinGradleCheck",
                ":buildHealth",
            )
    }
}
