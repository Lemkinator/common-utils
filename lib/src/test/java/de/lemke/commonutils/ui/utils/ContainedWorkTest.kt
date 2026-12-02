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

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContainedWorkTest {
    @Test
    fun `returns the result of the work`() =
        runTest {
            runContained("ContainedWorkTest", "Loading", "failed") { "loaded" } shouldBe "loaded"
        }

    @Test
    fun `returns the failure value when the work throws`() =
        runTest {
            runContained("ContainedWorkTest", "Loading", "failed") { error("broken") } shouldBe "failed"
        }

    @Test
    fun `returns the failure value when the work throws a cancellation while the caller is active`() =
        runTest {
            val result = runContained("ContainedWorkTest", "Loading", "failed") { throw CancellationException("timeout") }

            result shouldBe "failed"
        }

    @Test
    fun `rethrows when the caller is cancelled`() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val outcome = CompletableDeferred<Throwable?>()
            val caller =
                launch {
                    try {
                        runContained("ContainedWorkTest", "Loading", "failed") {
                            started.complete(Unit)
                            CompletableDeferred<String>().await()
                        }
                        outcome.complete(null)
                    } catch (e: CancellationException) {
                        outcome.complete(e)
                        throw e
                    }
                }
            runCurrent()
            started.isCompleted shouldBe true

            caller.cancel()
            runCurrent()

            outcome.await().shouldBeInstanceOf<CancellationException>()
        }
}
