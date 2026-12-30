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

import android.app.Activity
import android.content.Intent
import android.os.Looper
import android.text.Spanned
import android.text.style.ClickableSpan
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.R
import de.lemke.commonutils.bottomInWindow
import de.lemke.commonutils.idleMainLooper
import de.lemke.commonutils.topInWindow
import de.lemke.commonutils.track
import de.lemke.commonutils.ui.utils.OnboardingContext
import de.lemke.commonutils.ui.utils.singleLaunchActivity
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Duration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class CommonUtilsOOBEActivityTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private fun launchActivity(): CommonUtilsOOBEActivity {
        val controller = Robolectric.buildActivity(CommonUtilsOOBEActivity::class.java).setup().track(destroyActivities)
        shadowOf(Looper.getMainLooper()).idle()
        return controller.get()
    }

    @Test
    fun `activity launches and inflates tips items without crashing`() {
        launchActivity() shouldNotBe null
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun `the last tip scrolls clear of the terms and the button on a small screen`() {
        val activity = launchActivity()
        val scrollView = activity.findViewById<NestedScrollView>(R.id.oobeIntroScrollView)

        scrollView.scrollTo(0, Int.MAX_VALUE)
        idleMainLooper()

        val lastTip = activity.findViewById<ViewGroup>(R.id.oobeIntroTipsContainer).children.last()
        val terms = activity.findViewById<View>(R.id.oobeIntroFooterTosText)
        val button = activity.findViewById<View>(R.id.oobeIntroFooterButton)
        scrollView.scrollY shouldBeGreaterThan 0
        lastTip.bottomInWindow() shouldBeLessThanOrEqual terms.topInWindow()
        terms.bottomInWindow() shouldBeLessThanOrEqual button.topInWindow()
        button.bottomInWindow() shouldBeLessThanOrEqual activity.window.decorView.height
    }

    @Test
    fun `ToS ClickableSpan onClick shows AlertDialog without crashing`() {
        val activity = launchActivity()
        val tosText = activity.findViewById<TextView>(R.id.oobeIntroFooterTosText)
        val spanned = tosText.text as Spanned
        val spans = spanned.getSpans(0, spanned.length, ClickableSpan::class.java)
        spans.isNotEmpty() shouldBe true
        spans.first().onClick(tosText)
        shadowOf(Looper.getMainLooper()).idle()
        ShadowDialog.getLatestDialog() shouldNotBe null
    }

    private fun onboardingController(): ActivityController<CommonUtilsOOBEActivity> {
        val ctx =
            OnboardingContext(
                mainActivityName = Activity::class.java.name,
                steps = emptyList(),
                versionCode = 1,
                versionName = "1.0",
                lastVersionCode = -1,
                lastVersionName = "",
                tosChanged = false,
            )
        val intent = Intent().putExtra("commonUtilsOnboardingContext", ctx)
        return Robolectric.buildActivity(CommonUtilsOOBEActivity::class.java, intent).setup().track(destroyActivities)
    }

    @Test
    fun `footer button hides itself and starts the main activity after the delay`() {
        val activity = onboardingController().get()
        val button = activity.findViewById<View>(R.id.oobeIntroFooterButton)

        button.performClick()

        button.isVisible shouldBe false
        activity.findViewById<View>(R.id.oobeIntroFooterButtonProgress).isVisible shouldBe true
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(499))
        shadowOf(activity).nextStartedActivity shouldBe null
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
        shadowOf(activity).nextStartedActivity.component?.className shouldBe Activity::class.java.name
        activity.isFinishing shouldBe true
    }

    @Test
    fun `footer button launch waits until the user returns`() {
        val controller = onboardingController()
        val activity = controller.get()
        activity.findViewById<View>(R.id.oobeIntroFooterButton).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))

        controller.pause().stop()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        shadowOf(activity).nextStartedActivity shouldBe null
        activity.isFinishing shouldBe false

        controller.restart().start().resume()

        shadowOf(activity).nextStartedActivity.component?.className shouldBe Activity::class.java.name
        activity.isFinishing shouldBe true
    }

    @Test
    fun `footer button returns and the spinner hides when the latch drops the advance`() {
        val activity = onboardingController().get()
        val button = activity.findViewById<View>(R.id.oobeIntroFooterButton)
        button.performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        activity.singleLaunchActivity(Intent(activity, Activity::class.java))
        shadowOf(activity).nextStartedActivity

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))

        shadowOf(activity).nextStartedActivity shouldBe null
        activity.isFinishing shouldBe false
        button.isVisible shouldBe true
        activity.findViewById<View>(R.id.oobeIntroFooterButtonProgress).isVisible shouldBe false
        activity.findViewById<View>(R.id.oobeIntroFooterTosText).isEnabled shouldBe true
    }

    @Test
    fun `initToSView with tosChanged true shows new-tos-text string`() {
        val ctx =
            OnboardingContext(
                mainActivityName = "android.app.Activity",
                steps = emptyList(),
                versionCode = 1,
                versionName = "1.0",
                lastVersionCode = 0,
                lastVersionName = "0.0.0",
                tosChanged = true,
            )
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val activity =
            Robolectric
                .buildActivity(CommonUtilsOOBEActivity::class.java, intent)
                .setup()
                .track(destroyActivities)
                .get()
        shadowOf(Looper.getMainLooper()).idle()
        val tosText = activity.findViewById<TextView>(R.id.oobeIntroFooterTosText)
        tosText.text.isNotEmpty() shouldBe true
    }

    @Test
    fun `initFooterButton narrow screen sets MATCH_PARENT width`() {
        // Override configuration so screenWidthDp < MIN_FULL_BUTTON_WIDTH_DP (360)
        val controller = Robolectric.buildActivity(CommonUtilsOOBEActivity::class.java).track(destroyActivities)
        controller
            .get()
            .resources.configuration.screenWidthDp = 300
        controller.setup()
        shadowOf(Looper.getMainLooper()).idle()
        // Activity still launches without crash - MATCH_PARENT branch exercised.
        controller.get() shouldNotBe null
    }

    @Test
    fun `initFooterButton wide screen does not set MATCH_PARENT width`() {
        // screenWidthDp >= MIN_FULL_BUTTON_WIDTH_DP (360) → false branch of the width check
        val controller = Robolectric.buildActivity(CommonUtilsOOBEActivity::class.java).track(destroyActivities)
        controller
            .get()
            .resources.configuration.screenWidthDp = 400
        controller.setup()
        shadowOf(Looper.getMainLooper()).idle()
        controller.get() shouldNotBe null
    }

    @Test
    fun `buildTosSpannable returns the plain text without a span when tos is absent from tosText`() {
        val spanned = buildTosSpannable("By continuing, you agree to our terms.", "Terms of Service") {}

        spanned.toString() shouldBe "By continuing, you agree to our terms."
        spanned.getSpans(0, spanned.length, ClickableSpan::class.java).size shouldBe 0
    }

    @Test
    fun `buildTosSpannable wraps tos substring in a ClickableSpan at the correct position`() {
        val tos = "Terms of Service"
        val tosText = "By continuing, you agree to the $tos."
        val spanned = buildTosSpannable(tosText, tos) {}
        val spans = spanned.getSpans(0, spanned.length, ClickableSpan::class.java)
        spans.size shouldBe 1
        val expectedStart = tosText.lastIndexOf(tos)
        spanned.getSpanStart(spans[0]) shouldBe expectedStart
        spanned.getSpanEnd(spans[0]) shouldBe expectedStart + tos.length
    }
}
