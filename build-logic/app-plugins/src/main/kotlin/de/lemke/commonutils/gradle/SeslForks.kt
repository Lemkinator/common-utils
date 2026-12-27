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

import org.gradle.api.Project

/**
 * Takes Samsung's SESL forks, which `oneui-design` brings in under the original package names, in place of the AOSP
 * AndroidX modules in every configuration of this project. That includes androidTest, which launches SESL activities.
 * `com.android.test` modules do not call it: UiAutomator and benchmark need the genuine AOSP AndroidX.
 */
fun Project.useSeslForks() {
    configurations.configureEach {
        exclude(mapOf("group" to "androidx.core", "module" to "core"))
        exclude(mapOf("group" to "androidx.core", "module" to "core-ktx"))
        exclude(mapOf("group" to "androidx.customview", "module" to "customview"))
        exclude(mapOf("group" to "androidx.coordinatorlayout", "module" to "coordinatorlayout"))
        exclude(mapOf("group" to "androidx.drawerlayout", "module" to "drawerlayout"))
        exclude(mapOf("group" to "androidx.viewpager2", "module" to "viewpager2"))
        exclude(mapOf("group" to "androidx.viewpager", "module" to "viewpager"))
        exclude(mapOf("group" to "androidx.appcompat", "module" to "appcompat"))
        exclude(mapOf("group" to "androidx.fragment", "module" to "fragment"))
        exclude(mapOf("group" to "androidx.fragment", "module" to "fragment-ktx"))
        exclude(mapOf("group" to "androidx.preference", "module" to "preference"))
        exclude(mapOf("group" to "androidx.recyclerview", "module" to "recyclerview"))
        exclude(mapOf("group" to "androidx.slidingpanelayout", "module" to "slidingpanelayout"))
        exclude(mapOf("group" to "androidx.swiperefreshlayout", "module" to "swiperefreshlayout"))
        exclude(mapOf("group" to "com.google.android.material", "module" to "material"))
    }

    // exclude() alone is unreliable for androidx.core/core-ktx: several real, non-SESL-forked libraries (activity,
    // compose.ui, emoji2, autofill, window, graphics, savedstate) each pull a different real core version, and once
    // enough conflicting real versions are in one graph, Gradle stops honoring the exclude rule for this pair.
    // Declaring the SESL fork as an alternate provider of the real capability, then selecting it, closes that gap.
    dependencies.components.withModule("sesl.androidx.core:core") {
        allVariants { withCapabilities { addCapability("androidx.core", "core", id.version) } }
    }
    dependencies.components.withModule("sesl.androidx.core:core-ktx") {
        allVariants { withCapabilities { addCapability("androidx.core", "core-ktx", id.version) } }
    }
    configurations.configureEach {
        resolutionStrategy.capabilitiesResolution {
            withCapability("androidx.core:core") { select(candidates.first { it.id.toString().startsWith("sesl.") }) }
            withCapability("androidx.core:core-ktx") { select(candidates.first { it.id.toString().startsWith("sesl.") }) }
        }
    }
}

/**
 * Drops the camera and ML Kit dependencies of `oneui-design`. ML Kit starts with the app, although the app never
 * scans. Without them, the library's QR scanner classes (`QrScanActivity`, `QrCodeScannerView`) cannot be used.
 */
fun Project.removeBarcodeScanner() {
    dependencies.components.withModule("io.github.tribalfs:oneui-design") {
        allVariants {
            withDependencies {
                removeAll {
                    it.group == "androidx.camera" ||
                        it.group == "com.google.mlkit" ||
                        (it.group == "com.google.android.gms" && it.name == "play-services-mlkit-barcode-scanning")
                }
            }
        }
    }
}
