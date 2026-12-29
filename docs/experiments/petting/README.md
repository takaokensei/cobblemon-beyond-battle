# Pet a partner

With both hands empty, face your own nearby partner and right-click once.
Stay upright. Sneaking keeps Cobblemon's interaction menu. There is no new
key, reward or friendship change. A second click within 60 server ticks
does not start another response.

| Baseline | Reaching out | Response |
| --- | --- | --- |
| ![Baseline](before.png) | ![Use gesture](touch.png) | ![Floating hearts](after.png) |

The trainer sees the vanilla use gesture. The server checks ownership,
reach, line of sight and partner state, then asks the partner to look
toward the trainer when stationary. It sends the trainer Cobblemon's
happy/cry animation request and its infatuation hearts. A clip can be
audio-only, as with Eevee's cry. The hearts move freely and can briefly
cross the face. Petting does not change navigation or give an order.

## Reproduction

Use the same intermediary classpath and disposable demo launch as
`tools/lab.py probe`. Compile [PetProbe.java](../../../tools/petting/PetProbe.java)
instead of Probe.java. Use `dev.companions.check.PetProbe` as the sole
client entrypoint of the test mod. Never include the probe in a release.
Run only in a fresh demo directory with `-Dfieldlab.disposableDemo=true`.

The probe sends out Eevee and presses Use twice, seven ticks apart, with
the partner under the crosshair. It checks the number of distinct active
cry or happy clips. On the reference build add `-Dpet.baseline=true` to
expect zero. On this branch expect one.

The reference screenshot came from the #49 build with two ordinary
interaction packets. The branch captures came from the default Use key
on 2d0fde3, with one `animation.eevee.cry` and visible hearts. A separate
run accidentally picked up seeds and got no pet reaction. The probe now
selects an empty slot. Audio not heard. Manual play and two real players
were not tested.
