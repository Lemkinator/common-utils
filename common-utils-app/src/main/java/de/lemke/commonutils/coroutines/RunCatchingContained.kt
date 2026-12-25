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
package de.lemke.commonutils.coroutines

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Runs [work] and returns its result as a [Result], like `runCatching` for suspending code.
 *
 * Every [Throwable] that [work] throws, an [Error] and a [kotlinx.coroutines.CancellationException] included, becomes
 * a [Result.failure]; nothing is logged. The one exception: if the calling coroutine itself is no longer active
 * when [work] fails, the call throws that coroutine's [kotlinx.coroutines.CancellationException] instead, so a
 * cancelled caller never carries on after a failure. If [work] fails while the caller is cancelled, the caller's
 * [kotlinx.coroutines.CancellationException] is thrown and the failure of [work] is not delivered. A
 * [kotlinx.coroutines.CancellationException] that [work] throws while the caller is active, such as the one from a
 * `withTimeout` inside the call, is a failure.
 */
public suspend fun <T> runCatchingContained(work: suspend () -> T): Result<T> =
    runCatching { work() }.onFailure { currentCoroutineContext().ensureActive() }
