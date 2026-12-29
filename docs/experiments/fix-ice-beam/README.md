# Ice Beam rebuild (`ai/fix-ice-beam`)

Real-game captures of the rebuilt [`IceBeam.kt`](../../../src/client/kotlin/dev/companions/spectacle/IceBeam.kt) across **Lapras**, **Articuno** and **Glaceon**, plus a mid-charge cancel. No animation clips or real blocks are changed.

## What changed

- **Every species** gets the full beam (the old `if (!lapras && age >= 5) return` gate is removed), scaled gently by `actor.bbWidth`.
- **Mouth gathering** during both `AIM` hold (`G`) and `CHARGE` wind-up: crystalline core, inward ice needles, `iceshard.png` shards and `powdered_snow.png` mist.
- **Thick three-layer hard-pixel beam** (white core, cyan shell, glacier-blue outer mantle + diagonal planes) wrapped in spiraling ice ridges, `powdered_snow.png` mist and `icy_snow.png` sparkles.
- **Growing ice impact:** `impact_ice.png` flash, flying `iceshard.png` sprites, burst quads and faceted 3D ice spikes (`5` on tap, `12` on full charge).
- **Lingering frost:** block-aligned forks (`168` cells on tap, `387` cells on full charge) that thaw from the tips back (`76` ticks on tap → `120` ticks on full charge) with rising cold mist.

## Captures

![Lapras Tap vs Full Charge](lapras_tap_vs_full.png)

![Articuno Full Charge, Glaceon Tap, and Mid-Charge Cancel](species_and_cancel.png)

## Limits

- Captured by a disposable headless client probe (`IceBeamCompareProbe`, kept outside the repo); not a manual playtest.
- Sound was not heard.
- Night, mob hit, and half-charge (`50%`) frames were not separately filmed in this pass.
- In `lapras_tap_vs_full.png`, `powdered_snow` mist looks quite dense right in front of the wall at full charge (`t=84–92`); tune puff count down if players want more of the inner white core visible at close range.
