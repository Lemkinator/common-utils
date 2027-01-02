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

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.hypot

/** A moment in 2026, as the light starts from the time of day. */
private const val START_MILLIS = 1_798_718_400_000L

/** The ways of the lights repeat after this time. */
private const val CYCLE_MILLIS = 7_000_000L
private const val STEP_MILLIS = 250L

private val DAY = DayLight.Day.anchor

class LightPageTest :
    ShouldSpec({
        mapOf(
            0L to
                LightSpots(
                    main = LightSpot(206f, 210.45f, 473.8f, 432.6f),
                    warmer = LightSpot(432.6f, 210.45f, 329.6f, 329.6f),
                    cooler = LightSpot(0f, 210.45f, 255.44f, 255.44f),
                ),
            10_000L to
                LightSpots(
                    main = LightSpot(298.82f, 198.98f, 490.81f, 448.13f),
                    warmer = LightSpot(510.31f, 310.08f, 341.43f, 341.43f),
                    cooler = LightSpot(99.03f, 131.49f, 264.61f, 264.61f),
                ),
            START_MILLIS + 25_000L to
                LightSpots(
                    main = LightSpot(242.71f, 161.53f, 473.8f, 432.6f),
                    warmer = LightSpot(242.71f, -85.67f, 329.6f, 329.6f),
                    cooler = LightSpot(36.71f, 161.53f, 255.44f, 255.44f),
                ),
        ).forEach { (millis, expected) ->
            should("use the whole phone for the ways of the lights at $millis") {
                val spots = LightPage(width = 412, height = 915, density = 1f).spotsAt(millis, DAY, size = 1f)

                spots.main shouldBeNear expected.main
                spots.warmer shouldBeNear expected.warmer
                spots.cooler shouldBeNear expected.cooler
            }
        }

        should("move the main light of a phone by 14 dp a second at most") {
            LightPage(width = 412, height = 915, density = 1f).topSpeed { it.main } shouldBe (14f plusOrMinus 0.1f)
        }

        listOf(
            901 to 1442,
            1442 to 901,
            1280 to 800,
            1920 to 1080,
            2560 to 1440,
            3840 to 2160,
        ).forEach { (width, height) ->
            should("be about as slow as on a phone at $width x $height dp") {
                val page = LightPage(width, height, density = 1f)

                page.topSpeed { it.main } shouldBeLessThan 16.5f
                page.topSpeed { it.warmer } shouldBeLessThan 30f
                page.topSpeed { it.cooler } shouldBeLessThan 30f
            }
        }

        should("measure the page in dp") {
            LightPage(width = 3840, height = 2160, density = 2f).topSpeed { it.main } / 2 shouldBe
                (LightPage(width = 1920, height = 1080, density = 1f).topSpeed { it.main } plusOrMinus 0.1f)
        }

        should("keep the place of the lights while the window grows over the size of a phone") {
            val wider = (300..1920).map { it to 1080 }
            val higher = (300..1440).map { 1920 to it }
            for ((old, new) in wider.zipWithNext() + higher.zipWithNext()) {
                val before = LightPage(old.first, old.second, density = 1f).spotsAt(START_MILLIS, DAY, size = 1f)
                val after = LightPage(new.first, new.second, density = 1f).spotsAt(START_MILLIS, DAY, size = 1f)

                withClue("from $old to $new") {
                    before.main distanceTo after.main shouldBeLessThan 2f
                    before.warmer distanceTo after.warmer shouldBeLessThan 2f
                    before.cooler distanceTo after.cooler shouldBeLessThan 2f
                }
            }
        }

        listOf(
            Triple(412, 915, 60_000f),
            Triple(480, 1040, 60_000f),
            Triple(1920, 1080, 134_218f),
            Triple(480, 2080, 116_618f),
            Triple(3840, 2160, 200_000f),
            Triple(0, 0, 60_000f),
        ).forEach { (width, height, millis) ->
            should("glide for $millis ms at $width x $height dp") {
                LightPage(width, height, density = 1f).glideMillis shouldBe (millis plusOrMinus 5f)
            }
        }
    })

private infix fun LightSpot.shouldBeNear(expected: LightSpot) =
    withClue("$this is not $expected") {
        x shouldBe (expected.x plusOrMinus 0.01f)
        y shouldBe (expected.y plusOrMinus 0.01f)
        halfWidth shouldBe (expected.halfWidth plusOrMinus 0.01f)
        halfHeight shouldBe (expected.halfHeight plusOrMinus 0.01f)
    }

private infix fun LightSpot.distanceTo(other: LightSpot): Float = hypot(x - other.x, y - other.y)

/** The highest speed of a light by day in pixels a second. */
private fun LightPage.topSpeed(light: (LightSpots) -> LightSpot): Float =
    (START_MILLIS..START_MILLIS + CYCLE_MILLIS step STEP_MILLIS)
        .map { light(spotsAt(it, DAY, size = 1f)) }
        .zipWithNext { before, after -> before distanceTo after }
        .max() * 1000 / STEP_MILLIS
