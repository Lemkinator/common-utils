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

import android.util.Log
import de.lemke.commonutils.android.InternalCommonUtilsApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Runs [work] in the caller's coroutine context, without switching dispatcher, and returns its result. If [work]
 * throws an [Exception], it is logged under [tag] as "[what] failed" and [failure] is returned instead, so a state
 * holder never stays busy and never crashes its scope on a broken boundary call. An [Error] propagates.
 *
 * A [CancellationException] that [work] throws while the caller is still active, such as the one from a
 * `withTimeout` inside the call, counts as a failure too: it is logged as "[what] canceled" and [failure] is
 * returned. If the caller itself is cancelled, the [CancellationException] is rethrown.
 */
@Suppress("TooGenericExceptionCaught")
@InternalCommonUtilsApi
public suspend fun <T> runContained(
    tag: String,
    what: String,
    failure: T,
    work: suspend () -> T,
): T =
    try {
        work()
    } catch (e: CancellationException) {
        currentCoroutineContext().ensureActive()
        Log.e(tag, "$what canceled", e)
        failure
    } catch (e: Exception) {
        Log.e(tag, "$what failed", e)
        failure
    }
