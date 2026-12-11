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
package de.lemke.commonutils

import de.lemke.commonutils.ui.utils.toBrowsableUrl
import de.lemke.commonutils.ui.utils.urlEncode
import de.lemke.commonutils.ui.utils.urlEncodeAmpersand
import de.lemke.commonutils.ui.utils.withHttps
import de.lemke.commonutils.ui.utils.withoutHttps
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class URLUtilsTest : ShouldSpec(
    {
        context("withHttps") {
            should("prepend https to bare domain") {
                "example.com".withHttps() shouldBe "https://example.com"
            }
            should("leave https URL unchanged") {
                "https://example.com".withHttps() shouldBe "https://example.com"
            }
            should("leave http URL unchanged") {
                "http://example.com".withHttps() shouldBe "http://example.com"
            }
            should("prepend https to path without scheme") {
                "example.com/path".withHttps() shouldBe "https://example.com/path"
            }
            should("leave upper-case HTTPS URL unchanged") {
                "HTTPS://x.com".withHttps() shouldBe "HTTPS://x.com"
            }
            should("leave capitalized Http URL unchanged") {
                "Http://x.com".withHttps() shouldBe "Http://x.com"
            }
            should("leave mixed-case hTtPs URL unchanged") {
                "hTtPs://x.com".withHttps() shouldBe "hTtPs://x.com"
            }
        }
        context("withoutHttps") {
            should("remove https scheme") {
                "https://example.com".withoutHttps() shouldBe "example.com"
            }
            should("remove http scheme") {
                "http://example.com".withoutHttps() shouldBe "example.com"
            }
            should("remove trailing slash") {
                "https://example.com/".withoutHttps() shouldBe "example.com"
            }
            should("leave plain domain unchanged") {
                "example.com".withoutHttps() shouldBe "example.com"
            }
            should("strip https then http from doubly-prefixed input") {
                "https://http://example.com".withoutHttps() shouldBe "example.com"
            }
        }
        context("urlEncodeAmpersand") {
            should("replace single ampersand") {
                "a&b".urlEncodeAmpersand() shouldBe "a%26b"
            }
            should("replace multiple ampersands") {
                "a&b&c".urlEncodeAmpersand() shouldBe "a%26b%26c"
            }
            should("leave string without ampersand unchanged") {
                "hello".urlEncodeAmpersand() shouldBe "hello"
            }
        }
        context("urlEncode") {
            should("encode space as plus") {
                "hello world".urlEncode() shouldBe "hello+world"
            }
            should("encode special characters") {
                "a&b".urlEncode() shouldBe "a%26b"
            }
            should("leave alphanumeric unchanged") {
                "abc123".urlEncode() shouldBe "abc123"
            }
        }
        context("toBrowsableUrl") {
            context("rewrites a git-only repository URL to its web page") {
                listOf(
                    "git@github.com:sfuhrm/sudoku.git",
                    "scm:git:git@github.com:sfuhrm/sudoku.git",
                    "git://github.com/sfuhrm/sudoku.git",
                    "ssh://git@github.com:22/sfuhrm/sudoku.git",
                    "scm:git:ssh://git@github.com/sfuhrm/sudoku",
                    "git+ssh://git@github.com/sfuhrm/sudoku/",
                    "ssh+git://git@github.com/sfuhrm/sudoku.git",
                    " git@github.com:sfuhrm/sudoku.git ",
                ).forEach { url -> should("rewrite '$url'") { url.toBrowsableUrl() shouldBe "https://github.com/sfuhrm/sudoku" } }
            }
            should("rewrite an ssh URL without a user on another host") {
                "ssh://gitlab.example.com/group/repo.git".toBrowsableUrl() shouldBe "https://gitlab.example.com/group/repo"
            }
            should("not double the slash of an absolute scp-style path") {
                "git@host.example.com:/srv/repo.git".toBrowsableUrl() shouldBe "https://host.example.com/srv/repo"
            }
            should("drop the scm:git: prefix of a web URL") {
                "scm:git:https://github.com/sfuhrm/sudoku".toBrowsableUrl() shouldBe "https://github.com/sfuhrm/sudoku"
            }
            context("keep any other URL") {
                listOf(
                    "https://github.com/sfuhrm/sudoku",
                    "https://github.com/sfuhrm/sudoku.git",
                    "mailto:dev@example.com",
                    "",
                ).forEach { url -> should("keep '$url'") { url.toBrowsableUrl() shouldBe url } }
            }
        }
    },
)
