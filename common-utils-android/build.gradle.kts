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

import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("commonutils.publishing")
    id("commonutils.api-validation")
    id("commonutils.coverage")
}

description = "Android-only page start, launch latch, in-app review and in-page transform helpers for my Android projects."
android {
    namespace = "de.lemke.commonutils.android"
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            test.useJUnitPlatform()
            test.maxHeapSize = "4096m"
            test.jvmArgs(
                "-XX:+EnableDynamicAgentLoading",
                "--add-opens=java.base/java.lang=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED",
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-opens=java.base/java.net=ALL-UNNAMED",
                "--add-opens=java.base/java.security=ALL-UNNAMED",
                "--add-opens=java.base/java.text=ALL-UNNAMED",
                "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
            )
            test.testLogging.exceptionFormat = TestExceptionFormat.FULL
            test.systemProperty("robolectric.graphicsMode", "NATIVE")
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
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.junit.vintage.engine)

    testFixturesApi(libs.androidx.test.core)
    testFixturesCompileOnly(libs.robolectric)
    testFixturesCompileOnly(libs.kotest.runner.junit5)
    testFixturesCompileOnly(libs.kotlinx.coroutines.test)
}
