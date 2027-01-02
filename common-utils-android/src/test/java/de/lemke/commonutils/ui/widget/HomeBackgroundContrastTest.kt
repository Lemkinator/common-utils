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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.color.MaterialColors
import dev.oneuiproject.oneui.ktx.getRoundedCornerColor
import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import dev.oneuiproject.oneui.design.R as designR

/** A phone and a monitor, at ten dp per pixel. */
private val PAGES = listOf(41 to 92, 192 to 108)
private const val DENSITY = 0.1f

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeBackgroundContrastTest {
    private val context: Context = ContextThemeWrapper(ApplicationProvider.getApplicationContext(), designR.style.OneUITheme)

    private val appColors =
        listOf(
            "#94517F", // berry
            "#D49BC4",
            "#2F7F7A", // teal
            "#7CC4BC",
            "#6455B5", // violet
            "#B0A5F0",
            "#B4603F", // peach
            "#F6BB9C",
            "#0074D4", // the default of the library
            "#808080",
        ).associateWith { it.toColorInt() } +
            (0 until 360 step 15).associate { "hue $it" to ColorUtils.HSLToColor(floatArrayOf(it.toFloat(), 0.7f, 0.5f)) }

    @Test
    fun `text on the light theme is readable at every time of day`() = assertReadable(night = false)

    @Test
    @Config(qualifiers = "+night")
    fun `text on the dark theme is readable at every time of day`() = assertReadable(night = true)

    private fun assertReadable(night: Boolean) {
        val bitmaps = PAGES.map { (width, height) -> createBitmap(width, height) }
        val textColors =
            listOf(
                MaterialColors.getColor(context, android.R.attr.textColorPrimary, "no primary text color"),
                context.getColor(designR.color.oui_des_appinfolayout_app_label_text_color),
            )
        val halfGlides =
            DayLight.entries.flatMap { from ->
                (DayLight.entries - from).map { to -> "$from to $to" to from.alone().towards(to, step = 0.5f) }
            }
        val lights = DayLight.entries.map { it.name to it.alone() } + halfGlides
        for ((name, primary) in appColors) {
            for ((dayLight, shares) in lights) {
                val painter = DayLightPainter(primary, shares, night)
                val colors = bitmaps.flatMap { page -> (0 until 8).flatMap { page.colorsOf(painter, millis = it * 8_750L) } }.distinct()
                val worst = textColors.minOf { text -> colors.minOf { ColorUtils.calculateContrast(text, it) } }
                withClue("$name, $dayLight, night=$night") { worst shouldBeGreaterThanOrEqual 4.5 }
            }
        }
    }

    private fun Bitmap.colorsOf(
        painter: DayLightPainter,
        millis: Long,
    ): List<Int> {
        eraseColor(context.getRoundedCornerColor())
        painter.draw(Canvas(this), LightPage(width, height, DENSITY), millis)
        return IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }.distinct()
    }
}
