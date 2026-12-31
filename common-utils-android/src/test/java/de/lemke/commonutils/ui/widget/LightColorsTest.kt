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

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.math.abs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class LightColorsTest {
    private val pink = "#F48FB1".toColorInt()
    private val violet = "#8766C5".toColorInt()

    private fun Int.hsl() = FloatArray(3).also { ColorUtils.colorToHSL(this, it) }

    private fun Int.tone() = FloatArray(3).also { ColorUtils.colorToM3HCT(this, it) }[2]

    private fun LightColors.all() = listOf(main, warmer, cooler)

    @Test
    fun `the day keeps the hue of the app and shifts the side lights`() {
        val colors = lightColors(pink, DayLight.Day, night = false)

        colors.main.hsl()[0] shouldBe (340f plusOrMinus 1.5f)
        colors.warmer.hsl()[0] shouldBe (2f plusOrMinus 1.5f)
        colors.cooler.hsl()[0] shouldBe (316f plusOrMinus 1.5f)
        colors.main.hsl()[1] shouldBe (0.78f plusOrMinus 0.02f)
        colors.main.hsl()[2] shouldBe (0.83f plusOrMinus 0.01f)
    }

    @Test
    fun `the evening is warmer and the night cooler than the app color`() {
        lightColors(pink, DayLight.Evening, night = false).main.hsl()[0] shouldBe (356f plusOrMinus 1.5f)
        lightColors(pink, DayLight.Night, night = false).main.hsl()[0] shouldBe (315f plusOrMinus 1.5f)
    }

    @Test
    fun `no dark color is brighter than tone 45 on any hue`() {
        for (hue in 0 until 360 step 15) {
            val primary = ColorUtils.HSLToColor(floatArrayOf(hue.toFloat(), 0.7f, 0.5f))
            DayLight.entries.flatMap { lightColors(primary, it, night = true).all() }.forEach { it.tone() shouldBeLessThan 45.6f }
        }
    }

    @Test
    fun `a gray app color gives gray lights`() {
        for (night in listOf(false, true)) {
            DayLight.entries.flatMap { lightColors(Color.GRAY, it, night).all() }.forEach {
                abs(Color.red(it) - Color.green(it)) shouldBeLessThanOrEqual 2
                abs(Color.blue(it) - Color.green(it)) shouldBeLessThanOrEqual 2
            }
        }
    }

    @Test
    fun `two app colors give two lights`() {
        lightColors(pink, DayLight.Day, night = false) shouldNotBe lightColors(violet, DayLight.Day, night = false)
    }
}
