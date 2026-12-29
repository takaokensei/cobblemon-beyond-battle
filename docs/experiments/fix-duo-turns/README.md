# Duo-turn attacks through `Defense` (`ai/fix-duo-turns`)

Fixes the three root causes that prevented two out-of-party partners from taking real attacking turns against a strong hostile monster (plus a bonus vanilla-Minecraft bug caught by the new GameTest).

## Root causes fixed

1. **Active partner never attacked:** `DuoTurnCoordinator` only called `holdBackWaiting` every 10 ticks. It now runs a real `Session` for the active partner using `Defense.move(active, monster)` and `Defense.policy(owner)` (with `session.defending = true`), ticking `beforeEntityTick()` on `START_SERVER_TICK` and `advance(now)` every `END_SERVER_TICK`. The active partner walks in, aims, charges, and fires its strongest known move while the waiting partner stays held back on the opposite flank every tick (`Defense.holdBack` + `PartnerMind.yieldToOrder`).
2. **`AFTER_DAMAGE` UUID mismatch:** `TurnState.activeId` stores `pokemon.uuid`, whereas `AFTER_DAMAGE` compared it against `source.entity?.uuid` (the `PokemonEntity` UUID), so hits never swapped the turn. It now resolves `(source.entity as? PokemonEntity)?.pokemon?.uuid` and stores `hitLanded = true` so early hits swap cleanly as soon as the 15-tick cooldown passes.
3. **Ordinary zombies triggered duo turns:** `STRONG_HP_THRESHOLD` was `20.0f` and `mob.armorValue > 0` matches vanilla zombies even when unarmored (they have `2` base armor points). Raised `STRONG_HP_THRESHOLD` to `30.0f`, switched the armor check to `mob.armorSlots.any { !it.isEmpty }`, and required `Defense.isMonster(mob, player)` so pets and calm neutral mobs are never targeted.
4. **Trainer orders win:** Any active trainer order (`Turn.ordered`) on a partner in the duo immediately cancels the duo `Session` and drops the duo state. Disconnect, recall, and server stop also cancel the running `Session`.
5. **Test isolation:** Each test in `tools/gametest/DuoChecks.java` runs in its own batch (`duo_strong`, `duo_ordinary`, `duo_order`) so 80 HP zombies cannot leak into adjacent GameTests within `SEARCH_RANGE = 14`.

## Reused vs built

- **Reused:** `Session` (full walk-in, aim, charge, fire, Cobblemon effects, sound, `Defense.hit`), `Defense.move`, `Defense.policy`, `Defense.isMonster`, `Defense.holdBack`, `PartnerMind.yieldToOrder`, `Turn.ordered`, `AwayPartners`, `DuoTurnPolicy`, and `duo.companions.*` translation keys.
- **Built:** No new files in `src/` — updated `src/main/kotlin/dev/companions/fight/DuoTurnCoordinator.kt`, `src/test/kotlin/dev/companions/DuoTurnTest.kt`, and `tools/gametest/DuoChecks.java`. Did not touch `Companions.kt` or `Defense.kt`.

## Real-game capture

Captured with a disposable `DuoProbe` (outside the repo) spawning Pikachu (`thunderbolt`), Eevee (`quickattack`), and an 80 HP zombie:

![In-game duo-turn contact sheet](ingame_duo.jpg)

Key log lines from `DuoProbe`:

- `DUO_STATE t40 tick=40 active=pikachu swaps=0 zombieHp=80.0 hitters=0`
- `DUO_HIT tick=56 mon=pikachu dmg=7.4 hp=72.7184 new=true`
- `DUO_STATE after_hit1 tick=58 active=eevee swaps=1 zombieHp=72.7184 hitters=1`
- `DUO_HIT tick=98 mon=eevee dmg=4.25 hp=67.5204 new=true`
- `DUO_STATE after_hit2 tick=99 active=pikachu swaps=2 zombieHp=67.5204 hitters=2`
- `DUO_STATE after_order tick=114 active=none swaps=-1 zombieHp=66.5204 hitters=2`

## How to see it in one minute

1. Send out two partners that know damaging moves (for example Pikachu with `thunderbolt` and Eevee with `quickattack`).
2. Make sure defense is on (`/companions defense allow` and `/companions defense on`).
3. Spawn a strong monster within 14 blocks (e.g. a 40+ HP monster or armored zombie; an ordinary 20 HP unarmored zombie will NOT start duo turns).
4. Watch one partner walk in and fire its move while the other flanks on the opposite side; after the hit lands, the actionbar announces the swap and the second partner attacks. Give any order (e.g. `/companions order stay`) and duo turns stop immediately.

## Verification categories & limits

- **Domain:** `DuoTurnTest` passed in `./gradlew build` (30 HP threshold, armored/named filter, deferred `hitLanded` swap, 100-tick fallback timeout).
- **Server GameTest:** `python3 tools/lab.py A` -> `A 136/136 GameTests` (`twoPartnersAlternateOnStrongMonster` verified real damage from both Pikachu and Eevee, `ordinaryZombieDoesNotStartDuoTurns`, `trainerOrderWinsOverDuoTurns`).
- **Automated client:** `python3 tools/lab.py client` -> 28/28 `PASS` on retry (first attempt hit `PROBE_STALL during a cast, ms=627`).
- **Disposable filming:** `DuoProbe` verified both real hits (`7.4` and `4.25` dmg), both swaps, and immediate cancel on `"fica"`.
- **Not tested / weak spots:** No manual in-game playtest or audio listening. In the daytime `DuoProbe` film, the zombie took 1 HP sunburn damage between turns and Eevee's small `quickattack` sparks were partially hidden by the zombie/flames from the camera angle.
