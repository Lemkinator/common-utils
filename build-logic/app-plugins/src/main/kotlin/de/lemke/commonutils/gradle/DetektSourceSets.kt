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

import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.AndroidTest
import com.android.build.api.variant.Component
import dev.detekt.gradle.Detekt
import java.io.File
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.listProperty
import org.gradle.kotlin.dsl.withType

/**
 * Lets the typed detekt tasks analyze every source set once: the tasks of other build types skip what `debug`
 * analyzes, and the androidTest task skips `src/testShared`, which the unit-test task analyzes.
 */
fun Project.analyzeEachSourceSetOnce() {
    val referenceBuildType = "debug"
    val referenceSourceDirs = objects.listProperty<File>()
    val sharedTestDir = layout.projectDirectory.dir("src/testShared").asFile
    val components = extensions.getByType(AndroidComponentsExtension::class)
    components.onVariants(components.selector().all()) { variant ->
        val variantComponents = listOf(variant) + variant.nestedComponents
        if (variant.buildType == referenceBuildType) variantComponents.forEach { referenceSourceDirs.addAll(it.sourceDirs()) }
        variantComponents.forEach { component ->
            tasks
                .withType<Detekt>()
                .named { it == "detekt${component.name.replaceFirstChar(Char::uppercase)}" }
                .configureEach {
                    if (variant.buildType != referenceBuildType) {
                        exclude { element -> referenceSourceDirs.get().any { element.file.startsWith(it) } }
                    }
                    if (component is AndroidTest) {
                        exclude { element -> element.file.startsWith(sharedTestDir) }
                    }
                }
        }
    }
}

private fun Component.sourceDirs(): Provider<Set<File>> =
    listOfNotNull(sources.java, sources.kotlin)
        .map { it.static.map { dirs -> dirs.map(Directory::getAsFile).toSet() } }
        .reduce { acc, dirs -> acc.zip(dirs) { a, b -> a + b } }
