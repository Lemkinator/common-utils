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

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Looper
import android.view.View
import androidx.appcompat.widget.SearchView
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.LatchTestActivity
import de.lemke.commonutils.track
import dev.oneuiproject.oneui.layout.ToolbarLayout
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.appcompat.R as appcompatR
import dev.oneuiproject.oneui.design.R as designR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchViewUtilsTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private val page by lazy {
        val activity =
            Robolectric
                .buildActivity(LatchTestActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        ToolbarLayout(activity, null).also(activity::setContentView)
    }

    private lateinit var opened: SearchView

    private var onOpen: (SearchView) -> Unit = {}

    private val listener =
        object : ToolbarLayout.SearchModeListener {
            override fun onSearchModeToggle(
                searchView: SearchView,
                isActive: Boolean,
            ) {
                opened = searchView
                if (isActive) onOpen(searchView)
            }

            override fun onQueryTextSubmit(query: String?): Boolean = true

            override fun onQueryTextChange(newText: String?): Boolean = true
        }

    private fun openSearch(): SearchView {
        page.startSearchMode(listener)
        shadowOf(Looper.getMainLooper()).idle()
        return opened
    }

    private fun SearchView.plateColor(): String = findViewById<View>(appcompatR.id.search_plate).background.colorInTheMiddle()

    private fun Drawable.colorInTheMiddle(): String {
        val picture = createBitmap(100, 100)
        setBounds(0, 0, 100, 100)
        draw(Canvas(picture))
        return "%08x".format(picture.getPixel(50, 50))
    }

    @Test
    @Config(qualifiers = "desk-night")
    fun `the search field is dark gray in dark mode with a color palette`() {
        val searchView = openSearch()
        searchView.plateColor() shouldBe "fffcfcfc"

        searchView.useSolidSearchPlate()

        searchView.plateColor() shouldBe "ff3a3a3d"
    }

    @Test
    @Config(qualifiers = "desk-night")
    fun `the search field stays dark gray when set as the search opens`() {
        onOpen = { it.useSolidSearchPlate() }

        val searchView = openSearch()

        searchView.plateColor() shouldBe "ff3a3a3d"
    }

    @Test
    @Config(qualifiers = "desk-notnight")
    fun `the search field is white in light mode with a color palette`() {
        val searchView = openSearch()

        searchView.useSolidSearchPlate()

        searchView.plateColor() shouldBe "fffcfcff"
    }

    @Test
    @Config(qualifiers = "night")
    fun `the search field keeps its color without a color palette`() {
        val searchView = openSearch()
        searchView.plateColor() shouldBe "ff3a3a3d"

        searchView.useSolidSearchPlate()

        searchView.plateColor() shouldBe "ff3a3a3d"
    }

    @Test
    fun `a search field with an own background keeps it`() {
        val searchView = openSearch()
        searchView.background = ColorDrawable(Color.TRANSPARENT)

        searchView.useSolidSearchPlate()

        searchView.plateColor() shouldBe "00000000"
    }

    @Test
    @Config(qualifiers = "desk-night")
    fun `the search pill is opaque in dark mode with a color palette`() {
        page.showHomeSearchView(listener)
        shadowOf(Looper.getMainLooper()).idle()

        val pill = page.findViewById<View>(designR.id.oui_des_home_search_view_container)
        pill.background.colorInTheMiddle() shouldBe "ff3a3a3d"
    }
}
