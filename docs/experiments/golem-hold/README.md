# Golem charge pose

Added Blender-authored `hold` (5.6 s) and `release` (0.35 s) clips for Golem. At 1 s the arms are midway through the lift; they reach the full overhead boulder pose at 2 s and keep a staggered tremble through the end of the hold. Release starts from that full pose and unwinds it.

The previews use the pinned Cobblemon Golem model and `ground_idle`. Minimum cube height was checked on all 113 hold frames and 8 release frames; every cube stayed above y=0 after a small toe-clearance offset. The existing `rockslide` JSON object compares equal to the base commit.

![Before, half charge, full charge, and release](golem-hold-sheet.jpg)

Checks: `python3 tools/lab.py prepare` passed (Cobblemon 1.8.4 verified); `python3 -m unittest discover -s tools -p 'test_*.py'` passed (11 tests, 3 skipped); `git diff --check` passed. Gradle build, GameTest A, automated client, and real-game film were not run. The Gradle 8.14.3 distribution is not cached, and `xvfb-run`, `pulseaudio`, and `pactl` are unavailable. No dependencies were installed or downloaded.
