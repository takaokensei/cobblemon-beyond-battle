# Typhlosion charge pose

`typhlosion-hold.jpg` compares the pinned Cobblemon `ground_idle` pose, a 1 s half charge, the 2 s full charge, and the release at 0.15 s. The Blender preview uses the installed Cobblemon model and texture; neither is included in the repository.

The hold clip lasts 5.6 s, reaches full strength at 2 s, and keeps small breathing and staggered tremors through its final key. The release clip lasts 0.35 s and starts at the hold's final pose and scale. The Blender script checks the lowest model cubes against the y=0 floor plane through every frame.

Preview/render verification ran with Blender's `bpy 5.3.1`. Real-game capture and Gradle build were not run in this environment: the Gradle 8.14.3 wrapper distribution is not cached, and the task forbids downloading or installing software without authorization.
