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

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** Compiles against the SDK that the catalog names. */
fun CommonExtension.useCatalogCompileSdk(catalog: VersionCatalog) {
    compileSdk {
        version =
            release(catalog.version("compileSdk").toInt()) {
                minorApiLevel = catalog.version("compileSdkMinor").toInt()
            }
    }
}

/** Sets the Java source and target level to the `jvmTarget` of the catalog. */
fun CommonExtension.useCatalogJavaLevel(catalog: VersionCatalog) {
    compileOptions.sourceCompatibility = JavaVersion.toVersion(catalog.version("jvmTarget"))
    compileOptions.targetCompatibility = JavaVersion.toVersion(catalog.version("jvmTarget"))
}

/** Compiles interface members with a body to JVM default methods, without compatibility bridges. */
fun Project.useJvmDefaultMethods() {
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions.jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
    }
}

/** Reports outdated versions without failing: Renovate does the updates. */
fun Lint.reportVersionChecksAsInformational() {
    informational += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
}

/** The lint rules of every module that ships code. */
fun Lint.commonRules() {
    reportVersionChecksAsInformational()
    warningsAsErrors = true
    abortOnError = true
}

/** Leaves the license files of the dependencies out of the package. */
fun CommonExtension.excludeLicenseFiles() {
    packaging.resources.excludes +=
        setOf("META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/LICENSE*", "META-INF/licenses/**")
}

/** The one Gradle Managed Device of the device tests and the baseline profile. */
fun CommonExtension.registerPixel9Api35() {
    @Suppress("UnstableApiUsage")
    testOptions.managedDevices.localDevices.register("pixel9Api35") {
        device = "Pixel 9"
        apiLevel = 35
        systemImageSource = "aosp"
        testedAbi = "x86_64"
    }
}
