# Data loading and cache

All loaded data lives in the singleton `util/Data.kt` (`object Data`). There is
no reactive state; callers read `Data` directly after startup completes.

## `Data` fields

- `exercises: MutableList<Exercise>`, `workouts: MutableList<Workout>` —
  the main entities.
- `muscles: List<Muscle>` — fixed enum `Muscle.entries` (14 groups), each with
  `id = ordinal + 1`; never loaded from DB as data.
- `bars: MutableList<Bar>`, `gyms: MutableList<Gym>`.
- `weights: MutableMap<LocalDate, Weight>` — daily body weights.
- `gym: Gym?` (currently selected), `training: Training?` (current session),
  `superSet: Int?`, `weightPeriod: WeightPeriod?`.
- `loaded: Boolean` (`@Volatile`) — guards reloads.

Accessors (`getGym`, `getBar`, `getExercise`, `getMuscle`, `getVariation`,
`getWorkout`) throw `LoadException` when the id is not found.

## Startup (`Init.kt`)

`MainActivity.onCreate` calls `Init.startUp(lifecycleScope) { firstOpen -> ... }`:

1. Sets `AppCompatDelegate` night mode from the `THEME` preference.
2. Requests `POST_NOTIFICATIONS` permission (suspend wrapper), creates the
   notification channel, and prompts for exact-alarm access if needed.
3. If `Data.exercises.isEmpty()`, loads conversion parameters from prefs, then
   reads muscles from DB via `dbThreadSuspend { muscleDao().getOnlyMuscles() }`.
   - Empty muscle table → `onEnd(true)` (first launch) → `firstLoad(...)`.
   - Otherwise → `loadData(db)` then `onEnd(false)`.

`firstLoad` shows a confirm dialog. Choosing import opens a JSON document
picker and hands the URI to `LoadActivity` (which finishes MainActivity);
choosing default calls `InitialDataService.persist(assets, ...)` to seed
`assets/initialData.json`, then `loadData`.

## `loadData(db)` (runs on the DB thread)

Rebuilds `Data` in this order:

- Bars and gyms from their DAOs.
- Exercises via `exerciseDao().getAllWithMusclesAndVariations()`, resolving
  primary/secondary muscle ids against `Data.muscles` and wrapping variations
  (default variation name localized, sorted first).
- The current `Training` (`trainingDao().getCurrentTraining()`).
- Today's weight period via `updateTodayWeightPeriod()`.
- Workouts: loads all `WorkoutExercise` and `WorkoutSet` rows once, groups them
  by parent id in maps, then assembles nested objects (avoids N+1 queries).
- `weights` map keyed by `LocalDate`, value = stored int divided by 100.

`Context.ensureDataLoaded(db)` is the idempotent guard used by
`DatabaseAppCompatActivity`; it no-ops when `Data.loaded` is true.

## Mutations

`Data` is not reactive: after any DB insert/update/delete, update the cache
explicitly (e.g. `Data.workouts.add(workout)` after inserting a workout,
`Data.gyms.add(gym)` for a gym). Run writes on `dbThread` and report UI
feedback with `runOnUiThread` / `MessagingExts`.
