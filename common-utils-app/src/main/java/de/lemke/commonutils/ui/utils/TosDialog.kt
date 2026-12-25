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

import android.content.Context
import androidx.appcompat.app.AlertDialog
import de.lemke.commonutils.R
import de.lemke.commonutils.android.R as commonutilsAndroidR

private const val TOS_DIALOG_TAG = "commonutils_tos"

/** Shows the terms of service unless they already show in this context's activity. */
internal fun Context.showTosDialogOnce(): AlertDialog? =
    AlertDialog
        .Builder(this)
        .setTitle(R.string.commonutils_tos)
        .setMessage(R.string.commonutils_tos_content)
        .setPositiveButton(commonutilsAndroidR.string.commonutils_ok, null)
        .showOnce(TOS_DIALOG_TAG)
