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
package de.lemke.commonutils.ui.widget

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.time.LocalTime

class DayLightTest :
    ShouldSpec({
        listOf(
            "00:00" to DayLight.Night,
            "04:59" to DayLight.Night,
            "05:00" to DayLight.Morning,
            "09:59" to DayLight.Morning,
            "10:00" to DayLight.Day,
            "16:59" to DayLight.Day,
            "17:00" to DayLight.Evening,
            "20:59" to DayLight.Evening,
            "21:00" to DayLight.Night,
            "23:59" to DayLight.Night,
        ).forEach { (time, expected) ->
            should("be $expected at $time") { dayLight(LocalTime.parse(time)) shouldBe expected }
        }
    })
