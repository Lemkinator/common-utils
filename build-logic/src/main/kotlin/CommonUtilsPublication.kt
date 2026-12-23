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
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPom

/** The POM fields that every published module shares. */
internal fun MavenPom.commonUtilsPom(
    name: String,
    description: Provider<String>,
) {
    this.name.set(name)
    this.description.set(description)
    url.set("https://github.com/Lemkinator/common-utils")
    developers {
        developer {
            id.set("Lemkinator")
            this.name.set("Leonard Lemke")
            email.set("leo@leonard-lemke.com")
            url.set("https://www.leonard-lemke.com")
            timezone.set("Europe/Berlin")
        }
    }
    scm {
        connection.set("scm:git:git://github.com/Lemkinator/common-utils.git")
        developerConnection.set("scm:git:ssh://github.com/Lemkinator/common-utils.git")
        url.set("https://github.com/Lemkinator/common-utils")
    }
    issueManagement {
        system.set("GitHub Issues")
        url.set("https://github.com/Lemkinator/common-utils/issues")
    }
    licenses {
        license {
            this.name.set("Apache-2.0")
            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            distribution.set("repo")
        }
    }
}

/** The GitHub Packages repository that every published module publishes to. */
internal fun PublishingExtension.gitHubPackages(project: Project) {
    repositories {
        maven {
            name = "GitHubPackages"
            url = project.uri("https://maven.pkg.github.com/lemkinator/common-utils")
            credentials {
                username = project.githubProperty("ghUsername")
                password = project.githubProperty("ghAccessToken")
            }
        }
    }
}
