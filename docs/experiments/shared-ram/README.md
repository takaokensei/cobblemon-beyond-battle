# One ram on 716 bodies

`tools/blender/retarget/ram.py` holds one procedural `ram` performance as curves, fitted to any Cobblemon rig without naming a species. It reuses `bite.py`'s rig loader, surface-correction loop and pass limits (`sink <= 1/16`, `miss <= 0.15`), and adds visible ground/air wing and pectoral-fin discovery, multi-segment neck/tail chain pickup, zero-winding Euler unwrapping, and sub-4 MB track compaction.

- **Tooling:** `bpy 5.3.1`
- **Impact timing:** `HIT = 24` (`1.20 s` at `20 FPS`), `END = HIT + 22` (`2.30 s`). Every pre-hit keyframe scales with `HIT` (`_pre(u)`), and every post-hit keyframe offsets from `HIT` (`_post(d)`), so other impact times (`0.05`–`1.50 s`) can be re-baked from the same constant.
- **Asset:** `src/main/resources/assets/companions/bedrock/animations/companions_ram.animation.json` (`3,995,076` bytes / `3.81 MiB`, under the 4 MB limit).
- **Rebuild all:** `~/bpy/bin/python tools/blender/retarget/ram.py` (or in chunks with `--part i/8` and `--merge`).

[Video of the six reference bodies at normal speed and 3x slower](ram.mp4).

![Contact sheet of all 716 passing species at ticks 0, 16, 20, 24, 31](species.jpg)

## How far it reaches

749 implemented species learn at least one of the 12 `ram` moves (`aerialace`, `flamecharge`, `flamewheel`, `frustration`, `hornattack`, `horndrill`, `playrough`, `pursuit`, `quickattack`, `return`, `suckerpunch`, `tackle`) and have no `physical` clip of their own in Cobblemon. The same curves fit **716 of 749** (95.6%):

- **310** biped
- **147** quadruped
- **143** floating
- **92** flying
- **24** serpentine

### Six Stage 1 reference bodies (final Stage 2 clips)

| Species | Family | Feet | Bones | `miss` | `sink` | `overlap` | `jump` | `least` |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Mightyena | quadruped | 4 | 22 | 0.075 | 0.044 | 0.019 | 0.086 | 1.00 |
| Feraligatr | biped | 2 | 16 | 0.066 | 0.037 | 0.087 | 0.080 | 0.76 |
| Aerodactyl | flying | 2 | 23 | 0.080 | 0.000 | 0.026 | 0.145 | 1.00 |
| Seviper | serpentine | 0 | 15 | 0.000 | 0.018 | 0.000 | 0.205 | 1.00 |
| Sharpedo | floating | 0 | 5 | 0.000 | 0.014 | 0.000 | 0.154 | 1.00 |
| Snorlax | biped | 2 | 12 | 0.091 | 0.011 | 0.000 | 0.057 | 0.76 |

### Left out (33 species)

Species that still failed `passes()` or could not load from the pinned Cobblemon archive stay out:

- **Missing archive animation, idle clip or rig structure (7):**
  - `bounsweet` — missing `0761_bounsweet/bounsweet.animation.json` in the archive
  - `charjabug`, `tangela` — no compatible idle clip
  - `flabebe`, `floette` — missing `'root'` bone in rig loader
  - `maushold` — unresolved trunk (`body`/`torso`/`chest`)
  - `pawniard` — rig loader `KeyError: None`
- **Floor penetration (`sink > 0.0625`, 13):**
  - `bellsprout` (`0.149`), `corvisquire` (`0.067`), `deerling` (`0.104`), `doduo` (`0.089`), `dubwool` (`0.094`), `gothorita` (`0.080`), `impidimp` (`0.097`), `mudsdale` (`0.070`), `ponyta` (`0.094`), `rayquaza` (`0.068`), `sizzlipede` (`0.152`), `spearow` (`0.084`), `swellow` (`0.092`)
- **Foot sliding (`miss > 0.15`, 7):**
  - `krabby` (`0.173`), `lairon` (`0.185`), `naclstack` (`0.164`), `oinkologne` (`0.152`), `surskit` (`0.188`), `thievul` (`0.206`), `walrein` (`0.168`)
- **Both foot sliding and floor penetration (6):**
  - `galvantula` (`miss 0.163, sink 0.075`), `gogoat` (`miss 0.215, sink 0.086`), `mudbray` (`miss 0.153, sink 0.104`), `rampardos` (`miss 0.170, sink 0.094`), `spinarak` (`miss 0.202, sink 0.065`), `tauros` (`miss 0.173, sink 0.129`)

## Refinements

- **Stage 1 (`v1 → v4`):** Replaced nose-diving impact pitch with horizontal ram drives and counter-pitched biped heads behind the leading shoulder; discovered visible `wing_ground_*`/`fin_*` limbs and `tail_1`/`neck_?\d+` chains; kept flyer wings clear of the floor during gather; turned serpentine bodies into a coiled-back gather and straight horizontal spear lunge.
- **Stage 2 (full 749-species inspection):** Inspected every passing species across contact sheets. Adjusted trailing-foot timing and quadruped forward travel so tall quadrupeds do not over-stretch their hind legs, strengthened the floor-clearance penalty above `0.035` in `fitted()`, and added zero-winding XYZ Euler unwrapping (`_unwrap_rotation`) to eliminate `±360°` limb branch flips on half-ticks. Those general-rule fixes rescued 25 additional species (694 → 716) with zero per-species overrides.

## Known limits

- Alternate forms share the common model's clip. Forms with substantially different proportions (notably Hisuian Avalugg, Solo Wishiwashi, Galarian Farfetch'd, Midnight Lycanroc, Hisuian Lilligant, Rotom appliances, Furfrou trims, and three-segment Dudunsparce) can slide or sink more than the base form.
- The game does not wire `companions_ram.animation.json` yet; server GameTests, automated client checks, and in-game testing were skipped per `docs/shared-motions.md`.
