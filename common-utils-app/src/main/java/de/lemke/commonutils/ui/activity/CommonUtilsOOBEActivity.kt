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

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout.LayoutParams
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat.Type.displayCutout
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import de.lemke.commonutils.R
import de.lemke.commonutils.databinding.ActivityOobeBinding
import de.lemke.commonutils.ui.utils.LaunchOutcome
import de.lemke.commonutils.ui.utils.advanceOnboarding
import de.lemke.commonutils.ui.utils.onboardingContext
import de.lemke.commonutils.ui.utils.showTosDialogOnce
import de.lemke.commonutils.ui.utils.singleLaunchSuspending
import de.lemke.commonutils.ui.utils.toSquircleBitmap
import dev.oneuiproject.oneui.widget.OnboardingTipsItemView
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Pre-built onboarding (OOBE) screen that presents feature tips and a TOS acceptance flow. */
public class CommonUtilsOOBEActivity : AppCompatActivity() {
    private lateinit var binding: ActivityOobeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOobeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()
        initHeader()
        initTipsItems()
        initToSView()
        initFooterButton()
    }

    private fun applyInsets() {
        if (window.decorView.fitsSystemWindows) return
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, windowInsets ->
            val insets = windowInsets.getInsets(systemBars() or displayCutout())
            root.updatePadding(insets.left, insets.top, insets.right, insets.bottom)
            windowInsets
        }
    }

    private fun initHeader() {
        val iconSize = resources.getDimensionPixelSize(R.dimen.commonutils_oobe_icon_size)
        binding.oobeIcon.setImageBitmap(applicationInfo.loadIcon(packageManager).toSquircleBitmap(iconSize))
        binding.oobeTitle.text = applicationInfo.loadLabel(packageManager)
        ViewCompat.setAccessibilityHeading(binding.oobeTitle, true)
    }

    private fun initTipsItems() {
        val tipsData =
            listOf(
                Triple(R.string.commonutils_oobe1_title, R.string.commonutils_oobe1_summary, R.drawable.commonutils_oobe1_icon),
                Triple(R.string.commonutils_oobe2_title, R.string.commonutils_oobe2_summary, R.drawable.commonutils_oobe2_icon),
                Triple(R.string.commonutils_oobe3_title, R.string.commonutils_oobe3_summary, R.drawable.commonutils_oobe3_icon),
            )
        tipsData.forEach { (titleRes, summaryRes, iconRes) ->
            OnboardingTipsItemView(this).apply {
                setIcon(iconRes)
                title = getString(titleRes)
                summary = getString(summaryRes)
                binding.oobeIntroTipsContainer.addView(this, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
    }

    private fun initToSView() {
        val tosChanged = intent.onboardingContext?.tosChanged ?: false
        val tos = getString(R.string.commonutils_tos)
        val tosText = getString(if (tosChanged) R.string.commonutils_oobe_new_tos_text else R.string.commonutils_oobe_tos_text, tos)
        binding.oobeIntroFooterTosText.text = buildTosSpannable(tosText, tos) { showTosDialogOnce() }
        binding.oobeIntroFooterTosText.movementMethod = LinkMovementMethod.getInstance()
        binding.oobeIntroFooterTosText.highlightColor = TRANSPARENT
    }

    private fun initFooterButton() {
        if (resources.configuration.screenWidthDp < MIN_FULL_BUTTON_WIDTH_DP) {
            binding.oobeIntroFooterButton.layoutParams.width = MATCH_PARENT
        }
        binding.oobeIntroFooterButton.setOnClickListener {
            singleLaunchSuspending(
                work = {
                    showProceeding(true)
                    delay(PROCEED_DELAY_MS.milliseconds)
                },
            ) { if (advanceOnboarding() != LaunchOutcome.Started) showProceeding(false) }
        }
    }

    private fun showProceeding(proceeding: Boolean) {
        binding.oobeIntroFooterTosText.isEnabled = !proceeding
        binding.oobeIntroFooterButton.isVisible = !proceeding
        binding.oobeIntroFooterButtonProgress.isVisible = proceeding
    }

    public companion object {
        private const val PROCEED_DELAY_MS = 500L
        private const val MIN_FULL_BUTTON_WIDTH_DP = 360
    }
}

/**
 * Builds a [SpannableString] from [tosText] where the last occurrence of [tos] is a clickable span
 * that invokes [onClick]. Without [tos] in [tosText] the result is the plain text.
 */
internal fun buildTosSpannable(
    tosText: String,
    tos: String,
    onClick: () -> Unit,
): SpannableString {
    val spannable = SpannableString(tosText)
    val tosIndex = tosText.lastIndexOf(tos)
    if (tosIndex >= 0) {
        spannable.setSpan(
            object : ClickableSpan() {
                override fun onClick(widget: View) = onClick()
            },
            tosIndex,
            tosIndex + tos.length,
            SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }
    return spannable
}
