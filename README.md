<!--suppress HtmlDeprecatedAttribute CheckImageSize-->
<div align="center">

[![Website](https://img.shields.io/website?down_color=red&down_message=offline&up_color=blue&up_message=online&url=https%3A%2F%2Fwww.leonard-lemke.com)](https://www.leonard-lemke.com/rr)
[![License](https://badgen.net/badge/license/Apache%202.0/blue)](https://opensource.org/licenses/Apache-2.0)
[![API Level](https://badgen.net/badge/API/26%2B/green)](https://android-arsenal.com/api?level=26)
[![Kotlin](https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2FLemkinator%2Fcommon-utils%2Fmain%2Fgradle%2Flibs.versions.toml&query=%24.versions.kotlin&label=kotlin&color=7F52FF&logo=kotlin)](https://kotlinlang.org/)

[![Last Commit](https://badgen.net/github/last-commit/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils/commits/)
[![Issues](https://badgen.net/github/open-issues/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils/issues)
[![Pull Requests](https://badgen.net/github/open-prs/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils/pulls)
[![Contributors](https://badgen.net/github/contributors/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils/graphs/contributors)

[![Repo Size](https://img.shields.io/github/repo-size/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils)
[![Lines of Code](https://sloc.xyz/github/Lemkinator/common-utils)](https://github.com/Lemkinator/common-utils)
[![CodeFactor](https://www.codefactor.io/repository/github/lemkinator/common-utils/badge/main)](https://www.codefactor.io/repository/github/lemkinator/common-utils/overview/main)
[![codecov](https://codecov.io/gh/Lemkinator/common-utils/graph/badge.svg)](https://codecov.io/gh/Lemkinator/common-utils)

# Common utils

This lib consists of common utils that I use in my Android Apps.

<img loading="lazy" src="common-utils-app/src/test/screenshots/about_default_dark.png" height="350" alt="About"/>
<img loading="lazy" src="common-utils-app/src/test/screenshots/about_me_default_dark.png" height="350" alt="About me"/>
<img loading="lazy" src="common-utils-app/src/test/screenshots/libs_default_dark.png" height="350" alt="Open source libraries"/>
<img loading="lazy" src="common-utils-app/src/test/screenshots/oobe_default_dark.png" height="350" alt="Onboarding"/>
<img loading="lazy" src="common-utils-app/src/test/screenshots/settings_default_dark.png" height="350" alt="Settings"/>

<br><br>

## Modules

| Artifact | Content |
| --- | --- |
| `io.github.lemkinator:common-utils-app` | Screens, settings, backup screens, onboarding and the rest. Depends on `common-utils-android` and `common-utils-backup` with `api`. |
| `io.github.lemkinator:common-utils-android` | The base for every Android app: the gated page start (`singleLaunchActivity`, `popOverOrStartActivity`), the Play in-app review, sharing, export, clipboard, dialog, URL and lifecycle helpers. It needs `oneui-design`, nothing else of this library. |
| `io.github.lemkinator:common-utils-backup` | Backup export and import engine for Kotlin Multiplatform (JVM, Android and wasmJs): sections, merge rules and signature. The zip container runs on JVM and Android. |

An app without screens of this library depends on `common-utils-android`. All artifacts share one version, and each
package keeps its name in every artifact that holds it.

<br><br>

## Pages in One UI 9 style

- `HomeBackgroundView` (in `common-utils-android`) in the `backdrop` slot of a `ToolbarLayout`: a pale light in the app's color that moves slowly and follows the
  time of day. A test sets its `clock`.
- `NavDrawerLayout.setupAdaptiveNavigation(navigationView)`: a large screen gets the drawer with its rail. A phone gets no drawer, so
  the page shows a menu if the function returns false. `MenuItem.badgeOnAppUpdate(context)` marks the "About app" entry of that menu.
- `FloatingPreferenceFragment`: a preference list that scrolls behind the floating bars and ends above them.
- `?attr/commonutilsColorOnPrimary`: readable text and icons on `colorPrimary`, black or white below 4.5:1. An app needs no setup; a
  Robolectric screenshot test calls `Context.startColorOnPrimaryCheck()` first.
- `SearchView.useSolidSearchPlate()` (in `common-utils-android`): keeps the search field at the bottom dark in dark mode while the color
  palette of One UI is on. Call it in `SearchModeListener.onSearchModeToggle`.
- First start page: an app overrides points 2 and 3 through `commonutils_oobe2_title`, `commonutils_oobe2_summary` and the drawable
  `commonutils_oobe2_icon`, and the same names with `3`.

<br><br>

## Hilt coroutine bindings

The library ships the qualifiers `@IoDispatcher`, `@DefaultDispatcher`, `@MainDispatcher` and `@ApplicationScope`.
`CommonUtilsCoroutinesModule` provides them and installs itself nowhere. An app opts in by including it:

```kotlin
@Module(includes = [CommonUtilsCoroutinesModule::class])
@InstallIn(SingletonComponent::class)
interface AppCoroutinesModule
```

An app that includes it must drop its own bindings for `@IoDispatcher`, `@DefaultDispatcher`, `@MainDispatcher` and
`@ApplicationScope` (a duplicate binding is a Dagger compile error), and its Dagger/Hilt version must be at least the
library's.

`CommonUtilsInAppReviewModule` provides `InAppReview` as `PlayInAppReview(settings)` the same way; it needs a
`SettingsRepository` binding:

```kotlin
@Module(includes = [CommonUtilsInAppReviewModule::class])
@InstallIn(SingletonComponent::class)
interface InAppReviewModule
```

The app keeps its own `@InstallIn` wrapper module that includes `CommonUtilsInAppReviewModule`; tests replace that wrapper
with `@TestInstallIn(replaces = [InAppReviewModule::class])` and bind `FakeInAppReview`. The app must drop its own
binding for `InAppReview` (a duplicate binding fails compilation). An app without `common-utils-app` builds
`PlayInAppReview(cooldown)` over its own `InAppReviewCooldown`.

<br><br>

## Konsist test fixtures

The testFixtures Konsist rules (`assertArchitecture`, `assertClassBodyOrder`, `assertNoCommonUtilsTypeExtensions`,
`assertLaunchLatchConventions`, `assertHiltTestRuleConventions`) are built and tested against the Konsist version in
`gradle/libs.versions.toml` only. A consuming app must use that Konsist version.

<br><br>

## Apps using Common utils

<div>
  <a href="https://github.com/Lemkinator/oneurl"><img src="https://github-readme-stats.vercel.app/api/pin/?username=Lemkinator&repo=oneurl&title_color=0891b2&text_color=ffffff&icon_color=0891b2&bg_color=1c1917&hide_border=true&locale=en"  alt="OneURL"/></a>
  <a href="https://github.com/Lemkinator/sudoku"><img src="https://github-readme-stats.vercel.app/api/pin/?username=Lemkinator&repo=sudoku&title_color=0891b2&text_color=ffffff&icon_color=0891b2&bg_color=1c1917&hide_border=true&locale=en"  alt="Sudoku"/></a>
  <a href="https://github.com/Lemkinator/geticon"><img src="https://github-readme-stats.vercel.app/api/pin/?username=Lemkinator&repo=geticon&title_color=0891b2&text_color=ffffff&icon_color=0891b2&bg_color=1c1917&hide_border=true&locale=en"  alt="GetIcon"/></a>
</div>

<br><br>

## Stats

![Alt](https://repobeats.axiom.co/api/embed/61dfa06aca8ff95627bc7f603a2b01e5cab49252.svg "Repobeats analytics image")

<br>

## Code Coverage

[![Coverage Sunburst](https://codecov.io/gh/Lemkinator/common-utils/graphs/sunburst.svg)](https://codecov.io/gh/Lemkinator/common-utils)

<br>

<a href="https://www.star-history.com/?repos=Lemkinator%2Fcommon-utils&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=Lemkinator/common-utils&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=Lemkinator/common-utils&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=Lemkinator/common-utils&type=date&legend=top-left" />
 </picture>
</a>

</div>
