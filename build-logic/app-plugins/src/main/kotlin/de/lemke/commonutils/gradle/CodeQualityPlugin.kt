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

import com.diffplug.gradle.spotless.SpotlessExtension
import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

/** Spotless for Kotlin, detekt over `src` with type resolution in `check`, and dependency analysis. */
class CodeQualityPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("dev.detekt")
            pluginManager.apply("com.diffplug.spotless")
            pluginManager.apply("com.autonomousapps.dependency-analysis")
            configureSpotless()
            configureDetekt()
        }
    }
}

/** Formats the XML files under `src` and keeps their license header. */
fun Project.spotlessXml() {
    extensions.configure<SpotlessExtension> {
        format("xml") {
            target("src/**/*.xml")
            licenseHeaderFile(isolated.rootProject.projectDirectory.file("config/spotless/apache-2.0.xml"), "(<[^!?])")
            trimTrailingWhitespace()
            endWithNewline()
        }
    }
}

/** Skips the detekt tasks of [buildTypes], which analyze no source set of their own. */
fun Project.ignoreBuildTypes(vararg buildTypes: String) {
    extensions.configure<DetektExtension> {
        ignoredBuildTypes = buildTypes.toList()
    }
}

private fun Project.configureSpotless() {
    extensions.configure<SpotlessExtension> {
        kotlin {
            target("src/**/*.kt")
            licenseHeaderFile(isolated.rootProject.projectDirectory.file("config/spotless/apache-2.0.kt"))
            ktlint(catalog.version("ktlint"))
            trimTrailingWhitespace()
            endWithNewline()
        }
    }
}

private fun Project.configureDetekt() {
    extensions.configure<DetektExtension> {
        toolVersion = catalog.version("detekt")
        config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
        source.setFrom(layout.projectDirectory.dir("src"))
        buildUponDefaultConfig = true
        parallel = true
        autoCorrect = false
    }
    tasks.withType<Detekt>().configureEach {
        jvmTarget = catalog.version("jvmTarget")
        reports {
            html.required = true
            sarif.required = true
        }
    }
    tasks.named("check") {
        setDependsOn(dependsOn.filterNot { it is TaskProvider<*> && it.name == "detekt" })
        dependsOn("detektMain", "detektTest")
    }
}
