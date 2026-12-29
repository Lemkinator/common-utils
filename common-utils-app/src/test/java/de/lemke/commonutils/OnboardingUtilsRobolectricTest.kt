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
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.os.ParcelCompat
import androidx.fragment.app.FragmentActivity
import de.lemke.commonutils.data.SettingsRepository
import de.lemke.commonutils.domain.AppStartResult
import de.lemke.commonutils.ui.activity.CommonUtilsOOBEActivity
import de.lemke.commonutils.ui.utils.LaunchOutcome
import de.lemke.commonutils.ui.utils.Onboarding
import de.lemke.commonutils.ui.utils.OnboardingContext
import de.lemke.commonutils.ui.utils.advanceOnboarding
import de.lemke.commonutils.ui.utils.onboardIfNeeded
import de.lemke.commonutils.ui.utils.setupOnboarding
import de.lemke.commonutils.ui.utils.singleLaunch
import de.lemke.commonutils.ui.utils.singleLaunchActivity
import de.lemke.commonutils.ui.utils.tappedFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingUtilsRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private lateinit var settings: SettingsRepository

    private fun activity(): Activity =
        Robolectric
            .buildActivity(Activity::class.java)
            .setup()
            .track(destroyActivities)
            .get()

    private fun appCompatActivity(intent: Intent = Intent()): AppCompatActivity =
        Robolectric
            .buildActivity(AppCompatActivity::class.java, intent)
            .setup()
            .track(destroyActivities)
            .get()

    @Before
    fun initSettings() {
        settings = SettingsRepository(freshTestPreferences())
        // Onboarding.steps is a JVM-static set by setupOnboarding() — reset it so tests that don't
        // call setupOnboarding themselves don't inherit a value left by a previous test.
        setupOnboarding(emptyList())
    }

    private fun onboardingContext(
        mainActivityName: String = Activity::class.java.name,
        steps: List<String> = emptyList(),
    ) = OnboardingContext(
        mainActivityName = mainActivityName,
        steps = steps,
        versionCode = 1,
        versionName = "1.0",
        lastVersionCode = 0,
        lastVersionName = "",
        tosChanged = false,
    )

    @Test
    fun `advanceOnboarding finishes activity when no onboarding context`() {
        val a = activity()
        a.advanceOnboarding() shouldBe LaunchOutcome.Started
        a.isFinishing.shouldBeTrue()
    }

    @Test
    fun `advanceOnboarding with context where activity not in chain finishes without starting new activity`() {
        val ctx = onboardingContext(steps = emptyList())
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val a =
            Robolectric
                .buildActivity(Activity::class.java, intent)
                .setup()
                .track(destroyActivities)
                .get()
        a.advanceOnboarding() shouldBe LaunchOutcome.Started
        a.isFinishing.shouldBeTrue()
        shadowOf(a).nextStartedActivity.shouldBeNull()
    }

    @Test
    fun `advanceOnboarding completes onboarding when last step in chain`() {
        val stepClass = Activity::class.java.name
        val mainClass = Activity::class.java.name
        val ctx = onboardingContext(mainActivityName = mainClass, steps = listOf(stepClass))
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val a =
            Robolectric
                .buildActivity(Activity::class.java, intent)
                .setup()
                .track(destroyActivities)
                .get()
        a.advanceOnboarding() shouldBe LaunchOutcome.Started
        shadowOf(a).nextStartedActivity.component?.className shouldBe mainClass
        a.isFinishing.shouldBeTrue()
    }

    @Test
    fun `setupOnboarding without args covers default-param synthetic`() {
        setupOnboarding()
        Onboarding.steps shouldBe emptyList()
    }

    @Test
    fun `setupOnboarding stores steps and Onboarding object reflects them`() {
        setupOnboarding(listOf(Activity::class.java))
        Onboarding.steps shouldBe listOf(Activity::class.java)
    }

    @Test
    fun `setupOnboarding with OOBE class in steps throws IllegalArgumentException`() {
        shouldThrow<IllegalArgumentException> {
            setupOnboarding(listOf(CommonUtilsOOBEActivity::class.java))
        }
    }

    @Test
    fun `setupOnboarding with duplicate steps throws IllegalArgumentException`() {
        shouldThrow<IllegalArgumentException> {
            setupOnboarding(listOf(Activity::class.java, AppCompatActivity::class.java, Activity::class.java))
        }
    }

    @Test
    fun `advanceOnboarding starts next step when more steps remain in chain`() {
        val ctx = onboardingContext(steps = listOf(Activity::class.java.name, AppCompatActivity::class.java.name))
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val a =
            Robolectric
                .buildActivity(Activity::class.java, intent)
                .setup()
                .track(destroyActivities)
                .get()
        a.advanceOnboarding() shouldBe LaunchOutcome.Started
        shadowOf(a).nextStartedActivity shouldNotBe null
        a.isFinishing.shouldBeTrue()
    }

    @Test
    fun `onboardIfNeeded with allowSkip and skip extra bypasses OOBE and returns AppStart`() {
        val intent = Intent().apply { putExtra("commonUtilsSkipOnboarding", true) }
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java, intent).setup().track(destroyActivities)
        val result = controller.get().onboardIfNeeded(1, "1.0", settings, allowSkip = true)
        result shouldNotBe null
        shadowOf(controller.get()).nextStartedActivity shouldBe null
    }

    @Test
    fun `onboardIfNeeded allowSkip true but no skip extra starts OOBE`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup().track(destroyActivities)
        val result = controller.get().onboardIfNeeded(1, "1.0", settings, allowSkip = true)
        result shouldBe null
        shadowOf(controller.get()).nextStartedActivity shouldNotBe null
    }

    @Test
    fun `advanceOnboarding starts the main activity through the latch and finishes`() {
        val ctx = onboardingContext(steps = listOf(AppCompatActivity::class.java.name))
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val a = appCompatActivity(intent)

        a.advanceOnboarding() shouldBe LaunchOutcome.Started

        shadowOf(a).nextStartedActivity.component?.className shouldBe Activity::class.java.name
        a.isFinishing.shouldBeTrue()
        a.singleLaunch {}.shouldBeFalse()
    }

    @Test
    fun `advanceOnboarding during a pending launch neither starts the next step nor finishes`() {
        val ctx = onboardingContext(steps = listOf(AppCompatActivity::class.java.name))
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val a = appCompatActivity(intent)
        a.singleLaunchActivity(Intent(a, Activity::class.java)).shouldBeTrue()
        shadowOf(a).nextStartedActivity

        a.advanceOnboarding() shouldBe LaunchOutcome.Dropped

        shadowOf(a).nextStartedActivity shouldBe null
        a.isFinishing.shouldBeFalse()
    }

    @Test
    fun `onboardIfNeeded during a pending launch returns null without starting OOBE or finishing`() {
        val a = appCompatActivity()
        a.singleLaunchActivity(Intent(a, Activity::class.java)).shouldBeTrue()
        shadowOf(a).nextStartedActivity

        a.onboardIfNeeded(1, "1.0", settings) shouldBe null

        shadowOf(a).nextStartedActivity shouldBe null
        a.isFinishing.shouldBeFalse()
    }

    @Test
    fun `onboardIfNeeded starts OOBE through the latch and finishes`() {
        val a = appCompatActivity()

        a.onboardIfNeeded(1, "1.0", settings) shouldBe null

        shadowOf(a).nextStartedActivity.component?.className shouldBe CommonUtilsOOBEActivity::class.java.name
        a.isFinishing.shouldBeTrue()
        a.singleLaunch {}.shouldBeFalse()
    }

    @Test
    fun `onboardIfNeeded with onboarding context returns AppStart and commits version`() {
        val ctx =
            OnboardingContext(
                mainActivityName = AppCompatActivity::class.java.name,
                steps = emptyList(),
                versionCode = 1,
                versionName = "1.0",
                lastVersionCode = -1,
                lastVersionName = "0.0.0",
                tosChanged = false,
            )
        val intent = Intent().apply { putExtra("commonUtilsOnboardingContext", ctx) }
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java, intent).setup().track(destroyActivities)
        val a = controller.get()
        val result = a.onboardIfNeeded(1, "1.0", settings)
        result shouldNotBe null
        result!!.result shouldBe AppStartResult.FIRST_TIME
        settings.lastVersionCode shouldBe 1
    }

    @Test
    fun `onboardIfNeeded fresh install starts OOBE and returns null`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup().track(destroyActivities)
        val a = controller.get()
        val result = a.onboardIfNeeded(1, "1.0", settings)
        result shouldBe null
        shadowOf(a).nextStartedActivity shouldNotBe null
    }

    @Test
    fun `onboardIfNeeded FIRST_TIME_VERSION with unaccepted TOS sets tosChanged true and starts OOBE`() {
        settings.lastVersionCode = 1
        settings.acceptedTosVersion = -1
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup().track(destroyActivities)
        val result = controller.get().onboardIfNeeded(2, "2.0", settings)
        result shouldBe null
        shadowOf(controller.get()).nextStartedActivity shouldNotBe null
    }

    private val tappedUri = "content://files/document/42".toUri()

    private fun stepWithTappedFile(vararg steps: Class<out Activity>): AppCompatActivity {
        val ctx = onboardingContext(steps = steps.map { it.name })
        return appCompatActivity(Intent(Intent.ACTION_VIEW, tappedUri).putExtra("commonUtilsOnboardingContext", ctx))
    }

    @Test
    fun `onboardIfNeeded hands a tapped file to OOBE`() {
        val a = appCompatActivity(Intent(Intent.ACTION_VIEW, tappedUri))

        a.onboardIfNeeded(1, "1.0", settings)

        val started = shadowOf(a).nextStartedActivity
        started.component?.className shouldBe CommonUtilsOOBEActivity::class.java.name
        started.tappedFile shouldBe tappedUri
        started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `onboardIfNeeded hands a shared file to OOBE as a view of it`() {
        val share = Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, tappedUri)
        val a = appCompatActivity(share)

        a.onboardIfNeeded(1, "1.0", settings)

        val started = shadowOf(a).nextStartedActivity
        started.component?.className shouldBe CommonUtilsOOBEActivity::class.java.name
        started.action shouldBe "android.intent.action.VIEW"
        started.data shouldBe tappedUri
        started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `advanceOnboarding hands a tapped file to the next step`() {
        val a = stepWithTappedFile(AppCompatActivity::class.java, FragmentActivity::class.java)

        a.advanceOnboarding()

        val started = shadowOf(a).nextStartedActivity
        started.component?.className shouldBe FragmentActivity::class.java.name
        started.tappedFile shouldBe tappedUri
        started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `advanceOnboarding past the last step hands a tapped file to the main activity`() {
        val a = stepWithTappedFile(AppCompatActivity::class.java)

        a.advanceOnboarding()

        val started = shadowOf(a).nextStartedActivity
        started.component?.className shouldBe Activity::class.java.name
        started.tappedFile shouldBe tappedUri
        started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `onboardIfNeeded without a tapped file starts OOBE without data`() {
        val a = appCompatActivity()

        a.onboardIfNeeded(1, "1.0", settings)

        val started = shadowOf(a).nextStartedActivity
        started.data.shouldBeNull()
        started.action.shouldBeNull()
    }

    @Test
    fun `OnboardingContext parcels and unparcels correctly`() {
        val original =
            onboardingContext(
                mainActivityName = "com.example.MainActivity",
                steps = listOf("com.example.StepA", "com.example.StepB"),
            )
        val parcel = android.os.Parcel.obtain()
        try {
            parcel.writeParcelable(original, 0)
            parcel.setDataPosition(0)
            val restored = ParcelCompat.readParcelable(parcel, OnboardingContext::class.java.classLoader, OnboardingContext::class.java)
            restored shouldBe original
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun `onboardIfNeeded with accepted TOS returns AppStart`() {
        settings.lastVersionCode = 1
        settings.acceptedTosVersion = Int.MAX_VALUE
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup().track(destroyActivities)
        val a = controller.get()
        val result = a.onboardIfNeeded(1, "1.0", settings)
        result shouldNotBe null
        result!!.result shouldBe AppStartResult.NORMAL
    }
}
