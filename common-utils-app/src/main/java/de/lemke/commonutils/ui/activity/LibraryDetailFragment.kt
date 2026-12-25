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

import android.app.Dialog
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import de.lemke.commonutils.databinding.DialogLibraryCommonUtilsBinding
import de.lemke.commonutils.ui.utils.onSingleLaunchClick
import de.lemke.commonutils.ui.utils.openURL
import de.lemke.commonutils.ui.utils.showOnce
import de.lemke.commonutils.ui.utils.toBrowsableUrl
import de.lemke.commonutils.android.R as commonutilsAndroidR

private const val TAG = "commonutils_library"
private const val ARG_UNIQUE_ID = "uniqueId"

/** The description, links and licence texts of one library of [CommonUtilsLibsActivity]. */
internal class LibraryDetailFragment : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val uniqueId = requireArguments().getString(ARG_UNIQUE_ID)
        val library = (requireActivity() as CommonUtilsLibsActivity).libraries.firstOrNull { it.uniqueId == uniqueId }
        val builder = AlertDialog.Builder(requireContext())
        if (library == null) {
            dismiss()
            return builder.create()
        }
        val binding = DialogLibraryCommonUtilsBinding.inflate(layoutInflater)
        binding.libraryDescription.text = library.description
        binding.libraryDescription.isVisible = !library.description.isNullOrBlank()
        binding.librarySource.bindLink(library.scm?.url)
        binding.libraryWebsite.bindLink(library.website)
        binding.librarySponsor.bindLink(library.funding.firstOrNull()?.url)
        binding.libraryViewLicense.bindLink(library.sortedLicences.firstOrNull()?.url)
        binding.libraryLicenceText.text = library.licenceText
        binding.libraryLicenceText.isVisible = library.licenceText.isNotBlank()
        return builder
            .setTitle(library.name)
            .setView(binding.root)
            .setPositiveButton(commonutilsAndroidR.string.commonutils_ok, null)
            .create()
    }

    private fun Button.bindLink(address: String?) {
        val url = address?.takeIf(String::isNotBlank)?.toBrowsableUrl()
        isVisible = url != null
        onSingleLaunchClick { context.openURL(url) }
    }

    companion object {
        fun showOnce(
            fragmentManager: FragmentManager,
            uniqueId: String,
        ) {
            val fragment = LibraryDetailFragment()
            fragment.arguments = Bundle().apply { putString(ARG_UNIQUE_ID, uniqueId) }
            fragment.showOnce(fragmentManager, TAG)
        }
    }
}
