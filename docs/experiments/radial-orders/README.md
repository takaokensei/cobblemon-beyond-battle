# Partner orders on Y

Tap **Y** to browse, or hold it, point and release to order. Left click or use **1–4** for Fetch, Follow, Stay and Come, **5–8** for moves. Scroll for further moves when multiple partners are out. Right click or Escape closes without an order. The hub shows the first sent-out partner, or the first party member offering the highlighted move. Server selection still uses the existing order dispatcher.

Click the field switch to request a change. Releasing Y on it does nothing. The switch shows the server's last confirmed value. [World permission](../../field-utilities.md#using-it) still defaults to off.

| GUI scale at 854×480 | Before | After |
| --- | --- | --- |
| 1 | ![Separate list](before1.png) | ![Radial menu](after1.png) |
| 2 | ![Help across hotbar](before2.png) | ![Hotbar clear](after2.png) |

![Move focus and range](focus.png)
![Field work enabled](active.png)

## How to reproduce

The standard `python3 tools/lab.py client` covers a cast, cancel, Escape and Stay. For the scale comparison, use [RadialProbe.java](RadialProbe.java) as the sole disposable entry point in place of the demo probes. Compile with Java 21 against the same intermediary Minecraft, Fabric API modules, Loader, Kotlin, Cobblemon and Companions as `tools/lab.py probe`. Register `dev.companions.check.RadialProbe` as the client entry point in a separate probe JAR. Never ship it.

Use a fresh demo instance per run with `-Dfieldlab.disposableDemo=true` and `--demo --width 854 --height 480`. For a fresh demo with no movement tutorial covering the top-right sector, set `tutorialStep:none` in the test instance’s options.txt. Add `-Dradial.baseline=true` for the old layout. The probe creates its own stage and party, changes the GUI scale and exercises the field switch in its own world. Move slot order varies between fresh saves. No third-party assets are included in the wheel. [Draw.java](../../../art/radial-orders/Draw.java) regenerates the masks and four command icons.

These are automated captures. No manual Windows test or listening test.
