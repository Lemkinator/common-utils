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

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_VIEW
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.util.Log
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import de.lemke.commonutils.R
import java.net.URLEncoder

private const val TAG = "URLUtils"

/** Returns this string with an `https://` prefix, unless it already starts with `http://` or `https://` in any letter case. */
public fun String.withHttps(): String =
    if (startsWith("http://", ignoreCase = true) || startsWith("https://", ignoreCase = true)) this else "https://$this"

private val WEB_SCHEMES = setOf("http", "https")
private val SCP_LIKE_URL = Regex("""^[\w.-]+@([\w.-]+):(?!//)/?(.+?)(?:\.git)?/?$""")
private val GIT_PROTOCOL_URL = Regex("""^(?:git|ssh|git\+ssh|ssh\+git)://(?:[^@/]+@)?([^/:]+)(?::\d+)?/(.+?)(?:\.git)?/?$""")

/**
 * Rewrites a repository URL that only git understands, such as `scm:git:git@github.com:owner/repo.git`, to its
 * `https://` web page. Any other URL is returned without its `scm:git:` prefix.
 */
internal fun String.toBrowsableUrl(): String {
    val url = trim().removePrefix("scm:git:")
    val match = SCP_LIKE_URL.matchEntire(url) ?: GIT_PROTOCOL_URL.matchEntire(url) ?: return url
    val (host, path) = match.destructured
    return "https://$host/$path"
}

/** Removes `https://`, `http://`, and a trailing `/` from this string. */
public fun String.withoutHttps(): String = this.removePrefix("https://").removePrefix("http://").removeSuffix("/")

/** Replaces `&` with its percent-encoded form `%26` to prevent URL parameter splitting. */
public fun String.urlEncodeAmpersand(): String = this.replace("&", "%26")

/** Percent-encodes this string using UTF-8. */
public fun String.urlEncode(): String = URLEncoder.encode(this, "UTF-8")

/** Opens [url] with the app registered for it, showing a toast if no app can open it or the URL is blank. */
public fun Fragment.openURL(url: String?): LaunchOutcome = requireContext().openURL(url)

/** Opens [url] with the app registered for it, showing a toast if no app can open it or the URL is blank. */
public fun Context.openURL(url: String?): LaunchOutcome {
    if (url.isNullOrBlank()) {
        Log.e(TAG, "link is null or blank")
        toast(getString(R.string.commonutils_error_cant_open_url))
        return LaunchOutcome.Failed
    }
    val uri = url.toUri()
    // startActivity and the target app throw an open-ended exception set.
    @Suppress("TooGenericExceptionCaught")
    return try {
        launchForOutcome { startActivity(Intent(ACTION_VIEW, uri).addFlags(FLAG_ACTIVITY_NEW_TASK)) }
    } catch (e: ActivityNotFoundException) {
        val isWebLink = uri.normalizeScheme().scheme in WEB_SCHEMES
        Log.e(TAG, if (isWebLink) "No browser app installed" else "No app can open the link", e)
        toast(getString(if (isWebLink) R.string.commonutils_no_browser_app_installed else R.string.commonutils_error_cant_open_url))
        LaunchOutcome.Failed
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open URL", e)
        toast(getString(R.string.commonutils_error_cant_open_url))
        LaunchOutcome.Failed
    }
}
