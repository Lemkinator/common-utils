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

import android.app.Activity
import android.content.Intent
import android.view.View
import androidx.annotation.MainThread
import androidx.reflect.DeviceInfo
import dev.oneuiproject.oneui.ktx.activity
import dev.oneuiproject.oneui.ktx.startPopOverActivity
import dev.oneuiproject.oneui.popover.PopOverOptions
import dev.oneuiproject.oneui.utils.DeviceLayoutUtil

/**
 * Opens [cls] as a pop-over or a plain start; see the [Intent] overload.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public fun View.popOverOrStartActivity(
    cls: Class<*>,
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(context),
): Boolean = popOverOrStartActivity(Intent(context, cls), popOverOptions)

/**
 * Opens [T] as a pop-over or a plain start; see the [Intent] overload.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public inline fun <reified T : Activity> View.popOverOrStartActivity(
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(context),
): Boolean = popOverOrStartActivity(Intent(context, T::class.java), popOverOptions)

/**
 * Opens [intent] as a gated launch of this view's activity; see the [Activity] overload. A view without an activity
 * starts [intent] plainly.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public fun View.popOverOrStartActivity(
    intent: Intent,
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(context),
): Boolean = context.activity?.popOverOrStartActivity(intent, popOverOptions) ?: context.singleLaunchActivity(intent)

/**
 * Opens [cls] as a pop-over or a plain start; see the [Intent] overload.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public fun Activity.popOverOrStartActivity(
    cls: Class<*>,
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(this),
): Boolean = popOverOrStartActivity(Intent(this, cls), popOverOptions)

/**
 * Opens [T] as a pop-over or a plain start; see the [Intent] overload.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public inline fun <reified T : Activity> Activity.popOverOrStartActivity(
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(this),
): Boolean = popOverOrStartActivity(Intent(this, T::class.java), popOverOptions)

/**
 * Opens [intent] as a gated launch. The pop-over position comes from [popOverOptions].
 *
 * If this activity is itself a One UI pop-over, or runs on a One UI device with a smallest width of at least 600dp, the
 * activity starts as a pop-over with [popOverOptions]. A start from a full-window screen adds
 * [Intent.FLAG_ACTIVITY_SINGLE_TOP]; a start from inside a pop-over does not. Every other device, phones and non-One UI
 * large screens included, gets a plain [singleLaunchActivity]. [intent] stays unchanged by the pop-over launch.
 * @return true if the activity was started, false if the launch latch dropped it; see [singleLaunchActivity].
 */
@MainThread
public fun Activity.popOverOrStartActivity(
    intent: Intent,
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(this),
): Boolean {
    val windowKind = windowKind()
    return if (startsPopOver(windowKind)) {
        launchPopOver(intent, windowKind, popOverOptions)
    } else {
        singleLaunchActivity(intent)
    }
}

/**
 * Starts [intent] as a gated pop-over launch, so One UI animates the
 * open and the close. A page started from inside a pop-over lands in that pop-over.
 *
 * A launch from a [WindowKind.FullScreen] window is single-top. A launch from a [WindowKind.PopOver] window is not: the page
 * may open its own class with new extras and must get a new instance, and the launch latch already drops a double tap.
 * @param from The kind of this activity's window.
 */
internal fun Activity.launchPopOver(
    intent: Intent,
    from: WindowKind,
    popOverOptions: PopOverOptions = PopOverOptions.topCenterAnchored(this),
): Boolean =
    launchGated {
        val page =
            when (from) {
                WindowKind.FullScreen -> Intent(intent).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                WindowKind.PopOver -> Intent(intent)
            }
        startPopOverActivity(page, popOverOptions)
    }

// A pop-over has a smallest width of 360dp, so the width check alone misses a launch from inside one.
private fun Activity.startsPopOver(windowKind: WindowKind): Boolean = windowKind == WindowKind.PopOver || showsPopOver()

// One UI starts a pop-over only in a task whose smallest width is at least 600dp.
private fun Activity.showsPopOver(): Boolean = DeviceInfo.isOneUI() && DeviceLayoutUtil.isTabletLayout(resources)
