# Steelix charge hold

Steelix now gathers its linked iron segments into a delayed tail-to-head coil while a move charges. Its head draws back, the jaw opens, and separate counter-pulses keep the pose alive after it reaches full strength at 2 seconds. The 0.35 second release unwinds the pose as the move begins.

The clip was authored with `tools/blender/steelix_hold.py`. It loads Cobblemon's pinned `0208_steelix` male model, texture, and `ground_idle` animation from `local/cobblemon.jar`; none of those assets are copied into the repository. Three Blender preview rounds were inspected. The second tightened the coil, and the third drew the head back and lifted the animated body clear of the floor.

![Before, half charge, full charge, and release](steelix-hold-sheet.jpg)

## Checks and limits

- Blender render: passed with bpy 5.3.1. The sheet shows the idle pose, 1 second, 2 seconds, and the 0.175 second release frame.
- Clip validation: both clips load as JSON; hold is 5.6 seconds and release is 0.35 seconds. Every animated channel's last hold value equals its first release value.
- Floor check: sampled every game tick in both clips. The lowest mesh bound is z=0.090 during hold and z=0.025 during release.
- The release ends with a 2.4 model-pixel vertical offset to keep the lowest mesh above z=0; verify this small settling offset against the in-game idle pose.
- Python tools: `python3 -m unittest discover -s tools -p 'test_*.py'` passed (11 tests, 3 skipped).
- Gradle build, GameTest A, and automated client check: not run. The Gradle wrapper distribution is not cached, and running it would download additional software, which was not authorized.
- Manual in-game check: not run. These Blender renders do not confirm the final pose in Minecraft or its live interpolation.
