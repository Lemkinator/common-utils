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

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration.UI_MODE_NIGHT_MASK
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.graphics.Canvas
import android.os.PowerManager
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import java.time.Clock
import java.time.LocalTime
import androidx.appcompat.R as appcompatR

/**
 * A pale light in the app's own color that drifts slowly over a part of the page and follows the time of day. Put it into
 * the `backdrop` slot of a `ToolbarLayout`. It also fills the padding of its parent, which `ToolbarLayout` sets for the side
 * bars and the keyboard. It paints nothing outside the light, so the page keeps its normal background.
 *
 * The color comes from the theme's `colorPrimary`, which the color palette of One UI replaces. The light moves only while
 * the page is visible. It stands still if animations are off, in power saving mode and on a device with little memory.
 */
public class HomeBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private var ownClock: Clock? = null

    /**
     * Gives the time of day, read each time the page becomes visible, and the place of the light. The default follows the time
     * zone of the phone.
     */
    public var clock: Clock
        get() = ownClock ?: Clock.systemDefaultZone()
        set(value) {
            ownClock = value
            painter = createPainter()
            drawnMillis = value.millis()
            invalidate()
        }

    private var painter = createPainter()

    private var drawnMillis = clock.millis()

    private val powerManager = context.getSystemService(PowerManager::class.java)

    // A layout preview can lack this service.
    private val activityManager: ActivityManager? = context.getSystemService(ActivityManager::class.java)

    private val isLowRamDevice = activityManager?.isLowRamDevice ?: true

    private val totalMemory = activityManager?.totalMemory() ?: 0

    private val frameMillis = if (totalMemory < WEAK_PHONE_BYTES) WEAK_PHONE_FRAME_MILLIS else FRAME_MILLIS

    private var isShowing = false

    private val nextFrame =
        Runnable {
            drawnMillis = clock.millis()
            invalidate()
            scheduleNextFrame()
        }

    private val powerSaveReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = scheduleNextFrame()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        (parent as ViewGroup).clipToPadding = false
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        val page = parent as View
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec) + page.paddingLeft + page.paddingRight,
            MeasureSpec.getSize(heightMeasureSpec) + page.paddingTop + page.paddingBottom,
        )
    }

    override fun layout(
        l: Int,
        t: Int,
        r: Int,
        b: Int,
    ) {
        val page = parent as? View ?: return super.layout(l, t, r, b)
        super.layout(l - page.paddingLeft, t - page.paddingTop, r - page.paddingLeft, b - page.paddingTop)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible == isShowing) return
        isShowing = isVisible
        if (isVisible) {
            painter = createPainter()
            drawnMillis = clock.millis()
            ContextCompat.registerReceiver(
                context,
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            context.unregisterReceiver(powerSaveReceiver)
        }
        scheduleNextFrame()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        painter.draw(canvas, width, height, drawnMillis)
    }

    private fun scheduleNextFrame() {
        removeCallbacks(nextFrame)
        if (isShowing && moves()) postDelayed(nextFrame, frameMillis)
    }

    private fun moves(): Boolean = ValueAnimator.areAnimatorsEnabled() && !powerManager.isPowerSaveMode && !isLowRamDevice

    private fun createPainter() =
        DayLightPainter(
            primary = MaterialColors.getColor(this, appcompatR.attr.colorPrimary),
            dayLight = dayLight(LocalTime.now(clock)),
            night = resources.configuration.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES,
        )
}

private fun ActivityManager.totalMemory(): Long = ActivityManager.MemoryInfo().also(::getMemoryInfo).totalMem
