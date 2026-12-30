# Attack framing

Implementation and tests at [7e27caa](https://github.com/takaokensei/cobblemon-beyond-battle/commit/7e27caa3eb7714c55fcefeb7075cc662d78d1589). The [previous scan](../storm-occupancy.md) at 51d3239 identified 29 moves with edge contacts. The subsequent review commit 2184d65 was the starting point for this change.

## In one minute

Open **Moves → Hydro Pump → Blastoise**. Scrub to about 2.03 seconds. Look for the complete splash on the left, turn with the arrow keys and watch the contact shadow under Blastoise. Open **Eruption → Cyndaquil**, scrub past 2.5 seconds and follow the rising column. Rewind or pause. At a fixed viewport and angle the framing stays fixed across the cast.

[Interaction recording](turntable.mp4) · [Measurements](scan.md) · [All 131 previews](catalog.webp)

## Before and after

The left side is the prior viewer and the right side uses the sampled camera. Each pair shows the same time and viewport. The times come from the previous 480-pixel scan's highest edge count, so some wide layouts already had room. Images were recorded during development. The final scan below repeats the measurements after the flake and haze size adjustment.

| Move | Seconds | Portrait | Desktop | Landscape | Visual finding |
|---|---:|---|---|---|---|
| Hydro Pump | 2.027 | [390](hydropump-390.webp) | [1440](hydropump-1440.webp) | [844](hydropump-844.webp) | The spray beyond the twin jets fits on the left. |
| Thunderbolt | 1.693 | [390](thunderbolt-390.webp) | [1440](thunderbolt-1440.webp) | [844](thunderbolt-844.webp) | The main discharge ends in frame. The side arcs are shorter. |
| Eruption | 2.575 | [390](eruption-390.webp) | [1440](eruption-1440.webp) | [844](eruption-844.webp) | Both columns fit, including the high cinders. |
| Lava Plume | 2.575 | [390](lavaplume-390.webp) | [1440](lavaplume-1440.webp) | [844](lavaplume-844.webp) | The rising flame has headroom. |
| Thunder | 3.365 | [390](thunder-390.webp) | [1440](thunder-1440.webp) | [844](thunder-844.webp) | The narrowed storm cloud sits over the strike. A gap remains between the bolt and the ground flash. |
| Dragon Breath | 2.200 | [390](dragonbreath-390.webp) | [1440](dragonbreath-1440.webp) | [844](dragonbreath-844.webp) | The left plume stays clear of the crop. |
| Sludge Bomb | 2.493 | [390](sludgebomb-390.webp) | [1440](sludgebomb-1440.webp) | [844](sludgebomb-844.webp) | The dark splash is contained but still has low contrast. |
| Draco Meteor | 3.465 | [390](dracometeor-390.webp) | [1440](dracometeor-1440.webp) | [844](dracometeor-844.webp) | The incoming meteor fits. The long diagonal makes Garchomp small. |

## Rendered checks

Chromium 156.0.8078.79, Linux SwiftShader, Playwright, local production preview, pinned archive served by the range fixture. Phone sizes are emulated CSS viewports. The sheets show peak frames in [table order](scan.md). No physical device was used.

| Viewport | Canvas | Angle | Moves with edge contact | Posters with a visible difference |
|---|---|---|---:|---:|
| [390 × 844](390x844-0.webp) | 326 × 312 | Default | 0/29 | 29/29 |
| [1440 × 900](1440x900-0.webp) | 561 × 384 | Default | 0/29 | 29/29 |
| [844 × 390](844x390--3.webp) | 572 × 125 | Three left arrow presses | 0/29 | 29/29 |

These 1,131 paired frames include a poster and 12 equally spaced samples per cast. The comparison retains the previous 10-level per-channel threshold and two-pixel border. A particle between samples, another actor or an untested angle can still behave differently. On a short landscape screen the limited stage height makes tall effects especially small.

## Reproduction

Run from the wiki directory with the pinned local archive available. Set CHROME to the installed browser path. Rebuild with the commands in the [effects guide](../../README.md) and serve the production preview on port 4321.

```sh
ids=$(node -p "Array.from(new Set(Object.keys(require('./src/data/cast-bounds.json')).map(k=>k.split('/')[0]))).join(' ')")
VIEWPORT=390x844 node tests/stage.mjs $ids
VIEWPORT=1440x900 node tests/stage.mjs $ids
VIEWPORT=844x390 TURNS=-3 node tests/stage.mjs $ids
node tests/stage.mjs
```

The offline sampler runs the existing GLB and battle poses and the same sprite and cube emitters as the viewer at 30 samples per second. It stores distances in hundredths of a stage unit across 12 headings for each of 51 actor and move combinations. The viewer interpolates the distances and recenters the common pivot, keeping the contact shadow with the actor. Isolated studies and other moves retain their previous camera. No model edits, new animations or Blender step.

The preview scales broad weather drift, bounds Thunder's cloud radius, stops Bulldoze dust below ground and fits the long electric and silk strips between their endpoints. These are turntable adaptations. The earlier [Minecraft wall capture](../wall11.webp) shows a surface impact for Flamethrower only. It cannot establish in-game parity for the 29 moves.

## Verification and limits

- The 480 × 820 scan covered 131 moves and 1,703 pairs. No sampled frame touched the border, down from 29 affected moves. All posters had a visible difference. Close Combat still reported loading at the end of its first pass. The table and catalog use a rerun with textures ready, also with zero border contact.
- The angle test checked 51 envelopes at 12 headings and three aspect ratios. The rig audit checked 191 models and 912 frames with zero failures. Clean offline npm install, build, integrity, links (30 documents, 1,964 references), partners, previews, effects, resources, layout and axe passed. Integrity was repeated after the first invocation ran before the build had written the Moves page. All 40 Playwright tests passed in one run. The integrated browser failed to initialize. No Firefox, WebKit or hardware GPU certification.
- With the CDN blocked, the 1280 × 900 species profile measured 229,508 initial bytes, 461–1,033 ms to open and 13.9–40.3 median FPS across eight previews. Blastoise's p95 frame interval was 99.7 ms. Across seven forced-GC checkpoints over 56 opens, JS heap went from 6,462,288 to 6,899,276 bytes with one document, 347 listeners and no page errors. This measures SwiftShader and JS heap only.
- Cobblemon 1.8.4 preparation and all 17 Python tests passed. The Java 21 offline build lacked Mod Menu 11.0.3. The offline server A check lacked the pinned intermediary-1.21.1.jar. The client required PulseAudio. No fresh game capture or manual gameplay.
- The recording is silent. Automated sound scheduling passed. No listening test or sound changes. Coverage stays at 127 actors across 131 moves (57 dedicated, 64 compatible, six generic) and 104 moves with indexed sound. The four isolated studies and [exceptions](../../../models/preview-exceptions.md) remain. These partial adaptations still need game comparison, physical-device and audio review and rights verification before publication. Existing attribution to Cobblemon contributors applies. The model attribution cites CC BY-NC 3.0. No raw assets or modified GLBs are included.
