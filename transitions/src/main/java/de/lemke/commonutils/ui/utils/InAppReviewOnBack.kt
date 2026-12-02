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

import androidx.activity.addCallback
import androidx.annotation.MainThread
import androidx.appcompat.app.AppCompatActivity

/**
 * Shows the in-app review on back instead of leaving at once, if [inAppReview] can show it now. The check runs once, at
 * this call: if no review is due, no back callback exists and the system draws its own predictive back.
 */
@MainThread
public fun AppCompatActivity.showInAppReviewOnBack(inAppReview: InAppReview) {
    if (!inAppReview.canShow()) return
    onBackPressedDispatcher.addCallback(this) {
        isEnabled = false
        inAppReview.showOrFinish(this@showInAppReviewOnBack)
    }
}
