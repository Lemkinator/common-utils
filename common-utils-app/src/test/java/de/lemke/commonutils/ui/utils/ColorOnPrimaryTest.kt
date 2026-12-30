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

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.annotation.IdRes
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.color.MaterialColors
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.R
import de.lemke.commonutils.track
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import de.lemke.commonutils.test.R as testR

private const val EXTRA_THEMES = "themes"
private const val LIGHT_TEXT = 0xFFFAFAFA.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

open class PrimaryButtonTestActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        checkNotNull(intent.getIntArrayExtra(EXTRA_THEMES)).forEach { theme.applyStyle(it, true) }
        super.onCreate(savedInstanceState)
        setContentView(testR.layout.test_primary_button)
    }
}

class DesignLibraryThemeTestActivity : PrimaryButtonTestActivity()

class PlatformThemeTestActivity : Activity()

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ColorOnPrimaryTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    /** Unlike the system, Robolectric creates a provider only when a test reads it. */
    @Before
    fun startCheck() {
        Robolectric.setupContentProvider(ColorOnPrimaryProvider::class.java)
    }

    private fun launch(
        activityClass: Class<out PrimaryButtonTestActivity>,
        @StyleRes vararg themes: Int,
    ): Activity {
        val intent = Intent(ApplicationProvider.getApplicationContext(), activityClass).putExtra(EXTRA_THEMES, themes)
        return Robolectric
            .buildActivity(activityClass, intent)
            .setup()
            .track(destroyActivities)
            .get()
    }

    private fun Activity.textColorOf(
        @IdRes buttonId: Int,
    ): Int = findViewById<Button>(buttonId).currentTextColor

    private fun buttonTextColor(
        @StyleRes vararg themes: Int,
    ): Int = launch(PrimaryButtonTestActivity::class.java, *themes).textColorOf(testR.id.testPrimaryButton)

    private fun assertTextColors(vararg expected: Triple<String, Int, Int>) =
        expected.forEach { (name, primary, text) ->
            withClue(name) { buttonTextColor(primary) shouldBe text }
        }

    @Test
    @Config(qualifiers = "notnight")
    fun `the text on the light tones of the apps is light`() =
        assertTextColors(
            Triple("berry", testR.style.TestPrimary_BerryLight, LIGHT_TEXT),
            Triple("teal", testR.style.TestPrimary_TealLight, LIGHT_TEXT),
            Triple("violet", testR.style.TestPrimary_VioletLight, LIGHT_TEXT),
        )

    @Test
    @Config(qualifiers = "night")
    fun `the text on the dark tones of the apps is black`() =
        assertTextColors(
            Triple("berry", testR.style.TestPrimary_BerryDark, BLACK),
            Triple("teal", testR.style.TestPrimary_TealDark, BLACK),
            Triple("violet", testR.style.TestPrimary_VioletDark, BLACK),
        )

    @Test
    @Config(qualifiers = "notnight")
    fun `the text on a pale palette color is black in light mode too`() =
        assertTextColors(Triple("palette", testR.style.TestPrimary_PaletteLight, BLACK))

    @Test
    fun `the text is pure white where the light text of the design library has too little contrast`() =
        assertTextColors(Triple("gray", testR.style.TestPrimary_MiddleGray, WHITE))

    @Test
    @Config(qualifiers = "notnight")
    fun `the text on the default blue stays as it is in light mode`() {
        buttonTextColor() shouldBe LIGHT_TEXT
    }

    @Test
    @Config(qualifiers = "night")
    fun `the text on the default blue stays as it is in dark mode`() {
        buttonTextColor() shouldBe LIGHT_TEXT
    }

    @Test
    fun `a theme without the attribute gets a readable color`() {
        val activity = launch(DesignLibraryThemeTestActivity::class.java, testR.style.TestPrimary_BerryDark)

        activity.textColorOf(testR.id.testPrimaryButton) shouldBe BLACK
    }

    @Test
    fun `an activity without a primary color of AppCompat starts unchanged`() {
        val activity =
            Robolectric
                .buildActivity(PlatformThemeTestActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()

        MaterialColors.getColorOrNull(activity, R.attr.commonutilsColorOnPrimary) shouldBe null
    }

    @Test
    fun `the provider that starts the check holds no data`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = "content://${context.packageName}.commonutils.color-on-primary".toUri()
        val resolver = context.contentResolver

        resolver.query(uri, null, null, null, null) shouldBe null
        resolver.getType(uri) shouldBe null
        resolver.insert(uri, ContentValues()) shouldBe null
        resolver.update(uri, ContentValues(), null, null) shouldBe 0
        resolver.delete(uri, null, null) shouldBe 0
    }

    @Test
    fun `a primary button in a layout of the design library takes the same color`() {
        val activity = launch(PrimaryButtonTestActivity::class.java, testR.style.TestPrimary_BerryDark)

        activity.textColorOf(testR.id.testDesignLibraryButton) shouldBe BLACK
    }
}
