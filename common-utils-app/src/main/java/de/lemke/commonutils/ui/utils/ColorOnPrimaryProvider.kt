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

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import de.lemke.commonutils.R
import androidx.appcompat.R as appcompatR

private const val OPAQUE = 255
private const val MIN_CONTRAST = 4.5

/**
 * Keeps `?attr/commonutilsColorOnPrimary` readable in every activity of the app, whatever `colorPrimary` the color palette gives.
 * The system creates a provider before `Application.onCreate`, so an app needs no call. It holds no data.
 */
internal class ColorOnPrimaryProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        ((context as Context).applicationContext as Application).registerActivityLifecycleCallbacks(ColorOnPrimaryCallbacks)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

private object ColorOnPrimaryCallbacks : Application.ActivityLifecycleCallbacks {
    /** Runs inside `super.onCreate`, so before the activity inflates its layout. */
    override fun onActivityCreated(
        activity: Activity,
        savedInstanceState: Bundle?,
    ) = activity.applyColorOnPrimary()

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(
        activity: Activity,
        outState: Bundle,
    ) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}

/** Leaves the color of the theme if it is readable, else sets black or white, whichever contrasts more. */
private fun Activity.applyColorOnPrimary() {
    val primary = MaterialColors.getColorOrNull(this, appcompatR.attr.colorPrimary) ?: return
    val onPrimary = MaterialColors.getColorOrNull(this, R.attr.commonutilsColorOnPrimary)
    if (onPrimary != null && contrast(onPrimary, primary) >= MIN_CONTRAST) return
    val isBlackBetter = contrast(Color.BLACK, primary) > contrast(Color.WHITE, primary)
    theme.applyStyle(
        if (isBlackBetter) R.style.ThemeOverlay_CommonUtils_BlackOnPrimary else R.style.ThemeOverlay_CommonUtils_WhiteOnPrimary,
        true,
    )
}

private fun contrast(
    @ColorInt text: Int,
    @ColorInt background: Int,
): Double = ColorUtils.calculateContrast(text, ColorUtils.setAlphaComponent(background, OPAQUE))
