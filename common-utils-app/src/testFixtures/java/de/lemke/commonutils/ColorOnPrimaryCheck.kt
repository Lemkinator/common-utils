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

import android.content.Context
import androidx.core.net.toUri

/**
 * Starts the check that keeps `?attr/commonutilsColorOnPrimary` readable, for each activity that starts after this call. The
 * system starts it with the app, but Robolectric creates a content provider only when a test reads it. Call it in `@Before` of a
 * screenshot test.
 */
public fun Context.startColorOnPrimaryCheck() {
    contentResolver.getType("content://$packageName.commonutils.color-on-primary".toUri())
}
