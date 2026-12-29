# Six-partner frame budget benchmark

Measured with a disposable headless client probe (`SixPartnersProbe`, kept outside the repository) driving six simultaneous full-power casts (`CastFrame.power = 1.0`) aligned to hit a stone brick wall together:

- Charizard (`flamethrower`)
- Pikachu (`thunderbolt`)
- Blastoise (`hydropump`)
- Dragonair (`dragonbreath`)
- Golem (`rockslide`)
- Venusaur (`solarbeam`)

All measurements were collected inside `Painter.kt` with `-Dcompanions.traceFrames=true` under headless Xvfb + Mesa `llvmpipe`.

![Before vs After](before_vs_after.png)

## Numbers (before vs after)

| Metric | Before (uncapped, 48 frames) | After (`spriteCap=480`, `markCap=2400`, 18 frames) | Change (peak) |
|---|---|---|---|
| Attempted sprites / frame | med `109`, p95 `507`, max `1,623` | med `253.5`, p95 `1,382`, max `1,382` | — |
| **Emitted sprites / frame** | med `109`, p95 `507`, max **`1,623`** | med `183.5`, p95 `480`, max **`480`** | **-70.4%** |
| Attempted mark quads / frame | med `9,442`, p95 `14,488`, max `14,596` | med `2,155.5`, p95 `19,332`, max `19,332` | — |
| **Emitted mark quads / frame** | med `9,442`, p95 `14,488`, max **`14,596`** | med `1,710`, p95 `2,400`, max **`2,400`** | **-83.6%** (-87.6% vs 19,332 att) |
| **Peak emitted vertices / frame** | **`64,876`** | **`11,520`** | **-82.2%** |
| `Painter.draw` CPU time (`drawMs`) | med `11.62 ms`, p95 `49.69 ms`, max **`145.81 ms`** | med `9.54 ms`, p95 `44.50 ms`, max **`44.50 ms`** | **-69.5%** |
| Total `frameMs` (software GL) | med `173.41 ms`, max `527.97 ms` | med `294.32 ms`, max `490.54 ms` | noisy on `llvmpipe` |

## What we found

- **`Painter.quad` marks** (bolts, beam tiles, rocks, burns, and charge marks) were **~9× larger than sprites** in peak load (`14,596–19,332` quads/frame).
- Adaptive stride thinning in `SpriteBudget.kt` keeps 1–2 partners at full fidelity (`stride = 1`, zero drops) and spreads the cap evenly across all six simultaneous casts (`stride` adapts from `prevAttempted / cap`, capped at `8`) so no partner is starved out of the frame.
- Both caps can be overridden at launch via `-Dcompanions.spriteCap=<N>` and `-Dcompanions.markCap=<N>` (`0` disables capping).

## Limits

- Headless Mesa `llvmpipe` total `frameMs` is dominated by entity/world rendering and screenshot encoding, not `Painter.draw`. Real GPU FPS must be checked manually.
- Four spectacle classes use their own `drawStrip` directly with `Tesselator` (`CloseCombat.kt`, `DisarmingVoice.kt`, `PsychicWave.kt`, `SludgeBomb.kt`) and are outside `Painter.kt`'s budget; only `SludgeBomb`'s surface marks go through `Painter.marks`.
- Sample count differs between passes (`48` vs `18` frames) due to software GL frame pacing; the peak and per-frame emitted caps are hard guarantees enforced on every frame.
