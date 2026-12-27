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
package de.lemke.commonutils.backup.core

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        entries.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

private const val MIB = 1024 * 1024
private val SECTION_CAP = MAX_SECTION_BYTES.toInt()
private val TOTAL_CAP = MAX_TOTAL_BYTES.toInt()

private fun readFiles(
    bytes: ByteArray,
    cap: Long? = null,
    sectionCap: Long? = null,
): UnzippedBackup =
    when {
        cap == null -> unzipBackup(ByteArrayInputStream(bytes))
        sectionCap == null -> unzipBounded(ByteArrayInputStream(bytes), cap)
        else -> unzipBounded(ByteArrayInputStream(bytes), cap, sectionCap)
    }

private fun filesOf(read: UnzippedBackup): Map<String, String> =
    read.shouldBeInstanceOf<UnzippedBackup.Files>().files.mapValues { it.value.decodeToString() }

private class CloseTrackingStream(input: InputStream) : FilterInputStream(input) {
    var closed = false

    override fun close() {
        closed = true
        super.close()
    }
}

class BackupZipJvmTest : ShouldSpec(
    {
        should("round-trip files with manifest first") {
            val bytes = zipBackup(mapOf("sections/items.json" to "S".encodeToByteArray(), "manifest.json" to "M".encodeToByteArray()))
            val zip = ZipInputStream(ByteArrayInputStream(bytes))
            generateSequence { zip.nextEntry?.name }.toList() shouldContainExactly listOf("manifest.json", "sections/items.json")
            filesOf(readFiles(bytes)) shouldBe mapOf("manifest.json" to "M", "sections/items.json" to "S")
        }
        should("unzip the bytes of a zip file") {
            val zip = zipOf("manifest.json" to "M".encodeToByteArray())

            filesOf(unzipBackup(zip)) shouldBe mapOf("manifest.json" to "M")
        }
        should("write and read no zip file once the job is canceled") {
            val zip = zipOf("manifest.json" to byteArrayOf(1))

            coroutineScope {
                launch {
                    cancel()
                    shouldThrow<CancellationException> { zipBackup(mapOf("manifest.json" to byteArrayOf(1))) }
                    shouldThrow<CancellationException> { unzipBackup(zip) }
                }
            }
        }
        should("round-trip a signature.json entry") {
            val bytes = zipBackup(mapOf("manifest.json" to "M".encodeToByteArray(), "signature.json" to "G".encodeToByteArray()))
            filesOf(readFiles(bytes)) shouldBe mapOf("manifest.json" to "M", "signature.json" to "G")
        }
        should("write every entry with the DEFLATED method") {
            val bytes = zipBackup(mapOf("manifest.json" to "M".encodeToByteArray(), "sections/a.json" to "A".encodeToByteArray()))
            val zip = ZipInputStream(ByteArrayInputStream(bytes))
            generateSequence { zip.nextEntry?.method }.toList() shouldContainExactly listOf(ZipEntry.DEFLATED, ZipEntry.DEFLATED)
        }
        should("return Invalid for a non-zip stream") {
            readFiles("this is not a zip".encodeToByteArray()) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for a truncated zip") {
            val whole = zipOf("manifest.json" to ByteArray(5000) { (it * 31).toByte() })
            readFiles(whole.copyOf(whole.size / 2)) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for corrupt compressed data") {
            val zip = zipOf("manifest.json" to "M".encodeToByteArray())
            // The first DEFLATE byte, behind the 30 byte local header and the name; 0x07 names the reserved block type.
            zip[30 + "manifest.json".length] = 0x07

            readFiles(zip) shouldBe UnzippedBackup.Invalid
        }
        should("throw the failure of an input that fails in mid-stream") {
            val random = Random(1)
            val whole = zipOf("manifest.json" to ByteArray(5000).also(random::nextBytes))
            val failing =
                object : FilterInputStream(ByteArrayInputStream(whole.copyOf(whole.size / 2))) {
                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int = super.read(b, off, len).takeIf { it >= 0 } ?: throw IOException("gone")
                }

            shouldThrow<IOException> { unzipBackup(failing) }.message shouldBe "gone"
        }
        should("return Invalid for an entry named ../evil.json") {
            readFiles(zipOf("manifest.json" to byteArrayOf(1), "../evil.json" to byteArrayOf(1))) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for an entry named files/../evil.json") {
            readFiles(zipOf("manifest.json" to byteArrayOf(1), "files/../evil.json" to byteArrayOf(1))) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for an unknown entry name") {
            readFiles(zipOf("manifest.json" to byteArrayOf(1), "notes.txt" to byteArrayOf(1))) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for a files entry with an empty segment") {
            readFiles(zipOf("manifest.json" to byteArrayOf(1), "files//a.png" to byteArrayOf(1))) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for a duplicate entry name") {
            val zip = zipOf("sections/aa.json" to byteArrayOf(1), "sections/bb.json" to byteArrayOf(2))
            val text = String(zip, Charsets.ISO_8859_1).replace("sections/bb.json", "sections/aa.json")
            readFiles(text.toByteArray(Charsets.ISO_8859_1)) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for a duplicate entry name under files/") {
            val zip = zipOf("manifest.json" to byteArrayOf(1), "files/a.png" to byteArrayOf(1), "files/b.png" to byteArrayOf(2))
            val text = String(zip, Charsets.ISO_8859_1).replace("files/b.png", "files/a.png")
            readFiles(text.toByteArray(Charsets.ISO_8859_1)) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for an entry name that is no valid UTF-8") {
            val zip = zipOf("sections/aa.json" to byteArrayOf(1))
            val name = "sections/aa.json".encodeToByteArray()
            val at = (0..zip.size - name.size).first { zip.copyOfRange(it, it + name.size).contentEquals(name) }
            zip[at + name.size - 1] = 0xFF.toByte()
            readFiles(zip) shouldBe UnzippedBackup.Invalid
        }
        should("return Invalid for a zip without entries") {
            readFiles(zipOf()) shouldBe UnzippedBackup.Invalid
        }
        should("skip an entry under files/ and return the rest") {
            val read = readFiles(zipOf("manifest.json" to "M".encodeToByteArray(), "files/images/a-1.png" to byteArrayOf(1, 2, 3)))
            filesOf(read) shouldBe mapOf("manifest.json" to "M")
        }
        should("return TooLarge when uncompressed bytes exceed the cap") {
            val zip = zipOf("manifest.json" to ByteArray(100_000))
            (zip.size < 1000) shouldBe true
            readFiles(zip, cap = 1000) shouldBe UnzippedBackup.TooLarge
        }
        should("pin the section cap to 16 MiB and the total cap to 32 MiB") {
            MAX_SECTION_BYTES shouldBe 16L * MIB
            MAX_TOTAL_BYTES shouldBe 32L * MIB
        }
        should("accept 16 MiB uncompressed in one section by default and refuse one byte more") {
            val cap = SECTION_CAP
            filesOf(readFiles(zipOf("sections/a.json" to ByteArray(cap)))).getValue("sections/a.json").length shouldBe cap
            readFiles(zipOf("sections/a.json" to ByteArray(cap + 1))) shouldBe UnzippedBackup.TooLarge
        }
        should("accept a manifest of 64 KiB and refuse one byte more") {
            filesOf(readFiles(zipOf("manifest.json" to ByteArray(64 * 1024)))).getValue("manifest.json").length shouldBe 64 * 1024
            readFiles(zipOf("manifest.json" to ByteArray(64 * 1024 + 1))) shouldBe UnzippedBackup.TooLarge
        }
        should("accept a signature of 4 KiB and refuse one byte more") {
            val manifest = "manifest.json" to byteArrayOf(1)
            filesOf(readFiles(zipOf(manifest, "signature.json" to ByteArray(4 * 1024)))).getValue("signature.json").length shouldBe 4 * 1024
            readFiles(zipOf(manifest, "signature.json" to ByteArray(4 * 1024 + 1))) shouldBe UnzippedBackup.TooLarge
        }
        should("read two sections of 16 MiB each") {
            val read = readFiles(zipOf("sections/a.json" to ByteArray(SECTION_CAP), "sections/b.json" to ByteArray(SECTION_CAP)))
            read.shouldBeInstanceOf<UnzippedBackup.Files>().files.mapValues { it.value.size } shouldBe
                mapOf("sections/a.json" to SECTION_CAP, "sections/b.json" to SECTION_CAP)
        }
        should("accept 32 MiB uncompressed in all by default and refuse one byte more") {
            val atCap = zipOf("files/a.bin" to ByteArray(TOTAL_CAP - SECTION_CAP), "sections/a.json" to ByteArray(SECTION_CAP))
            filesOf(readFiles(atCap)).keys shouldBe setOf("sections/a.json")
            val overCap = zipOf("files/a.bin" to ByteArray(SECTION_CAP + 1), "sections/a.json" to ByteArray(SECTION_CAP))
            readFiles(overCap) shouldBe UnzippedBackup.TooLarge
        }
        should("refuse 32 MiB and one byte spread over two sections and a manifest") {
            val sections = Array(2) { "sections/s$it.json" to ByteArray(SECTION_CAP) }
            readFiles(zipOf(*sections, "manifest.json" to byteArrayOf(1))) shouldBe UnzippedBackup.TooLarge
        }
        should("fit the largest accepted backup of incompressible bytes into the archive limit") {
            val random = Random(7)
            val sections = Array(2) { "sections/s$it.json" to ByteArray(SECTION_CAP).also(random::nextBytes) }
            val zip = zipBackup(mapOf(*sections))
            (zip.size > TOTAL_CAP) shouldBe true
            (zip.size <= MAX_ARCHIVE_BYTES) shouldBe true
            filesOf(readFiles(zip)).keys shouldBe setOf("sections/s0.json", "sections/s1.json")
        }
        should("apply the section cap to sections only") {
            val zip = zipOf("manifest.json" to ByteArray(600), "sections/a.json" to ByteArray(400))
            filesOf(readFiles(zip, cap = 1000, sectionCap = 500)).keys shouldBe setOf("manifest.json", "sections/a.json")
            readFiles(zipOf("sections/a.json" to ByteArray(501)), cap = 1000, sectionCap = 500) shouldBe UnzippedBackup.TooLarge
        }
        should("count a skipped files/ entry toward the cap") {
            readFiles(zipOf("files/big.bin" to ByteArray(2000), "manifest.json" to byteArrayOf(1)), cap = 1000) shouldBe
                UnzippedBackup.TooLarge
        }
        should("count every entry toward one shared cap") {
            val zip = zipOf("manifest.json" to ByteArray(600), "sections/a.json" to ByteArray(600))
            readFiles(zip, cap = 1000) shouldBe UnzippedBackup.TooLarge
            filesOf(readFiles(zip, cap = 1200)).keys shouldBe setOf("manifest.json", "sections/a.json")
        }
        should("accept a zip file of exactly the archive limit and refuse one byte more") {
            val zip = zipOf("manifest.json" to "M".encodeToByteArray())
            filesOf(unzipBounded(ByteArrayInputStream(zip), maxArchiveBytes = zip.size.toLong())).keys shouldBe
                setOf("manifest.json")
            unzipBounded(ByteArrayInputStream(zip), maxArchiveBytes = zip.size - 1L) shouldBe UnzippedBackup.TooLarge
        }
        should("refuse trailing bytes after the last entry that pass the archive limit") {
            val zip = zipOf("manifest.json" to "M".encodeToByteArray())
            unzipBounded(ByteArrayInputStream(zip + ByteArray(5000)), maxArchiveBytes = zip.size + 4999L) shouldBe
                UnzippedBackup.TooLarge
        }
        should("stop pulling from a stream that never ends once it passes the archive limit") {
            val zip = zipOf("manifest.json" to "M".encodeToByteArray())
            var served = 0L
            val endless =
                object : InputStream() {
                    override fun read(): Int = error("The container reads in blocks")

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        check(served < 1000 + 8 * 1024) { "Read past the archive limit" }
                        for (i in 0 until len) b[off + i] = if (served + i < zip.size) zip[(served + i).toInt()] else 0
                        served += len
                        return len
                    }
                }

            unzipBounded(endless, maxArchiveBytes = 1000) shouldBe UnzippedBackup.TooLarge
            (served in 1001..1000 + 8 * 1024) shouldBe true
        }
        should("check the job before each entry and stop at a throw") {
            val zip = zipOf("manifest.json" to byteArrayOf(1), "sections/a.json" to byteArrayOf(2), "sections/b.json" to byteArrayOf(3))
            var checks = 0

            shouldThrow<CancellationException> {
                unzipBackup(ByteArrayInputStream(zip)) { if (++checks == 2) throw CancellationException("canceled") }
            }
            checks shouldBe 2
        }
        should("close the input after a read, a refusal and a canceled read") {
            val zip = zipOf("manifest.json" to byteArrayOf(1), "sections/a.json" to byteArrayOf(2))

            val read = CloseTrackingStream(ByteArrayInputStream(zip))
            unzipBackup(read).shouldBeInstanceOf<UnzippedBackup.Files>()
            read.closed shouldBe true

            val refused = CloseTrackingStream(ByteArrayInputStream(zip))
            unzipBounded(refused, maxTotalBytes = 1) shouldBe UnzippedBackup.TooLarge
            refused.closed shouldBe true

            val canceled = CloseTrackingStream(ByteArrayInputStream(zip))
            shouldThrow<CancellationException> { unzipBackup(canceled) { throw CancellationException("canceled") } }
            canceled.closed shouldBe true
        }
    },
)
