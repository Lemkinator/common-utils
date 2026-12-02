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
package de.lemke.commonutils.ui.activity

import android.os.Looper
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.track
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CommonUtilsLibsActivityTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @Test
    fun `activity launches and sets Compose content without crashing`() {
        val controller = Robolectric.buildActivity(CommonUtilsLibsActivity::class.java).setup().track(destroyActivities)
        shadowOf(Looper.getMainLooper()).idle()
        controller.get() shouldNotBe null
    }

    @Test
    fun `resting screen has no enabled back callback`() {
        val controller = Robolectric.buildActivity(CommonUtilsLibsActivity::class.java).setup().track(destroyActivities)
        shadowOf(Looper.getMainLooper()).idle()
        controller.get().onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
    }
}
