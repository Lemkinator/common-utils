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
import org.gradle.plugin.use.PluginDependency
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
    `maven-publish`
}

group = "io.github.lemkinator"
version =
    libs.versions.common.utils
        .get()

val javaLevel =
    libs.versions.jvmTarget
        .get()

java {
    sourceCompatibility = JavaVersion.toVersion(javaLevel)
    targetCompatibility = JavaVersion.toVersion(javaLevel)
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.fromTarget(javaLevel))
}

/** The plugin marker coordinates of a catalog plugin, so the plugins build against the catalog's versions. */
fun Provider<PluginDependency>.asDependency(): Provider<String> = map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

// compileOnly: the consumer's root plugins block brings each tool in the version of its own catalog.
dependencies {
    compileOnly(libs.gradle.api)
    compileOnly(
        libs.plugins.kotlin.android
            .asDependency(),
    )
    compileOnly(libs.plugins.spotless.asDependency())
    compileOnly(libs.plugins.detekt.asDependency())
    compileOnly(libs.plugins.kover.asDependency())
    compileOnly(libs.plugins.roborazzi.asDependency())
    compileOnly(libs.plugins.baselineprofile.asDependency())
    compileOnly(
        libs.plugins.dependency.analysis
            .asDependency(),
    )

    testImplementation(gradleTestKit())
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// TestKit cannot inject compileOnly plugins, so the fixture takes them from a repository like a consumer does.
val testRepository = layout.buildDirectory.dir("test-repository")
val repositoryRoot = layout.projectDirectory.dir("../..")

tasks.test {
    useJUnitPlatform()
    dependsOn("publishAllPublicationsToTestRepository")
    // Each publish rewrites maven-metadata.xml with a new timestamp.
    inputs
        .files(fileTree(testRepository) { exclude("**/maven-metadata.xml*") })
        .withPropertyName("pluginRepository")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(
        repositoryRoot.file("gradle/libs.versions.toml"),
        repositoryRoot.file(".editorconfig"),
        repositoryRoot.file(".gitattributes"),
    )
    inputs.dir(repositoryRoot.dir("config"))
    systemProperty("repository.root", repositoryRoot.asFile.absolutePath)
    systemProperty(
        "plugin.repository",
        testRepository
            .get()
            .asFile.absolutePath,
    )
    systemProperty(
        "testkit.directory",
        layout.buildDirectory
            .dir("test-kit")
            .get()
            .asFile.absolutePath,
    )
}

gradlePlugin {
    plugins {
        register("codeQuality") {
            id = "io.github.lemkinator.code-quality"
            implementationClass = "de.lemke.commonutils.gradle.CodeQualityPlugin"
        }
        register("androidApp") {
            id = "io.github.lemkinator.android-app"
            implementationClass = "de.lemke.commonutils.gradle.AndroidAppPlugin"
        }
        register("androidBenchmarks") {
            id = "io.github.lemkinator.android-benchmarks"
            implementationClass = "de.lemke.commonutils.gradle.AndroidBenchmarksPlugin"
        }
        register("androidRoot") {
            id = "io.github.lemkinator.android-root"
            implementationClass = "de.lemke.commonutils.gradle.AndroidRootPlugin"
        }
    }
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        // The markers keep their own artifact ids and depend on whatever this publication is called.
        if (name == "pluginMaven") artifactId = "common-utils-gradle-plugin"
        pom {
            name.set("common-utils-gradle-plugin")
            description.set("Gradle plugins with the shared build configuration of my Android projects.")
            url.set("https://github.com/Lemkinator/common-utils")
            developers {
                developer {
                    id.set("Lemkinator")
                    name.set("Leonard Lemke")
                    email.set("leo@leonard-lemke.com")
                    url.set("https://www.leonard-lemke.com")
                    timezone.set("Europe/Berlin")
                }
            }
            scm {
                connection.set("scm:git:git://github.com/Lemkinator/common-utils.git")
                developerConnection.set("scm:git:ssh://github.com/Lemkinator/common-utils.git")
                url.set("https://github.com/Lemkinator/common-utils")
            }
            issueManagement {
                system.set("GitHub Issues")
                url.set("https://github.com/Lemkinator/common-utils/issues")
            }
            licenses {
                license {
                    name.set("Apache-2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    distribution.set("repo")
                }
            }
        }
    }
    repositories {
        maven {
            name = "Test"
            url = uri(testRepository)
        }
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/lemkinator/common-utils")
            credentials {
                username = providers.gradleProperty("ghUsername").orElse(providers.environmentVariable("GH_USERNAME")).orNull
                password = providers.gradleProperty("ghAccessToken").orElse(providers.environmentVariable("GH_ACCESS_TOKEN")).orNull
            }
        }
    }
}
