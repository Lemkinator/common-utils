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

import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES.TIRAMISU
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import de.lemke.commonutils.transitions.NoCoverage
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Registers [onBackPressedLogic] as the back handler, enabled whenever [backPressLogicEnabled] emits `true`. */
@NoCoverage
public inline fun Fragment.addOnBackLogic(
    backPressLogicEnabled: StateFlow<Boolean>,
    crossinline onBackPressedLogic: () -> Unit = {},
) {
    if (SDK_INT >= TIRAMISU) {
        val onBackInvokedCallback = OnBackInvokedCallback { onBackPressedLogic.invoke() }
        lifecycleScope.launch {
            try {
                backPressLogicEnabled
                    .flowWithLifecycle(lifecycle)
                    .distinctUntilChanged()
                    .collectLatest { register ->
                        if (register) {
                            requireActivity().onBackInvokedDispatcher.registerOnBackInvokedCallback(PRIORITY_DEFAULT, onBackInvokedCallback)
                        } else {
                            requireActivity().onBackInvokedDispatcher.unregisterOnBackInvokedCallback(onBackInvokedCallback)
                        }
                    }
            } finally {
                activity?.onBackInvokedDispatcher?.unregisterOnBackInvokedCallback(onBackInvokedCallback)
            }
        }
    } else {
        val onBackPressedCallback =
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    onBackPressedLogic.invoke()
                }
            }
        requireActivity().onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
        lifecycleScope.launch {
            backPressLogicEnabled.flowWithLifecycle(lifecycle).collectLatest { enable -> onBackPressedCallback.isEnabled = enable }
        }
    }
}
