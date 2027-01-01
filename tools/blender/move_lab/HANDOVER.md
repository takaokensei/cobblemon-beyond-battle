# PR 17 capture handover

Continue on `ai/move-lab`, targeting main. Keep the existing PR as a draft.
No merge or force push. Use disposable Minecraft instances exclusively.

## Owner decision · bulk capture authorized

Do not wait for camera acceptance. Blocked pairs do not stop the queue.
Keep the PR in draft until each of the original 195 is approved or blocked
with a reason. Work in batches of up to four, with up to three casts per
new pair. After every 20 pairs commit and push the ledger, this handover
and approved files. During capture run only test_record.py and the wiki
move-lab test. Run the full AGENTS.md and site checks including Playwright
once at the end. Keep the average at or below 500,000 bytes per video.

Review frames of every take before approving. Require the correct actor
and move, visible body, target and impact, recognizable effect, onset and
recovery. Stray particles touching an edge and walking after recovery
are acceptable. Only trim after recovery, always at the original 20 fps.
Keep the published version until a better replacement passes review.
Startup and machine failures cost no attempt. A pending take needs review
before another cast. See record.RETAKES for the original history offsets.

## Current checkpoint

169 of the original 195 are published. 16 are blocked. 7 have no take.
Hyper Beam is an additional replacement. The 170 PR clips occupy 63,279,885 bytes,
averaging 372,235 bytes. Four unregistered concepts remain outside the queue.

Next eligible keys including replacements: totodile-surf, surskit-surf, kabuto-surf, drakloak-surf.
Use explicit keys for published replacements. The missing plan skips pending and
exhausted pairs. Pending retries: totodile-surf, surskit-surf, kabuto-surf.
All current blocks: greninja-watershuriken, dragonite-dracometeor, tinkaton-playrough, weavile-iceshard, sableye-leer, machoke-seismictoss, furret-quickattack, clefairy-pound, grimmsnarl-playrough, walrein-icefang, greninja-doubleteam, charmander-growl, ariados-infestation, cyndaquil-lavaplume, chansey-present, breloom-spore.
Detailed per-take evidence and revision IDs are in [reviews.json](reviews.json).

Greninja Water Shuriken is blocked because the hand and tongue cross the
edge during release. Dragonite Draco Meteor is blocked as a possible mod
defect. The full 200-frame take shows damage at 84, before landing around
100–107, and recovery after REST at 127. Do not change the mod here.
Zapdos Thunder passed under the revised edge rule. The original authorizations
were three new attempts per published camera case and one additional take
for each of the three previous blocks. Do not reset those budgets again.

Two Infestation runs at 0568cba crashed in Cobblemon GradientParticleTinting.getTint
at contact age 57. Blocked as a possible mod issue. Earlier completed takes were
recovered. Alakazam and Cyndaquil had not started and lost no attempts.

Spore crashed both times after frames 78 and 79 in DiscParticleEmitterShape.
No incomplete clip is published. No other pair was charged for the interruption.

The stalled Machoke take at 82e3ac1 is excluded. The final screenshot preceded the end of the order during a 6,329 ms server stall.

The Java 21 build passed (13 tasks). Eight recorder tests and the wiki
move-lab check passed. Run final verification after the queue is resolved.
Disposable setup uses only a level grass platform at Y=288, with vanilla
and Cobblemon spawning off. The field-of-view estimate targets 70% width
with vertical priority. A tick of settling avoids the initial targeting pan.

## Historical review before the reset

| Decision | Pair and evidence |
| --- | --- |
| Approved at c0a7294 | Blastoise Surf. Visible wave and red hit at frame 46 without a contact trace. Replacement Dragonite Hyper Beam shows the whole tail and a visible beam hit at 36. |
| Approved at 51aed0d | Eevee Quick Attack, Gyarados Hydro Pump and Breloom Drain Punch. Raised close view, ledge for the long body and grounded husk. |
| Blocked at c0a7294 | Greninja Water Shuriken fits through recovery but walks into the bottom edge by frame 105. Removing the walk would cut moving footage. |
| Blocked at c0a7294 | Dragonite Draco Meteor fits overhead but reports damage before visible landing. Frame 120 still has falling meteors. REST starts at age 127. This take lacks recovery. |
| Blocked at bd86eba | Zapdos Thunder has recovery at 160 but outer storm particles still cross the top at 107 with a 105-degree field of view. |

The real G order logs show `held=true` with horizontal drift below 1e-12
blocks at release. Frames show turning and action after release. The
disposable 100 HP husk survives contact. c0a7294 placed its feet half a
block above ground. 51aed0d corrected that for subsequent scenes.
A possible gap between damage and visible impact is recorded in the ledger.
Do not change mod rules or shipped animations here. The capture harness
previously budgeted 160 frames for Thunder and Draco Meteor. This change was tested
on Thunder only. Older 120-frame Draco Meteor footage remains blocked.

Five final MP4s total 2,276,179 bytes (455,236 on average). No trimming
was needed. Compared x264 slow CRF 20 through 26 on the same raw Surf
sequence. Sizes in bytes were 358611, 326690, 297906, 270540, 243287,
220928 and 198772. Chose 20 for detail after comparing the impact crops.
Each final file contains 120 frames, 960×540, 20 fps, yuv420p and faststart.
Only approved MP4s were added or replaced. Older evidence in the PR predates
this work. Never commit raw or rejected output.

## Disposable setup

1. Use a full checkout, not the old companions repository. Install JDK 21 and use the pinned Gradle 8.14.3 wrapper. Prepare the pinned JAR with python3 tools/lab.py prepare. Build with bash gradlew build. Run the server checks separately from the game. Concurrent GameTests and rendering reached memory pressure on a 10 GB machine and the first client exited 137.
2. On a normal desktop, use the record.py commands in NOTES.md. On a Linux sandbox with blocked Unix sockets use the optional headless helper below. Use an existing Xorg dummy driver config with xauth, xdpyinfo, OpenSSL, Mesa software GL and ffmpeg. Keep Xorg and Minecraft in the same command because separate shell invocations can have isolated networks. The NIO provider reports unsupported Unix sockets to Loom. It uses internal JDK 21 Linux APIs. Keep this setup outside the shipped mod.
3. Install headless/display.gradle in a dedicated GRADLE_USER_HOME/init.d only for headless runs. This disables Loom's additional Xvfb instance. For an offline cache include the genuine Mod Menu 11.0.3 compile dependency in the mods directory beside GRADLE_USER_HOME. Do not reuse an init script that excludes ModMenuEntry. Use offline mode only with populated caches. The wrapper and the build both require Java 21. Example from the project root

```sh
H=tools/blender/move_lab/headless
export GRADLE_USER_HOME="$PWD/.gradle-capture"
mkdir -p "$GRADLE_USER_HOME/init.d"
cp "$H/display.gradle" "$GRADLE_USER_HOME/init.d/"
bash "$H/run.sh" bash gradlew --no-daemon build
python3 tools/blender/move_lab/record.py --missing --plan
export GRADLE_OPTS="-Dorg.gradle.daemon=false -Dorg.gradle.jvmargs=-Xmx950m"
# Supply up to four eligible keys.
# bash "$H/run.sh" python3 tools/blender/move_lab/record.py <pair> ...
```

Loom resets the run directory on startup. The capture probe now applies
render distance 4, simulation distance 5, fast graphics and all particles
before opening the world. Keep four ticks per second. Never run server
GameTests alongside a capture. The first download can be slow.
For the automated client, the Linux helper sets the null audio driver.
Start PulseAudio for the disposable session and use
`bash "$H/run.sh" env ALSOFT_DRIVERS=pulse python3 tools/lab.py client`.
On this software renderer the default 12-chunk view stalled before delivery.
The successful client test used render distance 4 and simulation distance 5
in its own options.txt, written after Loom created run/logs and before the
title screen. Use a virtual source and sink. Never touch a player's profile.

## Checks and publishing

Follow [NOTES.md](NOTES.md) and AGENTS.md. Revalidate the actual scene log
and all frames before encoding. Melee can log approach before begin.
The earlier false rejection at 4201a1c was rechecked against all four logs
and 480 images with the fixed validator. The views still needed retakes.
Only approved entries go into clips, recordings.js and credits.json.
The static site uses one video per exact pair and otherwise labels the
simulation. An owner merge and deployment are still needed for live Pages.
