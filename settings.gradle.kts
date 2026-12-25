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
import java.io.StringReader
import java.util.Properties

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("""com\.android.*""")
                includeGroupByRegex("""com\.google.*""")
                includeGroupByRegex("""androidx.*""")
            }
        }
        mavenCentral()
        exclusiveContent {
            forRepository { gradlePluginPortal() }
            filter {
                includeGroupAndSubgroups("org.gradle.toolchains")
            }
        }
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val githubProperties =
    providers.fileContents(layout.rootDirectory.file("github.properties")).asText.map { text ->
        Properties().apply { load(StringReader(text)) }
    }

// Same lookup order as githubProperty in build-logic: github.properties, Gradle property, environment variable.
fun githubProperty(key: String): String =
    githubProperties
        .map { it.getProperty(key) }
        .orElse(providers.gradleProperty(key))
        .orElse(providers.environmentVariable(key.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()))
        .orNull
        ?: throw GradleException("Property $key not found")

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("""com\.android.*""")
                includeGroupByRegex("""com\.google.*""")
                includeGroupByRegex("""androidx.*""")
            }
        }
        mavenCentral()
        exclusiveContent {
            forRepository {
                maven("https://maven.pkg.github.com/tribalfs/oneui-design") {
                    credentials {
                        username = githubProperty("ghUsername")
                        password = githubProperty("ghAccessToken")
                    }
                }
            }
            filter {
                includeGroup("io.github.tribalfs")
                includeGroupByRegex("""sesl\..*""")
            }
        }
        ivy("https://nodejs.org/dist") {
            name = "Node Distributions"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }
        ivy("https://github.com/yarnpkg/yarn/releases/download") {
            name = "Yarn Distributions"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }
        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
            name = "Binaryen Distributions"
            patternLayout { artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.github.webassembly", "binaryen") }
        }
    }
}

rootProject.name = "common-utils"
include(":common-utils-app")
include(":common-utils-backup")
include(":common-utils-android")
include(":test-support")
