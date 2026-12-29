# Muk charge body

`muk_hold.py` exports `animation.companions_muk.hold` (5.6 s) and `.release` (0.35 s) from Muk's Cobblemon model with the existing Python 3.13 venv and `bpy 5.3.1`. The hold spreads the base early, lifts the body layers at staggered times, opens the jaw, draws the arms inward, and speeds up the sludge waves as the pose reaches full charge at 2 s. Release unwinds the transforms and scale while Sludge Bomb starts.

![Blender comparison of Muk before charge, at half and full strength, and during release](hold-review.jpg)

The sheet is rendered from the installed Cobblemon 1.8.4 model and texture through the repository's Blender helper. It shows the intended poses, not the game renderer or the actual charge blend.

## Checks

- `python3 tools/lab.py prepare` — passed; Cobblemon 1.8.4 verified.
- `/home/agent/bpy/bin/python tools/blender/muk_hold.py /tmp/muk-final` — passed; Blender rendered before, half, full, and release previews. `bpy` and `bpy.app.version_string` both report 5.3.1.
- `python3 -m unittest discover -s tools -p 'test_*.py'` — passed; 11 tests, 3 skipped.
- `./gradlew build` — blocked while Gradle Wrapper tried to download Gradle 8.14.3: `java.net.ConnectException: Connection refused (connect failed)` from `services.gradle.org`.
- `python3 tools/lab.py A` — not completed; failed because `/home/agent/.gradle/caches/fabric-loom/1.21.1/minecraft-server.jar` was missing after the build could not start.
- Game capture (`probe`) and `python3 tools/lab.py client` were not run. `sudo` is absent (`/bin/bash: line 1: sudo: command not found`); direct `apt-get update` failed with `E: List directory /var/lib/apt/lists/partial is missing. - Acquire (13: Permission denied)`, so the requested `xvfb` and PulseAudio packages could not be installed.

## Remaining weak spots

The right arm still reads fairly upright in the Blender render, and the visual difference between the 1.25 s and 2.00 s frames is present but modest. The in-game transition, game capture, and client check remain unverified in this environment.
