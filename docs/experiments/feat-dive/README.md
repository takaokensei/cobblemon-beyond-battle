# Water-type Swim Escort (`ai/feat-dive`)

Adds a Water-type swim escort: your partner swims ahead of you underwater, trails breathable bubble streams, gently tops up your air while you stay close, and pulls you upward toward the surface when air drops low. Zero blocks or items are ever modified, so it works safely on protected ground.

## How to trigger it

- **Wheel:** Open the order wheel while a Water partner is sent out and click the bottom-left **`Dive` / `Mergulhar`** pill (mirrors `Settings` on the bottom-right, shown only when a Water partner is out).
- **Text / Command:** `/companions order dive`, `swim with me`, `escort my swim`, `lead my dive` (EN) or `mergulha`, `mergulha comigo`, `guia meu mergulho`, `me acompanha na agua` (PT).
- **Voice:** `"dive"`, `"swim with me"`, `"escort my swim"`, `"lead my dive"` (EN) or `"mergulha"`, `"mergulha comigo"` (PT) in `VoicePhrases.kt`.
- **Cancel:** `/companions order stop` (or `stop` / `cancel` / `para` / `cancela`), recalling the partner, disconnecting, dying, leaving 22 blocks, or staying dry for 6 seconds (`120` ticks).

## What changed

- **New:** `src/main/kotlin/dev/companions/DivePolicy.kt` (pure timing/range/threshold/lead-point math, zero Minecraft imports).
- **New:** `src/main/kotlin/dev/companions/DiveEscort.kt` (server escort loop using `ParticleTypes.BUBBLE`, `ParticleTypes.BUBBLE_COLUMN_UP`, `SoundEvents.DOLPHIN_SPLASH` / `DOLPHIN_SWIM` / `BUBBLE_COLUMN_UPWARDS_INSIDE`, `Gesture.HAPPY` on start, `Turn.hold`, `PartnerMind.yieldToOrder`, direct fluid-state eye check so `submerged` works immediately and in GameTests, and stopping partner rescue lift at the water surface).
- **Wiring (minimal diffs):** `Orders.kt` (`FieldCommand.DIVE` PT+EN), `VoicePhrases.kt` (PT+EN), `Companions.kt` (register, `Turn.ordered`, `stop`, `cancelOrder`, `dive`), `OrderWheel.java` (bottom-left `Dive` pill when a Water partner is out), `en_us.json` + `pt_br.json` (key parity).
- **Tests:** `src/test/kotlin/dev/companions/DivePolicyTest.kt` and `tools/gametest/DiveChecks.java` (registered in `tools/gametest/fabric.mod.json`).

## Reused vs built

- **Reused:** `Gesture.HAPPY`, `Turn`, `PartnerMind.yieldToOrder`, `PartnerOrder.ready`, `Orders.kt`, `VoicePhrases.kt`, `OrderWheel.java` pill style, vanilla `ParticleTypes.BUBBLE` / `BUBBLE_COLUMN_UP`, and vanilla dolphin/bubble sounds.
- **Built:** `DivePolicy.kt`, `DiveEscort.kt`, `DivePolicyTest.kt`, `DiveChecks.java`, and the `Dive` wheel pill + PT/EN phrases/keys.

## Real-game capture

Captured with a disposable `DiveProbe` (outside the repo) placing Squirtle and the trainer inside a 4-block-deep glass water tank:

![In-game swim escort contact sheet](ingame_dive.jpg)

Key log lines from the second `DiveProbe` run (camera placed inside the tank):

- `DIVE_STATE escorting tick=36 active=true air=258 vy=-0.025 py=68.26`
- `DIVE_PROBE set_low_air=60`
- `DIVE_STATE rescue tick=55 active=true air=60 vy=-0.025 py=68.26`
- `DIVE_STATE after_bubbles tick=75 active=true air=85 vy=0.280 py=68.26`
- `DIVE_STATE stopped tick=93 active=false air=65 vy=-0.012 py=68.26`

(In the first `DiveProbe` run, `air` also climbed cleanly `55 -> 74 -> 110` with `vy=0.280`.)

## Verification categories & limits

- **Domain:** `./gradlew build` (`BUILD SUCCESSFUL in 1m 2s`, includes `DivePolicyTest` and `ResourceConsistencyTest`) and `python3 -m unittest discover -v -s tools -p 'test_*.py'` (`Ran 11 tests in 5.325s — OK`).
- **Server GameTest (`python3 tools/lab.py A`):** Both `DiveChecks` tests (`waterPartnerEscortsReplenishesAirAndPullsUpWhenLow`, `diveRefusesNonWaterPartnerAndDryLand`) **PASSED** on both runs. Each run hit 1 known unrelated unstable test listed in `docs/queue/play-test.md` (`135/136`): `welcomebackgametest.welcomerunsandjumps` on run 1 and `mindchecks.firepartnerrestsnearmagmathenwakes` on run 2.
- **Orders & voice:** `python3 tools/lab.py bench` -> `undue actions 0`, `missed stops 0`, `en_orders 376/376`, `en_stop 381/381`; `python3 tools/lab.py voice` -> 10/10 PT + 14/14 EN `PASS`.
- **Automated client:** `python3 tools/lab.py client` -> 28/28 `PASS`.
- **Disposable filming:** `DiveProbe` confirmed visible bubble column, air replenishment, upward rescue lift, and clean cancel.
- **Not tested / weak spots:** No manual in-game playtest or audio listening. In the `DiveProbe` frame `dive_03_air_refilled.png`, Squirtle carried slight upward momentum just above the surface of the 4-block-deep tank; tuning vertical damping at the surface is a nice polish follow-up. Also, the `Dive` wheel button was not clicked automatically in `lab.py client`.
