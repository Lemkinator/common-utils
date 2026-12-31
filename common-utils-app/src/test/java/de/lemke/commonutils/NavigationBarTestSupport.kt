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
package de.lemke.commonutils

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe

internal const val NAVIGATION_BAR_HEIGHT = 48

internal val Activity.page: View get() = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)

/** Lays the page out behind a navigation bar, as on a device without `fitsSystemWindows`. */
internal fun Activity.showNavigationBar() {
    val insets =
        WindowInsetsCompat
            .Builder()
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR_HEIGHT))
            .build()
    ViewCompat.dispatchApplyWindowInsets(page, insets)
    idleMainLooper()
}

/** Scrolls [list] to its end and checks that its last row ends above the bar of [showNavigationBar]. */
internal fun Activity.assertLastRowAboveNavigationBar(list: RecyclerView) {
    val lastPosition = checkNotNull(list.adapter).itemCount - 1
    list.scrollToPosition(lastPosition)
    idleMainLooper()
    list.scrollBy(0, Int.MAX_VALUE)
    idleMainLooper()

    val lastRow = checkNotNull(list.findViewHolderForAdapterPosition(lastPosition)).itemView
    list.canScrollVertically(1) shouldBe false
    lastRow.bottomInWindow() shouldBeLessThanOrEqual page.bottomInWindow() - NAVIGATION_BAR_HEIGHT
}
