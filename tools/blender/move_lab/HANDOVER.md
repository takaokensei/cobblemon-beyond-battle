# PR 17 capture handover

Continue on ai/move-lab, targeting main. Do not merge. Read AGENTS.md and NOTES.md. The owner paused after the first batch. No background capture is required. Confirm remaining counts on the current branch before working.

## Checkpoint

The client ran Beyond Battle 1.0.0 at 5c1542fa03de7a152a080a13cc5e9bc43eae80cd on Minecraft 1.21.1 with Cobblemon 1.8.4. Four silent 960×540 H.264 recordings have 120 frames each at 20 fps. The actual client ran at four ticks per second for sampling. The real G key, AI, renderer and target produced the footage. These are uncharged orders. A clip can show missing body work in the current mod. The experimental Blender sheets are never layered over Minecraft.

| Pair | Next action |
| --- | --- |
| [Dragonite Hyper Beam](../../../wiki/public/clips/dragonite-hyperbeam.mp4) | Included in the lab. The beam and target are visible, with server contact at age 36. |
| [Blastoise Surf](../../../evidence/move-lab/blastoise-surf.mp4) | Reshoot. The shell fills the screen and hides the target. Surf follows a special FIRE path that can skip the normal contact trace. |
| [Greninja Water Shuriken](../../../evidence/move-lab/greninja-watershuriken.mp4) | Reshoot. The actor leaves the right edge. Contact age 13. |
| [Dragonite Draco Meteor](../../../evidence/move-lab/dragonite-dracometeor.mp4) | Inspect overhead effects and the body before promotion. Contact age 61. Try a wider upward view. |

The four adjacent JSON logs include the actual server events. The frame number estimates contact by counting asynchronous screenshot messages. Ignore the fallback 38 when impact is null. Never infer visual quality from successful encoding or damage alone.

The wiki now has four recordings including the three older guide clips. Of 196 originally missing, 192 have never been captured in this pass and three remain review-only. The publication queue should report 195 missing, plus four unregistered concepts outside that queue. There are 203 studies across 135 moves. PR 16 is independent.

## Resume safely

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
bash "$H/run.sh" python3 tools/blender/move_lab/record.py blastoise-surf greninja-watershuriken
```

The successful pilot used these environment settings via separate local scripts and ran flameClient with -PprobeDir pointing at the disposable folder returned by lab.run("probe"). The consolidated helper has only been syntax checked. For consistent performance put renderDistance:4, simulationDistance:5, graphicsMode:0, particles:0, enableVsync:false, bobView:false and pauseOnLostFocus:false on separate lines in the disposable run/options.txt before launching. Allow roughly four minutes per four casts including startup here. Avoid a single 195-item run. record.py has a 600 second client timeout per batch. The proposed position fix in FlameProbe temporarily pauses partner AI until tick 59, then restores it. It compiled but has not been filmed. Check for walking, frozen poses and camera clipping before scaling. Keep four ticks per second until duplicate frames and timing have been checked.

## Optimize before publishing

- Resume with explicit small batches. Save each reviewed result before discarding its own disposable world. Add an incremental review ledger keyed by pair and build SHA to avoid repeating good pending footage. Fail closed on missing frames, wrong move IDs, timeouts, missing FIRE or canceled casts. Compare launch, contact, and recovery with the actual pictures. Watch for targets hidden behind large actors and small actors lost in the grass.
- Keep one lazy video source per selected pair and serve from the existing Pages base [Beyond Battle](https://takaokensei.github.io/cobblemon-beyond-battle/). Keep the offline all-in-one export optional. Avoid loading hundreds of MP4s on first paint. Compare CRF 20–23 at 960×540 with the master. Preserve 20 fps, yuv420p and faststart. Trim only inert lead and tail together with both visual layers. Never retime particles separately.
- Promote approved pairs into wiki/public/clips, wiki/public/move-lab/recordings.js and wiki/models/credits.json. Keep raw evidence outside public. Verify the guide in both languages, exact pair links, reduced motion, slow playback and frame stepping. Check the Pages path with /cobblemon-beyond-battle/move-lab/index.html?lang=pt&pair=dragonite-hyperbeam. The live site changes only after owner merge and deployment.
- From wiki run npm ci, node tests/move-lab.mjs, node tests/effects.mjs, node tests/integrity.mjs, npm run build and python3 tests/links.py. The pilot passed these checks and a local Chromium playback/filter smoke test. Also passed prepare, Gradle build, 17 Python tests and 210/210 A GameTests. The full lab.py client suite with microphone and full Playwright suite remain unverified. A real flameClient session alone does not cover those checks.
