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
package de.lemke.commonutils.ui.widget

import android.content.Context
import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.NoActionBarTestActivity
import de.lemke.commonutils.idleMainLooper
import de.lemke.commonutils.startColorOnPrimaryCheck
import de.lemke.commonutils.track
import dev.oneuiproject.oneui.ktx.getRoundedCornerColor
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import de.lemke.commonutils.test.R as testR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeBackgroundViewScreenshotTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @Before
    fun setUp() = ApplicationProvider.getApplicationContext<Context>().startColorOnPrimaryCheck()

    @Test
    fun homeBackground_morning() = capture("07:00", "morning")

    @Test
    fun homeBackground_day() = capture("12:00", "day")

    @Test
    fun homeBackground_evening() = capture("19:00", "evening")

    @Test
    fun homeBackground_night() = capture("23:00", "night")

    @Test
    @Config(qualifiers = "+night")
    fun homeBackground_morning_dark() = capture("07:00", "morning_dark")

    @Test
    @Config(qualifiers = "+night")
    fun homeBackground_day_dark() = capture("12:00", "day_dark")

    @Test
    @Config(qualifiers = "+night")
    fun homeBackground_evening_dark() = capture("19:00", "evening_dark")

    @Test
    @Config(qualifiers = "+night")
    fun homeBackground_night_dark() = capture("23:00", "night_dark")

    private fun capture(
        time: String,
        name: String,
    ) {
        val activity =
            Robolectric
                .buildActivity(NoActionBarTestActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        val context = ContextThemeWrapper(activity, testR.style.PinkAppTheme)
        val page = FrameLayout(context)
        page.setBackgroundColor(context.getRoundedCornerColor())
        page.addView(HomeBackgroundView(context).also { it.clock = Clock.fixed(Instant.parse("2026-12-30T$time:00Z"), ZoneOffset.UTC) })
        activity.setContentView(page)
        idleMainLooper()
        page.captureRoboImage("src/test/screenshots/home_background_$name.png")
    }
}
