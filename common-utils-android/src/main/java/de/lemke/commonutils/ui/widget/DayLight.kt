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

import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.sin

/** A share of the width and one of the height of the page. */
internal data class PageShare(
    val x: Float,
    val y: Float,
)

/** The [hue] in degrees that a time of day pulls the app's own hue to, by [share] of the way. */
internal data class HuePull(
    val hue: Float,
    val share: Float,
)

/** An HSL value in the light and in the dark theme, or a difference of one. */
internal data class PerTheme(
    val light: Float,
    val dark: Float,
)

/**
 * The light of one time of day on the home background.
 *
 * @property anchor the point the main light drifts around.
 * @property radius the radius of the main light as a share of the shorter side of the page.
 * @property huePull the shift of the app's own hue towards a warmer or cooler one.
 * @property lightness the lightness of the main light.
 * @property opacity the opacity at the center of the main light in the light theme.
 */
internal enum class DayLight(
    val anchor: PageShare,
    val radius: Float,
    val huePull: HuePull,
    val lightness: PerTheme,
    val opacity: Float,
) {
    Morning(
        anchor = PageShare(x = 0.12f, y = 0.72f),
        radius = 0.74f,
        huePull = HuePull(hue = 30f, share = 0.22f),
        lightness = PerTheme(light = 0.81f, dark = 0.50f),
        opacity = 0.52f,
    ),
    Day(
        anchor = PageShare(x = 0.50f, y = 0.10f),
        radius = 1f,
        huePull = HuePull(hue = 0f, share = 0f),
        lightness = PerTheme(light = 0.83f, dark = 0.58f),
        opacity = 0.56f,
    ),
    Evening(
        anchor = PageShare(x = 0.90f, y = 0.66f),
        radius = 0.87f,
        huePull = HuePull(hue = 18f, share = 0.42f),
        lightness = PerTheme(light = 0.73f, dark = 0.52f),
        opacity = 0.60f,
    ),
    Night(
        anchor = PageShare(x = 0.76f, y = 0.16f),
        radius = 0.53f,
        huePull = HuePull(hue = 235f, share = 0.24f),
        lightness = PerTheme(light = 0.70f, dark = 0.42f),
        opacity = 0.50f,
    ),
}

/** The time of day at [time]: morning from 05:00, day from 10:00, evening from 17:00 and night from 21:00. */
internal fun dayLight(time: LocalTime): DayLight =
    when {
        time < MORNING_START -> DayLight.Night
        time < DAY_START -> DayLight.Morning
        time < EVENING_START -> DayLight.Day
        time < NIGHT_START -> DayLight.Evening
        else -> DayLight.Night
    }

/** The shares of the times of day in a light, in the order of [DayLight], if only this one counts. */
internal fun DayLight.alone(): FloatArray = FloatArray(DayLight.entries.size) { if (it == ordinal) 1f else 0f }

/** These shares on the straight way to those of [target] alone, which itself grows by [step]. Their sum stays 1. */
internal fun FloatArray.towards(
    target: DayLight,
    step: Float,
): FloatArray {
    val goal = target.alone()
    val rest = 1 - this[target.ordinal]
    val part = if (step < rest) step / rest else 1f
    return FloatArray(size) { this[it] + (goal[it] - this[it]) * part }
}

private val MORNING_START = LocalTime.parse("05:00")
private val DAY_START = LocalTime.parse("10:00")
private val EVENING_START = LocalTime.parse("17:00")
private val NIGHT_START = LocalTime.parse("21:00")

/** One of the two smaller lights that circle around the main one. Its sizes are shares of the main light. */
internal enum class SideLight(
    val hueShift: Float,
    val lightnessShift: PerTheme,
    val radius: Float,
    val opacity: Float,
    val orbit: Drift,
) {
    Warmer(
        hueShift = 22f,
        lightnessShift = PerTheme(light = 0.02f, dark = -0.04f),
        radius = 0.8f,
        opacity = 0.7f,
        orbit = Drift(x = Wave(reach = 0.55f, speed = 0.5, phase = PI / 2), y = Wave(reach = 0.6f, speed = 0.5)),
    ),
    Cooler(
        hueShift = -24f,
        lightnessShift = PerTheme(light = 0.03f, dark = 0.04f),
        radius = 0.62f,
        opacity = 0.6f,
        orbit = Drift(x = Wave(reach = -0.5f, speed = 0.4, phase = PI / 2), y = Wave(reach = -0.45f, speed = 0.4)),
    ),
}

/** A path of two waves. */
internal data class Drift(
    val x: Wave,
    val y: Wave,
)

/** A sine that swings by [reach] to both sides, at [speed] times the pace of the main light. */
internal data class Wave(
    val reach: Float,
    val speed: Double,
    val phase: Double = 0.0,
) {
    fun at(angle: Double): Float = reach * sin(angle * speed + phase).toFloat()
}

/** The path of the main light around its anchor, in shares of the width and of the height. */
internal val MAIN_DRIFT = Drift(x = Wave(reach = 0.24f, speed = 1.0), y = Wave(reach = 0.13f, speed = 0.8, phase = PI / 2))

/** A slower path on top of [MAIN_DRIFT], so that the movement does not repeat visibly. */
internal val SLOW_DRIFT = Drift(x = Wave(reach = 0.1f, speed = 0.43), y = Wave(reach = 0.06f, speed = 0.37))

/** The change of the radius of all lights, as a share of it. */
internal val PULSE = Wave(reach = 0.07f, speed = 0.6)

/** The main light is an ellipse: its half width and half height as shares of its radius. */
internal const val MAIN_WIDTH = 1.15f
internal const val MAIN_HEIGHT = 1.05f

/** The time in which the main light runs once around its anchor. */
internal const val ROUND_MILLIS = 70_000L

/** The time in which the light glides to another time of day on a phone. Even the longest way is then slower than its own movement. */
internal const val GLIDE_MILLIS = 60_000f

/**
 * The pause after a picture. The next one waits for the next refresh of the screen, which makes six pictures a second. Each
 * picture makes the system draw the whole page again, so the cost follows their number. A faster light needs more of them, or
 * its steps become visible.
 */
internal const val PICTURE_DELAY_MILLIS = 160L

/** The share of [DayLight.opacity] that the dark theme keeps. */
internal const val DARK_OPACITY = 0.62f

internal val SATURATION = PerTheme(light = 0.78f, dark = 0.55f)

/** White text keeps a contrast of about 5 to 1 on every hue up to this HCT tone. */
internal const val MAX_DARK_TONE = 45f

/** HCT gives even a pure gray some chroma, about 2. An app color up to this one gives gray lights. */
internal const val GRAY_CHROMA = 4f

/** From this HCT chroma of the app color on the lights have their full saturation. */
internal const val FULL_CHROMA = 16f
