# Free-handed farm carriers (`ai/farm-carry`)

Makes farm-team carrying work end-to-end with real visual grip, hand-aware role selection, delivery feedback, and multi-drop chaining.

## What changed

1. **Real hand/mouth carry visual (`src/main/java/dev/companions/CarryVisual.java`):** Added `CarryVisual.withCarrier(actor, step)` reusing the existing `tickingPartner` `ThreadLocal` and `CarriedItemRendererMixin`. Previously, `CarryVisual` only knew about `PartnerOrder`, so `Farmhand` left `tickingPartner` null and the client could not lift picked-up harvest drops into the carrier's `hand_primary` / `hand_secondary` / `mouth` locator.
2. **Prefer free-handed partners for `CARRY` (`src/main/kotlin/dev/companions/work/FarmTeam.kt`):**
   - Added `hasFreeHands: Boolean = false` to `MemberSpec`, populated from `AttackMotion.body(species) == "biped"` (reusing the existing body-shape classifier with no new data list).
   - Updated `assignRoles` to keep type specialists (`WATER`, `HARVEST`, `TILL`) on their primary jobs first, then assign `CARRY` to an unassigned free-handed partner before other teammates.
   - Added `hasActiveCarrier()` so non-carrier teammates only skip storing while a `CARRY` member is actually ready and within trainer control range.
3. **Chained delivery and happy feedback (`src/main/kotlin/dev/companions/work/Farmhand.kt`):**
   - Wrapped `Farmhand.tick(now)` in `CarryVisual.withCarrier(actor) { stepTick(now) }`.
   - Checked `t.hasActiveCarrier()` instead of `t.hasCarrier()` in `tryStore`.
   - When a stack is completely stored in the chest/barrel, plays `Gesture.HAPPY` (never the missing Cobblemon `happy` clip) and immediately calls `tryStore(now)` so multi-drop harvests (for example wheat + seeds) do not stall behind the helper rest cooldown.
   - Left `Companions.kt` and `Helping.kt` untouched to stay conflict-free with open farm PRs (`ai/farm-sow`).

## Reused vs built

- **Reused:** `CarryVisual` + `CarriedItemRendererMixin`, `CarriedDrop`, `AttackMotion.body`, `Gesture.HAPPY` (`PlayPosableAnimationPacket`), `Farmhand.planInsert` / `insert` / `validChest` / `VanillaProtectionHook`.
- **Built:** `CarryVisual.withCarrier`, `FarmTeam.hasActiveCarrier`, free-handed `CARRY` preference in `FarmTeam.assignRoles`, `src/test/kotlin/dev/companions/FarmCarryTest.kt`, and `tools/gametest/FarmCarryChecks.java`.

## Real-game capture

Captured with a disposable `FarmCarryProbe` (outside the repo) spawning Bulbasaur (`harvest`), Dragonair (`carry` fallback), and Machamp (`carry` primary, free hands) next to ripe wheat, a chest, 4 wheat drops, and 3 wheat seeds:

![In-game farm-carry contact sheet](ingame_carry.jpg)

Key log lines:

- `CARRY_ROLES bulbasaur=harvest dragonair=carry machamp=carry`
- `CARRY_START ok=true`
- `CARRY_VISUAL_ACTIVE tick=24 carrierId=453 machampId=453`
- `CARRY_WHEAT_STORED tick=27`
- `CARRY_STATE final tick=67 wheat=4 seeds=3`

## How to see it in one minute

1. Place a small wheat patch with a chest within 6 blocks, and turn on field work (`/companions work allow`, `/companions work on`).
2. Send out a Grass partner (e.g. Bulbasaur) plus a partner with free hands (e.g. Machamp or Pikachu) — optionally add a Water/Rock/Dragon teammate too.
3. Aim at the crop and say `/companions order farm here`.
4. Watch the free-handed partner claim drops on the ground, lift them with `CarryVisual`, deposit them into the chest with a `Gesture.HAPPY` hop, and chain straight back for the remaining drops.

## Verification categories & limits

- **Domain:** `FarmCarryTest` + `FarmTeamTest` passed inside `./gradlew build` (`BUILD SUCCESSFUL in 2m 18s`).
- **Server GameTest:** `python3 tools/lab.py A` -> `A 137/137 GameTests` (includes `freeHandedCarrierAttachesVisualAndStoresMultipleDrops`, `fullChestKeepsOverflowDropSafe`, and `cancelReleasesCarriedDropCleanly`).
- **Automated client:** `python3 tools/lab.py client` -> 28/28 `PASS` on retry (first attempt hit `PROBE timed out before delivery` when Charmeleon napped during delivery).
- **Automated field work:** `python3 tools/lab.py work` -> 11/11 `PASS` (all 6 default scenes: fire, water, grass, electric, `cancel_dark`, `help`).
- **Disposable filming:** `FarmCarryProbe` verified `CarryVisual` carrier ID attachment, `Gesture.HAPPY` hop at the chest, and `wheat=4, seeds=3` stored with zero drops left.
- **Known limits / not tested:** No manual in-game playtest or audio listening. In the `FarmCarryProbe` capture, Machamp stood right next to the wheat and chest so storage took only 3 ticks; `carry_02_holding.png` caught the frame right after wheat storage rather than a mid-walk frame with wheat visibly held in hand. Also, `AttackMotion.body(species) == "biped"` treats biped species as free-handed; species-specific hand locator checks remain future work.
