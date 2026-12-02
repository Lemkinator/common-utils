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

import android.R.anim.fade_in
import android.R.anim.fade_out
import android.app.Activity
import android.app.Activity.OVERRIDE_TRANSITION_CLOSE
import android.app.Activity.OVERRIDE_TRANSITION_OPEN
import android.graphics.Color.TRANSPARENT
import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE
import android.transition.TransitionManager
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.google.android.material.transition.platform.MaterialArcMotion
import com.google.android.material.transition.platform.MaterialContainerTransform
import com.google.android.material.transition.platform.MaterialContainerTransform.FADE_MODE_CROSS

private const val DEFAULT_DURATION: Long = 400L
private const val DEFAULT_FADE_MODE: Int = FADE_MODE_CROSS

/**
 * Creates a configured MaterialContainerTransform for a view transition.
 * @receiver View The view to transition from.
 * @param endView The view to transition to.
 * @param duration The duration of the transition in milliseconds.
 * @param fadeMode The fade mode for the transition.
 * @return MaterialContainerTransform The configured container transform.
 */
private fun View.getContainerTransform(
    endView: View,
    duration: Long,
    fadeMode: Int,
) = MaterialContainerTransform().apply {
    this.startView = this@getContainerTransform
    this.endView = endView
    this.duration = duration
    this.fadeMode = fadeMode
    scrimColor = TRANSPARENT
    pathMotion = MaterialArcMotion()
    addTarget(endView)
}

/**
 * Transitions from this view to the target view. Existing transition in the parent view will be stopped.
 * @receiver View The view to transition from.
 * @param targetView The view to transition to.
 * @param duration The duration of the transition in milliseconds. Default is 400L.
 * @param fadeMode The fade mode for the transition. Default is MaterialContainerTransform.FADE_MODE_CROSS.
 */
public fun View.transformTo(
    targetView: View,
    duration: Long = DEFAULT_DURATION,
    fadeMode: Int = DEFAULT_FADE_MODE,
) {
    (parent as ViewGroup).also { container ->
        container.post {
            TransitionManager.endTransitions(container)
            isVisible = false
            targetView.isVisible = true
            TransitionManager.beginDelayedTransition(container, getContainerTransform(targetView, duration, fadeMode))
        }
    }
}

/**
 * Applies a fade-in open transition for this activity.
 *
 * **Call in two places for full API coverage:**
 * - **Destination** `onCreate` (after `super.onCreate`) — required for API 34+;
 *   overridePendingTransition is a no-op there on pre-34.
 * - **Source** immediately after a bare `startActivity` (no finish) — required for pre-34.
 *   On API 34+, overrideActivityTransition works from both sides; if both source and destination
 *   call this, they agree on the same animations and the redundancy is harmless.
 *
 * When the source calls `startActivity` and then [finishWithFade], the source-side call here is
 * unnecessary — [finishWithFade] already applies the entering fade to the new activity on pre-34.
 */
public fun Activity.overrideFadeOpenTransition() {
    if (SDK_INT >= UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, fade_in, fade_out)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(fade_in, fade_out)
    }
}

/** Applies a fade-out close transition and finishes the activity (predictive-back aware). */
public fun Activity.finishWithFade() {
    if (SDK_INT >= UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, fade_in, fade_out)
        finishAfterTransition()
    } else {
        finishAfterTransition()
        @Suppress("DEPRECATION")
        overridePendingTransition(fade_in, fade_out)
    }
}
