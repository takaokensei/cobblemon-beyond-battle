# Golem opens the field (`ai/farm-till`)

Play-test task from `docs/queue/play-test.md` (**Do this first**).

## What the player sees

With a Ground or Rock partner (such as Golem) out — solo or in a `FarmTeam` — aim at a crop or farmland and say/type `farm here` / `farm this field` (PT: `cuida da horta`).

- The partner receives the **Till** role (`FarmRole.TILL`), walks to eligible soil around the field one block at a time, plays `Gesture.SHAKE` (when `Turn.free`), emits dirt particles + `SoundEvents.HOE_TILL`, and converts it:
  - `coarse_dirt` → `dirt`
  - `dirt` / `grass_block` / `dirt_path` → `farmland`
- Only soil with **air above**, **water within 4 blocks** (same Y or Y+1), **inside the trainer's configured field radius** (`/companionsfarm size <1..8>`, default `4` → `9×9`), and **allowed by protection hooks** (`VanillaProtectionHook` + `PlayerBlockBreakEvents.BEFORE`) is tilled.
- Uses `FarmTeam` block reservations so two partners never target the same block.
- Cancel/recall/disconnect releases any claimed block and halts the partner cleanly.

## Checks run

- `FarmTillTest` (type check, 4-block water reach, radius clamping/bounds, vanilla hoe conversions)
- `WorkChecks`: `golemTillsWateredSoilOnly` (watered vs dry vs claimed vs out-of-radius soil)
- `prepare`, `./gradlew build`, Python unittest (11/11), `A`, `client`, `work`
