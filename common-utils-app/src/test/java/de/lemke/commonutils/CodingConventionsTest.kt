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
import io.kotest.core.spec.style.ShouldSpec

class CodingConventionsTest : ShouldSpec() {
    init {
        should("class bodies follow the declaration order") {
            Konsist.scopeFromProduction().assertClassBodyOrder()
        }
        should("storage calls stay in the known files") {
            Konsist.scopeFromProduction().assertStorageCalls(mapOf("SharingUtils.kt" to setOf("cacheDir")))
        }
        should("tests mock no type this project declares") {
            Konsist.scopeFromTest().assertNoMockedOwnTypes()
        }
    }
}
