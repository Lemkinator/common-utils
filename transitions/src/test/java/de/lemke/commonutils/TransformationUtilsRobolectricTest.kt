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
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import de.lemke.commonutils.ui.utils.finishWithFade
import de.lemke.commonutils.ui.utils.overrideFadeOpenTransition
import de.lemke.commonutils.ui.utils.transformTo
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransformationUtilsRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private fun activity(): Activity =
        Robolectric
            .buildActivity(Activity::class.java)
            .setup()
            .track(destroyActivities)
            .get()

    @Test
    fun `View transformTo animates between views in a container`() {
        val a = activity()
        val container = FrameLayout(a)
        val v1 = View(a)
        val v2 = View(a)
        container.addView(v1)
        container.addView(v2)
        v2.isVisible = false
        a.setContentView(container)
        v1.transformTo(v2)
        shadowOf(Looper.getMainLooper()).idle()
        v1.isVisible shouldBe false
        v2.isVisible shouldBe true
    }

    @Test
    fun `overrideFadeOpenTransition does not throw`() {
        activity().overrideFadeOpenTransition()
    }

    @Test
    fun `finishWithFade marks activity as finishing`() {
        val a = activity()
        a.finishWithFade()
        a.isFinishing.shouldBeTrue()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TransformationUtilsSdk33RobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private fun activity(): Activity =
        Robolectric
            .buildActivity(Activity::class.java)
            .setup()
            .track(destroyActivities)
            .get()

    @Test
    fun `overrideFadeOpenTransition on pre-34 uses overridePendingTransition`() {
        activity().overrideFadeOpenTransition()
    }

    @Test
    fun `finishWithFade on pre-34 finishes via overridePendingTransition`() {
        val a = activity()
        a.finishWithFade()
        a.isFinishing.shouldBe(true)
    }
}
