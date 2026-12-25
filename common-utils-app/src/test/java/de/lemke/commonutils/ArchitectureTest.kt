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
package de.lemke.commonutils

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withPackage
import com.lemonappdev.konsist.api.ext.list.withSourceSet
import com.lemonappdev.konsist.api.verify.assertFalse
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldNotBeEmpty

class ArchitectureTest : ShouldSpec() {
    private val codeScope = Konsist.scopeFromProduction()

    init {
        should("ui activities do not depend on widget internals") {
            codeScope.files
                .withPackage("de.lemke.commonutils.ui.activity..")
                .assertFalse(testName = this.testCase.name.toString()) {
                    it.hasImport { import -> import.name.contains(".widget.internal.") }
                }
        }
        should("backup core imports no android, androidx, java or javax packages") {
            val core = codeScope.files.withPackage("de.lemke.commonutils.backup.core..").withSourceSet("commonMain")
            core.shouldNotBeEmpty()
            core
                .assertFalse(testName = this.testCase.name.toString()) {
                    it.hasImport { import -> PLATFORM_PREFIXES.any { prefix -> import.name.startsWith(prefix) } }
                }
        }
        should("follow the shared architecture rules") {
            codeScope.assertArchitecture("de.lemke.commonutils")
        }
    }
}

private val PLATFORM_PREFIXES = listOf("android.", "androidx.", "java.", "javax.")
