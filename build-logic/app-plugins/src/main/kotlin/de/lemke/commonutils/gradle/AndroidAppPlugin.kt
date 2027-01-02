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
@file:OptIn(ExperimentalRoborazziApi::class)

package de.lemke.commonutils.gradle

import androidx.baselineprofile.gradle.consumer.BaselineProfileConsumerExtension
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import io.github.takahirom.roborazzi.RoborazziExtension
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create

/** What an app can set on the `android-app` plugin, in its `androidApp` block. */
interface AndroidAppExtension {
    /** The lowest instruction and branch coverage in percent that `koverVerifyDebug` accepts. */
    val coverageFloor: Property<Int>
}

/** The shared build configuration of an app module; the app's script runs after it and can override each value. */
class AndroidAppPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("com.google.dagger.hilt.android")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.mikepenz.aboutlibraries.plugin")
            pluginManager.apply(CodeQualityPlugin::class.java)
            pluginManager.apply("org.jetbrains.kotlinx.kover")
            pluginManager.apply("de.mannodermaus.android-junit")
            pluginManager.apply("androidx.baselineprofile")
            pluginManager.apply("io.github.takahirom.roborazzi")

            spotlessXml()
            ignoreBuildTypes("nonMinifiedRelease", "benchmarkRelease")
            configureAndroid()
            letBenchmarksSkipFirstRun()
            useJvmDefaultMethods()
            useSeslForks()
            analyzeEachSourceSetOnce()
            configureBaselineProfile()
            configureScreenshots()
            configureStorePictures()
            configureCoverage()
        }
    }
}

private fun Project.configureAndroid() {
    extensions.configure<ApplicationExtension> {
        useCatalogCompileSdk(catalog)
        useCatalogJavaLevel(catalog)
        defaultConfig {
            minSdk = 26
            targetSdk = catalog.version("targetSdk").toInt()
            buildConfigField("boolean", "FIRST_RUN_SKIPPABLE", "false")
        }
        configureSigningAndBuildTypes(this@configureAndroid)
        @Suppress("UnstableApiUsage")
        testFixtures.enable = true
        buildFeatures.viewBinding = true
        buildFeatures.buildConfig = true
        excludeLicenseFiles()
        lint {
            commonRules()
            checkDependencies = true
            checkReleaseBuilds = true
        }
        testOptions.unitTests.isIncludeAndroidResources = true
        testOptions.unitTests.all {
            it.configureUnitTests()
            it.declareScannedSources()
        }
        testOptions.animationsDisabled = true
        registerPixel9Api35()
    }
}

private fun Project.letBenchmarksSkipFirstRun() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        listOf("nonMinifiedRelease", "benchmarkRelease").forEach { buildType ->
            onVariants(selector().withBuildType(buildType)) { variant ->
                checkNotNull(variant.buildConfigFields).put(
                    "FIRST_RUN_SKIPPABLE",
                    BuildConfigField("boolean", "true", "Allow benchmarks to skip the first-run chain"),
                )
            }
        }
    }
}

private fun Project.configureBaselineProfile() {
    extensions.configure<BaselineProfileConsumerExtension> {
        automaticGenerationDuringBuild = false
        dexLayoutOptimization = true
        saveInSrc = false
        variants.create("release") {
            automaticGenerationDuringBuild = true
        }
    }
}

private fun Project.configureScreenshots() {
    extensions.configure<RoborazziExtension> {
        outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
        compare {
            outputDir.set(layout.buildDirectory.dir("reports/roborazzi"))
        }
    }
}

private fun Project.configureCoverage() {
    val app = extensions.create<AndroidAppExtension>("androidApp")
    app.coverageFloor.convention(100)
    extensions.configure<KoverProjectExtension> {
        reports {
            filters.excludes.classes(
                "*.databinding.*",
                "*.BuildConfig",
                "*Hilt_*",
                "*_HiltModules*",
                "*_Factory",
                "*_Factory\$InstanceHolder",
                "*_Provide*",
                "*_MembersInjector",
                "dagger.hilt.*",
                "hilt_aggregated_deps.*",
                "*_Impl",
                "*_Impl\$*",
            )
            variant("debug") {
                verify.rule {
                    listOf(CoverageUnit.INSTRUCTION, CoverageUnit.BRANCH).forEach { unit ->
                        bound {
                            minValue.set(app.coverageFloor)
                            coverageUnits.set(unit)
                        }
                    }
                }
            }
        }
    }
}
