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
import android.app.ActivityManager
import android.content.DialogInterface.BUTTON_POSITIVE
import android.content.res.Configuration.UI_MODE_NIGHT_MASK
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
import androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.preference.DropDownPreference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import de.lemke.commonutils.R
import de.lemke.commonutils.data.SaveLocation
import de.lemke.commonutils.data.SettingsRepository
import dev.oneuiproject.oneui.ktx.addRelativeLinksCard
import dev.oneuiproject.oneui.ktx.onNewValue
import dev.oneuiproject.oneui.ktx.setOnClickListenerWithProgress
import dev.oneuiproject.oneui.preference.HorizontalRadioPreference
import dev.oneuiproject.oneui.widget.RelativeLink
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import dev.oneuiproject.oneui.design.R as designR

private const val TAG = "PreferenceUtils"
private const val DELETE_APP_DATA_DELAY_MS = 500L
private const val DELETE_APP_DATA_DIALOG_TAG = "commonutils_delete_app_data"

/** Adds a relative-links card with "Share app" and "Rate app" actions to the preference screen. */
public fun PreferenceFragmentCompat.addShareAppAndRateRelativeLinksCard() {
    addRelativeLinksCard(
        RelativeLink(getString(R.string.commonutils_share_app)) { shareApp() },
        RelativeLink(getString(R.string.commonutils_rate_app)) { openApp(requireContext().packageName, false) },
    )
}

/**
 * Initializes the standard common-utils preferences (dark mode, save location, language, dev options, more info).
 * A tap on the privacy policy preference runs [onPrivacyPolicy], which opens the website by default. Start a screen
 * there with a gated launch, such as `popOverOrStartActivity`, so that a double tap starts it once.
 */
@JvmOverloads
public fun PreferenceFragmentCompat.initCommonUtilsPreferences(
    settings: SettingsRepository,
    onPrivacyPolicy: (activity: Activity) -> Unit = ::openPrivacyWebsite,
) {
    initDarkMode()
    initImageSaveLocation()
    initMoreInfo(onPrivacyPolicy)
    findPreference<PreferenceCategory>(getString(R.string.commonutils_preference_key_dev_options))?.apply {
        isVisible = settings.devModeEnabled
    } ?: Log.w(TAG, "dev options preference category is null, skipping initialization")

    findPreference<PreferenceScreen>(getString(R.string.commonutils_preference_key_delete_app_data))?.apply {
        onSingleLaunchClick { deleteAppDataAndExit() }
    } ?: Log.w(TAG, "delete app data preference is null, skipping initialization")

    findPreference<PreferenceScreen>(getString(R.string.commonutils_preference_key_language))?.apply {
        if (SDK_INT >= VERSION_CODES.TIRAMISU) {
            isVisible = true
            onSingleLaunchClick { openAppLocaleSettings() }
        }
    } ?: Log.w(TAG, "language preference is null, skipping initialization")
}

internal fun openPrivacyWebsite(activity: Activity) {
    activity.openURL(activity.getString(R.string.commonutils_privacy_website))
}

private fun PreferenceFragmentCompat.initMoreInfo(onPrivacyPolicy: (activity: Activity) -> Unit) {
    findPreference<PreferenceScreen>(getString(R.string.commonutils_preference_key_privacy_policy))?.apply {
        onSingleLaunchClick { onPrivacyPolicy(requireActivity()) }
    } ?: Log.w(TAG, "privacy preference is null, skipping initialization")
    findPreference<PreferenceScreen>(getString(R.string.commonutils_preference_key_tos))?.apply {
        onSingleLaunchClick { requireContext().showTosDialogOnce() }
    } ?: Log.w(TAG, "tos preference is null, skipping initialization")
    findPreference<PreferenceScreen>(getString(R.string.commonutils_preference_key_report_bug))?.apply {
        onSingleLaunchClick {
            sendEmailBugReport(
                getString(R.string.commonutils_email),
                requireContext().applicationInfo.loadLabel(requireContext().packageManager).toString(),
            )
        }
    } ?: Log.w(TAG, "report bug preference is null, skipping initialization")
}

private fun PreferenceFragmentCompat.initImageSaveLocation() {
    findPreference<DropDownPreference>(getString(R.string.commonutils_preference_key_image_save_location))?.apply {
        entries = SaveLocation.getLocalizedEntries(this@initImageSaveLocation.requireContext())
        entryValues = SaveLocation.entryValues
        if (SDK_INT <= VERSION_CODES.Q) {
            value = SaveLocation.CUSTOM.name
            isEnabled = false
        }
    } ?: Log.w(TAG, "imageSaveLocation preference is null, skipping initialization")
}

/** Shows a confirmation dialog, unless it already shows, and clears all application user data on confirmation. */
public fun Fragment.deleteAppDataAndExit(
    title: String? = null,
    message: String? = null,
    cancel: String? = null,
    delete: String? = null,
) {
    val dialog =
        AlertDialog
            .Builder(requireContext())
            .setTitle(title ?: getString(R.string.commonutils_delete_appdata_and_exit))
            .setMessage(message ?: getString(R.string.commonutils_delete_appdata_and_exit_warning))
            .setNegativeButton(cancel ?: getString(designR.string.oui_des_common_cancel), null)
            .setPositiveButton(delete ?: getString(R.string.commonutils_delete), null)
            .showOnce(DELETE_APP_DATA_DIALOG_TAG) ?: return
    dialog.getButton(BUTTON_POSITIVE).apply {
        setTextColor(requireContext().getColor(designR.color.oui_des_functional_red_color))
        setOnClickListenerWithProgress { _, _ ->
            lifecycleScope.launch { deleteAppData() }
        }
    }
}

private suspend fun Fragment.deleteAppData() {
    delay(DELETE_APP_DATA_DELAY_MS.milliseconds)
    requireContext().withSystemService(ActivityManager::class.java) { it.clearApplicationUserData() }
}

private fun PreferenceFragmentCompat.initDarkMode() {
    val darkModePref = findPreference<HorizontalRadioPreference>(getString(R.string.commonutils_preference_key_dark_mode))
    val autoDarkModePref = findPreference<SwitchPreferenceCompat>(getString(R.string.commonutils_preference_key_auto_dark_mode))
    if (autoDarkModePref == null || darkModePref == null) {
        Log.e(TAG, "autoDarkModePref or darkModePref is null, skipping initialization")
    } else {
        darkModePref.isEnabled = !autoDarkModePref.isChecked
        darkModePref.setDividerEnabled(false)
        darkModePref.setTouchEffectEnabled(false)
        if (autoDarkModePref.isChecked) {
            darkModePref.value = if (resources.configuration.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES) "1" else "0"
        }
        autoDarkModePref.onNewValue {
            darkModePref.isEnabled = !it
            if (it) darkModePref.value = if (resources.configuration.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES) "1" else "0"
            setDefaultNightMode(
                when {
                    it -> MODE_NIGHT_FOLLOW_SYSTEM
                    darkModePref.value == "1" -> MODE_NIGHT_YES
                    else -> MODE_NIGHT_NO
                },
            )
        }
        darkModePref.onNewValue {
            // HorizontalRadioPreference.value's setter never invokes onPreferenceChangeListener.
            if (!autoDarkModePref.isChecked) setDefaultNightMode(if (it == "1") MODE_NIGHT_YES else MODE_NIGHT_NO)
        }
    }
}
