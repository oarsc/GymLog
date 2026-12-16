# Weight and period system

Weights are non-trivial: they use `BigDecimal`, carry a unit flag, and are
persisted as integer hundredths. Read this before touching weight logic.

## Model (`model/Weight.kt`)

```kotlin
class Weight(val value: BigDecimal, val internationalSystem: Boolean)
```

- `internationalSystem == true` means kilograms, `false` means pounds.
- `getValue(system)` / `toKg()` / `toLbs()` convert on demand.
- `add`/`subtract` throw `ArithmeticException` if the two operands use
  different units; there are overloads that take a target system instead.
- `valid` is `value < BigDecimal.ZERO` (used to mark an invalid/absent weight,
  e.g. `Weight.INVALID`).

## Persistence (`room/entities/WeightEntity.kt`)

Body weight is stored as an `Int` (hundredths of a unit) plus a `kilos` boolean:

- `WeightEntity.weight: Int` = `value * 100`.
- On load (`Init.loadData`), the value is `weight.divideByHundred().setScale(2)`.
- `BarEntity` stores bar weight the same way (`internationalSystem` flag).

## Conversion (`util/WeightUtils.kt`)

- `setConvertParameters(exactConversion, conversionStep)` is called at startup
  from the `UNIT_CONVERSION_*` preferences; it controls rounding when
  converting between kg and lb (`LBS_RATIO = 2.2046226218488` in `Constants`).
- `toKilograms()` / `toPounds()` take an optional `WeightFormatter`
  (`util/WeightFormatter.kt`) that forces an exact or fixed scale.
- `WeightSpecification` (model enum) describes how a loaded weight is entered
  relative to the bar: `TOTAL_WEIGHT`, `NO_BAR_WEIGHT`, or `ONE_SIDE_WEIGHT`
  (which halves via `weightAffectation = 0.5`).
- `calculateTotal` / `calculate` convert between a total and a per-spec value,
  adding or subtracting the bar weight; `convertWeight` composes the two.

## Weight periods (`service/PeriodCalculationService.kt`)

`WeightPeriod` models a bulk/cut plan with `initialDate`, `endDate`,
`initialWeight`, weekly gain/loss/tolerance in grams, and
`WeightPeriodModification` entries that override the plan for a date range.

`PeriodCalculationService.execute()` projects the expected daily weight:

- Fills planned days up to the first modification, switching between gaining
  (`gainKgPerDay`) and losing (`lossKgPerDay`) based on a computed bulk/cut
  switch date (`calculateBulkDays`).
- Applies each modification, recomputes the switch date, and fills gaps.
- Returns a `WeightCalculationResult` mapping each `LocalDate` to a `DayInfo`
  (`weight`, `limitWeight`, `isBulkDay`).

This is the only logic with a unit test (`PeriodCalculationTest.kt`).
