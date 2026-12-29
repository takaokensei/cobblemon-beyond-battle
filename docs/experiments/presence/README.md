# Partner presence

These are disposable Profile A captures. The same handoff frame is taken ten client ticks after the server confirms a diamond in the trainer's inventory. The two runs use different fresh worlds and may spawn differently sized partners.

| Before (8ea8f6d) | After |
| --- | --- |
| ![Text at handoff](before.png) | ![Celebration at handoff](after.png) |

The first layout had a central arch and a high heart. In a close first-person view the particles overlapped the name and the heart left the frame. The [editable Blender study](../../../art/partner-presence/layout.py) uses an abstract body to check the silhouette. The game places two small fans perpendicular to the trainer's sight line, using the partner's width.

| Look at the trainer | Look together |
| --- | --- |
| ![Acknowledgment](greeting.png) | ![Shared gaze](shared.png) |
| **Rest** | **Turn back** |
| ![Lowered head](rest.png) | ![Eye contact again](return.png) |

Use the [test plan](../../test-plan.md#partner-presence) to repeat the sequence. The camera moves after the handoff. The server samples aim every four ticks and eases toward rest after 80 ticks within about ten degrees of the initial direction. A new direction wakes the partner. Walking releases the gaze immediately. Cancel, recall, death and disconnect use the same cleanup path. A new look target set by another behavior is left alone.

## Turning back for a second Flamethrower

| Before (5f912b3) | After |
| --- | --- |
| ![Chest still facing the trainer](turn-before.png) | ![Shoulders facing the wall](turn-after.png) |

Both frames show the fifth client tick of the second shot, just before cancel, in separate disposable Profile A worlds. Both runs use the same updated camera. The original JAR sometimes passed the mouth check even when its shoulders faced the trainer.

| Local run | Repeat mouth scores (higher is better) | Body to head yaw gap | Charge starts |
| --- | --- | --- | --- |
| Original JAR | 0.885, 0.861 | 75°, 67.5° | tick 4 |
| Updated JAR | 0.970, 0.999 | 15°, 0° | tick 19 |

The previous CI run measured 0.822. The threshold remains 0.85 for every firing sample. The [repeat test](../../test-plan.md#flamethrower-after-turning) also checks the yaw gap.

Minecraft 1.21.1 interpolates head updates over three ticks. A stationary mob's body controller can wait ten ticks before turning over another ten. For turns over 40°, the server estimates the wait once on entering AIM and counts charge toward it. Turns of 40° or less retain the four-tick minimum. The server still requires alignment and enforces the original timeout. The eight-tick charge, 24-tick jet and eight-tick recovery stay in sync with the animation.
