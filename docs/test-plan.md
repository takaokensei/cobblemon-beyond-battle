# Test plan and evidence (`0.2.0-m2`)

Checks are recorded in **four separate categories**. An automated or synthetic test is never described as a manual visual or audio test in game.

## Flamethrower after turning

Run `python3 tools/lab.py client` on the assembled JAR. Watch the second cast in `aim_repeat.png` just before cancel. The partner has had time to turn back to the trainer between shots. Both casts must report mouth samples and every firing sample must score at least 0.85. On the repeat shot, the body and head must stay within 32° of each other, the sum of their 20° and 12° aiming tolerances. Check the first-person and third-person views and the post-cancel frame too.

For a manual check, stand to one side of a wall and use **G**. Let the partner look back at you before repeating. A large turn should finish before the jet appears. A partner already facing the wall should still charge promptly. Try **Backspace** during the turn.

## A mind of its own

- **Domain.** `NeedsTest` checks nature, friendship, fatigue and the expiry of praise and threat memories.
- **Server.** Run A. `MindChecks` waits for automatic party discovery. Expect SNIFF and NAP beside the same poppy, recall to stop the nap and `fica` to override sniffing. Two more cases seed the completion and pet events, check the work switch and count the original throw on delivery or cancel.
- **Automated client.** Compare the [two disposable worlds and film](experiments/partner-mind/). The left partner should close the gap to the flowers while the right partner settles down.
- **Manual.** Try two trainers. Praise a completed fetch with empty hands within eight seconds, enable field work and throw a spare item three blocks. Repeat with the other trainer's throw, a full inventory and work off. Only the eligible throw should return. Recall during the trip and count the item once. Listen for a sniff near a flower and a chime during play.

## Sleep and mood while off duty

- **Domain.** Run the existing `PartnerMoodTest` for priority, low health, reactions and fallback clips.
- **Server.** In A, `napToWatchToComfort` uses a natural nap. Check the head turns toward a husk without damage, invisibility ends the watch, the partner approaches at low HP and petting soothes without healing. A new threat must still register. Stay, stop and recall must take priority.
- **Automated client.** Compare the [idle captures](experiments/idle-mood/). No stay or follow command is sent. Check that sleep marks stop appearing when the partner gets up, then inspect the approach and the response to an empty hand.
- **Manual.** In a disposable world, try a second trainer and a species without a sad clip. Check the private cues and sounds, a wall blocking the monster, an order during concern and a delivery during a scare.

## Partner presence

- **Domain.** Keep the existing partner phrase and cancellation checks. No new order or packet is needed.
- **Server.** In `stayComeAndFollow`, turn the trainer across the path after following, then reverse while staying. Check actual head yaw after the AI ticks and cancel each order.
- **Automated client.** Compare [the handoff captures](experiments/presence/) before and after. The demo then sends `segue`, faces the partner, turns down the path, waits for rest, looks back and cancels. Check the four presence frames. A saved image alone cannot prove the pose or the sound.
- **Manual.** Repeat the [30-second interaction](Windows.md#partner-orders) with two trainers. Check that the other trainer sees the head turn without hearing the cue. Recall or cancel mid-turn. A failed pickup or full inventory should never produce the celebration.

## Fetch and partner movement

1. **Domain.** Run `./gradlew build` and `python3 tools/lab.py bench`. Check the four directions, partner names, negative phrases, conversation and low-confidence voice. `python3 tools/lab.py voice` recognizes spoken samples. On `facec7a`, the parser returned `IGNORE` for `busca`, `pega os itens`, `vem`, `fica` and `segue`. The benchmark now covers 287 phrases including 25 partner cases.
2. **Server.** Run `python3 tools/lab.py A`. Before a release, also run C1 and C2. Each profile must pass every annotated GameTest. The retrieval tests dispatch real commands with mock trainers. Count the diamonds in the test area and both inventories throughout each trip. Check two stacks delivered exactly once, saved owner and gravity, full and partially full inventories in Survival and Creative, cancel, recall, trainer death, partner death, disconnect, competing pickup and owner restriction. The movement test switches from stay to come to follow with a moving trainer.
3. **Automated client.** Run `python3 tools/lab.py client`. Inspect the six cast images, then the three fetch images. Look for the diamond on the ground, above the partner on return and in the hotbar after handoff. The probe sends a text packet. It does not capture speech.
4. **Manual.** In a disposable world, try [partner orders](Windows.md#partner-orders) with two trainers, different body sizes, uneven terrain and a real microphone. Count the items in the world and both inventories before and after interruption.

### Automated captures

[Before the order](experiments/fetch/fetch_01_aim.png) · [Carrying the diamond](experiments/fetch/fetch_02_carry.png) · [After handoff](experiments/fetch/fetch_03_handoff.png)

In the [first attempt](experiments/fetch/first-carry.png), the diamond overlapped the face. The server now syncs the floating item above the partner's bounding box during travel and restores normal physics on release.

## Negated orders after M2 (archived)

Before partner movement, the suite had 262 synthetic cases. On the original `5c76b6a` JAR all five new text orders and their five voice equivalents at confidence 0.30 returned `IGNORE`. With the shared verb lists, all ten returned `STOP` (258/262 overall, zero undue actions). The four existing misses ask “qual dos dois?”. The benchmark fails on any missed stop or undue execution.

The JVM test covers addressed verbs at zero voice confidence, standalone denial and conversation. The Survival GameTest checks that the command dispatcher accepts both negated forms. To check the full interaction manually, start an order, then try “não dispare” during emission and “não colete” during simulated gathering. Repeat with a pending confirmation and verify that `/companions order sim` finds no pending order.

## Archived summary by category (`0.2.0-m2`)

| Category | Target / profile | Result | Limits |
|---|---|---|---|
| **1. Unit / domain tests** | `FieldActionTest` (11 JVM tests) | **11/11 OK** | Renders neither Minecraft nor real audio |
| **1. Intent benchmark** | `tools/lab.py bench` (250 synthetic phrases) | **246/250**, **0 undue actions** | Synthetic phrases; does not measure noisy human speech |
| **1. Offline voice (protocol, since replaced)** | `tools/voice/test_voice_bridge.py` (4 tests) | **4/4 OK** | Uses `MockBackend`; no microphone or real Vosk model |
| **1. SFX synthesis/verification** | `tools/gen_sfx.py --verify` (`sfx-report.json`) | **5/5 mono 44.1 kHz OGG, 0 clipping, loop −54.75 dBFS** | Objective signal metrics; **no substitute for human listening** |
| **2. Server GameTests (isolated)** | Profile **A** (`Guards=[]`, final JAR `bc081ed2...`) | **10/10 OK** (2.8 s) | No graphical rendering or sound |
| **2. Server GameTests (isolated)** | Profile **C1** (`Guards=[cobblestrike]`, `VISUALS_ONLY`) | **10/10 OK** (3.1 s) | Ran on the JAR before a 1-line change in `FieldClient.kt` only |
| **2. Server GameTests (isolated)** | Profile **C2** (`Guards=[fightorflight]`, combat off) | **10/10 OK** (3.3 s) | Ran on the JAR before a 1-line change in `FieldClient.kt` only |
| **2. Baseline reproduction** | `0.1.2-m1` (`repro-baseline.log`) | Defects reproduced | Confirmed `yRot=-180°` vs `yHeadRot=0°` and obstruction by the trainer |
| **3. Disposable client (`xvfb-run`)** | Profile **A** (real flow, Survival, `NoAI=false`, start at `180°`) | **Run + 6 PNGs inspected** | Software OpenGL (Mesa), `null` OpenAL (no sound heard), camera close to the right shoulder |
| **3. Client check in CI** (`tools/lab.py client`) | Profile **A**, two real orders, second one canceled | **8/8 OK** ([report](experiments/0.2.0-m2/client-report.txt), [jet](experiments/0.2.0-m2/client_fire_side.png), [after cancel](experiments/0.2.0-m2/client_after_cancel.png)) | Side camera. No audio device, so sounds are checked by event order only. A few flame particles remain for a moment after cancel |
| **4. Manual in game (Windows/Prism)** | Profiles **A, B, C1, C2** + Vosk microphone | **Pending (user)** | Needed to accept visuals, live audio, shaders (B) and keys |

## Archived evidence (`docs/experiments/0.2.0-m2/`)

- `A.xml`, `C1.xml`, `C2.xml`: JUnit reports of the 10 GameTests per profile.
- `repro-baseline.log`: reproduction of the defects in `0.1.2-m1`.
- `sfx-report.json`: objective metrics of the 5 original OGG files.
- `intent.tsv`: `IntentBench` results (`246/250`, `0` undue actions).
- `SHA256SUMS`: final SHA-256 sums of the `0.2.0-m2` deliverables.
- `m2_01_aim_turn.png` .. `m2_06_after_cancel.png`: captures of the real flow in a disposable Profile A client.

## Manual acceptance checklist (Windows / Prism)

Follow [Windows.md](Windows.md). The product should only be marked as accepted after every item below passes in your real test:

- [ ] Profile A imports and starts in Prism with Minecraft `1.21.1`, Fabric Loader `0.19.5`, Fabric API `0.116.18+1.21.1` and Cobblemon `1.8.4+1.21.1`.
- [ ] In Survival and Creative, **G** works with Charmeleon behind the trainer, beside them (parallax) and facing away (`180°`), without frequent distance or alignment errors.
- [ ] Body and head visibly turn before the jet. The jet leaves the mouth and ends at the target in 1st and 3rd person, seen from the side.
- [ ] The preparation, open mouth, arm and tail animation and the Snowstorm particles look satisfactory and do not break `ground_idle`.
- [ ] On headphones or speakers, `charge`, `ignite`, `loop` (no click at the seam), `impact` and `tail` sound balanced, without repeated triggering or an impact sound after an early cancel.
- [ ] **Backspace**, `/companions stop` and recalling with **R** cancel immediately in preparation, emission and recovery.
- [ ] No terrain fire, PP consumption, or damage to anything but hostile monsters. Blocks break only with field work on.
- [ ] Tested separately in Profile **B** (with and without shaders), **C1** and **C2**, without mixing comparators.

### Attack motion

In the [motion probe](experiments/attack-motion/README.md), compare Scraggy, Shinx, Mothim, Solosis and Huntail at wind-up and release against the original special request. Check that contact has a deeper lunge, Pikachu still uses its own special and physical clips, and the ordinary official move demo still completes and cancels. Keep the probe out of the installable jar.
