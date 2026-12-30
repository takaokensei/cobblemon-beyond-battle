# Web effects

The [coverage report](../models/move-coverage.md) lists 131 moves. 57 have dedicated attacks, 64 use a compatible Cobblemon battle or cry clip, and six use an original generic lean. Hidden Power, Powder, Pyro Ball and Spore retain the isolated view. The other 70 studies remain optional. See the [framing review](review/framing/README.md), [storm and seed review](review/storm.md), [previous verification](review/verification.md) and the [per-move exceptions](../models/preview-exceptions.md). All are partial. The extractor runs models/sample-effects.mjs to choose reduced-motion poses. Verified textures and sounds are cached locally when possible. On a cold CDN failure, original pixel silhouettes preserve the trajectories but uncached audio remains unavailable. The viewer describes them accordingly.

## Rebuild and extend

1. Prepare the pinned Cobblemon dependency with `python3 tools/lab.py prepare` from the project root. Work in `wiki` for the remaining steps.
2. Check that the new attack has a rig, clip and usable locator in the preview catalog. Read the move JSON, the client spectacle code and the action timeline. Add its family and any timing overrides to `models/move-index.py`. Implement custom layers in `effects/renderers` and dispatch them from `src/components/move-effects.js`.
3. Run `python3 models/battle.py`, `python3 models/move-index.py`, then `node models/audit.mjs`. Inspect the generated diff before accepting updated hashes. The build imports `check.mjs` to detect changed sources and generated data. A hash update alone cannot validate changed mathematics.
4. Run `node tests/effects.mjs`, `npm run build` and `npx playwright test`. Compare charge, contact, release and decay with a real client, scrubbing and rotating the preview. Update comparison flags only after inspection.

## Mapping and limits

The shared clock uses seconds, with 20 ticks per second. The stage samples the GLB animation, transforms locators into pivot space and intersects the shot with a small target box. A plane provides ground height. Travel and camera framing are scaled to fit the turntable. The preview represents a single uncharged cast. It does not simulate terrain, held power, damage, server cancellation, every locator or species variant.

- FlameShow, Blast and Painter supply the fire timing, expanding core, turbulent jet, splash, ember motion and palette. The moves island, camp and dialog share the fire renderer. Camp uses a shorter cue. Lighting, burn duration and surface detail differ from gameplay.
- HydroPump and WaterGun use foam strips and one or two launch points. Thunderbolt uses the three winding paths, forked trunk and impact rays with instanced segments. PsychicWave uses both ring strips. Beam, wave and physical layers vary in completeness.
- Snowstorm loads individual move definitions on demand. The numeric expression interpreter supports selected operators, functions, curves and variables. Unsupported expressions use defaults. The sampler handles bounded births, drag, parametric paths, creation, timeline and expiration events for emitters and particles, tint gradients and flipbooks. It omits full Molang, terrain collisions beyond an approximate floor, some facing modes and branching. Timing for official actions may be estimated from first target contact. The seed and scale differ from Minecraft.
- Sprites are instanced per texture. Snowstorm reconstructs event positions on seek and shares child batches along each event path. Each frame has room for 320 submissions, 48 batches, 96 instances per batch and 256 queued events through three child levels. Steady emitters sample across their active time. Dense bursts can lose detail. Local XY, XZ and YZ planes turn with the actor. Upright sprites preserve the stage vertical and directional strips follow projected motion. Parametric motion uses a radial direction estimate. Fire allows 336 puffs and 96 sparks. The body and effects share one renderer. Closing releases the context and materials. Sound is opt-in, limited to three voices and stopped on pause, hiding or close.

## References and distribution

The extractor reads Cobblemon 1.8.4 from the release pinned in [test-deps.json](../../reference/test-deps.json). Particle parameters derive from Cobblemon Bedrock definitions. Texture and sound rights remain with their creators. The site requests individual compressed sprite or OGG ranges from Modrinth with credentials omitted and verifies SHA-256 after decompression. No JAR, original PNG sheets or OGG files are bundled. A CDN or browser without range, CORS, decompression or decoding support can lose layers or audio. Review upstream permissions before publishing. Sound uses the first eligible registered sample, with indexed pitch and gain. Some actions use elemental impact cues.

## Development capture

Run `python3 effects/extract/capture.py` after lab preparation with a working client toolchain and display. It clones local HEAD into a disposable directory and instruments Stage, Painter and FlameShow there. The wall pass stores half-tick samples of mouth-relative positions, aim, sprite age, size, quarter turns, tint and surface quads. The output is large and stays outside production. For local Astro development only, serve that file as `trace.json` under the site base and open `species/?trace` with Charizard. Remove the file before building. Replay maps the first surface contact to tick 12 and aligns the recorded aim to the current shot. This adapter covers the flame probe only.

[Game sequence](review/wall11.webp) · [3D trace replay](review/replay11.webp) · [Browser samples](review/families.webp)

The game sequence came from the disposable wall probe. Razor Leaf, Thunderbolt and Shadow Ball were checked against the client probe. Additional references include the repository’s Blastoise, Ice Beam and Mewtwo Psychic experiments. These are qualitative comparisons. Charmander has a habit clip only, so the second fire example is Charmeleon.

## Preview audio

Opening the viewer unlocks Web Audio through the original click. Muting persists
locally across previews and reloads. Reduced motion leaves playback paused.
The 104 tracks with indexed sounds use the visual clock, including after seeking.
Target cues follow the hit marker. Actor cues keep their preparation or recovery
time. The loop leaves space for the final cue before starting over.

Run `node tests/audio.mjs` from wiki to check all timelines for missed or repeated
events. This uses a test audio sink. The browser repeat test needs the pinned
local archive and checks Web Audio source starts with decoded effects. Neither
test assesses the perceived loudness or quality of the sound.
