# Architecture

MVC-style Android app: Activities and Fragments talk directly to a Room
database through DAOs and a global in-memory cache. There is no repository
layer and no DI framework.

## Package layout (`org.oar.gymlog`)

- `model/` — domain models (Exercise, Variation, Workout, Bit, Weight, ...).
- `room/` — Room `AppDatabase`, `entities/`, `daos/`, `Converters.kt`, and the
  `EntityMappable<T>` interface.
- `service/` — business logic (Dropbox, JSON dump, period/stat calculations).
- `ui/` — Activities/Fragments grouped by feature; `ui/common/` holds shared
  base classes, custom views, and dialogs.
- `util/` — `Data` cache, extensions (`util/extensions/`), and helpers.

## Activity base-class hierarchy

All are in `ui/common/`:

- `ResultLauncherAppCompatActivity` — base that manages `ActivityResultLauncher`
  registration.
- `BindingAppCompatActivity<T: ViewBinding>` — inflates the ViewBinding in
  `onCreate` via a passed-in `(LayoutInflater) -> T`.
- `DatabaseAppCompatActivity<T>` — adds the DB-loading lifecycle (below).

`DatabaseAppCompatActivity` is the pattern every data-backed Activity follows:

1. `onCreate` sets `binding.root.alpha = 0f`.
2. `preLoad(savedInstanceState)` runs on the UI thread before data loads.
3. `dbThread { db -> ... }` runs `onLoad(savedInstanceState, db)` on the
   database thread. `onLoad` returns an `Int`: `CONTINUE` (0) proceeds,
   `ERROR_WITHOUT_MESSAGE` (-1) finishes silently, anything else is a string
   resource id shown as a toast before `finish()`.
4. On success, `onDelayedCreate` runs on the UI thread and the root view fades
   in (200 ms alpha animation).

Fragments under the bottom nav extend `ResultLauncherFragment` and do not use
this DB lifecycle directly.

## Activity results and parent refresh

- `ResultLauncherAppCompatActivity` and `ResultLauncherFragment` wrap
  `startActivityForResult(intent, IntentReference.X)` and dispatch to
  `onActivityResult(intentReference, data)` on the caller. Launch the child
  with `startActivityForResult` (not plain `startActivity`) whenever the parent
  must react to its result.
- When a child changes/deletes persisted data shown by the parent, it calls
  `ComponentsExts.mustRefreshParent()` before leaving (`finish()` or navigating
  away). This sets `RESULT_OK` with extra `"refresh" = true`.
- The parent checks `data.getBooleanExtra("refresh", false)` in
  `onActivityResult` and reloads its list/state from `Data` or the database.

## Threading model

- `util/SafeLooper.kt` lazily creates a `HandlerThread` per instance and posts
  `() -> Unit` runnables to it. `isCurrentThread` lets callers short-circuit.
- `util/extensions/DatabaseExts.kt` owns `dbLooper = SafeLooper("database-thread")`
  and the `Context.db` extension, which lazily builds and caches the single
  `AppDatabase` in `_db`.
- Always route DB access through one of:
  - `Context.dbThread { db -> ... }` (fire-and-forget),
  - `suspend Context.dbThreadSuspend { db -> ... }` (suspend wrapper),
  - `suspend Context.dbThreadSuspendable { db -> ... }` (for suspend DB work).
- Never touch the database or `Data` mutable state from the main thread; UI
  updates go through `runOnUiThread` or the activity's delayed-create callback.

## Room layer

- `AppDatabase` (`room/AppDatabase.kt`): version **1**, `exportSchema = false`,
  `@TypeConverters(Converters::class)`, 15 entities (Gym, Exercise, Variation,
  Muscle, two cross-refs for primary/secondary muscles, Bit, Bar, Training,
  Workout, WorkoutExercise, WorkoutSet, Weight, WeightPeriod,
  WeightPeriodModification).
- Models implement `EntityMappable<T>` and expose `toEntity()`; DAOs return
  entities that business code wraps back into models.
- Cross-references: `ExerciseMuscleCrossRef` (primary) and
  `SecondaryExerciseMuscleCrossRef` (secondary).

## List rendering

Many lists use custom scroll views instead of `RecyclerView`:
`SimpleListView` / `MultipleListView` / `CommonListView` in
`ui/common/components/listView/`, each driven by a `*ListHandler` class
(e.g. `WorkoutsListHandler`, `TrainingListHandler`). Row types implement small
interfaces like `ITrainingBitRow` / `IWorkoutSetRow`. New list screens follow
this same pattern.
