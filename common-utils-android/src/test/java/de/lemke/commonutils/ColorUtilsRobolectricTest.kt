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

import android.content.Context
import android.content.DialogInterface
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.createBitmap
import androidx.core.view.children
import androidx.picker.R
import androidx.picker3.app.SeslColorPickerDialog
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.lemke.commonutils.ui.utils.bindColorSwatch
import de.lemke.commonutils.ui.utils.showColorPickerOnce
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import dev.oneuiproject.oneui.design.R as designR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ColorUtilsRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @get:Rule
    val drainMainLooper = DrainMainLooperRule()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun activity(): AppCompatActivity =
        Robolectric
            .buildActivity(AppCompatActivity::class.java)
            .setup()
            .track(destroyActivities)
            .get()

    @Test
    fun `bindColorSwatch just below the luminance threshold uses white text`() {
        // rgb(117,117,117): relative luminance 0.177888..., just under sqrt(1.05*0.05)-0.05
        val button = Button(ctx)
        button.bindColorSwatch(Color.rgb(117, 117, 117))
        button.currentTextColor shouldBe Color.WHITE
    }

    @Test
    fun `bindColorSwatch just above the luminance threshold uses black text`() {
        // rgb(118,118,118): relative luminance 0.181164..., just over sqrt(1.05*0.05)-0.05
        val button = Button(ctx)
        button.bindColorSwatch(Color.rgb(118, 118, 118))
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch of 808080 uses black text`() {
        val button = Button(ctx)
        button.bindColorSwatch(0xFF808080.toInt())
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch of black uses white text`() {
        val button = Button(ctx)
        button.bindColorSwatch(Color.BLACK)
        button.currentTextColor shouldBe Color.WHITE
    }

    @Test
    fun `bindColorSwatch of white uses black text`() {
        val button = Button(ctx)
        button.bindColorSwatch(Color.WHITE)
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch of a transparent color measures the window background alone`() {
        val button = Button(ContextThemeWrapper(ctx, android.R.style.Theme_Light))
        button.bindColorSwatch(Color.TRANSPARENT)
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch enabled tints background and sets contrasting text color`() {
        val button = Button(ctx)
        button.bindColorSwatch(Color.RED)
        button.isEnabled.shouldBeTrue()
        button.backgroundTintList?.defaultColor shouldBe Color.RED
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch with translucent color under a light theme measures contrast against the light window background`() {
        val button = Button(ContextThemeWrapper(ctx, android.R.style.Theme_Light))
        button.bindColorSwatch(Color.argb(128, 0, 0, 0))
        button.currentTextColor shouldBe Color.BLACK
    }

    @Test
    fun `bindColorSwatch with translucent color under a dark theme measures contrast against the dark window background`() {
        val button = Button(ContextThemeWrapper(ctx, android.R.style.Theme))
        button.bindColorSwatch(Color.argb(128, 0, 0, 0))
        button.currentTextColor shouldBe Color.WHITE
    }

    private fun swatchButton() = Button(ContextThemeWrapper(ctx, designR.style.OneUITheme))

    private fun Button.disabledTint() = backgroundTintList?.getColorForState(intArrayOf(-android.R.attr.state_enabled), Color.TRANSPARENT)

    @Test
    @Config(qualifiers = "notnight")
    fun `bindColorSwatch disabled looks like a normal disabled button in light mode`() {
        val button = swatchButton()
        button.bindColorSwatch(Color.RED, enabled = false)
        button.isEnabled.shouldBeFalse()
        button.disabledTint() shouldBe 0x66E4E4E7
        button.currentTextColor shouldBe 0xFF8C8C8C.toInt()
    }

    @Test
    @Config(qualifiers = "night")
    fun `bindColorSwatch disabled looks like a normal disabled button in dark mode`() {
        val button = swatchButton()
        button.bindColorSwatch(Color.RED, enabled = false)
        button.disabledTint() shouldBe 0x663A3A3D
        button.currentTextColor shouldBe 0xFF999999.toInt()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `bindColorSwatch draws an outline that is paler on a disabled button`() {
        val button = swatchButton()
        button.layout(0, 0, 200, 60)

        button.bindColorSwatch(Color.WHITE)
        button.outlineColor() shouldBe 0xFF999999.toInt()

        button.bindColorSwatch(Color.WHITE, enabled = false)
        Color.alpha(button.outlineColor()) shouldBe 0x33
    }

    private fun Button.outlineColor(): Int {
        val outline = checkNotNull(foreground)
        outline.setBounds(0, 0, width, height)
        return createBitmap(width, height).also { outline.draw(Canvas(it)) }.getPixel(width / 2, 0)
    }

    @Test
    fun `showColorPickerOnce shows the color picker at the current color`() {
        val activity = activity()

        activity.showColorPickerOnce("picker", Color.RED, listOf(Color.RED, Color.BLUE)) {}.shouldBeTrue()

        val dialog = ShadowDialog.getLatestDialog().shouldBeInstanceOf<SeslColorPickerDialog>()
        dialog.isShowing.shouldBeTrue()
        dialog.colorPicker.recentColorInfo.currentColor shouldBe Color.RED
    }

    @Test
    fun `showColorPickerOnce offers the recent colors in the recent row`() {
        activity().showColorPickerOnce("picker", Color.RED, listOf(Color.RED, Color.BLUE, Color.GREEN)) {}

        val slots = ShadowDialog.getLatestDialog().findViewById<ViewGroup>(R.id.sesl_color_picker_used_color_item_list_layout)
        slots.children.count { !it.contentDescription.isNullOrEmpty() } shouldBe 3
    }

    @Test
    fun `showColorPickerOnce without recent colors leaves the recent row empty`() {
        activity().showColorPickerOnce("picker", Color.RED, emptyList()) {}

        val slots = ShadowDialog.getLatestDialog().findViewById<ViewGroup>(R.id.sesl_color_picker_used_color_item_list_layout)
        slots.children.count { !it.contentDescription.isNullOrEmpty() } shouldBe 0
    }

    @Test
    fun `showColorPickerOnce shows the transparency control`() {
        activity().showColorPickerOnce("picker", Color.RED, emptyList()) {}

        ShadowDialog.getLatestDialog().findViewById<View>(R.id.sesl_color_picker_opacity_seekbar).visibility shouldBe View.VISIBLE
    }

    @Test
    fun `showColorPickerOnce passes the confirmed color to onColorPicked`() {
        val activity = activity()
        val picked = mutableListOf<Int>()
        activity.showColorPickerOnce("picker", Color.GREEN, listOf(Color.GREEN)) { picked += it }

        (ShadowDialog.getLatestDialog() as SeslColorPickerDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        picked shouldContainExactly listOf(Color.GREEN)
    }

    @Test
    fun `showColorPickerOnce skips a second picker under the same tag while the first shows`() {
        val activity = activity()

        activity.showColorPickerOnce("picker", Color.RED, emptyList()) {}.shouldBeTrue()
        activity.showColorPickerOnce("picker", Color.BLUE, emptyList()) {}.shouldBeFalse()
        activity.showColorPickerOnce("otherPicker", Color.BLUE, emptyList()) {}.shouldBeTrue()

        ShadowDialog.getShownDialogs().size shouldBe 2
    }
}
