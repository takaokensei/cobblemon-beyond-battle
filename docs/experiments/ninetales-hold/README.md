# Ninetales Charge Pose

Holding G gives Ninetales a gradual chest lift and a nine-tail fan that opens from the center outward. The pose reaches full charge at 2 seconds, keeps a soft independent tail ripple through the 5.6-second hold, and unwinds in a 0.35-second release.

![Ninetales before, halfway through charge, fully charged, and releasing](charge-sequence.jpg)

The animation was authored in Blender with the pinned Cobblemon model and texture loaded from `local/cobblemon.jar`. The preview includes a ground plane at y=0. A vertex check across each hold tick and release tick found minimum clearances of 0.0082 and 0.0051 Blender units above the plane.

## Verification

- Blender render and exported Bedrock JSON: completed with bpy 5.3.1.
- Domain tests: not run; this change is an animation asset and Blender authoring script.
- Server GameTest: not run; the Gradle 8.14.3 wrapper distribution is missing locally.
- Automated client test: not run; it also requires Gradle and game setup.
- Manual in-game test: not run; these Blender captures do not validate the animation in Minecraft.

No Cobblemon model or texture is included in the repository.
