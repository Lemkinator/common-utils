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

import android.app.Application
import android.content.DialogInterface.BUTTON_POSITIVE
import android.content.Intent
import android.os.Looper
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.DrainMainLooperRule
import de.lemke.commonutils.R
import de.lemke.commonutils.assertLastRowAboveNavigationBar
import de.lemke.commonutils.databinding.ItemLibraryCommonUtilsBinding
import de.lemke.commonutils.idleMainLooper
import de.lemke.commonutils.showNavigationBar
import de.lemke.commonutils.track
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import androidx.appcompat.R as appcompatR
import dev.oneuiproject.oneui.design.R as designR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "h2000dp")
class CommonUtilsLibsActivityTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @get:Rule
    val drainMainLooper = DrainMainLooperRule()

    private val application: Application get() = ApplicationProvider.getApplicationContext()

    private fun launch(): ActivityController<CommonUtilsLibsActivity> =
        Robolectric
            .buildActivity(CommonUtilsLibsActivity::class.java)
            .setup()
            .track(destroyActivities)
            .also { idleMainLooper() }

    private val CommonUtilsLibsActivity.list: RecyclerView get() = findViewById(R.id.libraries)

    private val CommonUtilsLibsActivity.rows: List<ItemLibraryCommonUtilsBinding>
        get() = list.children.map { ItemLibraryCommonUtilsBinding.bind(it) }.toList()

    private fun CommonUtilsLibsActivity.row(name: String): ItemLibraryCommonUtilsBinding = rows.first { it.libraryName.text == name }

    private fun CommonUtilsLibsActivity.open(name: String): AlertDialog {
        row(name).root.performClick()
        idleMainLooper()
        return ShadowDialog.getLatestDialog() as AlertDialog
    }

    private val AlertDialog.title: String get() = findViewById<TextView>(appcompatR.id.alertTitle)!!.text.toString()

    private fun AlertDialog.text(id: Int): String = findViewById<TextView>(id)!!.text.toString()

    private val AlertDialog.scroll: NestedScrollView
        get() = findViewById(R.id.library_scroll)!!

    private val linkIds =
        listOf(R.id.library_source, R.id.library_website, R.id.library_sponsor, R.id.library_view_license)

    /** The address a tap on the link [id] opens; the activity pauses and resumes as it does around a browser. */
    private fun ActivityController<CommonUtilsLibsActivity>.follow(
        dialog: AlertDialog,
        id: Int,
    ): String? {
        dialog.findViewById<Button>(id)!!.performClick()
        pause().resume()
        idleMainLooper()
        val intent = shadowOf(application).nextStartedActivity
        intent.action shouldBe Intent.ACTION_VIEW
        return intent.dataString
    }

    @Test
    fun `lists every library of the licence file by name`() {
        val activity = launch().get()

        activity.list.adapter!!.itemCount shouldBe 9
        activity.rows
            .first()
            .libraryName.text
            .toString() shouldBe "Fixture Annotations"
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun `the last library ends above the navigation bar`() {
        val activity = launch().get()

        activity.showNavigationBar()

        activity.assertLastRowAboveNavigationBar(activity.list)
    }

    @Test
    fun `row shows author, description, version and licences`() {
        val row = launch().get().row("Fixture Dual Licensed")

        row.libraryAuthor.text.toString() shouldBe "Sample Labs"
        row.libraryDescription.text.toString() shouldBe "Dual licensed entry for the fixture library list."
        row.librarySummary.text.toString() shouldBe "1.5.0 · Apache License 2.0 · MIT License"
    }

    @Test
    fun `row hides the lines a library has no text for`() {
        val row = launch().get().row("Fixture Bare")

        row.librarySummary.text.toString() shouldBe "0.1.0 · MIT License"
        row.libraryAuthor.isVisible.shouldBeFalse()
        row.libraryDescription.isVisible.shouldBeFalse()
    }

    @Test
    fun `tap opens the description and the licence texts of the library`() {
        val dialog = launch().get().open("Fixture Dual Licensed")

        dialog.title shouldBe "Fixture Dual Licensed"
        dialog.text(R.id.library_description) shouldBe "Dual licensed entry for the fixture library list."
        dialog.text(R.id.library_licence_text) shouldBe "Apache License 2.0 fixture text.\n\nMIT License fixture text."
    }

    @Test
    fun `links open source, website, sponsor and licence`() {
        val controller = launch()
        val dialog = controller.get().open("Fixture Dual Licensed")

        linkIds.map { controller.follow(dialog, it) } shouldBe
            listOf(
                "https://github.com/fixture/dual",
                "https://example.com/fixture-dual",
                "https://github.com/sponsors/example",
                "https://spdx.org/licenses/Apache-2.0.html",
            )
        dialog.isShowing.shouldBeTrue()
    }

    @Test
    fun `links are buttons of at least 48 dp`() {
        val activity = launch().get()
        val dialog = activity.open("Fixture Dual Licensed")
        val minHeight = (48 * activity.resources.displayMetrics.density).toInt()

        linkIds.forEach { id ->
            val link = dialog.findViewById<Button>(id)!!
            link.accessibilityClassName.toString() shouldBe "android.widget.Button"
            link.isFocusable.shouldBeTrue()
            link.height shouldBeGreaterThanOrEqual minHeight
        }
    }

    @Test
    fun `detail of a library without addresses offers the licence only`() {
        val controller = launch()
        val dialog = controller.get().open("Fixture Bare")

        linkIds.filter { dialog.findViewById<Button>(it)!!.isVisible } shouldBe listOf(R.id.library_view_license)
        controller.follow(dialog, R.id.library_view_license) shouldBe "https://spdx.org/licenses/MIT.html"
    }

    @Test
    fun `detail of a library without a licence and with blank addresses shows the title only`() {
        val dialog = launch().get().open("Fixture Unlicensed")

        linkIds.filter { dialog.findViewById<Button>(it)!!.isVisible } shouldBe emptyList()
        dialog.findViewById<TextView>(R.id.library_licence_text)!!.isVisible.shouldBeFalse()
        dialog.title shouldBe "Fixture Unlicensed"
    }

    @Test
    fun `two fast taps show one dialog`() {
        val activity = launch().get()
        val row = activity.row("Fixture Dual Licensed")

        row.root.performClick()
        row.root.performClick()
        idleMainLooper()

        ShadowDialog.getShownDialogs() shouldHaveSize 1
        activity.supportFragmentManager.fragments.filterIsInstance<DialogFragment>() shouldHaveSize 1
    }

    @Test
    fun `OK closes the dialog`() {
        val dialog = launch().get().open("Fixture Dual Licensed")
        val ok = dialog.getButton(BUTTON_POSITIVE)
        ok.text.toString() shouldBe "Ok"

        ok.performClick()
        idleMainLooper()

        dialog.isShowing.shouldBeFalse()
    }

    @Test
    fun `dialog survives a recreation`() {
        val controller = launch()
        controller.get().open("Fixture Dual Licensed")

        controller.recreate()
        idleMainLooper()

        val restored = ShadowDialog.getLatestDialog() as AlertDialog
        restored.isShowing.shouldBeTrue()
        restored.title shouldBe "Fixture Dual Licensed"
    }

    @Test
    @Config(qualifiers = "h400dp")
    fun `scroll position survives a recreation`() {
        val controller = launch()
        (controller.get().list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(3, 0)
        idleMainLooper()

        controller.recreate()
        idleMainLooper()

        (controller.get().list.layoutManager as LinearLayoutManager).findFirstVisibleItemPosition() shouldBe 3
    }

    @Test
    fun `a dialog for a library the list no longer holds closes itself`() {
        val activity = launch().get()

        LibraryDetailFragment.showOnce(activity.supportFragmentManager, "org.example.fixture:removed")
        idleMainLooper()

        activity.supportFragmentManager.fragments.filterIsInstance<DialogFragment>() shouldBe emptyList()
        ShadowDialog.getLatestDialog().isShowing.shouldBeFalse()
    }

    @Test
    @Config(qualifiers = "h400dp")
    fun `dialog keeps its scroll position across a recreation`() {
        val controller = launch()
        LibraryDetailFragment.showOnce(controller.get().supportFragmentManager, "org.example.fixture:b-dual")
        idleMainLooper()
        (ShadowDialog.getLatestDialog() as AlertDialog).scroll.scrollTo(0, 20)

        controller.recreate()
        idleMainLooper()

        (ShadowDialog.getLatestDialog() as AlertDialog).scroll.scrollY shouldBe 20
    }

    @Test
    fun `back arrow finishes the activity`() {
        val activity = launch().get()
        val toolbar = activity.findViewById<Toolbar>(designR.id.toolbarlayout_main_toolbar)

        toolbar.children
            .filterIsInstance<ImageButton>()
            .first()
            .performClick()
        shadowOf(Looper.getMainLooper()).idle()

        activity.isFinishing.shouldBeTrue()
    }

    @Test
    fun `resting screen has no enabled back callback`() {
        launch().get().onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
    }
}
