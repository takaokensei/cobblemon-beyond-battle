# Cooking with a Normal partner

1. Have the host enable field work with `/companions work allow`. Send out a Normal partner and press **Shift + G** to turn work on.
2. Drop a plain stack beside a lit campfire or soul campfire. Keep the food within 2½ blocks of the point you aim at and in sight of your partner.
3. Aim at the **campfire** and press **G** or say `trabalha`. Your partner uses Present, cooks one kind of ingredient and brings the food back. Press **Backspace** before contact to cancel.

Leave food already on the grate to cook normally. The partner only uses dropped ingredients. If the fire goes out before contact, nothing is consumed.

## Menu

| Drop | Regular meal | Specialty | Minimum power for specialty |
|---|---|---|---|
| Potato | Baked potato | Ember-roasted Potato | 50 |
| Beef | Steak | Flame-seared Steak | 150 |
| Salmon | Cooked salmon | Smoked Salmon | 150 |
| Chicken, porkchop, mutton, rabbit or cod | Cooked meat or fish | | |
| Kelp | Dried kelp | | |
| Medicinal leek | Roasted leek | | |

Each specialty restores two extra hunger points and has a gold name. Higher power also raises the batch limit from 8 to 16, 32 or 64. Power uses the higher of Attack and Special Attack. Holding a Silk Scarf or Normal Gem multiplies it by 1.5.

The [menu](../../../src/main/resources/data/companions/companions/field_work/normal.json) lists specialties before their regular alternatives. For Normal conversions, `min_tier` uses the existing field power tier (0–3). Each serving costs one ingredient.

## Reproduce the client check

After preparing and building the mod, run the following from the repository root on Linux with Xvfb. The probe uses a disposable instance and the actual G key.

```sh
world=$(python3 tools/lab.py probe | awk '/^Disposable world / { print $3 }')
test -d "$world/mods" && ./gradlew -I tools/normal-field/scene.gradle normalClient -PprobeDir="$world"
```

Check the three stacks in the log and the frames in `normal-run/screenshots`. The first two orders should deliver three steaks and three roasted leeks. Canceling the last order should leave three raw potatoes on the ground.

## Captures from the automated client

| Before on `bd260e0` | Returning with three specialty steaks |
|---|---|
| ![No job at the lit campfire](before.png) | ![Carrying steaks with the gold name](steak.png) |
| **Soul campfire** | **Cancellation** |
| ![Roasted leeks on the way back](leek.png) | ![Raw potatoes beside the lit fire](cancel.png) |
