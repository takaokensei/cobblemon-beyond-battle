# A nap beside the trainer

Send out a partner, use `/companions order segue` and stop nearby. In third person, keep your view steady for about four seconds with the partner in sight. A standing partner on the ground lowers its head and settles into its species’ sleep pose. It sleeps through small steps and a turned head. Walk away or use `/companions order para` to wake it. Off duty, a nap lasts 45 to 90 seconds. You can also try `fica` at close range.

## Why the pose is local

The movement order owns the idle timer. It checks for a change of view or position every four ticks. After 72 still ticks it sends Cobblemon’s sleep pose to the trainer. Resuming movement or leaving the order restores the current server pose. The server keeps control of navigation, gravity and status. A bystander sees the normal pose. Resource packs and species determine which poses and reactions are available.

The same order code requests the first available `happy` or `cry` animation on arrival for `vem` and on the last successful `busca` handoff. All animations and effects come from the installed game at runtime.

## Reproduction and checks

- Run `python3 tools/lab.py client` and inspect `presence_03_rest.png` followed by `presence_04_return.png`. The probe turns back and shows a flower. The four-screenshot check only counts files. Verify the pose in the actual image, since a slow integrated server can fall behind the camera.
- The Eevee GameTest `stayComeAndFollow` keeps its earlier movement and gaze checks, then waits 90 ticks in a second stay. It verifies that the server entity remains awake, cancellation works and follow can resume.
- Baseline at `51aeda9` shows a standing partner under a Z. The unrelated repeated cast alignment check failed on that run.
- Client run, attempt 3 at `0b28c27` passed 23 checks. Both rest images are unedited `presence_03_rest.png` captures from separate disposable worlds. On this run the camera turned before the server caught up. The partner is upright again in `flower_after_18.png` after cancellation and the flower response. This sequence does not isolate the effect of turning alone.
- Attempt 1 counted all four presence captures but missed the nap during a server stall. Attempt 2 timed out before delivery. No checks were removed or relaxed.
- The build passed 19 domain tests. The intent benchmark matched 343 of 347 expected results, with the same four disagreements about “qual dos dois?” as on the baseline. All 27 GameTests passed in each of A, C1 and C2.
- No manual session, multiplayer check or species sweep. Sound was not heard.

| Before | After | Awake after cancellation |
| --- | --- | --- |
| ![Standing under a Z](before.png) | ![Resting beside the trainer](after.png) | ![Upright again during the flower reaction](awake.png) |
