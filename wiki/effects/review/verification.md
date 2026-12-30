# Viewer verification

Runtime and test revision [3afd509](https://github.com/takaokensei/cobblemon-beyond-battle/commit/3afd50918bc49cc111d73fa2f5f17f05e1ad4dbd). The follow-up contains only documentation and measurements.

[Phone before](fireblast-before-390.webp) · [Phone after](fireblast-after-390.webp) · [Desktop before](fireblast-before-1440.webp) · [Desktop after](fireblast-after-1440.webp) · [Silent interaction recording](field-preview.mp4)

## What to try

Open Moves, expand Fire Blast and select Charmander. Drag to rotate, scrub the line through the two timing marks and turn the effect off. The body continues. Compare with the secondary isolated study. Sound requires a separate click. On reduced motion the viewer starts paused.

The original hero and camp remain intact. In the visual review the official home page gave its illustration space and used strong text contrast. Here the stage keeps that emphasis on the subject with a quiet horizon, a contact shadow and a separate footer. The battle label distinguishes a borrowed pose from an authored attack.

## Browser and game evidence

- Chromium 158, SwiftShader, Linux. Production build, 30 documents, 1,964 references, no Vite chunk warning. All 40 Playwright cases passed after fixing keyboard focus in the deferred popover toggle. Tests cover both languages and themes, reduced motion, keyboard, touch, WebGL failure, JavaScript disabled and selected storage and audio scenarios.
- Firefox 162.0.1 in headless mode lacked WebGL2. With a virtual X display and software GL the Fire Blast actor and effect rendered. WebKit 27.2 rendered Fire Blast and Thunder. These are Linux smoke tests. Physical GPUs, phones, Safari, screen readers and all cross-browser audio combinations remain unverified.
- The browser fixture serves 206 ranges from the hash-pinned local archive. Real CDN reachability and CORS were not certified. Blocking it on first visit kept Fire Blast, Gust and Thunder visible. Node fault tests cover denied storage, quota, corrupt cache, interruption, invalid data, ignored ranges, missing headers, timeout and cancellation. The browser suite checks reuse after a warm outage.
- Separate game validation on unchanged gameplay sources passed preparation, Gradle build, 17 Python tests, 210/210 server GameTests and the automated client (28 passing checks). No manual playthrough. I inspected client captures for Flamethrower, Water Gun, Razor Leaf and Shadow Ball alongside web frames. The flame jet, blue stream, leaves and purple impact read as related effects. Camera, species, impact density, scale and timing differ. No frame parity claim. Sound was not heard.
- 104 moves have indexed cues. Fire Blast and Gust use registered actor and target samples at estimated cast and contact times. The other 27 lack a verified mapping in this pipeline. In particular, Ice Shard and Nasty Plot have numbered samples without a confirmed sequence. No music or new sound assets.

## Rig equivalence and performance

The comparison with c0324ed uses its ordinary separate-mesh draw path as the control. GitHub shows no GLB changes from that revision through 864d786. This is a paired rendering experiment, not a whole-site benchmark of a previous checkout. Same lighting, 144 px square, three angles and times per clip. All 191 originals and 304 clips passed over 912 frames. The control and batch kept equal triangle counts and node transforms. 32 pixels across all frames differed by more than four channel levels. The largest single discrepancy was four pixels. Before the normal correction, 29 frames exceeded the test tolerance. Draw submissions for one body per species fell from 9,925 to 191. Each skeleton released its texture and the renderer returned to its warmed resource counts.

Chromium species page, 1280 × 900, local production server, CDN blocked. Initial recorded transfer 229,502 bytes. Rig decode includes local loading. Setup includes traversal, materials and batching. Open is wall time to the first tracked canvas. Calls and particles are peak counters across 32 animation frames with each species' first clip. FPS is the reciprocal of the median RAF interval. This is a short software-rendered sample. It cannot isolate shader compilation, GPU time, driver memory or real-world download latency.

| Species | Body calls before | Triangles | Decode ms | Setup ms | Open ms | Stage calls | Particles | Median FPS | p95 ms |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Pikachu | 52 | 2692 | 10 | 1.1 | 365 | 7 | 153 | 59.9 | 16.9 |
| Mew | 53 | 2626 | 11.6 | 3 | 161 | 2 | 0 | 59.9 | 16.9 |
| Bayleef | 48 | 4980 | 8.4 | 1.9 | 215 | 4 | 20 | 59.9 | 17.7 |
| Charizard | 90 | 14036 | 22.5 | 9.5 | 274 | 4 | 226 | 59.9 | 19.6 |
| Blastoise | 47 | 14864 | 17.9 | 3.1 | 328 | 5 | 550 | 38.6 | 33.1 |
| Gyarados | 82 | 22754 | 19.4 | 4.8 | 255 | 7 | 275 | 51.3 | 38.7 |
| Snorlax | 47 | 10822 | 9.5 | 2.4 | 190 | 4 | 6 | 60.2 | 23.1 |
| Lapras | 40 | 12228 | 14.9 | 7.6 | 221 | 6 | 184 | 52.6 | 30.9 |

A heap snapshot showed a ResizeObserver retaining closed canvases. Its abort listener was removed before dispatch. Across 56 opens with forced GC every eight, retained JS heap originally grew from 12.51 to 46.56 MB. After the fix it went from 6.47 to 6.89 MB. Listener count stayed at 347 and node count settled at 4,345. The profile also checks link destinations while switching clips.

## Licensing and reproduction

The pinned archive includes an MPL 2.0 root license and separate noncommercial model notices. The existing painted GLBs retain the Cobblemon contributors' CC BY-NC 3.0 credit. The inspection did not establish individual redistribution terms for the 133 indexed particle sheets or 159 audio entries. No new GLBs, extracted models, sheets, original animation data or OGG files were added. The browser requests verified entries only. Confirm rights and delivery policy before public release.

Run the standard wiki suite, then `node tests/resources.mjs` and `node tests/rig-equivalence.mjs`. Against local preview on port 4321 run `node tests/profile.mjs` and `node tests/stage.mjs`. Use `ENGINE=firefox` or `ENGINE=webkit` for a second engine and pass individual move IDs for a smoke test. `MODE=film` records interaction. The stage scan compares effect on/off at the poster and 12 positions per move. It flags possible occlusion, faint or clipped effects without inferring their cause. See [exceptions](../../models/preview-exceptions.md).

## Final scan

[131-move contact sheet](contacts.webp) · [Per-move pixel counts](occupancy.md)

All 1,703 frame pairs were measured in Chromium. Each move changed pixels at least once and every reduced-motion poster differed from its control. The scan resolved 57 dedicated bodies, 64 range-loaded poses, six local gestures and four isolated studies. Twenty-six previews touched the two-pixel boundary at some point, including Hydro Pump and Thunder. Some contacts are stray particles. Tail Whip peaked at just 24 pixels and Frustration's poster changed 18. Thunder's dark clouds and Draco Meteor's high arc need more work. This is not a publication sign-off.

Layout and axe passed at all twelve tested viewport sizes including 320 × 568, 360 × 800, 390 × 844, 430 × 932, 768 × 1024, 1024 × 768, 1440 × 900, 1920 × 1080 and 3440 × 1440. The screenshots are browser captures. The recording is from the local preview with a pinned fixture and no audio.
