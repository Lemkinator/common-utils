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

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout

class RunCatchingContainedTest : ShouldSpec({
    should("return the result of the work as a success") {
        runTest {
            runCatchingContained { "loaded" } shouldBe Result.success("loaded")
        }
    }

    should("return a thrown exception as a failure") {
        runTest {
            val broken = IllegalStateException("broken")

            val result = runCatchingContained<String> { throw broken }

            result.exceptionOrNull() shouldBeSameInstanceAs broken
        }
    }

    should("return a thrown error as a failure") {
        runTest {
            val broken = OutOfMemoryError("heap")

            val result = runCatchingContained<String> { throw broken }

            result.exceptionOrNull() shouldBeSameInstanceAs broken
        }
    }

    should("return a cancellation thrown by the work as a failure while the caller is active") {
        runTest {
            val result = runCatchingContained<String> { withTimeout(1) { awaitCancellation() } }
            val after = runCatchingContained { "after" }

            result.exceptionOrNull().shouldBeInstanceOf<TimeoutCancellationException>()
            after shouldBe Result.success("after")
        }
    }

    should("rethrow the cancellation of the caller and run nothing after the call") {
        runTest {
            val started = CompletableDeferred<Unit>()
            val outcome = CompletableDeferred<Throwable?>()
            var continued = false
            val caller =
                launch {
                    try {
                        runCatchingContained {
                            started.complete(Unit)
                            CompletableDeferred<String>().await()
                        }
                        continued = true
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
            continued shouldBe false
        }
    }
})
