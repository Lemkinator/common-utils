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

import com.mikepenz.aboutlibraries.entity.Developer
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.entity.Organization
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

private fun library(
    developers: List<Developer> = emptyList(),
    organization: Organization? = null,
    artifactVersion: String? = null,
    licenses: Set<License> = emptySet(),
) = Library(
    uniqueId = "org.example:library",
    artifactVersion = artifactVersion,
    name = "Library",
    description = null,
    website = null,
    developers = developers,
    organization = organization,
    scm = null,
    licenses = licenses,
)

private fun developer(name: String?) = Developer(name = name, organisationUrl = null)

private fun licence(
    name: String,
    url: String? = null,
    content: String? = null,
) = License(name = name, url = url, licenseContent = content, hash = name)

private val organization = Organization(name = "Org", url = null)

class LibraryTextsTest : ShouldSpec(
    {
        context("author") {
            should("join the developer names") {
                library(developers = listOf(developer("Ada"), developer(null), developer("Grace"))).author shouldBe "Ada, Grace"
            }
            should("name the organization of a library without developers") {
                library(organization = organization).author shouldBe "Org"
            }
            should("be empty without developers and organization") {
                library().author shouldBe ""
            }
            should("be empty for a developer without a name, organization or not") {
                library(developers = listOf(developer(null)), organization = organization).author shouldBe ""
            }
        }
        context("licenceSummary") {
            should("be empty without version and licence") {
                library().licenceSummary shouldBe ""
            }
            should("list the licences by name and leave a blank version out") {
                library(artifactVersion = " ", licenses = setOf(licence("MIT"), licence("Apache"))).licenceSummary shouldBe
                    "Apache · MIT"
            }
        }
        context("licenceText") {
            should("be empty without a licence") {
                library().licenceText shouldBe ""
            }
            should("show the name and page of a licence without a text") {
                val licences =
                    setOf(
                        licence("C"),
                        licence("A", content = "MIT text"),
                        licence("B", url = "https://example.org/licence", content = " "),
                    )

                library(licenses = licences).licenceText shouldBe
                    """
                    MIT text

                    B
                    https://example.org/licence

                    C
                    """.trimIndent()
            }
        }
    },
)
