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

import androidx.appcompat.app.AppCompatActivity
import de.lemke.commonutils.ui.utils.FakeInAppReview
import de.lemke.commonutils.ui.utils.showInAppReviewOnBack
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InAppReviewOnBackRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private fun launch(): ActivityController<AppCompatActivity> =
        Robolectric.buildActivity(AppCompatActivity::class.java).setup().track(destroyActivities)

    @Test
    fun `no review due registers no back callback and back finishes the activity`() {
        val review = FakeInAppReview(available = false)
        val activity = launch().get()
        activity.showInAppReviewOnBack(review)

        activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
        activity.onBackPressedDispatcher.onBackPressed()
        activity.isFinishing.shouldBeTrue()
        review.calls.shouldBeEmpty()
    }

    @Test
    fun `review due enables a back callback that shows the review once`() {
        val review = FakeInAppReview(available = true)
        val activity = launch().get()
        activity.showInAppReviewOnBack(review)

        activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe true
        activity.onBackPressedDispatcher.onBackPressed()
        review.calls.shouldContainExactly(FakeInAppReview.Call.ShowOrFinish(activity))
        activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
    }

    @Test
    fun `destroying the activity removes the back callback`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val activity = controller.get()
        activity.showInAppReviewOnBack(FakeInAppReview(available = true))

        controller.destroy()

        activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
    }
}
