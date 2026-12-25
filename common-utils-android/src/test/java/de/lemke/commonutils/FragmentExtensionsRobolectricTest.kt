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

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Looper
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import de.lemke.commonutils.android.R
import de.lemke.commonutils.ui.utils.BitmapSaveResult
import de.lemke.commonutils.ui.utils.LaunchOutcome
import de.lemke.commonutils.ui.utils.copyToClipboard
import de.lemke.commonutils.ui.utils.createBitmapClip
import de.lemke.commonutils.ui.utils.exportBitmap
import de.lemke.commonutils.ui.utils.launchCreateDocument
import de.lemke.commonutils.ui.utils.openApp
import de.lemke.commonutils.ui.utils.openAppLocaleSettings
import de.lemke.commonutils.ui.utils.openURL
import de.lemke.commonutils.ui.utils.sendEmailBugReport
import de.lemke.commonutils.ui.utils.shareApp
import de.lemke.commonutils.ui.utils.shareText
import de.lemke.commonutils.ui.utils.startActivityForOutcome
import de.lemke.commonutils.ui.utils.toast
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** Tests that Fragment overloads correctly delegate to their Context counterparts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FragmentExtensionsRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    private lateinit var fragment: Fragment

    @Before
    fun setUp() {
        val activity =
            Robolectric
                .buildActivity(AppCompatActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        fragment = Fragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(fragment, "testFrag")
            .commitNow()
    }

    // ── ToastUtils Fragment overloads ──────────────────────────────────────────

    @Test
    fun `Fragment toast(String) shows toast`() {
        fragment.toast("Fragment toast msg")
        ShadowToast.getTextOfLatestToast() shouldBe "Fragment toast msg"
    }

    @Test
    fun `Fragment toast(StringRes) shows toast`() {
        fragment.toast(R.string.commonutils_copied_to_clipboard)
        // Just verify it doesn't crash; ShadowToast records count.
        ShadowToast.shownToastCount() shouldBe 1
    }

    // ── URLUtils Fragment overload ─────────────────────────────────────────────

    @Test
    fun `Fragment openURL null returns Failed`() {
        fragment.openURL(null) shouldBe LaunchOutcome.Failed
    }

    @Test
    fun `Fragment openURL blank returns Failed`() {
        fragment.openURL("") shouldBe LaunchOutcome.Failed
    }

    @Test
    fun `Fragment openURL valid delegates to Context openURL`() {
        fragment.openURL("https://example.com") shouldBe LaunchOutcome.Started
    }

    // ── EmailUtils Fragment overload ───────────────────────────────────────────

    @Test
    fun `Fragment sendEmailBugReport fires ACTION_SENDTO intent`() {
        fragment.sendEmailBugReport("bug@example.com", "Bug Subject")
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity.action shouldBe Intent.ACTION_SENDTO
    }

    // ── OpenUtils Fragment overloads ───────────────────────────────────────────

    @Test
    fun `Fragment openApp tryLocalFirst-false fires store intent`() {
        fragment.openApp("com.example.test", tryLocalFirst = false) shouldBe LaunchOutcome.Started
    }

    @Test
    fun `Fragment openApp tryLocalFirst-true with unknown package falls back to store`() {
        fragment.openApp("com.example.notinstalled", tryLocalFirst = true) shouldBe LaunchOutcome.Started
    }

    // ── SharingUtils Fragment overloads ───────────────────────────────────────

    @Test
    fun `Fragment shareApp delegates to Context shareApp`() {
        fragment.shareApp() shouldBe LaunchOutcome.Started
    }

    @Test
    fun `Fragment shareText delegates to Context shareText`() {
        fragment.shareText("hello", "title") shouldBe LaunchOutcome.Started
    }

    @Test
    fun `Fragment copyToClipboard delegates to Context copyToClipboard`() {
        fragment.copyToClipboard("clip text", "label").shouldBeTrue()
        val clipboard = fragment.requireContext().getSystemService(ClipboardManager::class.java)
        clipboard.primaryClip
            ?.getItemAt(0)
            ?.text
            .toString() shouldBe "clip text"
    }

    @Test
    @Config(shadows = [ShadowFileProvider::class])
    fun `Fragment createBitmapClip and copyToClipboard set the bitmap clip`() =
        runTest {
            val clip = fragment.createBitmapClip(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), "label", "test.png")

            fragment.copyToClipboard(clip).shouldBeTrue()

            val context = fragment.requireContext()
            val directory = context.cacheWriteDirectoryName("clipboard")
            context
                .getSystemService(ClipboardManager::class.java)
                .primaryClip
                ?.getItemAt(0)
                ?.uri
                .toString() shouldBe "content://de.lemke.commonutils.android.test.fileprovider/cache_root/clipboard/$directory/test.png"
        }

    // ── ExportUtils Fragment overloads ────────────────────────────────────────

    @Test
    fun `Fragment toast(BitmapSaveResult) shows the result message`() {
        fragment.toast(BitmapSaveResult.WriteFailed)
        ShadowToast.getTextOfLatestToast() shouldBe "Error creating file"
    }

    @Test
    fun `Fragment exportBitmap launches the document picker`() {
        val launcher = RecordingIntentLauncher()
        fragment.exportBitmap("test", launcher) shouldBe LaunchOutcome.Started
        launcher.launched.single().action shouldBe Intent.ACTION_CREATE_DOCUMENT
    }

    @Test
    fun `Fragment launchCreateDocument launches the picker for the given type`() {
        val launcher = RecordingIntentLauncher()

        fragment.launchCreateDocument("backup", "application/json", ".json", launcher) shouldBe LaunchOutcome.Started

        launcher.launched.single().type shouldBe "application/json"
    }

    @Test
    fun `Fragment startActivityForOutcome starts the intent`() {
        fragment.startActivityForOutcome(Intent(Settings.ACTION_WIRELESS_SETTINGS)) shouldBe LaunchOutcome.Started

        shadowOf(fragment.requireActivity()).nextStartedActivity.action shouldBe Settings.ACTION_WIRELESS_SETTINGS
    }
}

/** Tests [openAppLocaleSettings] Fragment overload - requires API 33+. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenAppLocaleSettingsApi33Test {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @Test
    fun `Fragment openAppLocaleSettings on API 33+ starts locale settings intent`() {
        val activity =
            Robolectric
                .buildActivity(AppCompatActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        val fragment = Fragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(fragment, "tag")
            .commitNow()
        fragment.openAppLocaleSettings() shouldBe LaunchOutcome.Started
        shadowOf(activity).nextStartedActivity.action shouldBe Settings.ACTION_APP_LOCALE_SETTINGS
    }
}

/** Tests [openAppLocaleSettings] Fragment overload below API 33 - shows error toast and returns false. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class OpenAppLocaleSettingsApi32Test {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @Test
    fun `Fragment openAppLocaleSettings below API 33 returns Failed`() {
        val activity =
            Robolectric
                .buildActivity(AppCompatActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        val fragment = Fragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(fragment, "tag")
            .commitNow()
        fragment.openAppLocaleSettings() shouldBe LaunchOutcome.Failed
    }
}
