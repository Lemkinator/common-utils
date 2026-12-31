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

import android.view.ViewGroup
import androidx.core.view.descendants
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieTask
import de.lemke.commonutils.ui.utils.cancelDelayedPlay
import java.util.concurrent.Executor
import org.junit.rules.ExternalResource

/**
 * Loads each Lottie composition at once on the calling thread. Without it a background thread loads the composition, and a
 * screenshot holds the animation only if that thread is fast enough.
 */
public class SynchronousLottieRule : ExternalResource() {
    private val original = LottieTask.EXECUTOR

    override fun before() {
        LottieTask.EXECUTOR = Executor(Runnable::run)
    }

    override fun after() {
        LottieTask.EXECUTOR = original
    }
}

/**
 * Stops each [LottieAnimationView] below this view at [progress], from 0 to 1. Lottie has its own animator, so a running
 * animation is captured at whichever frame happens to be current.
 */
public fun ViewGroup.pinLottieAnimations(progress: Float = 0f) {
    descendants.filterIsInstance<LottieAnimationView>().forEach {
        it.cancelDelayedPlay()
        it.pauseAnimation()
        it.progress = progress
    }
}
