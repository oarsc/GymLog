# Build and toolchain

Gradle project with a single `:app` module. Versions are pinned in
`gradle/libs.versions.toml` (the version catalog); avoid hardcoding versions in
build files.

## Pinned versions

- Gradle wrapper: **9.6.0** (`gradle/wrapper/gradle-wrapper.properties`)
- Android Gradle Plugin (AGP): **9.4.1**
- Kotlin: **2.2.10**
- compileSdk / targetSdk: **35**, minSdk: **34**, Java target: **11**
- Room: **2.7.0** (runtime + compiler via **kapt**, not KSP)
- Dropbox SDK: **7.0.0** (`dropbox-core-sdk` + `dropbox-android-sdk`)
- MPAndroidChart: **v3.1.0** (pulled from **jitpack.io**)
- Navigation: **2.8.9**, Material: **1.12.0**, Flexbox: **3.0.0**
- androidx.core:core-ktx **1.15.0**, core-splashscreen **1.0.1**

`app/build.gradle.kts` sets `applicationId`/`namespace` = `org.oar.gymlog`,
`versionCode = 1`, `versionName = "2.0"`, and enables `viewBinding`.

## Build commands

```bash
./gradlew assembleDebug        # debug APK
./gradlew assembleRelease      # release APK
./gradlew installDebug         # install on connected device/emulator
./gradlew test                 # unit tests (JVM)
./gradlew connectedAndroidTest # instrumented tests (needs device)
./gradlew lint                 # static analysis
./gradlew clean
```

## Gotchas

- **The root `AGENTS.md` lists outdated versions** (Kotlin 2.0.21, Gradle
  8.13.0, Room 2.6.1). Trust `gradle/libs.versions.toml` and the wrapper
  properties instead.
- `minSdk = 34` means the app only runs on Android 14 or newer.
- Release builds have minification disabled (`isMinifyEnabled = false`);
  `proguard-rules.pro` exists but is not active.
- Room uses `kapt` (`kotlin-kapt` plugin and `room-compiler`). There is no KSP
  setup.
- Repositories are Google + Maven Central + jitpack (required for
  MPAndroidChart). `settings.gradle.kts` uses
  `RepositoriesMode.FAIL_ON_PROJECT_REPOS`.
- No CI/CD, no detekt/ktlint, no code coverage reporting.
