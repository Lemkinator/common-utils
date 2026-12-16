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
package de.lemke.commonutils.ui.activity

import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.Configuration
import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import android.os.Build
import android.os.Build.VERSION.SDK_INT
import android.os.Bundle
import android.view.WindowInsets.Type.systemBars
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.AppBarLayout.OnOffsetChangedListener
import de.lemke.commonutils.R
import de.lemke.commonutils.databinding.ActivityAboutMeBinding
import de.lemke.commonutils.ui.utils.ExpandAppBarOnBackCallback
import de.lemke.commonutils.ui.utils.onSingleLaunchClick
import de.lemke.commonutils.ui.utils.openApp
import de.lemke.commonutils.ui.utils.openURL
import de.lemke.commonutils.ui.utils.requireSupportActionBar
import de.lemke.commonutils.ui.utils.sendEmailAboutMe
import de.lemke.commonutils.ui.utils.shareApp
import de.lemke.commonutils.ui.utils.showOnce
import dev.oneuiproject.oneui.ktx.isInMultiWindowModeCompat
import dev.oneuiproject.oneui.ktx.semSetToolTipText
import dev.oneuiproject.oneui.ktx.setEnableRecursive
import dev.oneuiproject.oneui.utils.DeviceLayoutUtil.isPortrait
import dev.oneuiproject.oneui.widget.AdaptiveCoordinatorLayout.Companion.MARGIN_PROVIDER_ADP_DEFAULT
import kotlin.math.abs
import dev.oneuiproject.oneui.design.R as designR

/** Pre-built About Me screen that presents developer info and an optional share-app action. */
public class CommonUtilsAboutMeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAboutMeBinding
    private val appBarListener: AboutAppBarListener = AboutAppBarListener()
    private lateinit var backCallback: ExpandAppBarOnBackCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutMeBinding.inflate(layoutInflater)
        binding.root.configureAdaptiveMargin(MARGIN_PROVIDER_ADP_DEFAULT, binding.aboutBottomContainer)
        setContentView(binding.root)
        applyInsetIfNeeded()
        setupToolbar()

        initContent()
        refreshAppBar(resources.configuration)
        setupOnClickListeners()
        backCallback = ExpandAppBarOnBackCallback(binding.aboutAppBar)
        onBackPressedDispatcher.addCallback(this, backCallback)
        updateBackEligibility()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshAppBar(newConfig)
        updateBackEligibility()
    }

    private fun applyInsetIfNeeded() {
        if (SDK_INT >= Build.VERSION_CODES.R && !window.decorView.fitsSystemWindows) {
            binding.root.setOnApplyWindowInsetsListener { _, insets ->
                val systemBarsInsets = insets.getInsets(systemBars())
                binding.root.setPadding(systemBarsInsets.left, systemBarsInsets.top, systemBarsInsets.right, systemBarsInsets.bottom)
                insets
            }
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.aboutToolbar)
        // Should be called after setSupportActionBar
        binding.aboutToolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        requireSupportActionBar().apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowTitleEnabled(false)
        }
    }

    @SuppressLint("RestrictedApi")
    private fun refreshAppBar(config: Configuration) {
        if (config.orientation != ORIENTATION_LANDSCAPE && !isInMultiWindowModeCompat) {
            binding.aboutAppBar.apply {
                seslSetCustomHeightProportion(true, EXPANDED_HEIGHT_PROPORTION)
                addOnOffsetChangedListener(appBarListener)
                setExpanded(true, false)
            }
            binding.aboutSwipeUpContainer.apply {
                updateLayoutParams { height = resources.displayMetrics.heightPixels / 2 }
                isVisible = true
            }
        } else {
            binding.aboutAppBar.apply {
                setExpanded(false, false)
                seslSetCustomHeightProportion(true, 0f)
                removeOnOffsetChangedListener(appBarListener)
            }
            binding.aboutBottomContainer.alpha = 1f
            binding.aboutSwipeUpContainer.isVisible = false
            setBottomContentEnabled(true)
        }
    }

    private fun initContent() {
        val icon = AppCompatResources.getDrawable(this, R.drawable.me4_round)
        binding.aboutHeaderIcon.setImageDrawable(icon)
        binding.aboutBottomIcon.setImageDrawable(icon)
        binding.aboutHeaderGithub.semSetToolTipText(getString(R.string.commonutils_github))
        binding.aboutHeaderPlayStore.semSetToolTipText(getString(R.string.commonutils_playstore))
        binding.aboutHeaderWebsite.semSetToolTipText(getString(R.string.commonutils_website))
        binding.aboutHeaderInsta.semSetToolTipText(getString(R.string.commonutils_instagram))
        binding.aboutHeaderTiktok.semSetToolTipText(getString(R.string.commonutils_tiktok))
    }

    private fun setBottomContentEnabled(enabled: Boolean) {
        binding.aboutHeaderIcons.setEnableRecursive(!enabled)
        binding.aboutBottomContent.aboutBottomScrollView.setEnableRecursive(enabled)
    }

    private fun openPlayStore() {
        AlertDialog
            .Builder(this)
            .setTitle(getString(R.string.commonutils_playstore_ad))
            .setMessage(getString(R.string.commonutils_playstore_redirect_message))
            .setPositiveButton(getString(R.string.commonutils_yes)) { _, _ -> onPlayStoreConfirmed() }
            .setNegativeButton(getString(designR.string.oui_des_common_cancel), null)
            .showOnce(PLAY_STORE_DIALOG_TAG)
    }

    /** Opens the developer's Play Store page after the user confirms the redirect dialog. */
    private fun onPlayStoreConfirmed() {
        openURL(getString(R.string.commonutils_playstore_developer_page_link))
    }

    /** Invokes the [onShareApp] callback and shares the app's Play Store link. */
    private fun handleShareApp() {
        onShareApp(this)
        shareApp()
    }

    /** Opens a pre-filled contact email addressed to the developer. */
    private fun handleWriteEmail() {
        sendEmailAboutMe(getString(R.string.commonutils_email), applicationInfo.loadLabel(packageManager).toString())
    }

    private fun setupOnClickListeners() {
        binding.aboutHeaderGithub.onSingleLaunchClick { openURL(getString(R.string.commonutils_my_github)) }
        binding.aboutHeaderPlayStore.onSingleLaunchClick { openPlayStore() }
        binding.aboutHeaderWebsite.onSingleLaunchClick { openURL(getString(R.string.commonutils_my_website)) }
        binding.aboutHeaderInsta.onSingleLaunchClick { openURL(getString(R.string.commonutils_my_insta)) }
        binding.aboutHeaderTiktok.onSingleLaunchClick { openURL(getString(R.string.commonutils_rick_roll_troll_link)) }
        with(binding.aboutBottomContent) {
            aboutBottomRelativePlayStore.onSingleLaunchClick { openPlayStore() }
            aboutBottomRelativeWebsite.onSingleLaunchClick { openURL(getString(R.string.commonutils_my_website)) }
            aboutBottomRelativeTiktok.onSingleLaunchClick { openURL(getString(R.string.commonutils_rick_roll_troll_link)) }
            aboutBottomRateApp.onSingleLaunchClick { openApp(packageName, false) }
            aboutBottomShareApp.onSingleLaunchClick { handleShareApp() }
            aboutBottomWriteEmail.onSingleLaunchClick { handleWriteEmail() }
        }
    }

    private inner class AboutAppBarListener : OnOffsetChangedListener {
        override fun onOffsetChanged(
            appBarLayout: AppBarLayout,
            verticalOffset: Int,
        ) {
            val totalScrollRange = appBarLayout.totalScrollRange
            val abs = abs(verticalOffset)
            if (abs >= totalScrollRange / 2) {
                binding.aboutSwipeUpContainer.alpha = 0f
                setBottomContentEnabled(true)
            } else if (abs == 0) {
                binding.aboutSwipeUpContainer.alpha = 1f
                setBottomContentEnabled(false)
            } else {
                val offsetAlpha = appBarLayout.y / totalScrollRange
                binding.aboutSwipeUpContainer.alpha = (1 + offsetAlpha * SWIPE_UP_FADE_FACTOR).coerceIn(0f, 1f)
            }
            val alphaRange = binding.aboutCTL.height * BOTTOM_ALPHA_RANGE_RATIO
            val layoutPosition = abs(appBarLayout.top).toFloat()
            val bottomAlpha =
                (BOTTOM_ALPHA_SCALE / alphaRange * (layoutPosition - binding.aboutCTL.height * BOTTOM_FADE_START_RATIO))
                    .coerceIn(0f, MAX_ALPHA)
            binding.aboutBottomContainer.alpha = bottomAlpha / MAX_ALPHA
        }
    }

    private fun updateBackEligibility() {
        backCallback.isEligible = isPortrait(resources.configuration) && !isInMultiWindowModeCompat
    }

    public companion object {
        private const val PLAY_STORE_DIALOG_TAG = "commonutils_play_store_redirect"
        private const val EXPANDED_HEIGHT_PROPORTION = 0.5f
        private const val SWIPE_UP_FADE_FACTOR = 3f
        private const val BOTTOM_ALPHA_RANGE_RATIO = 0.143f
        private const val BOTTOM_FADE_START_RATIO = 0.35f
        private const val BOTTOM_ALPHA_SCALE = 150f
        private const val MAX_ALPHA = 255f

        /** Optional callback invoked when the user taps the share button; defaults to a no-op. */
        public var onShareApp: (activity: Activity) -> Unit = {}
    }
}
