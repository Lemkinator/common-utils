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

import com.android.build.api.dsl.ApkSigningConfig
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * The build types of an app. Each one signs with the debug key. Only the `release` of a real release signs with the release
 * key, which the `releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias` and `releaseKeyPassword` properties name.
 */
internal fun ApplicationExtension.configureSigningAndBuildTypes(project: Project) {
    val debugKey = signingConfigs.getByName("debug")
    buildTypes.all { signingConfig = debugKey }
    if (project.isRealRelease()) {
        val releaseKey = signingConfigs.create("release") { useReleaseKey(project) }
        buildTypes.getByName("release") { signingConfig = releaseKey }
        // The baseline profile plugin copies the signing of the release into its own build types.
        project.extensions.configure<ApplicationAndroidComponentsExtension> {
            finalizeDsl { app ->
                app.buildTypes.filter { it.name != "release" }.forEach { it.signingConfig = debugKey }
            }
        }
    } else {
        project.warnAboutDebugSignedRelease()
    }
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

/**
 * `-PreleaseSigning`, with any value but `false`, or the variable `RELEASE_STORE_FILE` asks for a real release. The variable
 * counts even when it is empty, as GitHub passes a missing secret. The `releaseStoreFile` property alone does not
 * count: it can sit in a user's Gradle home.
 */
private fun Project.isRealRelease(): Boolean =
    providers.gradleProperty("releaseSigning").getOrElse("false") != "false" ||
        providers.environmentVariable("RELEASE_STORE_FILE").isPresent

private fun ApkSigningConfig.useReleaseKey(project: Project) {
    storeFile =
        project.isolated.rootProject.projectDirectory
            .file(project.signingProperty("releaseStoreFile"))
            .asFile
    storePassword = project.signingProperty("releaseStorePassword")
    keyAlias = project.signingProperty("releaseKeyAlias")
    keyPassword = project.signingProperty("releaseKeyPassword")
}

private fun Project.warnAboutDebugSignedRelease() {
    tasks.named { it == "validateSigningRelease" }.configureEach {
        outputs.upToDateWhen { false }
        doLast { logger.warn("This release is signed with the debug key. A real release needs -PreleaseSigning.") }
    }
}

/** A Gradle property, or the environment variable of its name in UPPER_SNAKE_CASE. Without a value the build fails. */
private fun Project.signingProperty(name: String): String {
    val variable = name.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()
    val value = providers.gradleProperty(name).orElse(providers.environmentVariable(variable)).orNull
    require(!value.isNullOrBlank()) { "A real release needs the property $name or the variable $variable." }
    return value
}
