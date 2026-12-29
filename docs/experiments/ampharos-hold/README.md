# Ampharos Charge Pose

`tools/blender/ampharos_hold.py` creates the additive `hold` and `release` clips in `companions_ampharos.animation.json`. The hold reaches its complete pose and chest scale at 2 seconds, keeps the beacon tail raised and trembling through 5.6 seconds, and the 0.35 second release unwinds from that final pose.

The body stays planted while the chest leans into the charge, the neck draws back, the arms close toward the sides, and the segmented tail carries the orb above the back. Each body part arrives on its own delay. The chest expands as charge grows.

![Before, half charge, full charge, and release Blender renders](ampharos-hold-sheet.png)

## Checks and limits

- Rendered and inspected every preview state with Blender `bpy 5.3.1`; adjusted the pose through multiple render passes.
- Checked all 113 hold frames for floor clearance. Lowest mesh extent varied only about `0.00000003` Blender units downward from frame 0, so the feet stay planted.
- Parsed the generated JSON and checked both clip names, lengths, and exact hold-end/release-start pose and scale continuity.
- Python tests: `python3 -m unittest discover -s tools -p 'test_*.py'` — 11 passed, 3 skipped.
- Game build and in-game capture: not run because Gradle 8.14.3 is not cached and `xvfb-run`, `pulseaudio`, and `pactl` are absent. No software was installed.
