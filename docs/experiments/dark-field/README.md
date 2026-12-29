# Dark field work

A Dark partner can dim a room with Night Shade. The host or an operator first enables field work with `/companions work allow`. It is off by default. Send out the partner, toggle field work with **Shift + G**, aim at a block and press **G**. The existing order also accepts `trabalha`. Use `/companions stop` before impact to cancel.

| Aim at | Result | Reach |
| --- | --- | --- |
| Lantern, torch or wall torch | Soul version, keeping its mounting | Matching exposed neighbors within the partner's limit |
| Glass | Tinted glass | Matching exposed neighbors within the partner's limit |
| Stone | Blackstone | Matching exposed neighbors within the partner's limit |
| Sand | Soul sand | Target only |
| Dirt | Soul soil | Target only |

The recipes name individual blocks to keep terrain changes predictable and exclude campfires with cooking slots. The existing field order checks permissions at each block. Cobblemon supplies Night Shade at runtime. Minecraft supplies the soul flames and sculk catalyst sound.

## Client evidence

These are unedited frames immediately before and after orders in the integrated client run at `038af06`. The partner was a level 70 Umbreon. Run `python3 tools/lab.py work` to repeat the scenes.

| Before pressing G | After impact |
| --- | --- |
| ![Three hanging lanterns lighting the grass](lanterns-before.png) | ![Three hanging soul lanterns with blue flames](lanterns-after.png) |
| ![Clear glass in front of nine sea lanterns](glass-before.png) | ![Tinted glass blocking light from the same wall](glass-after.png) |

![Night Shade reaches the window as Umbreon tints nine blocks](night-shade.png)

The probe checked each target block after the order. The server logged `soul_lights done=3` and `tint done=9`. In the third scene the server canceled the order at age 6 before contact. The client verified all nine stone blocks were still stone.

The other conversions have recipe coverage only. No manual play, microphone, multiplayer or third-party claim mod test. Sound not heard.
