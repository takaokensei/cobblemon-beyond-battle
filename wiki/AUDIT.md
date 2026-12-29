# Wiki implementation and verification

The work is isolated to the player wiki, its Pages workflow and NOTICE on `ai/wiki-audit`, starting at `36f8f6429c5e5700a28eb1b5bd53c714521fb468`. No game logic changed. The build uses committed web assets and source metadata. Neither the mod JAR nor the upstream textures are required for the production build.

| Area | Evidence and boundaries |
| --- | --- |
| A01–A04 | Installation and Help share compatibility data. The owner confirmed 1.0.0 is in review. Public project lookup returned 404, so the action is a project lookup with a warning. No published version or download filter was inferred. The Y binding was verified in OrderWheel.java. |
| B01–B05 | Stable species and move IDs, linked animations, English and Portuguese aliases, persistent filters, empty-state recovery, mobile summaries and recipe groups. Results reflect assets, not learnsets. |
| C01–C06 | Shared guide index, version references, technical summaries before compact scenes, updated camera and environment. See models/wiki-preview.jpg and models/interaction.jpg. |
| D01–D08 | Thirteen static posters, content revisions on GLB requests, parallel scene-specific fetches, time-based rotation, low frame rate adaptation, motion settings, native video handling, WebGL retry and disposal. Existing baked partner tracks are blended in Three.js. Blender regenerated the island geometry. The Moves test shifts the impact target while rotating and scaling the island. |
| E01–E08 | Keyboard navigation, wheel diagram, permissions, complete example commands and copy feedback, video descriptions, privacy guidance and Brazilian Portuguese routes. Coverage in Portuguese is more concise than the English reference. Both filters index 248 descriptive Portuguese item names and their English counterparts. Some game terms stay in English. |
| F01–F06 | Catalog integrity checks, asset inventory, Pages PR smoke tests, local credits endpoint, canonical URLs, social metadata, 404 and refreshed screenshots. The deployment guard remains in place. |

## Follow-up on PR #6

Blender 5.3.1 exported 22 prop clips on six islands at 30 fps. Tests check four-second
duration, loop endpoints and actual movement. Body clips come from the existing web assets.
The farm stream keeps each drop’s launch position, follows the wheat tip and applies
impact separately from wind. The pond ripple uses the water bounds. The camera tests
sample 40 times, eight angles and five viewport ratios per scene with actors. They check
the projected bounds, including the moving bird, tail flame and attack target. This is
separate from the 240 pose samples per island. Blender also passed 12 synthetic winding tests.

The five partner GLBs went from 1,003,944 to 274,980 bytes. The sum of per-file gzip
sizes dropped from 172,362 to 103,486 bytes. These are local compression measurements.
The two alternating parse benchmarks gave 18.04 to 19.51 ms and 18.23 to 17.91 ms for
all five assets. No consistent decode speedup was observed. Over 120 frames per asset,
the largest head or locator displacement was below 0.00075 model units.

### Chromium software WebGL follow-up

Same viewport and probe as below. The first two runs were on the previous PR revision
(`a21e8a2`). Three runs used instanced effects and the adaptive batch renderer. The
last run included the slightly wider hero framing. The machine was shared and the
results include some build activity. Frame times are in milliseconds.

| Revision and run | Idle median / p95 / p99 | Drag median / p95 / p99 | Idle over 33 / 50 ms | Drag over 33 / 50 ms |
| --- | --- | --- | --- | --- |
| Prior 1 | 66.7 / 116.7 / 199.9 | 66.7 / 116.7 / 183.3 | 100% / 65.9% | 100% / 73.6% |
| Prior 2 | 50 / 83.3 / 100 | 66.7 / 183.3 / 250 | 100% / 40.1% | 100% / 75% |
| Batched 1 | 33.3 / 50.1 / 66.7 | 33.3 / 50.1 / 83.4 | 55.2% / 5.0% | 51.8% / 6.5% |
| Batched 2 | 16.7 / 33.4 / 50 | 16.7 / 50 / 83.3 | 26.0% / 0.6% | 42.5% / 3.0% |
| Batched 3 | 16.7 / 33.4 / 66.7 | 16.7 / 50 / 66.7 | 33.3% / 1.7% | 35.8% / 2.4% |

All three batched runs used a 448 × 401 buffer with 21 draw calls and 26,936 triangles.
The previous counter recorded 256 calls including initial shadows before adaptation.
Lab LCP was 284–328 ms, CLS below 0.00002 and cumulative long tasks 79–164 through
the drag sample. The 20 ms desktop and 33 ms mobile p95 goals remain unverified
on target devices. Even the best software run missed both thresholds.

## Earlier lab measurements

Debian, Node 24.22.3, Chromium 156.0.8078.79 with software WebGL, 1440 × 940 CSS pixels, DPR 1. The probe sampled foreground animation frame intervals for 30 seconds per condition after a five-second warmup. Times are milliseconds. Drag is synthetic. These single sample runs during development are diagnostic only. Machine load varied and the final framing changed slightly afterwards.

| Build and interaction | Median | p95 | p99 | Over 33 ms | Over 50 ms |
| --- | ---: | ---: | ---: | ---: | ---: |
| Baseline, idle | 183.3 | 316.6 | 450.0 | 100% | 100% |
| Baseline, drag | 166.6 | 316.7 | 450.0 | 100% | 100% |
| Adaptive, idle | 83.3 | 200.1 | 366.6 | 100% | 83.9% |
| Adaptive, drag | 66.7 | 199.9 | 250.0 | 100% | 77.7% |

The adaptive run reduced the buffer to 448 × 401 and switched off dynamic shadows after sustained slow frames. Initial render counters showed 251 calls, 51,548 triangles and three textures. Lab LCP was 848 ms and CLS was 0.00002 in that run. The software renderer missed the frame targets. No field INP, hardware GPU, physical phone, screen reader or in-game claims follow from these measurements.

## Remaining checks outside this run

- Confirm the public listing and release filter after Modrinth approval, and repeat the nested 404 check on GitHub Pages after deployment.
- Confirm individual upstream artist credits where available. No commercial clearance was established. Review the noncommercial terms before monetization.
- Check NVDA with Firefox and VoiceOver with Safari, physical mobile gestures, and the Y wheel in a disposable game instance. The wiki checks do not exercise JVM domain tests, GameTest, the Minecraft client or a manual game session.
- Repeat the frame and load tests on reference hardware. No geometry simplification was applied. The compact posters, 2D preference and reduced motion path remain available even on slow devices.

## Production artifact

- 30 HTML documents, including 404 routes. The local link checker resolved 1,673 references and checked sharing metadata. Six external checks returned HTTP 403 for Modrinth and Creative Commons URLs. This network response does not establish that those links are broken.
- 16 Playwright scenarios passed. All 13 islands passed 240 pose samples each. The catalog check covered 131 moves, 191 listed species and 61 asset paths.
- Layout checks were expanded from nine to sixteen representative routes at 320, 390, 768, 820, 1024 and 1440 CSS pixels. The expanded scan found a keyboard scrolling issue on the server JSON example. Code blocks now wrap on narrow screens. The axe scan covered the 390 and 1440 widths. A separate check doubled the root font size on the Portuguese species page and verified the table width. The 390 px scene buffers measured 358 × 287, 537 × 430 and 716 × 574 at DPR 1, 1.5 and 2.
