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

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Parcel
import android.os.Process
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val file: Uri = "content://files/document/42".toUri()

private fun shared(type: String? = "application/octet-stream") = Intent(Intent.ACTION_SEND).setType(type)

/** A sender can deliver a clip without items, which no constructor builds. */
private fun emptyClipData(): ClipData {
    val parcel = Parcel.obtain()
    ClipDescription(null, arrayOf("application/octet-stream")).writeToParcel(parcel, 0)
    parcel.writeTypedObject(null, 0)
    parcel.writeInt(0)
    parcel.setDataPosition(0)
    return ClipData.CREATOR.createFromParcel(parcel).also { parcel.recycle() }
}

private fun sharedExtra(
    uri: Uri = file,
    type: String? = "application/octet-stream",
) = shared(type).putExtra(Intent.EXTRA_STREAM, uri)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TappedFileRobolectricTest {
    private fun contextWithAccess(access: Int) =
        object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun checkUriPermission(
                uri: Uri?,
                pid: Int,
                uid: Int,
                modeFlags: Int,
            ): Int {
                uri shouldBe file
                pid shouldBe Process.myPid()
                uid shouldBe Process.myUid()
                modeFlags shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
                return access
            }
        }

    @Test
    fun `a view of a content address is a tapped file`() {
        Intent(Intent.ACTION_VIEW, file).tappedFile shouldBe file
    }

    @Test
    fun `a file address, another action, no data and a start from the recent apps are no tapped file`() {
        Intent(Intent.ACTION_VIEW, "file:///data/data/app/x".toUri()).tappedFile.shouldBeNull()
        Intent(Intent.ACTION_SEND).setData(file).tappedFile.shouldBeNull()
        Intent(Intent.ACTION_VIEW).tappedFile.shouldBeNull()
        Intent(Intent.ACTION_VIEW, file).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY).tappedFile.shouldBeNull()
    }

    @Test
    fun `a shared file of unknown type is a tapped file`() {
        sharedExtra().tappedFile shouldBe file
    }

    @Test
    fun `a shared file that is only in the clip data is a tapped file`() {
        shared().apply { clipData = ClipData.newRawUri(null, file) }.tappedFile shouldBe file
    }

    @Test
    fun `the shared extra counts before the clip data`() {
        val intent = sharedExtra().apply { clipData = ClipData.newRawUri(null, "content://files/document/43".toUri()) }

        intent.tappedFile shouldBe file
    }

    @Test
    fun `a share of a wildcard type that covers unknown files is a tapped file`() {
        sharedExtra(type = "*/*").tappedFile shouldBe file
        sharedExtra(type = "application/*").tappedFile shouldBe file
    }

    @Test
    fun `a share of another type or of no type is no tapped file`() {
        listOf("text/plain", "image/jpeg", "application/pdf", "application/zip", null).forEach { type ->
            sharedExtra(type = type).tappedFile.shouldBeNull()
        }
    }

    @Test
    fun `a shared link with a preview picture is no tapped file`() {
        val intent =
            shared("text/plain").putExtra(Intent.EXTRA_TEXT, "https://example.com").apply {
                clipData = ClipData.newRawUri(null, file)
            }

        intent.tappedFile.shouldBeNull()
    }

    @Test
    fun `a share without a file is no tapped file`() {
        shared().tappedFile.shouldBeNull()
        shared().apply { clipData = ClipData.newPlainText(null, "x") }.tappedFile.shouldBeNull()
        shared().putExtra(Intent.EXTRA_STREAM, "x").tappedFile.shouldBeNull()
    }

    @Test
    fun `a share with a clip without items is no tapped file`() {
        val intent = shared().apply { clipData = emptyClipData() }

        intent.clipData?.itemCount shouldBe 0
        intent.tappedFile.shouldBeNull()
    }

    @Test
    fun `a shared file address and a shared start from the recent apps are no tapped file`() {
        sharedExtra("file:///data/data/app/x".toUri()).tappedFile.shouldBeNull()
        sharedExtra().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY).tappedFile.shouldBeNull()
    }

    @Test
    fun `several shared files are no tapped file`() {
        val intent =
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("application/octet-stream")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(file))

        intent.tappedFile.shouldBeNull()
    }

    @Test
    fun `a file the app can read is handed on with the right to read it`() {
        val intent = Intent().putTappedFile(contextWithAccess(PERMISSION_GRANTED), file)

        intent.action shouldBe "android.intent.action.VIEW"
        intent.data shouldBe file
        intent.flags shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `a file the app holds no right to is handed on without a grant`() {
        val intent = Intent().putTappedFile(contextWithAccess(PERMISSION_DENIED), file)

        intent.action shouldBe "android.intent.action.VIEW"
        intent.data shouldBe file
        intent.flags shouldBe 0
    }

    @Test
    fun `no file leaves the intent as it is`() {
        val intent = Intent().putTappedFile(ApplicationProvider.getApplicationContext(), null)

        intent.action.shouldBeNull()
        intent.data.shouldBeNull()
    }
}
