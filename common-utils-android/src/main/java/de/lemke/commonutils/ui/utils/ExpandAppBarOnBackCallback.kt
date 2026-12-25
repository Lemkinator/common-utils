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

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.annotation.MainThread
import androidx.core.view.animation.PathInterpolatorCompat
import com.google.android.material.appbar.AppBarLayout

/**
 * Back handler for a screen with a collapsing [appBar]: back expands a collapsed header before the screen closes.
 *
 * It is enabled only while the header is collapsed and [isEligible] is true, so the system draws its own predictive
 * back otherwise. A header with no scroll range has nothing to expand and never counts as collapsed. While a back
 * gesture runs, the header expands once the eased gesture progress passes [expandThreshold] and collapses again when it
 * falls below [collapseThreshold]; a cancelled gesture collapses it and a committed back expands it.
 *
 * Register the callback with `OnBackPressedDispatcher.addCallback(owner, callback)`: with the activity in an activity,
 * with `viewLifecycleOwner` in a fragment. The offset listener stays on [appBar] for the life of that view, so create
 * one callback per view.
 *
 * @param expandThreshold eased progress above which the header expands, in `0f..1f`.
 * @param collapseThreshold eased progress below which an expanding header collapses again, in `0f..1f` and below
 * [expandThreshold].
 * @throws IllegalArgumentException if a threshold lies outside `0f..1f` or [collapseThreshold] is not below
 * [expandThreshold].
 */
@MainThread
public class ExpandAppBarOnBackCallback(
    private val appBar: AppBarLayout,
    private val expandThreshold: Float = DEFAULT_EXPAND_THRESHOLD,
    private val collapseThreshold: Float = DEFAULT_COLLAPSE_THRESHOLD,
) : OnBackPressedCallback(false) {
    private val progressInterpolator = PathInterpolatorCompat.create(0f, 0f, 0f, 1f)
    private var isGestureRunning = false
    private var isExpanding = false
    private val isExpandable: Boolean get() = appBar.totalScrollRange > 0

    /** Whether the screen currently shows the collapsing header, for example not in landscape or multi-window. */
    public var isEligible: Boolean = true
        set(value) {
            field = value
            updateEnabled(appBar.seslIsCollapsed())
        }

    init {
        require(expandThreshold in 0f..1f) { "expandThreshold must be in 0..1 but was $expandThreshold" }
        require(collapseThreshold in 0f..1f) { "collapseThreshold must be in 0..1 but was $collapseThreshold" }
        require(collapseThreshold < expandThreshold) {
            "collapseThreshold ($collapseThreshold) must be below expandThreshold ($expandThreshold)"
        }
        appBar.addOnOffsetChangedListener { layout, verticalOffset ->
            updateEnabled(layout.totalScrollRange + verticalOffset == 0)
        }
        updateEnabled(appBar.seslIsCollapsed())
    }

    override fun handleOnBackPressed() {
        appBar.setExpanded(true)
        endGesture()
    }

    override fun handleOnBackStarted(backEvent: BackEventCompat) {
        isGestureRunning = true
    }

    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
        val progress = progressInterpolator.getInterpolation(backEvent.progress)
        if (progress > expandThreshold && !isExpanding) {
            isExpanding = true
            appBar.setExpanded(true, true)
        } else if (progress < collapseThreshold && isExpanding) {
            isExpanding = false
            appBar.setExpanded(false, true)
        }
    }

    override fun handleOnBackCancelled() {
        appBar.setExpanded(false)
        endGesture()
    }

    private fun endGesture() {
        isGestureRunning = false
        isExpanding = false
    }

    private fun updateEnabled(collapsed: Boolean) {
        if (isGestureRunning) return
        isEnabled = collapsed && isExpandable && isEligible
    }

    public companion object {
        /** Eased gesture progress above which the header expands. */
        public const val DEFAULT_EXPAND_THRESHOLD: Float = 0.5f

        /** Eased gesture progress below which an expanding header collapses again. */
        public const val DEFAULT_COLLAPSE_THRESHOLD: Float = 0.3f
    }
}
