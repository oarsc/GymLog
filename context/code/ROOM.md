# Room layer conventions

How entities are declared, mapped to/from models, and exposed through DAOs.
See `room/AppDatabase.kt` for the full entity/DAO list.

## Entities (`room/entities/`)

### Field and class conventions

- Entities are plain classes with **mutable `var` fields and default values**,
  not data classes with constructor params. Room requires this, and the JSON
  dumper (`JsonUtils.objectify`) also relies on `createInstance()` plus
  property setters, so keep a no-arg constructor.
- Primary keys are named `<entity>Id` (e.g. `exerciseId`, `variationId`,
  `bitId`, `workoutExerciseId`). Auto-generated ids use
  `@PrimaryKey(autoGenerate = true)`. Composite keys (cross-refs) use
  `@Entity(primaryKeys = [...])`. `MuscleEntity` uses a plain `@PrimaryKey`
  because the id is assigned manually from `Muscle.ordinal + 1`.
- `@Entity` names the table with `tableName` (snake_case, e.g. `"exercise"`,
  `"workout_exercise"`, `"exercise_x_muscle_group"`); otherwise the class name
  is used.
- Foreign keys are declared inline with `foreignKeys = [ForeignKey(...)]`,
  using `onDelete = ForeignKey.CASCADE` (owned children) or `SET_NULL`
  (optional reference, e.g. `VariationEntity.lastBarId`). `indices = [...]`
  covers FK columns and hot query paths; composite indexes list multiple
  columns (see `BitEntity`).

### Type converters (`room/Converters.kt`)

Registered once via `@TypeConverters(Converters::class)` on `AppDatabase`:

- `LocalDateTime` and `LocalDate` are stored as epoch millis `Long`.
- Enums (`WeightSpecification`, `ExerciseType`, `GymRelation`) are stored as
  `Short` via `.ordinal` / `entries[...]`.

### JSON annotations

`JsonUtils` reflection uses two runtime annotations on entity properties:

- `@NoJsonify` — exclude the field from the backup JSON dump (e.g. generated
  ids, `ExerciseEntity.lastTrained`).
- `@JsonFieldName("...")` — rename the field in the dump; `BitEntity` uses
  short keys (`"v"`, `"t"`, `"w"`, `"s"`) to shrink exports.

`// Last configs` is a common comment marking "last used" persisted UI state
(e.g. `lastTrained`, `lastWeightSpec`, `lastStep`, `lastRestTime`).

### Relations (`@Relation`)

Many-to-many and one-to-many reads use a nested wrapper class inside the
entity, e.g. `ExerciseEntity.WithMusclesAndVariations`:

- `@Embedded var exercise: ExerciseEntity?` for the parent.
- `@Relation(parentColumn, entityColumn)` for direct FK relations
  (`variations`).
- `@Relation(..., associateBy = Junction(XRef::class))` for junction-table
  relations (`primaryMuscles`, `secondaryMuscles`).

The default variation flag is stored as `def` in the entity but `default` in
the model, because `default` is a Kotlin keyword.

## Model ↔ entity mapping

- Models implement `room/EntityMappable<T>` (single method `toEntity(): T`).
- Each model has a secondary constructor `constructor(entity: XxxEntity)` that
  copies entity fields into model fields. Models hold object references (e.g.
  `Variation` holds `exercise: Exercise` and `bar: Bar?`); entities hold only
  FK ids (`exerciseId`, `lastBarId`).
- `toEntity()` builds the entity with an `.apply { ... }` block and can throw
  `SaveException` for validation (e.g. `Exercise.toEntity()` rejects empty
  name/image).
- One model can fan out to several entity rows: `Exercise` has
  `toMuscleListEntities()`, `toSecondaryMuscleListEntities()`, and
  `toVariationListEntities()` for the two cross-ref tables and child
  variations (each child entity gets the parent `exerciseId` set).
- Weights cross the boundary as integers: `Bar.toEntity()` does
  `value.multiplyByHundred()`, and `Bar(entity)` / `Variation(entity)` convert
  back with `divideByHundred()`. See `code/WEIGHT_SYSTEM.md`.

DAO methods return entities; business code (`Init.loadData`, services) wraps
them back into models.

## DAOs (`room/daos/`)

- `@Dao` **interfaces** (not abstract classes), one per aggregate but they may
  cover multiple related tables.
- Standard method set per DAO:
  - `@Query("SELECT * FROM <table>") fun getAll(): List<XEntity>`
  - `@Query("... WHERE <id> = :id") fun getById(id: Int): XEntity?`
  - `@Insert fun insert(x: XEntity): Long` and
    `@Insert fun insertAll(xs: List<XEntity>): LongArray`. The returned ids are
    aligned with the input; assign them back to the models before inserting
    children that reference them (e.g. workout -> workout_exercise ->
    workout_set).
  - `@Update fun update(vararg xs: XEntity)` plus a `List` overload
  - `@Delete fun delete(...)` (vararg or single)
  - `@Query("DELETE FROM <table>") fun clear()` for full reset/restore.
- Relation queries are annotated `@Transaction` (e.g.
  `ExerciseDao.getAllWithMusclesAndVariations()`).
- Custom `@Query` methods use explicit table names; reserved SQL words are
  backticked (e.g. `` WHERE `end` IS NULL `` in `TrainingDao`).
- `ExerciseMuscleCrossRefDao` deliberately serves **two** cross-ref tables
  (`exercise_x_muscle_group` and `secondary_exercise_x_muscle_group`) in one
  interface, with `clearMusclesFromExercise` /
  `clearSecondaryMusclesFromExercise` helpers.
- `AppDatabase` declares every DAO as an abstract `fun` and lists every entity
  in `@Database`. Adding a table means: create the entity, create/update its
  DAO, and register both in `AppDatabase`.
