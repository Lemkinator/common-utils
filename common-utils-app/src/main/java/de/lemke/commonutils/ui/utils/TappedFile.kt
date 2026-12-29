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

import android.content.ClipDescription
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import androidx.core.content.IntentCompat

private const val MIME_TYPE_UNKNOWN_FILE = "application/octet-stream"

/**
 * The file another app opened this activity with, by a tap (`VIEW`) or by "Share" (`SEND`), or null. A shared file counts only
 * as a file of unknown type: a shared link can carry a preview picture. Only a `content` address counts: a `file` address can
 * point into this app's own storage. A start from the recent apps repeats the old intent, so it counts as none.
 */
public val Intent.tappedFile: Uri?
    get() =
        receivedUri?.takeIf {
            it.scheme == ContentResolver.SCHEME_CONTENT && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        }

private val Intent.receivedUri: Uri?
    get() =
        when (action) {
            Intent.ACTION_VIEW -> data
            Intent.ACTION_SEND -> if (isUnknownFileType) sharedUri else null
            else -> null
        }

private val Intent.isUnknownFileType: Boolean
    get() = type?.let { ClipDescription.compareMimeTypes(MIME_TYPE_UNKNOWN_FILE, it) } == true

private val Intent.sharedUri: Uri?
    get() =
        IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
            ?: clipData?.takeIf { it.itemCount > 0 }?.run { getItemAt(0).uri }

/**
 * Hands [file] to the activity this intent starts, which reads it as [tappedFile], with this app's right to read it, if it
 * holds one. A null [file] changes nothing.
 */
public fun Intent.putTappedFile(
    context: Context,
    file: Uri?,
): Intent {
    if (file == null) return this
    // The system throws for a grant flag on an address this app holds no right to.
    val access = context.checkUriPermission(file, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (access == PackageManager.PERMISSION_GRANTED) addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return setAction(Intent.ACTION_VIEW).setData(file)
}
