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
package de.lemke.commonutils.backup

import de.lemke.commonutils.backup.core.BackupEngine
import de.lemke.commonutils.backup.core.BackupExport
import de.lemke.commonutils.backup.core.BackupReadResult
import de.lemke.commonutils.backup.core.BackupRefusal
import de.lemke.commonutils.backup.core.BackupSigner
import de.lemke.commonutils.backup.core.ImportMode
import de.lemke.commonutils.backup.core.Item
import de.lemke.commonutils.backup.core.MemorySection
import de.lemke.commonutils.backup.core.app
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.ByteArrayInputStream
import java.util.Base64

private const val GOLDEN_MANIFEST =
    """{"kind":"backup","format":1,"app":"oneurl","appVersionCode":100,"createdAt":"2026-10-27T14:30:00+01:00",""" +
        """"sections":[{"id":"items","version":1,"entries":2}]}"""

private const val GOLDEN_ITEMS = """{"entries":[{"key":"a","value":1},{"key":"ü","value":2}]}"""

private const val GOLDEN_SIGNATURE =
    """{"alg":"HMAC-SHA256","keyId":"golden","mac":"b46c698cbd96990d1f39a150308faf51628dc437f56e901da062cbcdf69e09d6"}"""

private const val GOLDEN_PLAIN = """
    UEsDBBQACAgIAMBzW10AAAAAAAAAAAAAAAANAAAAbWFuaWZlc3QuanNvbiWNQQrCMBRE7zJbU/iJopCdeAVxIy5i8oVQm4QkdVN6d791MzDMvJkFY0wBFk/n
    x7lA4ZXr5DqsVnClSJITz/WNzd64tpjTJQeWBpGCr+w6h7MQMGSOg6bBnK76YPdkiXakRQVu7LuQDfa+IP4eY+epSfL5b26PnHqNLCWzPtYvUEsHCAYrjU6A
    AAAAnAAAAFBLAwQUAAgICADAc1tdAAAAAAAAAAAAAAAAEwAAAHNlY3Rpb25zL2l0ZW1zLmpzb26rVkrNKynKTC1WsoquVspOrVSyUkpU0lEqS8wpTVWyMqzV
    gYke3oMQNqqNrQUAUEsHCCKnoBcuAAAAOgAAAFBLAQIUABQACAgIAMBzW10GK41OgAAAAJwAAAANAAAAAAAAAAAAAAAAAAAAAABtYW5pZmVzdC5qc29uUEsB
    AhQAFAAICAgAwHNbXSKnoBcuAAAAOgAAABMAAAAAAAAAAAAAAAAAuwAAAHNlY3Rpb25zL2l0ZW1zLmpzb25QSwUGAAAAAAIAAgB8AAAAKgEAAAAA
"""

private const val GOLDEN_SIGNED = """
    UEsDBBQACAgIAMBzW10AAAAAAAAAAAAAAAANAAAAbWFuaWZlc3QuanNvbiWNQQrCMBRE7zJbU/iJopCdeAVxIy5i8oVQm4QkdVN6d791MzDMvJkFY0wBFk/n
    x7lA4ZXr5DqsVnClSJITz/WNzd64tpjTJQeWBpGCr+w6h7MQMGSOg6bBnK76YPdkiXakRQVu7LuQDfa+IP4eY+epSfL5b26PnHqNLCWzPtYvUEsHCAYrjU6A
    AAAAnAAAAFBLAwQUAAgICADAc1tdAAAAAAAAAAAAAAAAEwAAAHNlY3Rpb25zL2l0ZW1zLmpzb26rVkrNKynKTC1WsoquVspOrVSyUkpU0lEqS8wpTVWyMqzV
    gYke3oMQNqqNrQUAUEsHCCKnoBcuAAAAOgAAAFBLAwQUAAgICADAc1tdAAAAAAAAAAAAAAAADgAAAHNpZ25hdHVyZS5qc29uDcgxDoMwDADAv3imkpMQN+6G
    usDQqS9w7JgBWuaq4u9kvPuD7Cs8YH5Nz9t7nmImGGBrv8X6rsdu7dvjI9pZR1LiotWYmNGCJ5aQMWFx8RwoFtMx3T1TYwwmSFGrmhM3ZCM4L1BLBwjBuG1C
    ZAAAAG8AAABQSwECFAAUAAgICADAc1tdBiuNToAAAACcAAAADQAAAAAAAAAAAAAAAAAAAAAAbWFuaWZlc3QuanNvblBLAQIUABQACAgIAMBzW10ip6AXLgAA
    ADoAAAATAAAAAAAAAAAAAAAAALsAAABzZWN0aW9ucy9pdGVtcy5qc29uUEsBAhQAFAAICAgAwHNbXcG4bUJkAAAAbwAAAA4AAAAAAAAAAAAAAAAAKgEAAHNp
    Z25hdHVyZS5qc29uUEsFBgAAAAADAAMAuAAAAMoBAAAAAA==
"""

private val goldenItems = listOf(Item("a", 1), Item("ü", 2))

private val goldenSigner = HmacSha256BackupSigner("golden", "golden-file-key".encodeToByteArray())

private fun filesOf(archive: String): MutableMap<String, ByteArray> =
    ZipBackupContainer.read(ByteArrayInputStream(Base64.getMimeDecoder().decode(archive))).shouldBeInstanceOf<ZipRead.Files>().files

private fun engine(
    store: MutableList<Item>,
    signer: BackupSigner? = null,
) = BackupEngine(setOf(MemorySection(store = store)), DirectBackupTransaction(), app, { "2026-10-27T14:30:00+01:00" }, signer)

private suspend fun BackupEngine.replaceWith(archive: String) {
    val ready = read(filesOf(archive)).shouldBeInstanceOf<BackupReadResult.Ready>()
    restore(ready, ImportMode.REPLACE)
}

class BackupGoldenArchiveTest : ShouldSpec(
    {
        should("unzip the plain archive to its manifest and section bytes") {
            filesOf(GOLDEN_PLAIN).mapValues { it.value.decodeToString() } shouldBe
                mapOf("manifest.json" to GOLDEN_MANIFEST, "sections/items.json" to GOLDEN_ITEMS)
        }
        should("unzip the signed archive to its signature too") {
            filesOf(GOLDEN_SIGNED).mapValues { it.value.decodeToString() } shouldBe
                mapOf("manifest.json" to GOLDEN_MANIFEST, "sections/items.json" to GOLDEN_ITEMS, "signature.json" to GOLDEN_SIGNATURE)
        }
        should("restore the plain archive without a signer") {
            val store = mutableListOf<Item>()
            engine(store).replaceWith(GOLDEN_PLAIN)
            store shouldBe goldenItems
        }
        should("restore the signed archive with its key and refuse the plain one") {
            val store = mutableListOf<Item>()
            engine(store, goldenSigner).replaceWith(GOLDEN_SIGNED)
            store shouldBe goldenItems
            engine(store, goldenSigner).read(filesOf(GOLDEN_PLAIN)) shouldBe BackupReadResult.Refused(BackupRefusal.Tampered)
        }
        should("sign an export of the same entries with the same MAC") {
            val export = engine(goldenItems.toMutableList(), goldenSigner).export().shouldBeInstanceOf<BackupExport.Files>()
            export.files.getValue("signature.json").decodeToString() shouldBe GOLDEN_SIGNATURE
        }
    },
)
