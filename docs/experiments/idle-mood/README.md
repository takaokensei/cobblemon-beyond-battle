# An off-duty partner wakes up

Send out a partner near you. Let it rest without giving an order. If it sees a hostile monster within seven blocks while it can see you, it wakes and watches the monster. The watch itself never attacks. Explicit orders and an item already being fetched take priority.

When its HP falls to a third or less, or when it notices you have been hurt, it turns back toward you and tries to come within reach. Pet it with both hands empty. It looks up and responds with its usual happy reaction. Comfort gives a ten-second pause from worrying during that idle session. It never restores health or hides a new threat. Without a pet, the partner resumes ordinary activities after three seconds and takes the same pause.

## Automated comparison

[Before](before.jpg) · [After](after.jpg) · [Silent client capture](wake.mp4)

Read each sheet from left to right, then down. A relaxed level 30 partner rests, a stationary husk appears, the partner has low HP after the husk leaves, and the trainer pets it. The two demo worlds are separate. Terrain, AI and particle timing vary.

The existing ordered mood reactions supply the expressions, gaze, tears and sounds. The marks above a sleeping partner are drawn on the client and stop when it wakes. No new body clips or sound files.

## Reproduce

Use Java 21 and the intermediary classpath from `tools/lab.py probe`. Compile [WakeProbe.java](../../../tools/idle-mood/WakeProbe.java) and use it as the only test entrypoint in a separate client-only Fabric mod with entrypoint `dev.companions.check.WakeProbe`. Add it to profile A in a **new disposable directory**. The probe builds a clearing and changes the test partner's HP. Launch with `--demo --width 854 --height 480`, `-Dfieldlab.disposableDemo=true` and `-Dcompanions.trace=true`.

The probe summons a husk at server tick 68 after send-out, moves it away at 123, sets HP to one quarter at 143 and invokes the server's empty-hand use callback at 196. Compare `wake_*.png` and check `WAKE pet` for unchanged HP. The server GameTest also checks cancel and recall. Audio and hands-on play are outside this capture.
