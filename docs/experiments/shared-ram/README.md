# One ram on 718 bodies

`tools/blender/retarget/ram.py` holds one procedural `ram` performance as curves, fitted to any Cobblemon rig without naming a species. It reuses `bite.py`'s rig loader, surface-correction loop and pass limits (`sink <= 1/16`, `miss <= 0.15`), and adds visible ground/air wing and pectoral-fin discovery, multi-segment neck/tail chain pickup, Euler angles chosen over the whole track, and sub-4 MB track compaction.

- **Tooling:** `bpy 5.3.1`
- **Impact timing:** `HIT = 24` (`1.20 s` at `20 FPS`), `END = HIT + 22` (`2.30 s`). Every pre-hit keyframe scales with `HIT` (`_pre(u)`), and every post-hit keyframe offsets from `HIT` (`_post(d)`), so other impact times (`0.05`–`1.50 s`) can be re-baked from the same constant.
- **Asset:** `src/main/resources/assets/companions/bedrock/animations/companions_ram.animation.json` (`3,976,713` bytes / `3.79 MiB`, under the 4 MB limit).
- **Rebuild all:** `~/bpy/bin/python tools/blender/retarget/ram.py` (or in chunks with `--part i/8` and `--merge`).

[Video of the six reference bodies at normal speed and 3x slower](ram.mp4).

![Contact sheet from before the review, 716 species at ticks 0, 16, 20, 24, 31](species.jpg)

## How far it reaches

749 implemented species learn at least one of the 12 `ram` moves (`aerialace`, `flamecharge`, `flamewheel`, `frustration`, `hornattack`, `horndrill`, `playrough`, `pursuit`, `quickattack`, `return`, `suckerpunch`, `tackle`) and have no `physical` clip of their own in Cobblemon. The same curves fit **718 of 749** (95.9%):

- **310** biped
- **146** quadruped
- **143** floating
- **93** flying
- **26** serpentine

### Six Stage 1 reference bodies (final Stage 2 clips)

| Species | Family | Feet | Bones | `miss` | `sink` | `overlap` | `jump` | `least` |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Mightyena | quadruped | 4 | 22 | 0.075 | 0.058 | 0.019 | 0.086 | 1.00 |
| Feraligatr | biped | 2 | 16 | 0.066 | 0.037 | 0.088 | 0.081 | 0.76 |
| Aerodactyl | flying | 2 | 23 | 0.057 | 0.000 | 0.027 | 0.151 | 1.00 |
| Seviper | serpentine | 0 | 15 | 0.000 | 0.018 | 0.000 | 0.201 | 1.00 |
| Sharpedo | floating | 0 | 5 | 0.000 | 0.014 | 0.000 | 0.154 | 1.00 |
| Snorlax | biped | 2 | 12 | 0.091 | 0.012 | 0.000 | 0.057 | 0.76 |

### Left out (31 species)

| Species | Why |
| --- | --- |
| bellsprout | sinks 0.078, snaps to rest 0.117 |
| bounsweet | the rig or its idle clip could not be loaded |
| charjabug | the rig or its idle clip could not be loaded |
| deerling | sinks 0.104 |
| doduo | sinks 0.172 |
| dubwool | sinks 0.109 |
| flabebe | the rig or its idle clip could not be loaded |
| floette | the rig or its idle clip could not be loaded |
| galvantula | foot slides 0.235 |
| gogoat | sinks 0.138 |
| gothorita | sinks 0.080 |
| impidimp | sinks 0.099 |
| krabby | foot slides 0.173 |
| lairon | foot slides 0.229 |
| maushold | the rig or its idle clip could not be loaded |
| mudbray | sinks 0.080, foot slides 0.234 |
| mudsdale | sinks 0.070 |
| naclstack | foot slides 0.164 |
| ninetales | sinks 0.093, foot slides 0.191 |
| oinkologne | foot slides 0.154 |
| pawniard | the rig or its idle clip could not be loaded |
| ponyta | sinks 0.095 |
| rampardos | foot slides 0.162 |
| spearow | sinks 0.115 |
| spinarak | sinks 0.065, foot slides 0.202 |
| surskit | foot slides 0.188 |
| swellow | sinks 0.088 |
| tangela | the rig or its idle clip could not be loaded |
| tauros | sinks 0.129, foot slides 0.173 |
| thievul | foot slides 0.206 |
| walrein | foot slides 0.168 |

## Refinements

- **Stage 1 (`v1 → v4`):** Replaced nose-diving impact pitch with horizontal ram drives and counter-pitched biped heads behind the leading shoulder; discovered visible `wing_ground_*`/`fin_*` limbs and `tail_1`/`neck_?\d+` chains; kept flyer wings clear of the floor during gather; turned serpentine bodies into a coiled-back gather and straight horizontal spear lunge.
- **Stage 2 (full 749-species inspection):** Inspected every passing species across contact sheets. Adjusted trailing-foot timing and quadruped forward travel so tall quadrupeds do not over-stretch their hind legs, strengthened the floor-clearance penalty above `0.035` in `fitted()`, and added zero-winding XYZ Euler unwrapping (`_unwrap_rotation`) to eliminate `±360°` limb branch flips on half-ticks. Those general-rule fixes rescued 25 additional species (694 → 716) with zero per-species overrides.

- **Review:** Wings, toes and legs could snap to rest on the last tick, by up to 0.58 of the height on Registeel. Angles were chosen tick by tick and could end half a turn away from zero, and the wings had a constant 14° that vanished at rest. The angles now come from the shortest path over the whole track and the wing clearance fades out. `check()` also watches every corner while the body settles. A leg could flip for a single tick too. `calm_legs()` smooths those ticks when the feet still hold.

## Known limits

- Monferno, Arcanine, Alomomola, Mothim, Rapidash, Latios, Yungoos, Geodude and Aerodactyl still have one corner that leaves its path for a tick, by 0.08 to 0.13 of the height.
- Alternate forms share the common model's clip. Forms with substantially different proportions (notably Hisuian Avalugg, Solo Wishiwashi, Galarian Farfetch'd, Midnight Lycanroc, Hisuian Lilligant, Rotom appliances, Furfrou trims, and three-segment Dudunsparce) can slide or sink more than the base form.
- The game does not wire `companions_ram.animation.json` yet; server GameTests, automated client checks, and in-game testing were skipped per `docs/shared-motions.md`.
