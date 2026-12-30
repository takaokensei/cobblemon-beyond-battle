# Storm and seed review

Tested [51d3239](https://github.com/takaokensei/cobblemon-beyond-battle/commit/51d323962296773311c96bded8d64b425b2e1f0a). The [earlier review](verification.md) covers a different revision. Its game, hardware and browser results are historical.

[Contact sheet](storm-contacts.webp) · [Measurements](storm-occupancy.md) · [Silent interaction recording](storm-seed.mp4) · [Known approximations](../../models/preview-exceptions.md)

## Try the changes

Open Moves and expand Thunder. Choose Chansey, enable effects, then scrub around 3.3 seconds. Look for the discharge below the cloud and the bright impact underneath it. Turn the stage with an arrow key. Open Leech Seed with Treecko and scrub from 1.25 to 2.55 seconds, then backwards. The seeds travel first and the sprouts remain at the landing site after the seeds expire. The recording shows actual Chromium interaction with the local range fixture. Software rendering under load makes playback uneven. The first cold frame can show a placeholder before the texture arrives.

Each comparison shows the same viewport before (left, 7839259) and after (right). Phone sizes are emulated. These are the default reduced-motion poses, which may use different timestamps.

| Move | Phone | Desktop | Visual finding |
|---|---|---|---|
| Thunder | [390](thunder-390.webp) | [1440](thunder-1440.webp) | The missing zigzag is visible. High clouds still extend beyond the top and the strike can appear disconnected from the ground flash. |
| Leech Seed | [390](leechseed-390.webp) | [1440](leechseed-1440.webp) | Green shoots replace a distant brown dot as the poster subject. |
| Tail Whip | [390](tailwhip-390.webp) | [1440](tailwhip-1440.webp) | Rhyhorn is more central. Rear sparkles still overlap its flank and do not convey a full tail swing. |
| Leer | [390](leer-390.webp) | [1440](leer-1440.webp) | A gold glint reads across Treecko's face. This is a single eye anchor. |
| Frustration | [390](frustration-390.webp) | [1440](frustration-1440.webp) | The red and black burst is larger but disconnected from Lopunny. The authored black tint is intentional. |
| Draco Meteor | [390](dracometeor-390.webp) | [1440](dracometeor-1440.webp) | The small descending trail is still weak on a phone. |

## Fidelity and coverage

All 131 moves are partial. 127 have actors, with 57 dedicated attacks, 64 compatible clips and six generic leans. Hidden Power, Powder, Pyro Ball and Spore remain isolated. No rigs, clips or learnsets changed. No Blender step was needed. The event sampler reconstructs births, motion and expiration at seek time. It limits child depth and burst density. The floor is approximate, velocity inheritance is partial and local planes can turn edge-on. Correcting malformed numeric expressions during extraction does not implement the full Molang language.

The existing [Minecraft wall sequence](wall11.webp) and [web replay](replay11.webp) show how the flame stream expands into contact. The new Flamethrower sample retains the narrow launch and wider terminal plume. Its stage lacks the wall and the game's terrain lighting. These references cannot establish Thunder or Leech Seed parity. Fresh matching client captures are needed.

## Delivery and sound

Chromium fetched real Modrinth byte ranges from a localhost origin. The Chansey animation, Thunder bolt and Thunder target sound returned CORS-readable 206 responses with exposed Content-Range and no extra content encoding. The compressed lengths were 13,832, 1,839 and 65,509 bytes. The production reader inflated and verified all three, then served a second read without another request. Decoding produced animation JSON, a 224 × 128 bitmap and a 4.23-second audio buffer. The actual Thunder viewer reported a battle clip and ready textures. This tests one network and origin. It does not certify GitHub Pages delivery.

The index has 140 texture, 159 sound and 25 animation entries. 104 moves have indexed cues and 27 have no verified mapping. No new audio cues or music. No listening test. Verify balance, distortion and contact timing on speakers before release. Keep the existing attribution to Cobblemon contributors. The model attribution references CC BY-NC 3.0. Check redistribution permissions for individual sheets, audio and animation before publication. The MPL code license does not settle those rights. No raw assets or changed GLBs are included.

## Frame review

The standard stage run compared 1,703 pairs (poster plus 12 samples per move) against pinned archive ranges. Eight runs still reported loading at the last sample. Repeated those moves with the same settings and 1.6 seconds after warm-up instead of 150 ms. The table and sheet use their settled captures. All 131 final rows reported ready textures at the end, positive peaks and nonzero poster differences. That includes actor lighting and recoil. Tail Whip rose from 24 to 644 peak pixels, Frustration from 18 to 641 poster pixels and Leech Seed from 137 to 1,221 peak pixels. Draco Meteor fell from 7,517 to 1,832 peak pixels. Its terminal burst and dark trail need direct comparison with the client.

[Boundary frames](storm-edges.webp) show the worst sampled edge time for the union of the old 26 and current 29 contacts. Night Shade and Spore now have zero and show the poster. Body Slam, Haze, Icy Wind, Magical Leaf and Smokescreen are new. Read each row from left to right.

| Row | Frames | Assessment |
|---|---|---|
| 1 | Blizzard, Body Slam, Bulldoze, Close Combat, Crunch, Draco Meteor | Mostly stray flakes, dust, sparks and fist accents. An incoming meteor touches the side. |
| 2 | Dragon Breath, Ember, Eruption, Fire Blast, Haze, Hydro Pump | The dragon plume and water splash are cut at the left. Eruption loses the tip of its column. The other contacts are small. |
| 3 | Ice Beam, Icy Wind, Lava Plume, Leaf Storm, Magical Leaf, Mud Bomb | Lava Plume loses part of its column. Mud reaches the left edge. The ice core and foliage remain legible. |
| 4 | Night Shade, Play Rough, Powder Snow, Psychic, Seismic Toss, Shadow Ball | The pink cloud and ring approach the left side. The main shapes remain legible. Shadow Ball needs better dark-scene contrast. |
| 5 | Sludge Bomb, Smokescreen, Spore, String Shot, Thunder, Thunder Shock | Sludge is visibly cropped. Smoke and silk trails reach the edge. Thunder loses high cloud detail. |
| 6 | Thunderbolt | The fork extends off the left. Protect the discharge endpoint on the next camera pass. |

Next, measure per-side extents over each posed rig and its impact frames in the default and rotated views. Start with Hydro Pump, Dragon Breath, Sludge Bomb, Thunderbolt and the two Cyndaquil columns. Preserve actor scale when only debris crosses the edge. Compare with fresh client captures before tuning the remaining weak attacks. Double Team still reads as streaks, and Eruption and Lava Plume look too similar. Verify the isolated studies against actual learnsets before adding actors.

## Verification

- Linux Chromium 156.0.8078.79 with SwiftShader through Playwright. The integrated browser failed to initialize. Firefox and WebKit launches failed because their executables were absent. No physical mobile, Safari or hardware GPU test.
- Clean dependency installation and production build completed. Integrity, links (30 documents and 1,964 references), partner, preview, resource fault, expression, effect, seed rewind and cleanup checks passed. The layout sweep passed across 12 viewport sizes, with axe in both themes at 390 and 1440. Open viewer axe checks passed. The phone review found the controls readable, though the help link can fall below the fold on short screens.
- Lab preparation and 17 Python tests passed with JDK 21 on PATH. The normal offline Gradle build lacked Mod Menu 11.0.3. A diagnostic build excluding that dependency and ModMenuEntry.java via a temporary init script passed with deprecation and mixin warnings, including the CarriedItemRendererMixin target warning. This does not certify a complete mod build. Server A was blocked by the missing pinned intermediary-1.21.1.jar. The client stopped at missing PulseAudio. No fresh game film or manual gameplay.
- Rig equivalence passed for 191 batched models and 912 sampled frames. With the CDN blocked at 1280 × 900, the initial species transfer was 229,504 bytes. Seven forced-GC checkpoints across 56 opens held at one document and 347 listeners. DOM nodes went from 4,365 to 4,345. Used JS heap rose from 6,436,932 to 6,871,936 bytes. This does not measure GPU memory or rule out slower leaks. No profile page errors.

Each rate uses the median frame interval over 32 frames under software rendering. These are local measurements, not device predictions.

| Actor | Open ms | Peak calls | Peak particles | Median FPS | p95 ms |
|---|---:|---:|---:|---:|---:|
| Pikachu | 1393 | 8 | 31 | 28.0 | 51.6 |
| Mew | 419 | 2 | 0 | 37.3 | 36.5 |
| Bayleef | 646 | 4 | 26 | 30.9 | 53.4 |
| Charizard | 633 | 4 | 190 | 18.5 | 67.1 |
| Blastoise | 906 | 5 | 554 | 11.4 | 173.3 |
| Gyarados | 854 | 7 | 272 | 12.3 | 107.7 |
| Snorlax | 572 | 2 | 0 | 16.8 | 85.3 |
| Lapras | 567 | 7 | 183 | 18.1 | 80.4 |

The full Playwright run passed 38 of 40. Under concurrent load the keyboard picker missed the title timeout and the audio test missed the active voice window. The first retry passed keyboard but missed audio on resume. With the other render jobs finished, both original tests passed together in 17.9 seconds with unchanged assertions. Investigate delayed playback and manual seeking during suppressed repeat cycles on slow devices.

Publication remains pending. Prioritize the framing issues above, actor-specific motion and listening on hardware. Recheck the game references, asset permissions and missing browser matrix before sign-off.
