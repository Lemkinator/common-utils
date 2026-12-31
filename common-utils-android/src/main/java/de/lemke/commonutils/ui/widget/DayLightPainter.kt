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

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withTranslation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

private const val UNIT_RADIUS = 100f
private const val EDGE_STEPS = 8
private const val OPAQUE = 255

/**
 * Draws the lights of [dayLight] and nothing outside them. Their place depends on the time alone, so the same time gives
 * the same picture.
 */
internal class DayLightPainter(
    @ColorInt primary: Int,
    private val dayLight: DayLight,
    night: Boolean,
) {
    private val opacity = dayLight.opacity * if (night) DARK_OPACITY else 1f
    private val colors = lightColors(primary, dayLight, night)
    private val main = lightPaint(colors.main, opacity)
    private val warmer = lightPaint(colors.warmer, opacity * SideLight.Warmer.opacity)
    private val cooler = lightPaint(colors.cooler, opacity * SideLight.Cooler.opacity)

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        millis: Long,
    ) {
        val angle = millis * 2 * PI / ROUND_MILLIS
        val x = width * (dayLight.anchor.x + MAIN_DRIFT.x.at(angle) + SLOW_DRIFT.x.at(angle))
        val y = height * (dayLight.anchor.y + MAIN_DRIFT.y.at(angle) + SLOW_DRIFT.y.at(angle))
        val radius = min(width, height) * dayLight.radius * (1 + PULSE.at(angle))

        fun drawSideLight(
            light: SideLight,
            paint: Paint,
        ) = canvas.drawLight(
            paint,
            x + radius * light.orbit.x.at(angle),
            y + radius * light.orbit.y.at(angle),
            radius * light.radius,
            radius * light.radius,
        )
        canvas.drawLight(main, x, y, radius * MAIN_WIDTH, radius * MAIN_HEIGHT)
        drawSideLight(SideLight.Warmer, warmer)
        drawSideLight(SideLight.Cooler, cooler)
    }
}

/** Movement and size only move and scale the canvas, so a picture creates no gradient. */
private fun Canvas.drawLight(
    paint: Paint,
    x: Float,
    y: Float,
    halfWidth: Float,
    halfHeight: Float,
) = withTranslation(x, y) {
    scale(halfWidth / UNIT_RADIUS, halfHeight / UNIT_RADIUS)
    drawCircle(0f, 0f, UNIT_RADIUS, paint)
}

/** A light of [color] that fades from [opacity] at its center to nothing along a squared cosine. */
private fun lightPaint(
    @ColorInt color: Int,
    opacity: Float,
): Paint {
    val positions = FloatArray(EDGE_STEPS + 1) { it.toFloat() / EDGE_STEPS }
    val colors =
        IntArray(positions.size) {
            val edge = cos(positions[it] * PI / 2)
            ColorUtils.setAlphaComponent(color, (edge * edge * opacity * OPAQUE).roundToInt())
        }
    return Paint().apply {
        isDither = true
        shader = RadialGradient(0f, 0f, UNIT_RADIUS, colors, positions, Shader.TileMode.CLAMP)
    }
}
