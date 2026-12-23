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
import com.diffplug.gradle.spotless.SpotlessExtension
import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension

plugins {
    id("dev.detekt")
    id("com.diffplug.spotless")
    id("com.autonomousapps.dependency-analysis")
}

group = "io.github.lemkinator"
version = catalog.version("common-utils")

extensions.configure<SpotlessExtension> {
    kotlin {
        target("src/**/*.kt")
        licenseHeaderFile(isolated.rootProject.projectDirectory.file("config/spotless/apache-2.0.kt"))
        ktlint(catalog.version("ktlint"))
        trimTrailingWhitespace()
        endWithNewline()
    }
    format("xml") {
        target("src/**/*.xml")
        licenseHeaderFile(isolated.rootProject.projectDirectory.file("config/spotless/apache-2.0.xml"), "(<[^!?])")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

extensions.configure<DetektExtension> {
    toolVersion = catalog.version("detekt")
    config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    parallel = true
    autoCorrect = false
}
tasks.withType<Detekt>().configureEach {
    jvmTarget = catalog.version("jvmTarget")
    reports {
        html.required.set(true)
        sarif.required.set(true)
    }
}

tasks.named("check") {
    setDependsOn(dependsOn.filterNot { it is TaskProvider<*> && it.name == "detekt" })
    dependsOn("detektMain", "detektTest")
}
