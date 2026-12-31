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

import androidx.appcompat.widget.SearchView
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.oneuiproject.oneui.layout.ToolbarLayout
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class HomeSearchPillTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private val activity = Robolectric.buildActivity(NoActionBarTestActivity::class.java)

    private fun showPage(): ToolbarLayout {
        val page = activity.setup().track(destroyActivities).get()
        return ToolbarLayout(page, null).also {
            page.setContentView(it)
            idleMainLooper()
        }
    }

    @Test
    fun `a tap on the pill starts the search`() {
        val layout = showPage()
        layout.showHomeSearchView(IgnoreSearch)
        idleMainLooper()

        activity.get().tapHomeSearchPill()
        idleMainLooper()

        layout.isSearchMode.shouldBeTrue()
    }

    @Test
    fun `a page without a pill fails with the reason`() {
        showPage()

        shouldThrow<IllegalStateException> { activity.get().tapHomeSearchPill() }.message shouldBe "The page has no search pill"
    }

    @Test
    fun `a hidden pill fails with the reason`() {
        showPage().apply {
            showHomeSearchView(IgnoreSearch)
            hideHomeSearchView()
        }

        shouldThrow<IllegalStateException> { activity.get().tapHomeSearchPill() }.message shouldBe "The search pill is hidden"
    }
}

private object IgnoreSearch : ToolbarLayout.SearchModeListener {
    override fun onSearchModeToggle(
        searchView: SearchView,
        isActive: Boolean,
    ) = Unit

    override fun onQueryTextSubmit(query: String?): Boolean = true

    override fun onQueryTextChange(newText: String?): Boolean = true
}
