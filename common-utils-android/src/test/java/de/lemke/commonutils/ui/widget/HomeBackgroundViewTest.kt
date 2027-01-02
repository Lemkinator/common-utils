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

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.os.Parcelable
import android.os.PowerManager
import android.os.SystemClock
import android.util.SparseArray
import android.view.ContextThemeWrapper
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.color.MaterialColors
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.LatchTestActivity
import de.lemke.commonutils.track
import dev.oneuiproject.oneui.layout.ToolbarLayout
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.doubles.shouldBeBetween
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowUiAutomation
import androidx.appcompat.R as appcompatR
import de.lemke.commonutils.android.test.R as testR
import dev.oneuiproject.oneui.design.R as designR

private const val WIDTH = 100
private const val HEIGHT = 220

/** A window of 1920 x 1080 dp, 1440 pixels wide. */
private const val MONITOR = "+w1920dp-h1080dp-land-ldpi"

/** The light is at the same place again after 7000 seconds, so this is the place of 15:20:00. */
private const val EVENING_AT_SAME_PLACE = "17:16:40"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeBackgroundViewTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private val controller: ActivityController<LatchTestActivity> =
        Robolectric.buildActivity(LatchTestActivity::class.java)

    private fun showPage(clock: Clock = clockAt("12:00:00")): HomeBackgroundView {
        val activity: Activity = controller.setup().track(destroyActivities).get()
        return HomeBackgroundView(activity).also {
            it.clock = clock
            activity.setContentView(it)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun HomeBackgroundView.picture(): Bitmap {
        layout(0, 0, WIDTH, HEIGHT)
        return createBitmap(WIDTH, HEIGHT).also { draw(Canvas(it.apply { eraseColor(Color.WHITE) })) }
    }

    /** The controller stops an activity but, unlike the system, leaves its window visible. */
    private fun hidePage() {
        controller.pause().stop()
        controller
            .get()
            .window.decorView.isVisible = false
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun showPageAgain() {
        controller.restart().start().resume()
        controller
            .get()
            .window.decorView.isVisible = true
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** True if the view asks for a new picture on its own within 200 ms. */
    private fun HomeBackgroundView.moves(): Boolean {
        shadowOf(Looper.getMainLooper()).idle()
        picture()
        isDirty.shouldBeFalse()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        return isDirty
    }

    /** The middle of the strongest pixel over one round, as shares of width and height. */
    private fun HomeBackgroundView.lightAt(hour: String): Pair<Double, Double> {
        val brightest =
            (0 until 70 step 5).map { second ->
                clock = Clock.offset(clockAt("$hour:00:00"), Duration.ofSeconds(second.toLong()))
                val picture = picture()
                (0 until WIDTH * HEIGHT).maxBy { abs(Color.luminance(picture.getPixel(it % WIDTH, it / WIDTH)) - 1f) }
            }
        return brightest.map { it % WIDTH }.average() / WIDTH to brightest.map { it / WIDTH }.average() / HEIGHT
    }

    @Test
    fun `morning light is low on the left`() {
        val (x, y) = showPage().lightAt("07")
        x shouldBeLessThan 0.5
        y shouldBeGreaterThan 0.5
    }

    @Test
    fun `day light is high in the middle`() {
        val (x, y) = showPage().lightAt("12")
        x.shouldBeBetween(0.3, 0.7, 0.0)
        y shouldBeLessThan 0.4
    }

    @Test
    fun `evening light is low on the right`() {
        val (x, y) = showPage().lightAt("19")
        x shouldBeGreaterThan 0.5
        y shouldBeGreaterThan 0.5
    }

    @Test
    fun `night light is high on the right`() {
        val (x, y) = showPage().lightAt("23")
        x shouldBeGreaterThan 0.5
        y shouldBeLessThan 0.4
    }

    @Test
    fun `a corner far from the light keeps the background of the page`() {
        showPage(clockAt("23:00:00")).picture().getPixel(0, HEIGHT - 1) shouldBe Color.WHITE
    }

    @Test
    fun `the dark theme dims the light`() {
        val activity = controller.setup().track(destroyActivities).get()
        val dark = Configuration().apply { uiMode = Configuration.UI_MODE_NIGHT_YES }
        val darkTheme = ContextThemeWrapper(activity, designR.style.OneUITheme).apply { applyOverrideConfiguration(dark) }

        fun brightestOnBlack(context: Context): Float {
            val view = HomeBackgroundView(context).also { it.clock = clockAt("12:00:00") }
            view.layout(0, 0, WIDTH, HEIGHT)
            val picture = createBitmap(WIDTH, HEIGHT).also { view.draw(Canvas(it.apply { eraseColor(Color.BLACK) })) }
            return (0 until WIDTH * HEIGHT).maxOf { Color.luminance(picture.getPixel(it % WIDTH, it / WIDTH)) }
        }

        brightestOnBlack(darkTheme) shouldBeLessThan brightestOnBlack(activity) / 2
    }

    @Test
    fun `the default clock follows a change of the time zone`() {
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val view = HomeBackgroundView(controller.get())
            TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"))

            view.clock.zone shouldBe ZoneId.of("America/Lima")
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `a new clock places the light and the same time gives the same picture`() {
        val view = showPage(clockAt("12:00:00"))
        val first = view.picture()

        view.clock = clockAt("12:00:10")
        view.picture().sameAs(first).shouldBeFalse()
        view.clock = clockAt("12:00:00")
        view.picture().sameAs(first).shouldBeTrue()
    }

    @Test
    fun `a still light is at the place of the new time of day at once`() {
        setPowerSaveMode(true)
        val clock = SettableClock(Instant.parse("2026-12-30T15:20:00Z"))
        val view = showPage(clock)

        hidePage()
        clock.now = Instant.parse("2026-12-30T17:01:00Z")
        showPageAgain()

        view.picture().sameAs(showLightAt(EVENING_AT_SAME_PLACE)).shouldBeTrue()
    }

    @Test
    fun `the light glides to the new time of day after the page was in the background`() {
        val clock = SettableClock(Instant.parse("2026-12-30T15:20:00Z"))
        val view = showPage(clock)
        val before = view.picture()

        hidePage()
        clock.now = Instant.parse("2026-12-30T17:01:00Z")
        showPageAgain()

        view.picture().sameAs(before).shouldBeTrue()
        view.strongestStepIn(seconds = 61) shouldBeLessThanOrEqual 3
        view.picture().differenceToLightAround("17:17:41") shouldBeLessThanOrEqual 2
        view.picture().strongestDifferenceTo(before) shouldBeGreaterThan 20
    }

    @Test
    fun `a glide rests in the background and turns to a later time of day without a jump`() {
        val clock = SettableClock(Instant.parse("2026-12-30T15:20:00Z"))
        val view = showPage(clock)
        hidePage()
        clock.now = Instant.parse("2026-12-30T17:01:00Z")
        showPageAgain()
        view.strongestStepIn(seconds = 10)
        val halfway = view.picture()

        hidePage()
        clock.now = Instant.parse("2026-12-30T23:00:00Z")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        showPageAgain()

        view.picture().sameAs(halfway).shouldBeTrue()
        view.strongestStepIn(seconds = 61) shouldBeLessThanOrEqual 3
        view.picture().differenceToLightAround("21:11:11") shouldBeLessThanOrEqual 2
    }

    @Test
    fun `a third glide after two unfinished ones is as slow as the first`() {
        val clock = SettableClock(Instant.parse("2026-12-30T09:00:00Z"))
        val view = showPage(clock)
        for (time in listOf("10:05:00", "17:05:00")) {
            hidePage()
            clock.now = Instant.parse("2026-12-30T${time}Z")
            showPageAgain()
            view.strongestStepIn(seconds = 20)
        }

        hidePage()
        clock.now = Instant.parse("2026-12-30T21:05:00Z")
        showPageAgain()

        view.strongestStepIn(seconds = 21) shouldBeLessThanOrEqual 3
        view.picture().differenceToLightAround("22:37:41") shouldBeGreaterThan 10
        view.strongestStepIn(seconds = 41) shouldBeLessThanOrEqual 3
        view.picture().differenceToLightAround("22:38:22") shouldBeLessThanOrEqual 2
    }

    @Test
    fun `a page that is built again after the time of day changed glides from the old light`() {
        val saved = SparseArray<Parcelable>()
        val before = showPage(clockAt("15:20:00")).apply { id = testR.id.homeBackground }
        val old = before.picture()
        before.saveHierarchyState(saved)

        val rebuilt = HomeBackgroundView(controller.get()).apply { id = testR.id.homeBackground }
        rebuilt.clock = clockAt("17:01:00")
        rebuilt.restoreHierarchyState(saved)
        controller.get().setContentView(rebuilt)
        shadowOf(Looper.getMainLooper()).idle()

        rebuilt.picture().sameAs(old).shouldBeTrue()
        rebuilt.strongestStepIn(seconds = 61) shouldBeLessThanOrEqual 3
        rebuilt.picture().differenceToLightAround("17:17:41") shouldBeLessThanOrEqual 2
    }

    @Test
    @Config(qualifiers = MONITOR)
    fun `a page on a monitor limits the ways of the lights in dp`() {
        setPowerSaveMode(true)
        val view = showPage(clockAt("12:00:10"))

        view.width shouldBe 1440
        view.smallPicture().sameAs(view.smallPictureOf(DayLight.Day, "12:00:10")).shouldBeTrue()
    }

    @Test
    @Config(qualifiers = MONITOR)
    fun `a glide on a monitor takes longer than on a phone`() {
        val clock = SettableClock(Instant.parse("2026-12-30T16:00:00Z"))
        val view = showPage(clock)
        hidePage()
        clock.now = Instant.parse("2026-12-30T17:01:00Z")
        showPageAgain()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(70))
        view.smallPicture().strongestDifferenceTo(view.smallPictureOf(DayLight.Evening, "16:01:10")) shouldBeGreaterThan 10

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(66))
        view.smallPicture().strongestDifferenceTo(view.smallPictureOf(DayLight.Evening, "16:02:16")) shouldBeLessThanOrEqual 3
    }

    @Test
    fun `a visible page asks for the next picture`() {
        showPage().moves().shouldBeTrue()
    }

    @Test
    fun `the light draws six pictures in a second`() {
        showPage().picturesInASecond() shouldBe 6
    }

    @Test
    fun `the light is at the same place again after the page was in the background`() {
        val clock = SettableClock(Instant.parse("2026-12-30T12:00:00Z"))
        val view = showPage(clock)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        val before = view.picture()

        hidePage()
        clock.now = Instant.parse("2026-12-30T12:00:30Z")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        showPageAgain()

        view.picture().sameAs(before).shouldBeTrue()
    }

    @Test
    fun `the light goes on from its place after the page was in the background`() {
        val view = showPage()
        hidePage()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        showPageAgain()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

        view.picture().strongestDifferenceTo(showLightAt("12:00:05")) shouldBeLessThanOrEqual 2
        view.picture().strongestDifferenceTo(showLightAt("12:00:35")) shouldBeGreaterThan 5
    }

    @Test
    fun `a page that is built again takes over the place of the light`() {
        val saved = SparseArray<Parcelable>()
        val before = showPage(clockAt("12:00:00")).apply { id = testR.id.homeBackground }
        val rebuilt = HomeBackgroundView(controller.get()).apply { id = testR.id.homeBackground }
        rebuilt.clock = clockAt("12:00:30")
        rebuilt.picture().sameAs(before.picture()).shouldBeFalse()

        before.saveHierarchyState(saved)
        rebuilt.restoreHierarchyState(saved)

        rebuilt.picture().sameAs(before.picture()).shouldBeTrue()
    }

    @Test
    fun `a still light takes its new place if a visible page gets its saved state`() {
        setPowerSaveMode(true)
        val saved = SparseArray<Parcelable>()
        showPage(clockAt("15:20:00")).apply { id = testR.id.homeBackground }.saveHierarchyState(saved)
        val rebuilt = HomeBackgroundView(controller.get()).apply { id = testR.id.homeBackground }
        rebuilt.clock = clockAt("17:01:00")
        controller.get().setContentView(rebuilt)
        shadowOf(Looper.getMainLooper()).idle()

        rebuilt.restoreHierarchyState(saved)

        rebuilt.picture().sameAs(showLightAt(EVENING_AT_SAME_PLACE)).shouldBeTrue()
    }

    @Test
    fun `a hidden view rests until it is shown again`() {
        val view = showPage()

        view.isVisible = false
        view.moves().shouldBeFalse()

        view.isVisible = true
        view.moves().shouldBeTrue()
    }

    @Test
    fun `a page in the background rests`() {
        val view = showPage()

        hidePage()

        view.moves().shouldBeFalse()
    }

    @Test
    fun `the light stands still while animations are off`() {
        ShadowUiAutomation.setAnimationScaleCompat(0f)

        showPage().moves().shouldBeFalse()
    }

    @Test
    fun `the light stands still in power saving mode and moves again after it`() {
        val view = showPage()

        setPowerSaveMode(true)
        view.moves().shouldBeFalse()

        setPowerSaveMode(false)
        view.moves().shouldBeTrue()
    }

    @Test
    fun `a still light keeps its place if the view is drawn again`() {
        setPowerSaveMode(true)
        val clock = SettableClock(Instant.parse("2026-12-30T12:00:00Z"))
        val view = showPage(clock)
        val before = view.picture()

        clock.now = Instant.parse("2026-12-30T12:00:02Z")
        view.invalidate()

        view.picture().sameAs(before).shouldBeTrue()
    }

    @Test
    fun `the light goes on from its place after the power saving mode`() {
        val view = showPage()
        val before = view.picture()

        setPowerSaveMode(true)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        view.picture().sameAs(before).shouldBeTrue()

        setPowerSaveMode(false)
        view.picture().sameAs(before).shouldBeTrue()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        view.picture().strongestDifferenceTo(showLightAt("12:00:05")) shouldBeLessThanOrEqual 2
    }

    @Test
    fun `the light stands still on a device with little memory`() {
        shadowOf(controller.get().getSystemService(ActivityManager::class.java)).setIsLowRamDevice(true)

        showPage().moves().shouldBeFalse()
    }

    @Test
    fun `the light stands still without an activity service`() {
        val activity: Activity = controller.setup().track(destroyActivities).get()
        val previewContext =
            object : ContextWrapper(activity) {
                override fun getSystemService(name: String): Any? = if (name == ACTIVITY_SERVICE) null else super.getSystemService(name)
            }
        val view = HomeBackgroundView(previewContext).also { it.clock = clockAt("12:00:00") }

        activity.setContentView(view)

        view.moves().shouldBeFalse()
        view.picture().getPixel(WIDTH / 2, HEIGHT / 10) shouldNotBe Color.WHITE
    }

    @Test
    fun `the light fills the page behind bars at the side`() {
        val activity: Activity = controller.setup().track(destroyActivities).get()
        activity.setContentView(testR.layout.test_home_page)
        val page = activity.findViewById<ToolbarLayout>(testR.id.page)
        val view = activity.findViewById<HomeBackgroundView>(testR.id.homeBackground)
        shadowOf(Looper.getMainLooper()).idle()
        val sideBars = Insets.of(80, 0, 40, 0)

        ViewCompat.dispatchApplyWindowInsets(
            page,
            WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.navigationBars(), sideBars).build(),
        )
        // Idling would let the page ask for the real insets of the window again.
        page.measure(makeMeasureSpec(page.width, EXACTLY), makeMeasureSpec(page.height, EXACTLY))
        page.layout(0, 0, page.width, page.height)

        page.paddingLeft shouldBe 80
        view.bounds() shouldBe Rect(0, 0, page.width, page.height)
    }

    @Test
    fun `the light keeps its size above an open keyboard and is drawn behind it`() {
        val activity: Activity = controller.setup().track(destroyActivities).get()
        val page = FrameLayout(activity)
        val view = HomeBackgroundView(activity).also { it.clock = clockAt("19:00:00") }
        page.addView(view)
        activity.setContentView(page)
        shadowOf(Looper.getMainLooper()).idle()
        val before = createBitmap(page.width, page.height).also { page.draw(Canvas(it)) }

        page.setPadding(0, 0, 0, page.height / 2)
        shadowOf(Looper.getMainLooper()).idle()

        view.bounds() shouldBe Rect(0, 0, page.width, page.height)
        createBitmap(page.width, page.height).also { page.draw(Canvas(it)) }.sameAs(before).shouldBeTrue()
    }

    @Test
    fun `a screen reader skips the light`() {
        showPage().importantForAccessibility shouldBe View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun View.smallPicture(): Bitmap = smallPicture { draw(it) }

    /** The light of [dayLight] alone at [time], on the page of this view at the density of [MONITOR]. */
    private fun View.smallPictureOf(
        dayLight: DayLight,
        time: String,
    ): Bitmap {
        val primary = MaterialColors.getColor(this, appcompatR.attr.colorPrimary)
        val painter = DayLightPainter(primary, dayLight.alone(), night = false)
        return smallPicture { painter.draw(it, LightPage(width, height, density = 0.75f), clockAt(time).millis()) }
    }

    private fun View.smallPicture(drawLight: (Canvas) -> Unit): Bitmap =
        createBitmap(width / 10, height / 10).applyCanvas {
            drawColor(Color.WHITE)
            scale(0.1f, 0.1f)
            drawLight(this)
        }

    private fun showLightAt(time: String): Bitmap = HomeBackgroundView(controller.get()).also { it.clock = clockAt(time) }.picture()

    /** The largest difference of one color channel of one pixel, in steps of 255. */
    private fun Bitmap.strongestDifferenceTo(other: Bitmap): Int =
        (0 until width * height).maxOf {
            val mine = getPixel(it % width, it / width)
            val theirs = other.getPixel(it % width, it / width)
            maxOf(
                abs(Color.red(mine) - Color.red(theirs)),
                abs(Color.green(mine) - Color.green(theirs)),
                abs(Color.blue(mine) - Color.blue(theirs)),
            )
        }

    /** The difference to the most similar light within a second of [time], as the test clock also runs while a picture is drawn. */
    private fun Bitmap.differenceToLightAround(time: String): Int =
        (-1000L..1000L step 50).minOf { millis ->
            val clock = Clock.offset(clockAt(time), Duration.ofMillis(millis))
            strongestDifferenceTo(HomeBackgroundView(controller.get()).also { it.clock = clock }.picture())
        }

    /** The strongest difference between two pictures that follow each other. */
    private fun HomeBackgroundView.strongestStepIn(seconds: Int): Int {
        val end = SystemClock.uptimeMillis() + seconds * 1000
        var last = picture()
        var strongest = 0
        while (SystemClock.uptimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            if (isDirty) {
                val next = picture()
                strongest = maxOf(strongest, next.strongestDifferenceTo(last))
                last = next
            }
        }
        return strongest
    }

    private fun HomeBackgroundView.picturesInASecond(): Int {
        picture()
        return (1..1000).count {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
            isDirty.also { isDue -> if (isDue) picture() }
        }
    }

    private fun View.bounds() = Rect(left, top, right, bottom)

    private fun setPowerSaveMode(on: Boolean) {
        val activity = controller.get()
        shadowOf(activity.getSystemService(PowerManager::class.java)).setIsPowerSaveMode(on)
        activity.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        shadowOf(Looper.getMainLooper()).idle()
    }
}

private fun clockAt(time: String): Clock = Clock.fixed(Instant.parse("2026-12-30T${time}Z"), ZoneOffset.UTC)

private class SettableClock(
    var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)

    override fun instant(): Instant = now
}
