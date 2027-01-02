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
import android.app.SearchManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

/** Robolectric's `SearchManager` returns no `SearchableInfo`, so only a device parses the file. */
@LargeTest
@RunWith(AndroidJUnit4::class)
class SearchableInstrumentedTest {
    @Test
    fun searchableFile_startsTheSpeechRecognizerForVoiceSearch() {
        ActivityScenario.launch(SearchableTestActivity::class.java).use { scenario ->
            scenario.waitUntil { searchableInfo() != null }

            val searchable = scenario.read { it.searchableInfo() }.shouldNotBeNull()

            searchable.voiceSearchEnabled shouldBe true
            searchable.voiceSearchLaunchRecognizer shouldBe true
            searchable.voiceSearchLaunchWebSearch shouldBe false
        }
    }

    private fun Activity.searchableInfo() = getSystemService(SearchManager::class.java).getSearchableInfo(componentName)
}

class SearchableTestActivity : Activity()
