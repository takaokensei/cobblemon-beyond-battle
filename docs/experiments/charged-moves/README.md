# Charged moves

Hold **G** and the partner gathers strength before the move. A tap works as before.

![Pikachu charging and striking a husk](sequence.jpg)

- **The server measures the time.** The client only says that the key went down and up. The charge starts five ticks after the partner begins to aim and is full 40 ticks later. After 100 ticks the partner lets go by itself, so a lost packet cannot freeze it.
- **Damage:** a full charge adds 60%, on hostile monsters only. Field work, voice, text and defending do not charge.
- **Look:** motes of the move's element rush in, chips lift off the ground, the camera shakes a little and a bar of ten cells fills under the crosshair. At the limit there is one ring and the bar turns gold.
- **Body:** any species can have `animation.companions_<species>.hold` and `.release`. Pikachu does, from `tools/blender/pikachu_hold.py`. The second clip undoes the pose while the move's own clip begins.

A charged Thunderbolt first drew one beam 80% thicker. It lost the shape of lightning, so the charge now adds strands around the trunk.

To film it: `THUNDER_PROBE=1 THUNDER_HOLD=1 python3 tools/lab.py flame`.
