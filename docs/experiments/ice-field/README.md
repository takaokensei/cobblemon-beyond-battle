# Ice Beam in the field

Aim at a pond with an Ice partner out. On a world where the operator has enabled field work with `/companions work allow`, press **Shift + G** to turn it on, then press **G**. After the cooldown, target the ice to pack it. [Snow and cauldrons](../../field-utilities.md#using-it) use the same order.

## What changed

Before these recipes a Glaceon had no Ice work to perform on the pond. The existing order now selects Ice Beam for the surface. Cobblemon supplies the move, animation and frost at runtime. The field system applies the recipe once at contact and checks protection per block.

The frames below show the same scene before the order, during Ice Beam and after it ends. They come directly from the disposable Minecraft client on 3a084e6. The two rows are separate orders with a level 70 Glaceon.

| Before G | Ice Beam | After |
| --- | --- | --- |
| ![Water](freeze_before.png) | ![Ice Beam hits the pond](freeze_144.png) | ![Frozen surface](freeze_result.png) |
| ![Translucent ice](pack_before.png) | ![Ice Beam hits the wall](pack_144.png) | ![Packed ice](pack_result.png) |

## What the probe checked

Run `python3 tools/lab.py work` after building. Look for these events in the disposable world's `work.log`.

| Scene | Server result | Client assertion |
| --- | --- | --- |
| `freeze` | `freeze_surface done=9` | Nine ice blocks over nine water blocks |
| `pack` | `pack_ice done=9` | All nine wall blocks are packed ice |
| `powder` | `powder_cauldron done=1` | A water cauldron became a powder snow cauldron |
| `cancel_ice` | `canceled move=icebeam started=false` | The server confirmed cancellation and all nine blocks remained regular ice |

![Cancellation reply and undisturbed ice](cancel_ice_096.png)

The two ground snow conversions have recipe tests only. The probe checks the cauldron type. The fill level remains unverified. No manual play, physical microphone, multiplayer or external claim mod test. Sound not heard.
