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

import android.content.Context
import android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP
import androidx.test.core.app.ApplicationProvider
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import de.lemke.commonutils.test.R as TestR

@RunWith(RobolectricTestRunner::class)
class BackupRulesRobolectricTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `the shipped rule files hold no rule`() {
        context.backupRules().shouldBeEmpty()
    }

    @Test
    fun `an exclude is listed with its section`() {
        context.backupRules(TestR.xml.test_backup_rules, TestR.xml.test_data_extraction_rules).shouldContainExactly(
            "full-backup-content: include sharedpref .",
            "full-backup-content: exclude sharedpref device.xml",
            "cloud-backup: exclude database app",
            "device-transfer: exclude file secrets",
        )
    }

    @Test
    fun `a rule file in the place of the other fails`() {
        val error =
            shouldThrow<IllegalStateException> {
                context.backupRules(R.xml.commonutils_data_extraction_rules, R.xml.commonutils_backup_rules)
            }

        error.message shouldBe "The root tag is <data-extraction-rules>, not <full-backup-content>"
    }

    @Test
    fun `a manifest that turns the backup off fails`() {
        context.applicationInfo.flags = context.applicationInfo.flags and FLAG_ALLOW_BACKUP.inv()

        val error = shouldThrow<IllegalStateException> { context.backupRules() }

        error.message shouldBe "The manifest turns the backup off"
    }
}
