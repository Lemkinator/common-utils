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

import android.util.Xml
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PaletteMetadataTest {
    private fun read(xml: String) = Xml.newPullParser().apply { setInput(xml.reader()) }.readPaletteMetadata()

    @Test
    fun `reads the package and its colors in file order`() {
        read(
            """
            <AppMetaData TargetPackageName="com.example.app">
                <Group>
                    <Property UID="app-1" DestAttribName="primary_color" ValueRef="accent1_600" />
                    <Property UID="app-2" DestAttribName="background_color" ValueRef="neutral1_50" />
                </Group>
            </AppMetaData>
            """,
        ) shouldBe
            PaletteMetadata(
                targetPackage = "com.example.app",
                entries =
                    listOf(
                        PaletteEntry("app-1", "primary_color", "accent1_600"),
                        PaletteEntry("app-2", "background_color", "neutral1_50"),
                    ),
            )
    }

    @Test
    fun `names the attribute that an entry lacks`() {
        val error =
            shouldThrow<IllegalStateException> { read("""<AppMetaData TargetPackageName="a"><Property UID="app-1" /></AppMetaData>""") }

        error.message shouldBe "DestAttribName is missing"
    }
}
