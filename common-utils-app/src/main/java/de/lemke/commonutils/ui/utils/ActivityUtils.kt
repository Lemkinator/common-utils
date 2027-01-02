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
import android.text.SpannableString
import de.lemke.commonutils.ui.activity.CommonUtilsAboutActivity
import de.lemke.commonutils.ui.activity.CommonUtilsAboutMeActivity
import de.lemke.commonutils.ui.activity.CommonUtilsSettingsActivity

/**
 * Configures the settings activity with the given preference XML resources.
 * [relativeLinksCard] adds the share and rate card; it needs a preference screen, so it stays off without [preferences].
 * [onPrivacyPolicy] runs on a tap on the privacy policy preference; see [initCommonUtilsPreferences].
 * Call it in `Application.onCreate`: a screen that the system recreates after process death reads this setup.
 */
@JvmOverloads
public fun setupCommonUtilsSettingsActivity(
    vararg preferences: Int,
    relativeLinksCard: Boolean = true,
    onPrivacyPolicy: (activity: Activity) -> Unit = ::openPrivacyWebsite,
) {
    setupCommonUtilsSettingsActivity(preferences.toList(), relativeLinksCard, onPrivacyPolicy)
}

/**
 * Configures the settings activity with the given preference XML resource list.
 * [relativeLinksCard] adds the share and rate card; it needs a preference screen, so it stays off without [preferences].
 * [onPrivacyPolicy] runs on a tap on the privacy policy preference; see [initCommonUtilsPreferences].
 * Call it in `Application.onCreate`: a screen that the system recreates after process death reads this setup.
 */
@JvmOverloads
public fun setupCommonUtilsSettingsActivity(
    preferences: List<Int>,
    relativeLinksCard: Boolean = true,
    onPrivacyPolicy: (activity: Activity) -> Unit = ::openPrivacyWebsite,
) {
    CommonUtilsSettingsActivity.preferences = preferences
    CommonUtilsSettingsActivity.relativeLinksCard = relativeLinksCard
    CommonUtilsSettingsActivity.onPrivacyPolicy = onPrivacyPolicy
}

/**
 * Configures the About Me activity with an optional share-app callback.
 * Call it in `Application.onCreate`: a screen that the system recreates after process death reads this setup.
 */
public fun setupCommonUtilsAboutMeActivity(onShareApp: (activity: Activity) -> Unit = {}) {
    CommonUtilsAboutMeActivity.onShareApp = onShareApp
}

/**
 * Configures the About activity with a static version string and optional extra text.
 * Call it in `Application.onCreate`: a screen that the system recreates after process death reads this setup.
 */
public fun setupCommonUtilsAboutActivity(
    appVersion: String,
    optionalText: SpannableString? = null,
) {
    CommonUtilsAboutActivity.apply {
        this.appVersion = appVersion
        this.optionalText = optionalText
    }
}
