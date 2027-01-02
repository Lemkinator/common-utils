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
import android.os.Bundle
import android.os.Parcelable
import android.os.PowerManager
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import androidx.core.os.bundleOf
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
 * the page is visible and then goes on from its place, also in a page that is built again if the view has an id. After a
 * change of the time of day it glides to its new place. On a tablet or a monitor it is as slow as on a phone.
 *
 * It stands still if animations are off, in power saving mode and on a device with little memory. A glide then rests too, and
 * the light takes its new place when the page becomes visible again.
 */
public class HomeBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private var ownClock: Clock? = null

    /**
     * Gives the time of day, read each time the page becomes visible, and the place where the light starts. The default follows
     * the time zone of the phone.
     */
    public var clock: Clock
        get() = ownClock ?: Clock.systemDefaultZone()
        set(value) {
            ownClock = value
            dayLight = currentDayLight()
            shares = dayLight.alone()
            painter = createPainter()
            lightMillis = value.millis()
            invalidate()
        }

    private var dayLight = currentDayLight()

    /** The shares of the times of day in the light. They glide to those of [dayLight] alone. */
    private var shares = dayLight.alone()

    private var painter = createPainter()

    /** The time that places the light. It stands still while the light does. */
    private var lightMillis = clock.millis()

    private var pictureUptime = 0L

    private val powerManager = context.getSystemService(PowerManager::class.java)

    // A layout preview can lack this service.
    private val activityManager: ActivityManager? = context.getSystemService(ActivityManager::class.java)

    private val isLowRamDevice = activityManager?.isLowRamDevice ?: true

    private var isShowing = false

    private val lightPage: LightPage
        get() = LightPage(width, height, resources.displayMetrics.density)

    private val nextPicture =
        Runnable {
            val now = SystemClock.uptimeMillis()
            val elapsed = now - pictureUptime
            lightMillis += elapsed
            if (!shares.contentEquals(dayLight.alone())) {
                shares = shares.towards(dayLight, step = elapsed / lightPage.glideMillis)
                painter = createPainter()
            }
            invalidate()
            scheduleNextPicture(now)
        }

    private val powerSaveReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = scheduleNextPicture()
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
            dayLight = currentDayLight()
            if (!moves()) shares = dayLight.alone()
            painter = createPainter()
            ContextCompat.registerReceiver(
                context,
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            context.unregisterReceiver(powerSaveReceiver)
        }
        scheduleNextPicture()
    }

    override fun onSaveInstanceState(): Parcelable =
        bundleOf(KEY_VIEW_STATE to super.onSaveInstanceState(), KEY_LIGHT_MILLIS to lightMillis, KEY_SHARES to shares)

    override fun onRestoreInstanceState(state: Parcelable) {
        val saved = state as Bundle
        super.onRestoreInstanceState(BundleCompat.getParcelable(saved, KEY_VIEW_STATE, Parcelable::class.java))
        lightMillis = saved.getLong(KEY_LIGHT_MILLIS)
        shares = if (moves()) saved.getFloatArray(KEY_SHARES) as FloatArray else dayLight.alone()
        painter = createPainter()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        painter.draw(canvas, lightPage, lightMillis)
    }

    private fun scheduleNextPicture(now: Long = SystemClock.uptimeMillis()) {
        removeCallbacks(nextPicture)
        pictureUptime = now
        if (isShowing && moves()) postOnAnimationDelayed(nextPicture, PICTURE_DELAY_MILLIS)
    }

    private fun moves(): Boolean = ValueAnimator.areAnimatorsEnabled() && !powerManager.isPowerSaveMode && !isLowRamDevice

    private fun currentDayLight(): DayLight = dayLight(LocalTime.now(clock))

    private fun createPainter() =
        DayLightPainter(
            primary = MaterialColors.getColor(this, appcompatR.attr.colorPrimary),
            shares = shares,
            night = resources.configuration.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES,
        )
}

private const val KEY_VIEW_STATE = "viewState"
private const val KEY_LIGHT_MILLIS = "lightMillis"
private const val KEY_SHARES = "shares"
