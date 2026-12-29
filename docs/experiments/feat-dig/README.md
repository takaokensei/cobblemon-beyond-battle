# Dig for treasure (`ai/feat-dig`)

Automated real-game capture using a disposable `DigProbe` client mod (`build/fieldlab-probe-0rgj_c2l/dig-run`). This is an automated capture, not a manual playtest.

## Scene

- Partner: `sandshrew level=30` (Ground type) on a grass/sand/coarse-dirt patch under daylight (`time set 6000`).
- Trigger: `DigTreasure.INSTANCE.start(player, null)` with `companionsFieldWork` enabled.
- Observed log:
  - `DIG_START res=1 active=true`
  - `FieldLab dig start actor=Sandshrew spot=-41, 66, 63 dist=3.54`
  - `FieldLab dig dig start actor=Sandshrew spot=-41, 66, 63 dist=2.47`
  - `FieldLab dig found item=minecraft:bone x1` (`tick=80`)
  - `FieldLab dig delivered x1 minecraft:bone` (`tick=82`, `invCount=1`)
  - `DIG_FINAL inv=1 secondTrySameDay=0`

## Frames (`ingame_dig.jpg`)

1. **Before dig:** Sandshrew standing by the sand and grass patch.
2. **Digging (`t=56`):** Sandshrew walks to the coarse dirt spot and digs with soil chunks and dust clouds rising.
3. **Dirt burst (`t=72`):** Mid-lunge contact animation (`companions_body:animation.companions_body.biped_contact`) with dirt chunks flying.
4. **Delivered (`t=88`):** `x1` bone delivered directly into the trainer's inventory with `HAPPY_VILLAGER` sparkles and `Gesture.HAPPY`.

## Not filmed

- Audio was not heard by a human listener.
- The trainer stood within `2.6` blocks of the dig spot, so delivery completed 2 ticks after the find (a longer carry walk was not separately framed).
- The `OrderWheel` top-right `Dig` pill was verified by compilation and `lab.py client` wheel launch (`settings open from the wheel`), not screenshotted directly.
