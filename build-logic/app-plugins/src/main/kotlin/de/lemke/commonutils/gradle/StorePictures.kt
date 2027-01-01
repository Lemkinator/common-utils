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
package de.lemke.commonutils.gradle

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.HostTestBuilder
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

private const val STORE_TESTS = "*.StoreScreenshots"

/**
 * Lets `testReleaseUnitTest -PstorePictures` run the class `StoreScreenshots`, and only that class. The release build has the real
 * app name and no debug entries. Without the property it has no unit tests. No other test task ever runs the class.
 */
internal fun Project.configureStorePictures() {
    val drawsPictures = providers.gradleProperty("storePictures").isPresent
    extensions.configure<ApplicationAndroidComponentsExtension> {
        beforeVariants(selector().withBuildType("release")) {
            if (drawsPictures) it.hostTests.getValue(HostTestBuilder.UNIT_TEST_TYPE).enable = true
        }
    }
    tasks.withType<Test>().configureEach {
        if (drawsPictures && name == "testReleaseUnitTest") {
            filter.includeTestsMatching(STORE_TESTS)
            outputs.dir(layout.buildDirectory.dir("store")).withPropertyName("storePictures")
        } else {
            filter.excludeTestsMatching(STORE_TESTS)
        }
    }
}
