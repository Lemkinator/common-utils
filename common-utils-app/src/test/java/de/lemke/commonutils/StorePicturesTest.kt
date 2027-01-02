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

import android.content.ComponentName
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StorePicturesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val started = mutableListOf<Pair<String, String>>()
    private val pages = mutableListOf<ScrollView>()
    private val rows = mutableListOf<HorizontalScrollView>()

    @Before
    fun addActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, NoActionBarTestActivity::class.java))
    }

    private fun capture() =
        captureEachLanguage("type/01_page", listOf("en", "de"), folder.root.path) { language ->
            ActivityScenario.launch(NoActionBarTestActivity::class.java).onActivity { activity ->
                started += language to
                    activity.resources.configuration.locales[0]
                        .language
                val page = ScrollView(activity)
                val row = HorizontalScrollView(activity)
                row.addView(RecyclerView(activity))
                page.addView(row)
                pages += page
                rows += row
                activity.setContentView(page)
            }
        }

    private fun sizeOf(language: String): Pair<Int, Int> {
        val picture = BitmapFactory.decodeFile(File(folder.root, "$language/type/01_page.png").path)
        return picture.width to picture.height
    }

    @Test
    @Config(qualifiers = StoreScreen.PHONE)
    fun `each language gets its own phone picture without scroll bars`() {
        capture()

        started shouldBe listOf("en" to "en", "de" to "de")
        listOf("en", "de").map(::sizeOf) shouldBe listOf(1080 to 1920, 1080 to 1920)
        pages.map { it.isVerticalScrollBarEnabled } shouldBe listOf(false, false)
        rows.map { it.isHorizontalScrollBarEnabled } shouldBe listOf(false, false)
    }

    @Test
    @Config(qualifiers = StoreScreen.TABLET)
    fun `a tablet picture is wide`() {
        capture()

        sizeOf("en") shouldBe (2560 to 1440)
    }

    @Test
    @Config(qualifiers = StoreScreen.TABLET_PORTRAIT)
    fun `an upright tablet picture is high`() {
        capture()

        sizeOf("en") shouldBe (1440 to 2560)
    }
}
