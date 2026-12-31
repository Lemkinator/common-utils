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
package de.lemke.commonutils.ui.utils

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.widget.Button
import androidx.annotation.ColorInt
import androidx.annotation.MainThread
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.toColor
import androidx.picker3.app.SeslColorPickerDialog
import de.lemke.commonutils.android.R
import kotlin.math.roundToInt
import androidx.appcompat.R as appcompatR

private const val MAX_CHANNEL_VALUE = 255

// Point where WCAG contrast to black equals contrast to white: sqrt(1.05*0.05)-0.05.
private const val CONTRASTING_TEXT_LUMINANCE_THRESHOLD = 0.17912878474

private fun compositeChannel(
    src: Int,
    srcAlpha: Float,
    dst: Int,
): Int = (src * srcAlpha + dst * (1f - srcAlpha)).roundToInt()

/** Composites this (possibly translucent) color over the opaque [over] backdrop, source-over with straight alpha. */
private fun Int.compositeOver(
    @ColorInt over: Int,
): Int {
    val srcAlpha = Color.alpha(this) / MAX_CHANNEL_VALUE.toFloat()
    return Color.rgb(
        compositeChannel(Color.red(this), srcAlpha, Color.red(over)),
        compositeChannel(Color.green(this), srcAlpha, Color.green(over)),
        compositeChannel(Color.blue(this), srcAlpha, Color.blue(over)),
    )
}

/**
 * Returns [Color.BLACK] or [Color.WHITE], whichever contrasts more with [background].
 *
 * [background] may be translucent: it is composited over the [over] backdrop (source-over, straight alpha)
 * before measuring luminance, since [android.graphics.Color.luminance] ignores alpha.
 * [over]'s own alpha is ignored - it is always treated as opaque.
 */
@ColorInt
private fun contrastingTextColor(
    @ColorInt background: Int,
    @ColorInt over: Int,
): Int {
    val luminance = background.compositeOver(over).toColor().luminance()
    return if (luminance >= CONTRASTING_TEXT_LUMINANCE_THRESHOLD) Color.BLACK else Color.WHITE
}

/** The theme's `android:colorBackground`, or [Color.WHITE] if the attribute doesn't resolve. */
private fun Context.resolveWindowBackground(): Int {
    val attributes = obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground))
    val background = attributes.getColor(0, Color.WHITE)
    attributes.recycle()
    return background
}

/** The background colors of a normal button in this theme, one per state. */
private fun Context.resolveButtonColors(): ColorStateList? {
    val attributes = obtainStyledAttributes(intArrayOf(appcompatR.attr.colorButtonNormal))
    val colors = attributes.getColorStateList(0)
    attributes.recycle()
    return colors
}

/**
 * Fills this button with [color] as a swatch preview: sets [isEnabled], tints the background, and sets a
 * readable text color. A thin gray outline, set as [foreground], keeps a color visible that equals the surface behind
 * it; its corners fit a button with the `OneUI.ContainedButtonTheme`. When [enabled] is `false`, the button looks like
 * a normal disabled button of its theme instead of showing [color].
 */
public fun Button.bindColorSwatch(
    @ColorInt color: Int,
    enabled: Boolean = true,
) {
    isEnabled = enabled
    foreground = AppCompatResources.getDrawable(context, R.drawable.commonutils_color_swatch_outline)
    if (enabled) {
        backgroundTintList = ColorStateList.valueOf(color)
        setTextColor(contrastingTextColor(color, context.resolveWindowBackground()))
    } else {
        backgroundTintList = context.resolveButtonColors()
        setTextColor(context.getColor(R.color.commonutils_secondary_text_icon_color))
    }
}

/**
 * Shows the OneUI color picker, with its transparency control, under [tag] unless the picker last shown under [tag]
 * in this context's activity still shows; see [android.app.Dialog.showOnce].
 *
 * The picker starts at [currentColor] and offers [recentColors] in its recent row; keep them with
 * `SharedPreferenceDelegates.recentColors`. [onColorPicked] receives the color the user
 * confirms.
 * @return true if the picker was shown, false if the one under [tag] still shows.
 */
@MainThread
public fun Context.showColorPickerOnce(
    tag: String,
    @ColorInt currentColor: Int,
    recentColors: List<Int>,
    onColorPicked: (Int) -> Unit,
): Boolean =
    SeslColorPickerDialog(this, onColorPicked, currentColor, recentColors.toIntArray(), true)
        .apply { setTransparencyControlEnabled(true) }
        .showOnce(tag)
