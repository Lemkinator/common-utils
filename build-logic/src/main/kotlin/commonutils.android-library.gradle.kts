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
import com.android.build.api.dsl.LibraryExtension
import de.lemke.commonutils.buildlogic.INTERNAL_API_MARKER
import de.lemke.commonutils.gradle.analyzeEachSourceSetOnce
import de.lemke.commonutils.gradle.catalog
import de.lemke.commonutils.gradle.commonRules
import de.lemke.commonutils.gradle.excludeLicenseFiles
import de.lemke.commonutils.gradle.useCatalogCompileSdk
import de.lemke.commonutils.gradle.useCatalogJavaLevel
import de.lemke.commonutils.gradle.useJvmDefaultMethods
import de.lemke.commonutils.gradle.useSeslForks
import dev.detekt.gradle.extensions.DetektExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

plugins {
    id("com.android.library")
    id("commonutils.code-quality")
}

extensions.configure<LibraryExtension> {
    useCatalogJavaLevel(catalog)
    useCatalogCompileSdk(catalog)
    defaultConfig.minSdk = 26

    lint {
        commonRules()
        checkDependencies = true
        // Explicit: pins intent against future AGP default changes.
        checkReleaseBuilds = true
    }

    testOptions.animationsDisabled = true

    excludeLicenseFiles()
}

extensions.configure<KotlinAndroidProjectExtension> {
    explicitApi()
    compilerOptions.optIn.add(INTERNAL_API_MARKER)
}

useJvmDefaultMethods()
useSeslForks()

extensions.configure<DetektExtension> {
    source.setFrom(
        listOf("main", "test", "testFixtures", "androidTest", "testShared").flatMap { sourceSet ->
            listOf("java", "kotlin").map { "src/$sourceSet/$it" }
        },
    )
}

analyzeEachSourceSetOnce()
