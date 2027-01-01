# PR 17 capture handover

Continue on `ai/move-lab`, targeting main. The capture queue is closed and the PR is ready for independent review.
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

## Final capture results

All 195 requested pairs have a decision. **179 approved, 16 blocked, 0 pending.**
Dragonite Hyper Beam is an extra replacement. These 180 approved MP4s
total 65,624,634 bytes and average 364,581 bytes. The player has 183 recordings
including three unchanged guide clips (67,399,883 bytes total). Four
unregistered concepts remain outside the recording queue.

The five replacement views passed, as did Zapdos Thunder under the revised
edge rule. The camera projects the combined bounds of the actor, husk and
effect, targeting 70% width with vertical priority for falling effects.
The disposable grass platform is at Y=288 with wild and vanilla spawning
disabled. The target is a stationary 100 HP husk. Every promoted clip had
its frames inspected. Surf was checked against the visible wave and hit
even when no contact event was logged. Frame numbers refer to the raw takes.
Selected clips end after recovery to omit walking. Playback stays at 20 fps.

### Blocked pairs

| Pair | Evidence |
| --- | --- |
| Greninja Water Shuriken | The hand and tongue cross the edge at release, before recovery. |
| Dragonite Draco Meteor | Damage at 84 precedes landing at 100–107. The full 200 frames include recovery after REST at 127. |
| Weavile Ice Shard | Damage at 28 precedes ice contact at 60–66. |
| Cyndaquil Lava Plume | Damage at 69 precedes falling fire at 82–86. |
| Chansey Present | Damage at 42 precedes release at 54–55, even at shorter range. |
| Tinkaton Play Rough and Grimmsnarl Play Rough | Both vanish at impact even in wide shots. |
| Machoke Seismic Toss | The body vanishes during the throw despite overhead clearance. |
| Clefairy Pound | White particles hide most of the body through contact in three takes. |
| Walrein Ice Fang | Three angles still obscure the target during the bite. |
| Sableye Leer and Charmander Growl | Eye glint or mouth movement alone, with no visible target effect. |
| Furret Quick Attack | Body absent at contact or no recognizable dash. |
| Greninja Double Team | Gestures and a spin without visible doubles. |
| Ariados Infestation | Two crashes in Cobblemon GradientParticleTinting.getTint at contact age 57. |
| Breloom Spore | Two crashes in Cobblemon DiscParticleEmitterShape after frames 78 and 79. |

The timing gaps and renderer crashes are possible mod issues. No gameplay
or animation fixes were made. Complete siblings of interrupted scenes were
recovered. The 6,329 ms stall during Machoke at 82e3ac1 was excluded.
The owner granted three new tries for each replacement and one more for
each previous block. Those allowances have been applied. No retries remain
in the plan. Consult the ledger before any future capture work.

## Verification at 5eac8f5

The follow-up removes three superseded pilot MP4s from the PR and updates this handover. Their original trace JSON files remain available.

- **Domain** — `python3 tools/lab.py prepare` → Cobblemon 1.8.4 verified. `bash gradlew build` → BUILD SUCCESSFUL, 13 tasks up-to-date. `python3 -m unittest discover -v -s tools -p 'test_*.py'` → 17 tests, OK. `python3 tools/blender/move_lab/test_record.py` → 8 tests, OK.
- **Server GameTests** — `python3 tools/lab.py A` → 209/210 on the first run. `mindchecks.firepartnerrestsnearmagmathenwakes` reported “fire partner ignored magma”. Isolated server rerun with no code changes → A 210/210 GameTests.
- **Automated client** — `python3 tools/lab.py client` → 25/28 initially. The disposable JVM lacked proxy settings for the speech model download. First-press setup, spoken order and Quick Attack completion failed. With the proxy passed to the game JVM, 28/28 passed including spoken Quick Attack. Inspected the 70 initial and 77 successful run screenshots. Final repeat body/head difference 0.0 degrees.
- **Manual in-game testing** — None. The footage and client checks are automated. The microphone and output were virtual. No physical microphone or listening test.
- **Wiki** — `npm run build` → 30 pages. `node tests/move-lab.mjs` → 203 cases, 135 moves, 51 sheets, 1,421 frames. `node tests/effects.mjs` → 51 actor-specific casts fit 12 angles at three aspect ratios. `node tests/integrity.mjs` → 499 credited assets, 131 moves, 191 species and 59 habits in both languages. `node models/check-partners.mjs` → distinct poses across 240 samples. `python3 tests/links.py` → 31 documents, 2,235 references. `CHROME=/usr/bin/chromium npx playwright test` → 41 passed (3.5m).
- **Media** — Cross-checked all 180 approvals against the registry, exact build credits and ffprobe. H.264, yuv420p, 960×540, 20 fps, faststart, no audio. `python3 tools/blender/move_lab/publish.py --offline` → local HTML rebuilt (112,808,800 bytes). No live Pages deployment.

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
