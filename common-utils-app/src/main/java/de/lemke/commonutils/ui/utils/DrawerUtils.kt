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

import android.content.Context
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.appcompat.content.res.AppCompatResources
import com.google.android.material.navigation.NavigationView
import de.lemke.commonutils.NoCoverage
import de.lemke.commonutils.ui.activity.CommonUtilsAboutActivity
import dev.oneuiproject.oneui.ktx.setBadge
import dev.oneuiproject.oneui.layout.Badge
import dev.oneuiproject.oneui.layout.NavDrawerLayout
import dev.oneuiproject.oneui.navigation.widget.DrawerNavigationView
import dev.oneuiproject.oneui.widget.AdaptiveCoordinatorLayout.Companion.ZERO_SIDE_INSET_STRATEGY
import dev.oneuiproject.oneui.R as iconsR

/** Bundle key for persisting search mode state. */
public const val COMMONUTILS_KEY_IS_SEARCH_MODE: String = "commonutils_isSearchMode"

/** Bundle key for persisting action mode state. */
public const val COMMONUTILS_KEY_IS_ACTION_MODE: String = "commonutils_isActionMode"

/** Bundle key for persisting the set of selected item IDs during action mode. */
public const val COMMONUTILS_KEY_SELECTED_IDS: String = "commonutils_selectedIds"

/** Saves search and action mode state into this bundle for later restoration via [restoreSearchAndActionMode]. */
public fun Bundle.saveSearchAndActionMode(
    isSearchMode: Boolean = false,
    isActionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
) {
    if (isSearchMode) {
        putBoolean(COMMONUTILS_KEY_IS_SEARCH_MODE, true)
    }
    if (isActionMode) {
        putBoolean(COMMONUTILS_KEY_IS_ACTION_MODE, true)
        putLongArray(COMMONUTILS_KEY_SELECTED_IDS, selectedIds.toLongArray())
    }
}

/** Restores search and action mode state from this bundle, invoking the provided callbacks as needed. */
@NoCoverage
public inline fun Bundle?.restoreSearchAndActionMode(
    crossinline onSearchMode: () -> Unit = {},
    crossinline onActionMode: (selectedIds: Set<Long>) -> Unit = {},
    crossinline bundleIsNull: () -> Unit = {},
) {
    if (this == null) {
        bundleIsNull()
    } else {
        if (getBoolean(COMMONUTILS_KEY_IS_SEARCH_MODE)) {
            onSearchMode()
        }
        if (getBoolean(COMMONUTILS_KEY_IS_ACTION_MODE)) {
            onActionMode(getLongArray(COMMONUTILS_KEY_SELECTED_IDS)?.toSet().orEmpty())
        }
    }
}

/**
 * Sets up the drawer header button with an info icon that opens [CommonUtilsAboutActivity] through [popOverOrStartActivity]
 * and configures the nav rail.
 */
public fun NavDrawerLayout.setupHeaderAndNavRail(aboutApp: String) {
    setHeaderButtonIcon(AppCompatResources.getDrawable(context, iconsR.drawable.ic_oui_info_outline))
    setHeaderButtonTooltip(aboutApp)
    setHeaderButtonOnClickListener(View::openAboutActivity)
    setSideInsetStrategy(ZERO_SIDE_INSET_STRATEGY)
    closeNavRailOnBack = true
    context.onAppUpdateAvailable { setButtonBadges(Badge.DOT, Badge.DOT) }
}

/**
 * Gives a large screen the drawer with its rail and a phone no drawer, where a menu holds the entries instead.
 *
 * While search or action mode is active, the rail stays closed and the entries of [navigationView] take no taps. Call it
 * after the menu of [navigationView] is inflated.
 * @return [NavDrawerLayout.isLargeScreenMode], so that the page shows its menu by the same value.
 */
public fun NavDrawerLayout.setupAdaptiveNavigation(navigationView: DrawerNavigationView): Boolean {
    lockNavRailOnSearchMode = true
    lockNavRailOnActionMode = true
    setDrawerLockListener { navigationView.updateLock(it) }
    if (isLargeScreenMode) {
        setDrawerEnabled(true)
    } else {
        post {
            setDrawerOpen(false, animate = false)
            setDrawerEnabled(false)
        }
    }
    return isLargeScreenMode
}

/** Shows a dot on this "About app" entry of an options menu if [onAppUpdateAvailable] finds an update. */
public fun MenuItem.badgeOnAppUpdate(context: Context) {
    context.onAppUpdateAvailable { setBadge(Badge.DOT) }
}

private fun View.openAboutActivity() {
    popOverOrStartActivity<CommonUtilsAboutActivity>()
}

/**
 * Sets [listener] to handle item selections as inputs, so a fast second tap launches nothing; a dropped selection
 * leaves the item unselected. See [singleLaunch].
 */
public fun DrawerNavigationView.onSingleLaunchItemSelected(listener: NavigationView.OnNavigationItemSelectedListener) {
    setNavigationItemSelectedListener { item -> context.singleLaunchOrNull { listener.onNavigationItemSelected(item) } ?: false }
}
