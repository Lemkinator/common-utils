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

import android.os.Looper
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.AppBarLayout.LayoutParams.SCROLL_FLAG_EXIT_UNTIL_COLLAPSED
import com.google.android.material.appbar.AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL
import de.lemke.commonutils.ui.utils.ExpandAppBarOnBackCallback
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import java.time.Duration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpandAppBarOnBackCallbackRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private class Screen(
        val activity: AppCompatActivity,
        val appBar: AppBarLayout,
    ) {
        val dispatcher: OnBackPressedDispatcher get() = activity.onBackPressedDispatcher
        val offset: Int
            get() = ((appBar.layoutParams as CoordinatorLayout.LayoutParams).behavior as AppBarLayout.Behavior).topAndBottomOffset
        val collapsedOffset: Int get() = -appBar.totalScrollRange
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun idleAnimations() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun screen(): Screen {
        val activity =
            Robolectric
                .buildActivity(AppCompatActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        val appBar =
            AppBarLayout(activity).apply {
                addView(
                    View(activity),
                    AppBarLayout.LayoutParams(MATCH_PARENT, HEADER_HEIGHT).apply {
                        scrollFlags = SCROLL_FLAG_SCROLL or SCROLL_FLAG_EXIT_UNTIL_COLLAPSED
                    },
                )
            }
        activity.setContentView(
            CoordinatorLayout(activity).apply {
                addView(appBar, CoordinatorLayout.LayoutParams(MATCH_PARENT, CoordinatorLayout.LayoutParams.WRAP_CONTENT))
            },
        )
        idle()
        return Screen(activity, appBar)
    }

    private fun Screen.register(callback: ExpandAppBarOnBackCallback) = dispatcher.addCallback(activity, callback)

    private fun Screen.collapse() {
        appBar.setExpanded(false, false)
        idle()
        offset shouldBe collapsedOffset
        appBar.seslIsCollapsed().shouldBeTrue()
    }

    private fun Screen.expand() {
        appBar.setExpanded(true, false)
        idle()
        offset shouldBe 0
        appBar.seslIsCollapsed().shouldBeFalse()
    }

    private fun Screen.start() = dispatcher.dispatchOnBackStarted(backEvent(0.5f))

    private fun Screen.progress(progress: Float) {
        dispatcher.dispatchOnBackProgressed(backEvent(progress))
        idleAnimations()
    }

    private fun Screen.cancel() {
        dispatcher.dispatchOnBackCancelled()
        idleAnimations()
    }

    private fun backEvent(progress: Float) = BackEventCompat(10f, 500f, progress, BackEventCompat.EDGE_LEFT)

    @Test
    fun `the header measures a scroll range of 400 pixels`() {
        screen().appBar.totalScrollRange shouldBe HEADER_HEIGHT
    }

    @Test
    fun `callback is disabled while the header is expanded`() {
        val screen = screen()
        screen.expand()

        ExpandAppBarOnBackCallback(screen.appBar).isEnabled.shouldBeFalse()
    }

    @Test
    fun `callback is enabled once the header collapses and disabled once it expands again`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        screen.expand()
        callback.isEnabled.shouldBeFalse()

        screen.collapse()
        callback.isEnabled.shouldBeTrue()

        screen.expand()
        callback.isEnabled.shouldBeFalse()
    }

    @Test
    fun `callback stays disabled while the host is not eligible`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        callback.isEligible = false

        screen.collapse()

        callback.isEnabled.shouldBeFalse()
    }

    @Test
    fun `callback is enabled again when the host becomes eligible with a collapsed header`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        callback.isEligible = false
        screen.collapse()

        callback.isEligible = true

        callback.isEnabled.shouldBeTrue()
    }

    @Test
    fun `callback keeps its enabled state while a back gesture runs`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        screen.register(callback)
        screen.collapse()
        callback.isEnabled.shouldBeTrue()

        screen.start()
        screen.progress(0.2f)

        screen.offset shouldBe 0
        callback.isEnabled.shouldBeTrue()
    }

    @Test
    fun `callback follows the header again after a cancelled gesture`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        screen.register(callback)
        screen.collapse()
        screen.start()
        screen.progress(0.2f)
        screen.cancel()
        callback.isEnabled.shouldBeTrue()

        screen.expand()

        callback.isEnabled.shouldBeFalse()
    }

    @Test
    fun `progress above the expand threshold expands a collapsed header`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()

        screen.start()
        screen.progress(0.2f)

        screen.offset shouldBe 0
    }

    @Test
    fun `progress between the thresholds keeps an expanding header expanded`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()
        screen.start()
        screen.progress(0.2f)

        screen.progress(0.1f)

        screen.offset shouldBe 0
    }

    @Test
    fun `progress below the collapse threshold collapses an expanding header`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()
        screen.start()
        screen.progress(0.2f)

        screen.progress(0.04f)

        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `progress below the collapse threshold before expanding leaves the header collapsed`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()

        screen.start()
        screen.progress(0.04f)

        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `progress between the thresholds before expanding leaves the header collapsed`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()

        screen.start()
        screen.progress(0.1f)

        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `a second progress above the expand threshold does not expand the header again`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()
        screen.start()
        screen.progress(0.2f)
        screen.collapse()

        screen.progress(0.3f)

        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `cancel collapses an expanding header`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()
        screen.start()
        screen.progress(0.2f)

        screen.cancel()

        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `a new gesture after a cancel expands the header again`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.collapse()
        screen.start()
        screen.progress(0.2f)
        screen.cancel()

        screen.start()
        screen.progress(0.2f)

        screen.offset shouldBe 0
    }

    @Test
    fun `committed back expands a collapsed header without a gesture`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        screen.register(callback)
        screen.collapse()

        screen.dispatcher.onBackPressed()
        idleAnimations()

        screen.activity.isFinishing.shouldBeFalse()
        screen.offset shouldBe 0
        callback.isEnabled.shouldBeFalse()
    }

    @Test
    fun `committed back after a gesture expands the header and the next gesture expands again`() {
        val screen = screen()
        val callback = ExpandAppBarOnBackCallback(screen.appBar)
        screen.register(callback)
        screen.collapse()
        screen.start()
        screen.progress(0.2f)

        screen.dispatcher.onBackPressed()
        idleAnimations()
        screen.offset shouldBe 0
        callback.isEnabled.shouldBeFalse()
        screen.collapse()
        screen.start()
        screen.progress(0.2f)

        screen.offset shouldBe 0
    }

    @Test
    fun `committed back finishes the activity once the header is expanded`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar))
        screen.expand()

        screen.dispatcher.onBackPressed()

        screen.activity.isFinishing.shouldBeTrue()
    }

    @Test
    fun `custom thresholds replace the defaults`() {
        val screen = screen()
        screen.register(ExpandAppBarOnBackCallback(screen.appBar, expandThreshold = 0.9f, collapseThreshold = 0.8f))
        screen.collapse()
        screen.start()

        screen.progress(0.2f)
        screen.offset shouldBe screen.collapsedOffset

        screen.progress(0.9f)
        screen.offset shouldBe 0

        screen.progress(0.2f)
        screen.offset shouldBe screen.collapsedOffset
    }

    @Test
    fun `default thresholds are 0_5 to expand and 0_3 to collapse`() {
        ExpandAppBarOnBackCallback.DEFAULT_EXPAND_THRESHOLD shouldBe 0.5f
        ExpandAppBarOnBackCallback.DEFAULT_COLLAPSE_THRESHOLD shouldBe 0.3f
    }

    private companion object {
        const val HEADER_HEIGHT = 400
    }
}
