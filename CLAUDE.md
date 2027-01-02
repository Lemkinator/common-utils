# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working
with code in this repository.

## Overview

Android utility libraries published to GitHub Packages as `io.github.lemkinator:common-utils-app`,
`common-utils-android` and `common-utils-backup`. Four modules: `:common-utils-app`, `:common-utils-android`,
`:common-utils-backup` and the unpublished `:test-support`.
The build also publishes `common-utils-gradle-plugin`, the shared build configuration of the Android apps.
See `gradle/libs.versions.toml` for SDK and language versions.

## Modules

- `:common-utils-android` (`io.github.lemkinator:common-utils-android`, same version): the base for every Android app,
  without screens, Hilt, Lottie or Compose. It holds the helpers for page starts and the launch latch
  (`SingleLaunchUtils.kt`, `PopOverOrStartUtils.kt`, `ExpandAppBarOnBackCallback.kt`), the in-app review (`InAppReview`,
  `PlayInAppReview`, `InAppReviewCooldown`, the Play `review` dependency), sharing, export, clipboard, dialog, URL,
  email, toast, color, search field and lifecycle helpers, `HomeBackgroundView`, `SaveLocation`, `RecentColors`, and their strings and test fixtures. It
  depends on `oneui-design`, not on `:common-utils-app`.
  `WindowKind` (`WindowKind.kt`) is the one source for "this window is a One UI pop-over" (a device other than One UI is always `FullScreen`): every
  `popOverOrStartActivity` overload starts a pop-over page when the launching activity is itself a pop-over.
- `:common-utils-backup` (`io.github.lemkinator:common-utils-backup`, same version): the backup engine as a Kotlin
  Multiplatform library with a `jvm` and a `wasmJs` target; Android takes the jvm artifact. See "Backup".
  `src/testShared/kotlin` holds the in-memory sections that its tests and the tests of `:common-utils-app` share; `:common-utils-app` compiles
  that folder into its unit tests, so it uses public API only.
- `:common-utils-app` (`io.github.lemkinator:common-utils-app`): the screens, the settings store, the backup screens,
  onboarding, Hilt modules and everything else. It re-exports `:common-utils-android` and `:common-utils-backup` with
  `api`, so an app that depends on it also gets their classes and test fixtures.
- `:test-support`: an Android library that no publication includes. It holds the Robolectric helpers that the tests of
  `:common-utils-app` and `:common-utils-android` share: `DestroyActivitiesRule`, `DrainMainLooperRule`, `LatchTestActivity` (registered in
  its manifest), `LatchTestFragment`, `LaunchLatchRobolectricTest`, `StartActivityFailingContext` and
  `FakeInAppReviewCooldown`. Both modules add it with `testImplementation(project(":test-support"))`. Put a helper
  that only these tests use there; put one that apps call in the testFixtures of the module that owns the type.
- `launchGated`, `singleLaunchOrNull`, `admitsLaunchPreparation`, `runContained`, `launchForOutcome` and
  `deleteDocument` are public in `:common-utils-android` only so that the other modules can call them. They carry
  `@InternalCommonUtilsApi`, a `RequiresOptIn(ERROR)` marker: the build opts every module in through the Kotlin
  compiler options, an app that calls one fails to compile, and the ABI validation lists the marker as a non-public
  marker, so they are not in the dump.
- `SettingsRepository` implements `InAppReviewCooldown`, the narrow interface `:common-utils-android` reads and writes
  `lastInAppReview` through. `PlayInAppReview` and the `showInAppReview*` functions take an `InAppReviewCooldown`.
  `CommonUtilsInAppReviewModule` in `:common-utils-app` provides `PlayInAppReview(settings)`.
- `build-logic/` is an included build with the convention plugins: `commonutils.code-quality` (group, version, Spotless,
  Detekt, dependency analysis), `commonutils.android-library` (Android, lint, explicit API, opt-in marker, SESL
  exclusions), `commonutils.kmp-library` (the jvm and wasmJs targets, lint, explicit API, the `detektMain` and
  `detektTest` tasks), `commonutils.publishing` (the Maven publication under the project name; a module sets
  `description`), `commonutils.kmp-publishing` (the publications of a multiplatform module; a
  module sets `description`), `commonutils.api-validation` (the `apiBuild`, `apiCheck` and `apiDump` tasks of an Android
  module), `commonutils.coverage` (the 100 % Kover floor, of the debug variant or of the jvm target),
  `commonutils.managed-device` (the one Gradle Managed Device, `pixel9Api35`; only `:common-utils-app` applies it, because only it holds device tests)
  and `commonutils.root`. The build uses `app-plugins` itself, so the SESL exclusions, detekt, Spotless Kotlin, the
  managed device and the unit-test setup (`Test.configureUnitTests()`) have one source for the library and the apps.
- `build-logic/app-plugins/` publishes `io.github.lemkinator:common-utils-gradle-plugin`, with the version of the
  library. It holds four plugins (package `de.lemke.commonutils.gradle`). An app lists all it uses in its root `plugins`
  block:
  - `io.github.lemkinator.android-app` (`:app`): AGP, Hilt, KSP, AboutLibraries, android-junit, baseline profile,
    Kover, Roborazzi and code quality, with SDK levels, signing, build types, lint, tests, SESL exclusions and Spotless
    XML. `androidApp { coverageFloor = 99 }` sets a Kover floor other than 100. The app script runs after the plugin, so
    it can override each value.
    Every build type signs with the debug key, and `validateSigningRelease` warns when a release carries it. Only a real
    release signs `release` with the release key: with `-PreleaseSigning` (any value but `false`) or the variable
    `RELEASE_STORE_FILE`. It takes `releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias` and
    `releaseKeyPassword`, or the variables of these names (`RELEASE_STORE_FILE`), and fails if one is missing.
  - `io.github.lemkinator.android-benchmarks` (`:benchmarks`): SDK levels, target `:app`, profile device and code
    quality.
  - `io.github.lemkinator.code-quality` (a plain module; the two above apply it): Spotless Kotlin, detekt over `src` with
    type resolution in `check`, dependency analysis.
  - `io.github.lemkinator.android-root` (root project): Spotless for `*.gradle.kts`, the dependency analysis severities.
  Every tool is `compileOnly`: the consumer's version catalog and root `plugins` block pick the tool versions. The
  plugins read six versions from the catalog `libs` by name: `compileSdk`, `compileSdkMinor`, `targetSdk`, `jvmTarget`,
  `ktlint` and `detekt`. They also need `config/detekt/detekt.yml` and the headers in `config/spotless/`. A dropped
  check stays green in a consumer, so `./gradlew :build-logic:app-plugins:test` runs the published plugins on a fixture
  app. It plants faults for lint (also in a dependency module), typed detekt (`:app` main, debug, release, test,
  testShared, androidTest and testFixtures, `:engine` main and test, `:benchmarks` main), the shared `detekt.yml`,
  Spotless (Kotlin, XML, build scripts), the Kover floor and the hand-written names next to its exclusions, the three
  failing severities of the dependency analysis and a red unit test. It expects the signing key of each build
  type, R8 and resource shrinking with both rule files in the release, the SESL core in place of
  `androidx.core:core-ktx`, and the class `StoreScreenshots` on no test task but `testReleaseUnitTest -PstorePictures`. A new check or guarding setting gets a planted fault or a literal expectation there.
- Each published module has its own ABI dump (`common-utils-app/api`, `common-utils-android/api`, `common-utils-backup/api`) and Kover floor.
  `:common-utils-app` declares an internal `NoCoverage` annotation.
  `:common-utils-backup` checks its ABI with the validation of the Kotlin Gradle plugin, for jvm and klib.

## Build Commands

```bash
./gradlew build          # Build the library
./gradlew clean          # Clean build outputs
./gradlew tasks          # List all tasks
./gradlew assembleRelease
./gradlew test           # Run unit tests
./gradlew koverVerifyDebug    # Coverage floor of the Android modules (debug variant)
./gradlew koverVerifyJvm      # Coverage floor of the multiplatform module
./gradlew :common-utils-backup:jvmTest :common-utils-backup:wasmJsNodeTest  # Its tests, on the JVM and on Node
./gradlew apiCheck       # Compare the public ABI of each module with its api/<module>.api dump
./gradlew apiDump        # Rewrite the api dumps after an intended API change
./gradlew buildHealth    # Dependency analysis report and gate
./gradlew detektMain detektTest  # Detekt with type resolution; check and CI run these
./gradlew :common-utils-app:pixel9Api35DebugAndroidTest  # Device tests on the managed device
./gradlew :build-logic:app-plugins:test  # The build plugins on a fixture app
```

Tests live under `common-utils-app/src/test/java/de/lemke/commonutils/`, `common-utils-android/src/test/java/de/lemke/commonutils/` and
`common-utils-backup/src/{commonTest,jvmTest}/kotlin/`; the shared helpers of the Android tests live in
`test-support/src/main/java/de/lemke/commonutils/`.

**Test stack**: Kotest 6 (`ShouldSpec` style) for pure Kotlin tests; plain JUnit 4
(`@RunWith(AndroidJUnit4::class)`) for every Android/Robolectric test. Konsist
for architecture rules.

**`ShadowFileProvider`** (published testFixtures) — Robolectric shadow for both
`FileProvider.getUriForFile` overloads and the provider's `query`, `getType`, `openFile` and
`delete`, which normalizes paths to `/` before matching; apply
`@Config(shadows = [ShadowFileProvider::class])` instead of `mockkStatic(FileProvider::class)`
whenever a test needs a real (not stubbed) URI or reads one back through a `ContentResolver`, since
the stock implementation compares raw `getCanonicalPath()` strings and throws on Windows. The shadow
resolves roots per call and keeps no strategy cache. It throws for the `external-path` and `external-media-path` tags, which stock supports. `FileProviderContentContract` calls
`resetFileProviderCache()` in its own `@After`, so no subclass can drop it: stock `getUriForFile` caches the path strategy per authority
and Robolectric does not attach the provider again for the next test, so a root cached by the previous test makes it throw.
`resetFileProviderCache()` attaches a fresh `FileProvider` to each declared provider that is not exported and grants URI
permissions, once per authority; `FileProvider.attachInfo` drops that authority from the cache.
`FileProviderContentContract` (`src/testShared`) holds the stock-provider tests; the Robolectric shadow test and
`StockFileProviderInstrumentedTest` (stock `FileProvider` on a device) both run it.

**`assertLaunchLatchConventions`** (published testFixtures,
`LaunchLatchConventions.kt`): each app's Konsist `CodingConventionsTest` calls
`Konsist.scopeFromProduction().assertLaunchLatchConventions()`. It fails on raw
activity launches, raw result registration and every `show`/`showNow` whose
receiver is no allowlisted non-dialog type. An app passes its own non-dialog
types as `extraShowReceivers`.

**`assertNoMockedOwnTypes`** (published testFixtures, `MockingConventions.kt`): each app's Konsist
`CodingConventionsTest` calls `Konsist.scopeFromTest().assertNoMockedOwnTypes()`. It fails on
a `mockk`, `spyk`, `mockkClass`, `mockkStatic`, `mockkObject` or `mockkConstructor` call and on a `@MockK`,
`@RelaxedMockK` or `@SpyK` property whose type the project declares: own types get a fake, MockK stays at external
boundaries. The KDoc lists the forms it detects and the inferred-type cases it misses.

**Published testFixtures** declare kotest, coroutines-test, JUnit 4, Hilt testing, Konsist and Robolectric as
`compileOnly`, so a consumer keeps its own versions and adds the ones its fixture groups need to its own test classpath:

- `MainDispatcherExtension(dispatcher)` — Kotest extension; sets a fresh test `Dispatchers.Main` around each root test.
  Needs kotest and coroutines-test.
- `PausableDispatcher(delegate, whileResumed)` — holds blocks dispatched between `pause()` and `resume()`; `resume()`
  hands them to the delegate in dispatch order and no later block overtakes them. `WhileResumed.Dispatch` (default)
  hands every other block to the delegate; `WhileResumed.RunInPlace` runs it in place like `Dispatchers.Unconfined`.
  Needs only kotlinx-coroutines.
- `HiltTestRule(this)` and `assertHiltTestRuleConventions()` — the one Hilt rule of a `@HiltAndroidTest`; it closes
  everything registered with `closeAfterTest` after the test. The rule needs hilt-android-testing and JUnit 4; the
  convention check also needs Robolectric and Konsist, built and tested against the version in `gradle/libs.versions.toml` only.
- `assertClassBodyOrder()`, `assertArchitecture(rootPackage)`, `assertNoCommonUtilsTypeExtensions()` and
  `assertLaunchLatchConventions()` — Konsist rules that each app's `CodingConventionsTest` and `ArchitectureTest`
  call on `Konsist.scopeFromProduction()`. Need Konsist; built and tested against the version in `gradle/libs.versions.toml` only.
- `assertNoMockedOwnTypes()` — Konsist rule that each app's `CodingConventionsTest` calls on `Konsist.scopeFromTest()`.
  Needs Konsist; built and tested against the version in `gradle/libs.versions.toml` only.
- `assertBackupConventions()` — Konsist rule that each app with a backup calls on `Konsist.scopeFromProduction()`: no class
  is both `@Entity` and `@Serializable`. Needs Konsist.
- `assertStorageCalls(known)` — Konsist rule that each app's `CodingConventionsTest` calls on `Konsist.scopeFromProduction()`, with
  the storage calls per file name: an unlisted call fails, and so does a listed call that is gone. Files with the same name share
  an entry. Needs Konsist.
- `Context.backupRules()` — each `include` and `exclude` of the backup rule files that the merged manifest names; it fails if the
  manifest turns the backup off or names no file, or a file stands in the place of the other. Needs Robolectric.
- `BackupSectionContract<E>` and `DirectBackupTransaction` — the tests every backup section runs through `BackupEngine`
  (JUnit 4; see "Backup"), and a transaction that runs in place. `FakeBackupDocuments` fakes `BackupDocuments`; `BackupEngine.exportFiles()` returns the files of
  an export and fails on `BackupExport.TooLarge`.
- `testBackupScreenDeps(engine, dispatcher, documents, sectionLabels)` — builds the `BackupScreenDeps` that an app view model injects;
  a Hilt test binds it with `@BindValue`.
- `RecordingDocumentsProvider` (records and performs `deleteDocument`), `ShadowFileProvider`, `Activity.receivePickerResult`
  (returns the picker intent it answered),
  `File.hasPngSignature`, `RecordingIntentLauncher` — export and launcher fakes. The provider and the shadow need Robolectric.
- `Context.cacheWriteUriPattern(pathName, directoryName, fileName)` and `Context.cacheFileOf` — the content URI layout of a
  cache write; `directoryName` is `share` or `clipboard`.
- `FakeInAppReview(available)` (`canShow()` returns `available`; records `showIfPossible`/`showOrFinish` calls; `showOrFinish` finishes the activity) — the fake of the `InAppReview` interface that `PlayInAppReview(cooldown)` implements; it also drives `showInAppReviewOnBack`.
- `Intent.shouldBePopOverTo(cls, options)`, `Intent.shouldBePopOverFromPopOverTo(cls, options)` and
  `Intent.shouldBePlainStartTo(cls, options)` — assert the started intent and its options bundle (the `intent` and `options` of
  Robolectric's `IntentForResult`) after `popOverOrStartActivity` or `singleLaunchActivity`: the target class, the single-top flag
  (pop-over from a full-window screen only; a start from inside a pop-over and a plain start have none) and the activity options (a plain start has none). They do not check the
  pop-over position. They live in the `:common-utils-android` testFixtures. `popOverOrStartActivity` started
  from an activity that is itself a pop-over (`WindowKind.PopOver`) starts a pop-over page, so `shouldBePopOverFromPopOverTo` holds there.
- `idleMainLooper`, `awaitMainLooperUntil`, `ActivityScenario.read` and `returnFromLaunchedScreen` (Robolectric);
  `ActivityScenario.waitUntil` and `RecyclerView.isSettled` (instrumented).
- `XmlPullParser.readPaletteMetadata()` — the entries of an app's `meta_<app>.xml`, from the built resource or from the source file
  of another build type. Needs no test library.
- `Context.startColorOnPrimaryCheck()` — starts the check of `ColorOnPrimaryProvider` in a Robolectric test. Call it in `@Before` of
  each screenshot test, or a golden shows a text color that the app never shows.
- `Activity.tapHomeSearchPill()` — taps the pill of `ToolbarLayout.showHomeSearchView`; it fails without a visible pill.
- `captureEachLanguage(picture, languages)` and the qualifiers in `StoreScreen` — write the Google Play pictures of an app's
  `StoreScreenshots` class. `testReleaseUnitTest -PstorePictures` runs it (`android-app` plugin). Needs Robolectric, Roborazzi and Espresso.
- `SynchronousLottieRule` and `ViewGroup.pinLottieAnimations(progress)` — a screenshot always holds the same Lottie frame. The
  face of `NoEntryView` is transparent at frame 0, so pin it at 0.5. The rule needs JUnit 4.
- `ViewModel.clearForTest()` — cancels `viewModelScope` and calls `onCleared`.

**Robolectric + JUnit 5**: See the shared Robolectric/JUnit 5 policy in
`~/.claude/android-rules/test-setup.md`. This repo previously bridged Robolectric onto JUnit 5 via the
experimental `tech.apter.junit5.jupiter:robolectric-extension`; it was reverted because
that bridge only isolates state **per test class**, not per test method, which let shared
Robolectric/Android state leak between a class's own test methods (worked around at the
time by hand-draining the main Looper, or collapsing multiple tests into one) and,
because Robolectric reuses its sandbox classloader across test classes with identical
`@Config`, potentially between unrelated classes too. `AndroidJUnit4` hands a local test to
Robolectric, which resets Robolectric's own shadowed framework/Looper state before every test method, which
removed the need for hand-draining *that* state. It does **not** reset real third-party
static singletons (see next paragraph) — those still need manual `@After` cleanup.

Every `@HiltAndroidTest` Robolectric activity test must destroy its launched
`ActivityController` in `@After` — `AppCompatDelegate.setDefaultNightMode()` recreates
every live `AppCompatActivity` process-wide (including ones left over from a previous test
class), and a leaked activity's Hilt injection then fails against its now-dead test
component. More generally: Robolectric only resets its **own** shadowed framework
statics between tests — a real third-party static singleton (e.g.
`com.google.android.material.snackbar.SnackbarManager`)
is not a shadow and keeps whatever state a previous test left it in. Drain/reset any such
singleton after each test, not just defensively before it — for pending main-Looper tasks,
add `@get:Rule val drainMainLooper = DrainMainLooperRule()` rather than hand-rolling an
`@After` method per test class.

**`@NoCoverage`** (each module declares its own internal `NoCoverage`; Kover reads it through `annotatedBy`): it sits only on
`inline` functions whose callers are tested, because Kotlin copies an inline body into each caller and the definition itself
never runs. `NoCoverageConventionsTest` fails on the mark on any other declaration. The Kover class excludes of each
module hold only generated code (Hilt, data binding, `BuildConfig`); no hand-written class pattern hides code.

## Dependency Analysis

`./gradlew buildHealth` runs in the `check-formatting` CI job. It fails on unused dependencies, incorrect
configurations and unused annotation processors; other advice warns. Advice about used transitive dependencies is
ignored: do not declare a transitive artifact only to satisfy it, and keep no version-less catalog entry for one. The
`dependencyAnalysis {}` block in the root `build.gradle.kts` holds the `oneui` and `robolectric` facade bundles and the
`hilt-android` exclude. The `oneui` bundle silences "remove `api(libs.oneui.design)`" and the `robolectric` bundle silences "change
`libs.robolectric` from `api` to `implementation`", both advice for `:test-support`. Each bundle names its primary and only the
transitive internals the report lists, so it never masks a declared artifact; add a bundle only when `buildHealth` reports
advice that one fixes.
`hilt-android` is excluded from the incorrect-configuration check: the plugin reads the types Hilt generates into the
module as public API, while the library keeps Hilt `implementation` (see Hilt). `oneui-design` and the testFixtures
`androidx.test:core` are `api` because their types appear in the public API. Report:
`build/reports/dependency-analysis/build-health-report.txt`.

## Pre-commit Hook

Enable local static-analysis checks before every commit:

```bash
git config core.hooksPath .githooks
```

`common-utils-app/lint.xml` lists the approved Overdraw files.

Detekt runs with type resolution through `./gradlew detektMain detektTest`: together they analyze every source set once.
The `release` tasks skip the source sets `debug` already analyzes. The plugin adds each component's compiled classes
to the task's `libraries`, so generated view binding, `BuildConfig` and Hilt classes resolve. The androidTest task
skips `src/testShared`, which the unit-test task analyzes. `check` depends on, and CI runs, `detektMain` and
`detektTest`, not the plain `detekt` task, which has no type resolution, so rules that need it stay silent. The
pre-commit hook runs plain `detekt` only, so type-aware rules run in `check` and CI. The hook does not replace
`./gradlew detektMain detektTest`; run it before you push.

The hook runs `spotlessCheck detekt` and exits 1 with a `./gradlew spotlessApply` reminder on failure. If the build queue
exits 75 or 76, nothing ran: the hook exits with that code and a message that says so. It also fails fast
with a targeted message if `core.autocrlf=true` is detected.

## Architecture

**Multi-module utility library** (`:common-utils-app`, plus `:common-utils-android` and `:common-utils-backup` that it re-exports and the
unpublished `:test-support`) — ships opt-in Hilt modules and one ViewModel, `BackupViewModel`, which hosts
the backup flow of the settings screen.
Code is organized into:

- **Helpers** (`ui/utils/` in both Android modules): extension functions on `Context`, `Activity` and `Fragment`
  (e.g., `SharingUtils.kt`, `URLUtils.kt`, `EmailUtils.kt`).
- **Pre-built Activities** (`ui/activity/`): Drop-in About, Settings,
  OOBE, open source licenses and AboutMe screens.
- **Screen setup** (`setupCommonUtilsSettingsActivity`, `setupCommonUtilsAboutMeActivity` and
  `setupCommonUtilsAboutActivity`, `ActivityUtils.kt`): call each in `Application.onCreate`. A screen that the system recreates
  after process death reads the setup when it is created, so a later call misses it. The About Me share action reads
  its callback at tap time, so a later call applies there.
- **UI Widgets** (`ui/widget/`): `NoEntryView`, `HomeBackgroundView` (`:common-utils-android`; its goldens stay in
  `:common-utils-app`, because only that module has Roborazzi).
- **Page parts**: `setupAdaptiveNavigation` and `badgeOnAppUpdate` (`DrawerUtils.kt`), `FloatingPreferenceFragment`.
- **Text on the primary color** (`ColorOnPrimaryProvider.kt`): use `ButtonStyle.Colored` or `?attr/commonutilsColorOnPrimary`, never a
  fixed white. `ColorOnPrimaryProvider`, a content provider without data, starts a check in each activity: it compares the color of the
  theme with `colorPrimary`, which the color palette of One UI can replace, and sets black or white below 4.5:1. A theme set after
  `super.onCreate` drops that choice. Robolectric does not start the provider: a
  screenshot test calls `Context.startColorOnPrimaryCheck()` (testFixtures).
- **Data layer** (`data/`): `SettingsRepository.kt`
  (SharedPreferences-backed app settings) and `DelegatesAdvanced.kt`
  (type-safe `ReadWriteProperty` delegates for preferences).

**UI stack**: Samsung OneUI Design system (`io.github.tribalfs:oneui-design`)
is the UI framework. Screens are Views with View Binding; the library uses no Compose.

**Key dependencies**: Lottie (animations), AboutLibraries core (the data behind the license
screen), Play Core (in-app updates + reviews), Splashscreen.

**Dependency exclusions**: Many AndroidX libraries are excluded in the
`commonutils.android-library` convention plugin to avoid version conflicts with OneUI Design's
bundled dependencies — be careful when adding new dependencies.

## Preference XML ↔ Settings Binding Convention

See the shared convention in `A:\repo\android\CLAUDE.md` — applies to this library's own screens
(`CommonUtilsSettingsActivity`) exactly as it does to every consumer app.

## Version Policy

See the shared version policy in `A:\repo\android\CLAUDE.md`. Two additional exceptions specific to
this library:

1. **`oneui-design`** — versioned against OneUI major releases (e.g. `0.9.10+oneui8`); review
   manually per bump.
2. **Hilt version** — must match consumer apps to avoid duplicate-class errors. Renovate's `hilt`
   group bumps both repos together.

## Backup

Export and import of an app's data to one file under the app's own extension, such as `.oneurl`; the content is a zip.
The engine lives in `:common-utils-backup`, package `de.lemke.commonutils.backup.core`. Its `commonMain` (no `android.*`,
`androidx.*`, `java.*` or `javax.*` import, guarded by `ArchitectureTest`) holds the manifest, read, upgrade, validate,
Merge, Replace and the optional signature interface. `jvmMain` holds `zipBackup` and `unzipBackup`,
`HmacSha256BackupSigner` and the offset stamps. `jvmMain` compiles against the Java 8 API (`-Xjdk-release`): lint checks
no API level outside an Android module. `common-utils-app/src/main/java/de/lemke/commonutils/backup/` holds the Android layer:
`BackupDocuments`, `BackupStateHolder`, `BackupViewModel`.

A section id matches `[a-z0-9_-]+`; the engine refuses another id. The engine also refuses an empty section set, so an app with the backup module binds at least one section. An export that exceeds an import limit returns
`BackupExport.TooLarge` instead of files the import refuses; the holder deletes the partial document and shows
`BackupResult.ExportTooLarge`.

An app opts in with:

- one `BackupSection<E>` per data kind, bound `@Binds @IntoSet`; a `MergeableSection` adds merge rules and
  enables Merge, otherwise the app offers Replace only. Entries are `@Serializable` DTOs, never Room entities.
- one `BackupSectionLabel(sectionId, @StringRes label)` per section, `@Provides @IntoSet`: the import preview names the
  section by it, or by its id if the app binds none.
- `BackupApp(id, versionCode, BackupFileExtension(".oneurl"))`, whose extension (a dot, 1 to 16 lowercase letters or digits, no default)
  names the saved file `<App>_export_yyyy_MM_dd_HH_mm_ss.<ext>`, and a `BackupTransaction` bound to its database transaction (an object expression: the interface has a
  generic method, so no lambda).
- `@Module(includes = [CommonUtilsBackupModule::class])` on its own module, with `CommonUtilsCoroutinesModule` bound for
  `@DefaultDispatcher`, plus `R.xml.preferences_backup` in the preference list it passes to
  `setupCommonUtilsSettingsActivity`, called during process start (`Application.onCreate`) because the list is static
  and a recreated screen after process death needs it. The module binds `BackupScreenDeps`; the settings fragment injects
  `Optional<BackupScreenDeps>` through Hilt, so it needs no static setup and works after process death. An app without
  the module binds nothing and the screen removes the Import/Export category.
  An app view model that hosts its own backup screen injects `BackupScreenDeps`, calls `stateHolder(viewModelScope)`
  and passes `sectionLabels` to `bindBackupPreferences`.

For an import from a tap on a file, an app adds a `VIEW` intent filter to its main activity and starts its settings
screen with `Intent.putTappedFile`. `CommonUtilsSettingsActivity` then reads the file. An own settings screen calls
`BackupStateHolder.onImportFilePicked` with `Intent.tappedFile` on its first creation.
An app that takes shared files adds a second filter: `SEND` with `application/octet-stream` and no scheme.

The save picker uses `application/octet-stream`, because SAF appends `.zip` to a title when the type is `application/zip`;
the open picker accepts `application/zip` and `application/octet-stream`, and the import trusts only the manifest.

An app that signs its backups binds `@Provides fun signer(): BackupSigner = HmacSha256BackupSigner(keyId, key)` in its
module: its export carries `signature.json`, and its import refuses an unsigned file, or one with a changed manifest or section file, before any write. An
app without that binding exports and reads plain files, and ignores a signature it finds. The key never enters a repo.

`BackupSectionContract` and `assertBackupConventions()` (testFixtures) test a section through the whole engine.
Merge helpers `newerWins` and `higherRankWins` end in a total order, so every device keeps the same entry, only if
their `order` tells two different entries apart: pass `encodedOrder`, or the local entry stays on a tie.
Stamps in the file are ISO-8601 text with a UTC offset.
The import skips and counts an entry whose `upgrade`, decoding or `validate` throws any exception.
An `upgrade` step throws for an entry it cannot map.
The import refuses a file with no known section.
It refuses a section file with more than 100,000 entries.
It refuses a section file that nests deeper than 64 levels.
It refuses an entry of more than 100,000 values.
It refuses an entry of more than 1 MiB, counted between two separators.
A scan of the bytes finds the nesting, value and entry byte limits before any decode builds a tree.
The decode counts the entries of a section.
Size caps: 16 MiB uncompressed per section and 32 MiB in all.
The manifest holds at most 64 KiB, the signature file at most 4 KiB.
The import streams at most 33 MiB of the picked document.
It never holds the zip file in memory.
`BackupEngine.read` empties the map it receives.
Each section file leaves the map when its decode starts.
The reader decodes a section file one entry at a time.
While a section decodes, memory holds the section files still to come.
It also holds the bytes and the text of that section, one entry tree and the typed entries so far.
Turning the bytes into text needs a temporary buffer of up to twice the section size.
The manifest and the signature file obey the nesting limit.
A section file over a limit shows "The file could not be read."

## Launches and Exports

Helpers that start another screen return a `LaunchOutcome`. A RESUMED collector marks its
state handled when `LaunchOutcome.isSettled` is true; on `Dropped` the state stays pending.

- `startActivityForOutcome(intent, errorMessage)` — gated start; any start failure toasts `errorMessage`
  (default: the generic error). The share helpers pass the sharing-not-supported message.
- `launchCreateDocument(fileName, mimeType, extension, launcher)` — `ACTION_CREATE_DOCUMENT`
  picker for any type; `exportBitmap` is its PNG case.
- `registerForDocumentPick { pick -> }` (activity or fragment) — the picker launcher; it
  delivers a `DocumentPick`.
- `registerForOpenDocument { uri -> }` (activity or fragment) and `launchOpenDocument(mimeType, launcher)` — the gated
  picker for an existing document; `uri` is null when the user cancels. A device without a picker shows the error toast.
- `File.share(context, mimeType, title)` / `List<File>.share(context, mimeType, title)` — PNG and no chooser title by
  default.
- `BitmapExportStateHolder(scope, exporter)` — one save, copy or share at a time, exposed
  as `BitmapExport` state. Only `Running` blocks: a new export replaces a waiting `Result`, and a document
  created while one runs is deleted. The screen passes each `BitmapExport.Result` to
  `launchBitmapExport(result, picker)` and calls `onHandled(result)` when that returns true.
  Tests drive the holder with the testFixtures `FakeBitmapExporter`.
- Recent colors: `MAX_RECENT_COLORS`, `List<Int>.withRecentColor`, the
  `delegates.recentColors(default)` delegate, and `showColorPickerOnce(tag, color, recent)`.

## Hilt

Hilt is a same-module `implementation` dep: apps that include a module apply Hilt themselves, so the library
does not leak its Hilt version onto their compile classpath. Qualifier annotations (`@IoDispatcher`,
`@DefaultDispatcher`, `@MainDispatcher`, `@ApplicationScope`) ship compiled into the published AAR.

No binding installs itself into a consumer DI graph. An opt-in module carries `@DisableInstallInCheck` and apps include
it. The one `@InstallIn(SingletonComponent::class)` module of the library, `BackupScreenOptionalModule`, holds only
`@BindsOptionalOf BackupScreenDeps`: it adds no binding, so an app without a backup is unaffected.

`CommonUtilsCoroutinesModule` provides the four qualified bindings; an app opts in with:

```kotlin
@Module(includes = [CommonUtilsCoroutinesModule::class])
@InstallIn(SingletonComponent::class)
interface AppCoroutinesModule
```

An app that includes it must drop its own bindings for `@IoDispatcher`, `@DefaultDispatcher`, `@MainDispatcher` and
`@ApplicationScope` (a duplicate binding is a Dagger compile error), and its Dagger/Hilt version must be at least the
library's.

`CommonUtilsInAppReviewModule` provides `InAppReview` as `PlayInAppReview(settings)` (needs a `SettingsRepository` binding); an app
includes it from its own `InAppReviewModule`, which a test replaces with `@TestInstallIn` to bind `FakeInAppReview`. The app must drop its own `@Binds` for `InAppReview`, because a duplicate binding fails compilation.

Hilt modules need no ProGuard/R8 keep rules.

## Configuration

- Version catalog: `gradle/libs.versions.toml`
- Build config: configuration cache enabled, JVM max heap set in `gradle.properties`
- Maven artifacts: `io.github.lemkinator:common-utils-app`, `io.github.lemkinator:common-utils-android` and
  `io.github.lemkinator:common-utils-backup` (with `-jvm` and `-wasm-js`) at the version defined in
  `libs.versions.toml`
- Build plugin: `io.github.lemkinator:common-utils-gradle-plugin` and one marker per plugin id, at the same version
- Package namespace: `de.lemke.commonutils`; the R class of `:common-utils-android` is `de.lemke.commonutils.android.R`

## README

If a change makes a statement in `README.md` wrong or adds a main feature, update the README in the same branch.

## Releases

A push to main that changes the `common-utils` version in `gradle/libs.versions.toml` publishes, after the build plugin
test and the unit tests pass in the publish workflow. A release that
an app needs goes out once all checks are green; the maintainer decides on every other release. A release bumps the
patch number, or the minor number when compiled callers break (changed or removed public signatures).

A release publishes the library and the build plugin together. The plugin is built with this repository's Gradle
wrapper, and an app on an older Gradle can reject it. So update the wrapper of the apps first, then release the plugin.

If a publish fails halfway, rerun the workflow: it uploads the missing publications and fails on the published ones. A
publication with only part of its files stays incomplete; publish the next patch then.

## First-Run Flow

OneUI is activity-oriented; this lib is **multi-activity** (no single-activity /
Navigation Component). Shared screens (OOBE, About, AboutMe, Settings, Libs) are
activities. Fragments only for genuine sibling/tab content inside one screen.

First run = an ordered **chain of task-root activities**, OOBE first, advanced by
finish-then-start-next (`OnboardingUtils.kt`):

- `setupOnboarding(steps)` — app steps after OOBE (omit for OOBE-only apps).
- `onboardIfNeeded(versionCode, versionName, allowSkip)` — call FIRST in the launcher
  activity's `onCreate`, before inflating UI; returns `null` (caller must `?: return`)
  when it launched OOBE. `allowSkip` (gated by the app) honors `EXTRA_SKIP_ONBOARDING`
  for benchmarks.
- `advanceOnboarding()` — a step calls this when done; starts the next step or, past the
  last, commits `acceptedTosVersion` and starts the main activity. Returns a `LaunchOutcome`:
  on `Dropped` the step stays open and restores its controls.

A tapped file (`Intent.tappedFile`: a `VIEW` or a `SEND` of a `content` address) travels along the chain as the `data` of
each step intent, with the right to read it (`Intent.putTappedFile`); from the first step on it is a `VIEW`. A `Uri` in an
extra carries no right. The main activity gets it as from a tap.

The OOBE page shows three points. An app overrides points 2 and 3 with what it can do: the strings `commonutils_oobe2_title`,
`commonutils_oobe2_summary`, `commonutils_oobe3_title` and `commonutils_oobe3_summary` in each of its languages, and the
icons with `<drawable name="commonutils_oobe2_icon">@drawable/…</drawable>` (and `3`) in a values file. No point names a price,
ads, purchases or tracking. A language the library lacks needs the texts of all three points.

Why: each step is task root ⇒ predictive back = app exit, no main behind. Redirect
before building main ⇒ no leak on first start. Commit only past the last step ⇒
atomic (kill mid-chain replays from OOBE). Full chain on any first-run trigger
(install or TOS bump) for one uniform, reliable commit point.
