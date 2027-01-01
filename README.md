# Common utils

The shared parts of my Android apps: ready-made screens in One UI style, helpers for everyday Android tasks, and a backup engine. The screens use the [One UI design library](https://github.com/tribalfs/oneui-design) by tribalfs.

[![Version](https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2FLemkinator%2Fcommon-utils%2Fmain%2Fgradle%2Flibs.versions.toml&query=%24.versions%5B%27common-utils%27%5D&label=version&color=0969da)](https://github.com/Lemkinator/common-utils/packages) [![CI](https://img.shields.io/github/actions/workflow/status/Lemkinator/common-utils/ci.yml?branch=main&label=CI)](https://github.com/Lemkinator/common-utils/actions/workflows/ci.yml) [![Coverage](https://img.shields.io/codecov/c/github/Lemkinator/common-utils?label=coverage)](https://codecov.io/gh/Lemkinator/common-utils)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="common-utils-app/src/test/screenshots/oobe_default_dark.png">
  <img src="common-utils-app/src/test/screenshots/oobe_default.png" width="150" alt="Onboarding">
</picture>&nbsp;
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="common-utils-app/src/test/screenshots/settings_default_dark.png">
  <img src="common-utils-app/src/test/screenshots/settings_default.png" width="150" alt="Settings">
</picture>&nbsp;
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="common-utils-app/src/test/screenshots/about_default_dark.png">
  <img src="common-utils-app/src/test/screenshots/about_default.png" width="150" alt="About the app">
</picture>&nbsp;
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="common-utils-app/src/test/screenshots/about_me_default_dark.png">
  <img src="common-utils-app/src/test/screenshots/about_me_default.png" width="150" alt="About me">
</picture>&nbsp;
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="common-utils-app/src/test/screenshots/libs_default_dark.png">
  <img src="common-utils-app/src/test/screenshots/libs_default.png" width="150" alt="Open source licenses">
</picture>

## Apps that use it

<table>
  <tr>
    <td><a href="https://github.com/Lemkinator/OneUrl"><img src="https://raw.githubusercontent.com/Lemkinator/OneUrl/main/img/OneURL_squircle.png" width="40" alt=""></a></td>
    <td><a href="https://github.com/Lemkinator/OneUrl"><b>OneURL</b></a><br>Shortens links and makes QR codes.</td>
  </tr>
  <tr>
    <td><a href="https://github.com/Lemkinator/Sudoku"><img src="https://raw.githubusercontent.com/Lemkinator/Sudoku/main/img/Sudoku_squircle.png" width="40" alt=""></a></td>
    <td><a href="https://github.com/Lemkinator/Sudoku"><b>Sudoku</b></a><br>Sudoku with levels and a daily puzzle.</td>
  </tr>
  <tr>
    <td><a href="https://github.com/Lemkinator/GetIcon"><img src="https://raw.githubusercontent.com/Lemkinator/GetIcon/main/img/GetIcon_squircle.png" width="40" alt=""></a></td>
    <td><a href="https://github.com/Lemkinator/GetIcon"><b>Get Icon</b></a><br>Shows and saves the icon of any installed app.</td>
  </tr>
</table>

## Add it to an app

| Artifact | Content |
| --- | --- |
| `common-utils-app` | The screens above and the backup pages. Includes the other two. |
| `common-utils-android` | Only the helpers: sharing, export, clipboard, dialogs, links, in-app review. |
| `common-utils-backup` | Only the backup engine, for Kotlin Multiplatform (Android, JVM and Wasm). |

```kotlin
implementation("io.github.lemkinator:common-utils-app:<version>")
```

All artifacts share the version in the badge above. An app needs Android 8.0 (API 26) or newer.

The artifacts are on GitHub Packages, which asks for a GitHub user name and a [token](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-gradle-registry) with the scope `read:packages`. Keep both in the `gradle.properties` of your user folder, not in the project.

<details>
<summary>Repositories for <code>settings.gradle.kts</code></summary>

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        listOf("lemkinator/common-utils", "tribalfs/oneui-design").forEach { repository ->
            maven("https://maven.pkg.github.com/$repository") {
                credentials {
                    username = providers.gradleProperty("ghUsername").get()
                    password = providers.gradleProperty("ghAccessToken").get()
                }
            }
        }
    }
}
```

</details>

The design library replaces some AndroidX modules, so an app must [exclude the originals](build-logic/app-plugins/src/main/kotlin/de/lemke/commonutils/gradle/SeslForks.kt). The setup of the screens, the Hilt modules and the backup is in [CLAUDE.md](CLAUDE.md).

I make this library for my own apps, so a new minor version can change or remove functions.

## License

[Apache License 2.0](LICENSE)

## Stats

![Activity of the last 30 days](https://repobeats.axiom.co/api/embed/61dfa06aca8ff95627bc7f603a2b01e5cab49252.svg)

<a href="https://codecov.io/gh/Lemkinator/common-utils"><img src="https://codecov.io/gh/Lemkinator/common-utils/graphs/sunburst.svg" width="260" alt="Coverage per file"></a>&nbsp;
<a href="https://www.star-history.com/?repos=Lemkinator%2Fcommon-utils&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=Lemkinator/common-utils&type=date&theme=dark&legend=top-left">
    <img src="https://api.star-history.com/chart?repos=Lemkinator/common-utils&type=date&legend=top-left" width="480" alt="Star history">
  </picture>
</a>
