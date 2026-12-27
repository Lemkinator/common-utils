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

import com.autonomousapps.DependencyAnalysisExtension
import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** The shared build configuration of an app's root project: script formatting and the dependency analysis gate. */
class AndroidRootPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.diffplug.spotless")
            pluginManager.apply("com.autonomousapps.dependency-analysis")
            formatBuildScripts()
            configureDependencyAnalysis()
        }
    }
}

private fun Project.formatBuildScripts() {
    extensions.configure<SpotlessExtension> {
        kotlinGradle {
            target(
                fileTree(layout.projectDirectory) {
                    include("**/*.gradle.kts")
                    exclude("**/build/**", "**/.gradle/**")
                },
            )
            licenseHeaderFile(layout.projectDirectory.file("config/spotless/apache-2.0.kt"), "(^(?![\\/ ]\\*).*$)")
            ktlint(catalog.version("ktlint"))
        }
    }
}

private fun Project.configureDependencyAnalysis() {
    extensions.configure<DependencyAnalysisExtension> {
        issues {
            all {
                onUnusedDependencies { severity("fail") }
                onIncorrectConfiguration { severity("fail") }
                onUnusedAnnotationProcessors { severity("fail") }
                onUsedTransitiveDependencies { severity("ignore") }
                onRuntimeOnly { severity("warn") }
                onCompileOnly { severity("warn") }
                onRedundantPlugins { severity("warn") }
                onDuplicateClassWarnings { severity("warn") }
            }
        }
        structure {
            bundle("leakcanary") {
                primary("com.squareup.leakcanary:leakcanary-android")
                includeDependency("com.squareup.leakcanary:leakcanary-android-core")
                includeDependency("com.squareup.leakcanary:leakcanary-object-watcher-android-core")
            }
        }
    }
}
