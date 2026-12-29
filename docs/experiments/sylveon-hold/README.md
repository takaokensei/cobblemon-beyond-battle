# Sylveon charged move body

Added Sylveon `hold` and `release` clips for `ChargeUp.kt` to find by name. The 5.6-second hold grows to full strength at 2 seconds: a long inhale lifts the chest, tips the head back, raises a front paw after the chest, and sends staggered waves down the ear and neck ribbons. The chest and ribbons keep a small breath and sway through the hold. The 0.35-second release unwinds from the exact final hold pose. No Kotlin changed.

The Blender script loads Cobblemon 1.8.4's `0700_sylveon` model, texture, and `ground_idle` pose from the local pinned jar. It uses the repository's existing `Pokemon` loader; no model or texture is stored here.

![Before, half charge, full charge, and release](sylveon-hold.png)

## Checks

- **Blender preview:** rendered and visually reviewed in the installed Blender 4.3.2. `bpy 5.3.1` was not installed because this task was later constrained to avoid installing software. Denoising is disabled in this Blender build; the sheet uses 32 Cycles samples.
- **Ground plane:** evaluated every cube vertex at 113 hold frames and 8 release frames. No vertex crosses the y=0 plane; minimum clearance was 0.010012 and 0.018322 Blender world units respectively.
- **Clip continuity:** JSON parsed; clip lengths are 5.6 s and 0.35 s; each hold channel's final key equals the corresponding release channel's first key across 46 bones.
- **Prepare:** `python3 tools/lab.py prepare` passed; Cobblemon 1.8.4 verified.
- **Python:** `python3 -m unittest discover -s tools -p 'test_*.py'` passed (11 tests, 3 skipped).
- **Build:** `./gradlew build` was attempted twice and could not download Gradle 8.14.3 from `services.gradle.org`: `java.net.ConnectException: Connection refused (connect failed)`.
- **Server GameTest:** `python3 tools/lab.py A` did not run; `build/fieldlab` setup stopped because `/home/agent/.gradle/caches/fabric-loom/1.21.1/minecraft-server.jar` was missing after Gradle could not start.
- **Automated client and real-game film:** not run; `python3 tools/lab.py client` stopped because `pactl`/PulseAudio is absent. No packages were installed. The Sylveon real-game probe was not filmed.
- **Manual in-game test:** not run.

## Suggested follow-up copy

- **README:** “Sylveon now gathers breath and unfurls her ribbons while a move is charged with G.”
- **Changelog:** “Added Sylveon’s charged move hold and release body animations.”
- **Roadmap:** “Sylveon’s charged move body clips are ready for real-game review.”
