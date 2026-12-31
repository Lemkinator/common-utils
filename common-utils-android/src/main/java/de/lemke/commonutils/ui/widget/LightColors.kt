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

import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils

private const val FULL_CIRCLE = 360f
private const val HALF_CIRCLE = 180f

/** Hue, saturation and lightness in HSL, or hue, chroma and tone in HCT. */
private const val COLOR_PARTS = 3

/** The opaque colors of the lights, before their opacity applies. */
internal data class LightColors(
    @ColorInt val main: Int,
    @ColorInt val warmer: Int,
    @ColorInt val cooler: Int,
)

/** The colors of [dayLight] in the hue of [primary]; [night] tells the dark theme from the light one. */
internal fun lightColors(
    @ColorInt primary: Int,
    dayLight: DayLight,
    night: Boolean,
): LightColors {
    val hue = primary.hue().pulledBy(dayLight.huePull)
    val saturation = SATURATION.of(night) * primary.vividness()
    val lightness = dayLight.lightness.of(night)

    fun color(
        hueShift: Float,
        lightnessShift: Float,
    ): Int {
        val color =
            ColorUtils.HSLToColor(
                floatArrayOf((hue + hueShift + FULL_CIRCLE) % FULL_CIRCLE, saturation, lightness + lightnessShift),
            )
        return if (night) color.withToneAtMost(MAX_DARK_TONE) else color
    }

    fun color(sideLight: SideLight): Int = color(sideLight.hueShift, sideLight.lightnessShift.of(night))
    return LightColors(color(hueShift = 0f, lightnessShift = 0f), color(SideLight.Warmer), color(SideLight.Cooler))
}

private fun PerTheme.of(night: Boolean): Float = if (night) dark else light

private fun Int.hue(): Float = FloatArray(COLOR_PARTS).also { ColorUtils.colorToHSL(this, it) }[0]

/** The share of the full saturation. It counts HCT chroma, because HSL calls a nearly white gray saturated. */
private fun Int.vividness(): Float = ((toM3HCT()[1] - GRAY_CHROMA) / (FULL_CHROMA - GRAY_CHROMA)).coerceIn(0f, 1f)

private fun Int.toM3HCT(): FloatArray = FloatArray(COLOR_PARTS).also { ColorUtils.colorToM3HCT(this, it) }

/** This hue, moved along the shorter way around the circle. */
private fun Float.pulledBy(pull: HuePull): Float {
    val way = (pull.hue - this + FULL_CIRCLE + HALF_CIRCLE) % FULL_CIRCLE - HALF_CIRCLE
    return (this + way * pull.share + FULL_CIRCLE) % FULL_CIRCLE
}

private fun Int.withToneAtMost(limit: Float): Int {
    val (hue, chroma, tone) = toM3HCT()
    return if (tone > limit) ColorUtils.M3HCTToColor(hue, chroma, limit) else this
}
