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

import de.lemke.commonutils.gradle.configureUnitTests

plugins {
    id("commonutils.publishing")
    id("commonutils.api-validation")
    id("commonutils.coverage")
}

description = "Page start, launch latch, in-app review, sharing, export, dialog and URL helpers for my Android projects."
android {
    namespace = "de.lemke.commonutils.android"
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            test.configureUnitTests()
        }
    }
    sourceSets {
        getByName("test").res.directories += "src/testShared/res"
        getByName("test").kotlin.directories += "src/testShared/java"
    }
    @Suppress("UnstableApiUsage")
    testFixtures {
        enable = true
    }
}

dependencies {
    api(libs.oneui.design)
    implementation(libs.review)

    testImplementation(testFixtures(project(":common-utils-android")))
    testImplementation(project(":test-support"))
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testRuntimeOnly(libs.roborazzi)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.junit.vintage.engine)

    testFixturesApi(libs.androidx.test.core)
    testFixturesCompileOnly(libs.robolectric)
    testFixturesCompileOnly(libs.kotest.runner.junit5)
    testFixturesCompileOnly(libs.kotlinx.coroutines.test)
}
