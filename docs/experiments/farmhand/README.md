# Farmhand

Feature from `docs/queue/features.md` (`ai/feat-farmhand`).

## What the player can do

Aim at farmland or a crop (up to 16 blocks away) with a Water or Grass partner out and say or type:

- English: `farm here`, `farm this field`, `tend the field`, `tend the crops`
- Portuguese: `cuida da horta`, `cuida da plantação`, `cuida da fazenda`

The partner stays pinned to that marked field (trainer may roam up to `RangePolicy.PARTNER_CONTROL_RANGE` = 22 blocks), repeats watering/harvesting/replanting like `help here`, and carries settled drops to the nearest allowed chest or barrel within 6×2×6 of the field. If no container exists or the container is full, it falls back safely (saying `work.companions.farm_storage_full` when full) and never loses or doubles items.

## Safety

- Behind both `companionsFieldWork` game rule and the player's field-work switch.
- Field and container access check both `VanillaProtectionHook.canActAt(..., mutatesBlock = true)` and `PlayerBlockBreakEvents.BEFORE`.
- Cancel, recall, disconnect, server stop, or switching to another order calls `Helping.stop()` -> `Farmhand.stop()`, releasing any carried `ItemEntity` with pickup delay.
- `Farmhand.planInsert` merges matching partial stacks first, then empty slots, preserving `deltas.sum() + left == incoming`.

## Checks run

- `FarmhandTest` (domain unit tests)
- `WorkChecks`: `farmHarvestsReplantsAndStores`, `farmRefusesProtectedField`, `cancelFarmBeforeContact`
- `prepare`, `./gradlew build`, Python unittest (11/11), `A` (94/94), `bench`, `voice`, `client`, `work`
