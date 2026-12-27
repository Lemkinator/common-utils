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

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project

/**
 * The build types of an app. Every build type signs with the release key that the `releaseStoreFile`,
 * `releaseStorePassword`, `releaseKeyAlias` and `releaseKeyPassword` properties name, or with the debug key without it.
 */
internal fun ApplicationExtension.configureSigningAndBuildTypes(project: Project) {
    val storeFilePath = project.signingProperty("releaseStoreFile")
    val releaseKey = signingConfigs.create("release")
    if (storeFilePath.isNullOrEmpty()) {
        project.logger.warn("Release signing configuration not found. Using debug signing config.")
    } else {
        project.logger.lifecycle("Using release signing configuration from: $storeFilePath")
        releaseKey.storeFile =
            project.isolated.rootProject.projectDirectory
                .file(storeFilePath)
                .asFile
        releaseKey.storePassword = project.signingProperty("releaseStorePassword")
        releaseKey.keyAlias = project.signingProperty("releaseKeyAlias")
        releaseKey.keyPassword = project.signingProperty("releaseKeyPassword")
    }
    val signingKey = signingConfigs.getByName(if (storeFilePath.isNullOrEmpty()) "debug" else "release")
    buildTypes.all { signingConfig = signingKey }
    buildTypes.getByName("release") {
        isDebuggable = false
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        ndk { debugSymbolLevel = "FULL" }
    }
    buildTypes.getByName("debug") {
        isDebuggable = true
        isMinifyEnabled = false
        isShrinkResources = false
        applicationIdSuffix = ".debug"
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
}

/** A Gradle property, or the environment variable of its name in UPPER_SNAKE_CASE. */
private fun Project.signingProperty(name: String): String? {
    val variable = name.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()
    return providers.gradleProperty(name).orElse(providers.environmentVariable(variable)).orNull
}
