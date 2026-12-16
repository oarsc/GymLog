# Project

GymLog is a single-module Android app for logging workouts and tracking body
weight. It is written in Kotlin and uses a classic MVC style with plain
Activities, Fragments, and a Room database. There is no dependency injection
framework, no Jetpack Compose, and no ViewModel usage in practice (the
lifecycle ViewModel dependency is declared but not used by the UI layer).

## What it does

- Log training sessions: exercises, variations, sets (bits), rest timers, and
  supersets.
- Manage reusable workout templates (exercises grouped into sets).
- Track body weight over time through "weight periods" with bulk/cut planning.
- Show statistics and a weight chart (MPAndroidChart), plus personal records
  ("top records").
- Backup and restore all data as a JSON dump via Dropbox.

## Entry point and navigation

- `MainActivity` is the launcher. It shows a splash screen, runs startup
  (`Init.startUp`), then inflates `ActivityMainBinding` with a bottom
  navigation view.
- Five bottom-nav destinations (defined in
  `app/src/main/res/navigation/mobile_navigation.xml`), start destination is
  Exercises:
  1. Workouts (`WorkoutsFragment`)
  2. Exercises / Muscles (`MusclesFragment`)
  3. Stats (`StatsFragment`)
  4. History (`HistoryFragment`)
  5. Preferences (`PreferencesFragment`)
- Everything else is a separate Activity (declared in the manifest), e.g.
  `TrainingActivity`, `RegistryActivity`, `ExercisesActivity`,
  `WeightPeriodsActivity`, `TopActivity`.

## Key facts

- Package: `org.oar.gymlog`, applicationId `org.oar.gymlog`.
- minSdk 34 (Android 14+), target/compileSdk 35. Main activity is locked to
  portrait.
- Database is a single Room instance, file name `gymlog-db`, version 1.
- The full data model is cached in memory in the `Data` object
  (`util/Data.kt`); see `code/DATA_FLOW.md`.
- Exercise images are loaded as assets with muscle-group masks, not drawable
  resources.
