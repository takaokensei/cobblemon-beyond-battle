# Farm team (Roles on one field)

Play-test task from `docs/queue/play-test.md` (`ai/farm-team`, **First.**).

## What the player sees

With two or more ready partners out and field work allowed, aim at a crop or farmland and say/type `farm here` / `farm this field` (PT: `cuida da horta` / `cuida da plantação`).

- Every eligible partner near the trainer joins the team and receives a distinct role based on its type:
  - `Water` → **Water** (hydrates dry farmland)
  - `Grass` → **Harvest** (harvests & replants ripe crops), second Grass → **Sow** (foundation for `ai/farm-sow`)
  - `Ground` / `Rock` → **Till** (foundation for `ai/farm-till`)
  - `Normal` / others (or duplicate types) → **Carry** (collects drops and stores them in the chest/barrel)
- Shared block and drop reservations prevent two partners from targeting the same tile or item.
- `OrderWheel.java` receives `FarmTeamState` (`companions:farm_team_v1`) and displays each partner's active role below the settings pill (`Squirtle · Water`, `Bulbasaur · Harvest`, `Eevee · Carry`).
- Protection hooks (`VanillaProtectionHook` + `PlayerBlockBreakEvents.BEFORE`), field-work switches, and cancel/recall/disconnect cleanups apply to the whole team.

## Checks run

- `FarmTeamTest` (role assignment and duplicate-type spread)
- `WorkChecks`: `farmTeamSplitsRolesAndStores`
- `prepare`, `./gradlew build`, Python unittest (11/11), `A`, `client`, `work`
