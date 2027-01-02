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

import android.view.View
import android.view.ViewGroup
import androidx.core.view.descendants
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.RuntimeEnvironment

/**
 * Starts a screen with [launch] in each of [languages] and writes it, without scroll bars, to `<folder>/<language>/<picture>.png`.
 * The plugin `android-app` declares the default [folder] as output of `testReleaseUnitTest`. [launch] gets the language.
 */
@OptIn(ExperimentalRoborazziApi::class)
public fun captureEachLanguage(
    picture: String,
    languages: List<String>,
    folder: String = "build/store",
    launch: (language: String) -> ActivityScenario<*>,
) {
    languages.forEach { language ->
        RuntimeEnvironment.setQualifiers("+$language")
        launch(language).use {
            idleMainLooper()
            onView(isRoot()).check { root, _ -> root.hideScrollBars() }
            onView(isRoot()).captureRoboImage("$folder/$language/$picture.png", RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
    }
}

private fun View.hideScrollBars() {
    (this as ViewGroup).descendants.forEach {
        it.isVerticalScrollBarEnabled = false
        it.isHorizontalScrollBarEnabled = false
        if (it is RecyclerView) it.seslSetFastScrollerEnabled(false)
    }
}
