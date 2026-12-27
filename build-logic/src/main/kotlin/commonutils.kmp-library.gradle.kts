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

@file:OptIn(ExperimentalWasmDsl::class)

import de.lemke.commonutils.gradle.catalog
import de.lemke.commonutils.gradle.commonRules
import de.lemke.commonutils.gradle.version
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsPlugin

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.lint")
    id("commonutils.code-quality")
}

kotlin {
    explicitApi()
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(catalog.version("jvmTarget")))
            jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
        }
        // Android takes this artifact, and lint checks no API level in a module without an Android plugin. The Java 8
        // release is the check. The tests stay on the toolchain version, because Kotest inlines newer bytecode.
        compilations.named("main") {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_1_8)
                    freeCompilerArgs.add("-Xjdk-release=1.8")
                }
            }
        }
    }
    wasmJs { nodejs() }
}

// The settings repositories serve these downloads; without a base URL the plugin adds no project repository.
plugins.withType<WasmNodeJsPlugin> {
    the<WasmNodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}
plugins.withType<BinaryenPlugin> {
    the<BinaryenEnvSpec>().downloadBaseUrl.set(null as String?)
}

lint {
    commonRules()
}

extensions.configure<DetektExtension> {
    source.setFrom(
        listOf("commonMain", "jvmMain", "wasmJsMain", "commonTest", "testShared", "jvmTest", "wasmJsTest").map { "src/$it/kotlin" },
    )
}

// Detekt registers typed tasks per compilation here, not the lifecycle tasks that the build commands name.
tasks.register("detektMain") {
    group = "verification"
    dependsOn("detektMainJvm", "detektWasmJsMainSourceSet")
}
tasks.register("detektTest") {
    group = "verification"
    dependsOn("detektTestJvm", "detektWasmJsTestSourceSet")
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    maxHeapSize = "4096m"
    testLogging.exceptionFormat = TestExceptionFormat.FULL
}
