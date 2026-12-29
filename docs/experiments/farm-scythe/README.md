# Experiment: Scyther Harvests (`ai/farm-scythe`)

## Problem
In `docs/queue/play-test.md`, Scyther was assigned `"carry"` on a marked farm team because `FarmTeam.assignRoles` looked only at elemental types and `Helping.kt` only allowed Grass types to harvest.

## Change
- **`FarmScythePolicy`** (`src/main/kotlin/dev/companions/work/FarmScythe.kt`): Pure, Minecraft-free rules identifying fast blade harvesters by species (e.g. Scyther, Scizor, Kleavor, Kabutops, Gallade, Sceptile, Leavanny, Bisharp, Kingambit, Ceruledge, Absol, Farfetch'd, Sirfetch'd, Beedrill, Kricketune, Zangoose, Weavile, Sneasler, Kartana, Lokix) or fast (`speed >= 70`) blade-move users (`cut`, `slash`, `xscissor`, `nightslash`, `leafblade`, `furycutter`, `razorleaf`, `airslash`, `aerialace`, `psychocut`, `sacredsword`, `falseswipe`, `solarblade`, `crosspoison`, `metalclaw`, `shadowclaw`, `dragonclaw`). Picks the longest contiguous horizontal E/W or N/S row of ripe crops (capped at `MAX_ROW_LENGTH = 5`, deterministic tie-break).
- **`FarmScythe`** (`src/main/kotlin/dev/companions/work/FarmScythe.kt`): Walks briskly to the row start, plays `Gesture.SHAKE` when `Turn.free(actor)`, then dashes along the row cutting one ripe crop every 4 ticks with `SWEEP_ATTACK` particles and `PLAYER_ATTACK_SWEEP` sound. Replants using one seed from each crop's own drops (never invents seeds). Releases all block reservations on finish or `stop()`.
- **`FarmTeam`** (`src/main/kotlin/dev/companions/work/FarmTeam.kt`): Extended `MemberSpec` with default `species`, `moves`, and `speed` parameters (backward-compatible with existing tests). Added Pass 0 in `assignRoles` so blade harvesters take priority for `HARVEST` even alongside a Grass partner. Creates and stops `FarmScythe` alongside the member's `Helping` controller.
- **`Helping.kt` & `Farmhand.kt` & `Companions.kt`**: Allowed blade actors to harvest in `help here` and to lead a solo `farm here` team.

## One-minute repro
1. Summon Scyther (optionally with Bulbasaur) next to a straight row of 3–5 ripe wheat crops and a chest.
2. Enable field work and order `farm here` on the crops.
3. On the order wheel / team sync, Scyther receives `harvest` (Bulbasaur takes `carry`). Scyther walks to the end of the row, shakes briefly if free, and dashes across cutting and replanting the ripe wheat with sweep particles.
4. Order `stop` or turn field work off: Scyther halts and releases block claims.

## Safety
- Honors `FieldSwitch.isOn` / `FieldSwitch.allowed`, `world.isPositionEntityTicking`, `Farmhand.canTouch` (claims/protection), and `FarmTeam.canClaimBlock` / `claimBlock`.
- Never invents seeds: replants only when `Block.getDrops` includes the crop's seed item; otherwise clears to air.
- Audio (`PLAYER_ATTACK_SWEEP`) is wired server-side; not heard in headless tests.
