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
import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TARGET = "de.lemke.commonutils.TargetActivity"

class TargetActivity : Activity()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LaunchAssertionsRobolectricTest {
    private val plainOptions: Bundle = ActivityOptions.makeBasic().toBundle()

    private fun launch(vararg flags: Int) =
        Intent().setClassName("de.lemke.commonutils", TARGET).also { intent -> flags.forEach(intent::addFlags) }

    @Test
    fun `a single-top launch with plain options is a pop-over`() {
        launch(Intent.FLAG_ACTIVITY_SINGLE_TOP).shouldBePopOverTo(TargetActivity::class.java, plainOptions)
    }

    @Test
    fun `a pop-over of another class fails and names both classes`() {
        val error =
            shouldThrow<AssertionError> {
                launch(Intent.FLAG_ACTIVITY_SINGLE_TOP).shouldBePopOverTo(Activity::class.java, plainOptions)
            }

        error.message shouldContain "<android.app.Activity>"
        error.message shouldContain "<$TARGET>"
    }

    @Test
    fun `a launch without the single-top flag is a pop-over from a pop-over`() {
        launch().shouldBePopOverFromPopOverTo(TargetActivity::class.java, plainOptions)
    }

    @Test
    fun `a pop-over from a pop-over that carries the single-top flag fails`() {
        val error =
            shouldThrow<AssertionError> {
                launch(Intent.FLAG_ACTIVITY_SINGLE_TOP).shouldBePopOverFromPopOverTo(TargetActivity::class.java, plainOptions)
            }

        error.message shouldContain "without single-top"
    }

    @Test
    fun `a pop-over without the single-top flag fails`() {
        val error = shouldThrow<AssertionError> { launch().shouldBePopOverTo(TargetActivity::class.java, plainOptions) }

        error.message shouldContain "single-top"
    }

    @Test
    fun `a pop-over without options fails`() {
        val error =
            shouldThrow<AssertionError> {
                launch(Intent.FLAG_ACTIVITY_SINGLE_TOP).shouldBePopOverTo(TargetActivity::class.java, null)
            }

        error.message shouldContain "with plain activity options but options were null"
    }

    @Test
    fun `a launch without flags and options is a plain start`() {
        launch().shouldBePlainStartTo(TargetActivity::class.java, null)
    }

    @Test
    fun `a plain start that carries the single-top flag fails`() {
        val error =
            shouldThrow<AssertionError> {
                launch(Intent.FLAG_ACTIVITY_SINGLE_TOP).shouldBePlainStartTo(TargetActivity::class.java, null)
            }

        error.message shouldContain "without single-top"
    }

    @Test
    fun `a plain start with options fails`() {
        val error = shouldThrow<AssertionError> { launch().shouldBePlainStartTo(TargetActivity::class.java, plainOptions) }

        error.message shouldContain "without activity options but options were"
    }

    @Test
    fun `a plain start of another class fails and names both classes`() {
        val error = shouldThrow<AssertionError> { launch().shouldBePlainStartTo(Activity::class.java, null) }

        error.message shouldContain "<android.app.Activity>"
        error.message shouldContain "<$TARGET>"
    }
}
