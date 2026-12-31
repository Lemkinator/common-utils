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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.SeslScrollable
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.util.withContext
import de.lemke.commonutils.databinding.ActivityLibsCommonUtilsBinding
import de.lemke.commonutils.databinding.ItemLibraryCommonUtilsBinding
import de.lemke.commonutils.ui.utils.onSingleLaunchClick
import dev.oneuiproject.oneui.app.AbsFloatingScrollActivity
import dev.oneuiproject.oneui.layout.ToolbarLayout
import dev.oneuiproject.oneui.recyclerview.ktx.enableCoreSeslFeatures
import dev.oneuiproject.oneui.utils.ItemDecorRule
import dev.oneuiproject.oneui.utils.SemItemDecoration

/** Pre-built open-source licenses screen over the list the AboutLibraries plugin writes. */
public class CommonUtilsLibsActivity : AbsFloatingScrollActivity() {
    private lateinit var binding: ActivityLibsCommonUtilsBinding
    internal val libraries: List<Library> by lazy {
        Libs
            .Builder()
            .withContext(this)
            .build()
            .libraries
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLibsCommonUtilsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.libraries.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = LibraryAdapter(this@CommonUtilsLibsActivity.libraries, ::showLibrary)
            addItemDecoration(SemItemDecoration(context, ItemDecorRule.ALL, ItemDecorRule.NONE))
            enableCoreSeslFeatures()
        }
    }

    override fun getLayout(): ToolbarLayout = binding.toolbarLayout

    override fun getScrollingView(): SeslScrollable = binding.libraries

    override fun autoApplyBottomPadding(): Boolean = true

    private fun showLibrary(library: Library) {
        LibraryDetailFragment.showOnce(supportFragmentManager, library.uniqueId)
    }
}

private class LibraryAdapter(
    private val libraries: List<Library>,
    private val onLibrary: (Library) -> Unit,
) : RecyclerView.Adapter<LibraryAdapter.Row>() {
    override fun getItemCount(): Int = libraries.size

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): Row = Row(ItemLibraryCommonUtilsBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(
        holder: Row,
        position: Int,
    ) {
        val library = libraries[position]
        holder.binding.apply {
            libraryName.text = library.name
            libraryAuthor.text = library.author
            libraryAuthor.isVisible = library.author.isNotBlank()
            libraryDescription.text = library.description
            libraryDescription.isVisible = !library.description.isNullOrBlank()
            librarySummary.text = library.licenceSummary
            librarySummary.isVisible = library.licenceSummary.isNotBlank()
            root.onSingleLaunchClick { onLibrary(library) }
        }
    }

    class Row(
        val binding: ItemLibraryCommonUtilsBinding,
    ) : RecyclerView.ViewHolder(binding.root)
}

/** The developer names of this library, or without developers the name of its organization. */
internal val Library.author: String
    get() =
        if (developers.isEmpty()) {
            organization?.name.orEmpty()
        } else {
            developers.mapNotNull { it.name }.joinToString(", ")
        }

/** The licences of this library by name, since their set has no order of its own. */
internal val Library.sortedLicences: List<License>
    get() = licenses.sortedBy { it.name }

/** The version and the licence names of this library, as its row shows them. */
internal val Library.licenceSummary: String
    get() = (listOfNotNull(artifactVersion?.takeIf(String::isNotBlank)) + sortedLicences.map { it.name }).joinToString(" · ")

/** The text of each licence of this library; a licence the list holds no text of shows its name and page. */
internal val Library.licenceText: String
    get() =
        sortedLicences.joinToString("\n\n") { licence ->
            licence.licenseContent?.takeIf(String::isNotBlank) ?: listOfNotNull(licence.name, licence.url).joinToString("\n")
        }
