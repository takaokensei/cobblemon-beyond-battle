# Fighting field work

A Fighting partner can split dropped logs into planks, shape dropped stone like a stonecutter, and crack masonry blocks in place using Cobblemon's official **Close Combat** action effect. Enable field work first with `/companions work allow`, toggle it on with **Shift + G**, aim at dropped items or a stone wall, and press **G**. Cancel before contact with `/companions stop`.

| Aim at | Result | Scope |
| --- | --- | --- |
| Dropped logs, stems or bamboo blocks (`#minecraft:*_logs`, `*_stems`, `bamboo_blocks`) | Matching planks (`×4` per log/stem, `×2` per bamboo block) | Item drops near target (runs before block cracking) |
| Dropped stone, cobbled deepslate, deepslate bricks, granite, diorite, andesite, sandstone, red sandstone, blackstone, tuff or quartz block | Stonecutter brick/polished/cut block (`1:1`) | Item drops near target (runs before block cracking) |
| Stone bricks, deepslate bricks, deepslate tiles, nether bricks, polished blackstone bricks | Cracked masonry variant | Exposed connected blocks within partner radius |
| Stone or deepslate (no matching drops nearby) | Cobblestone or cobbled deepslate | Exposed connected blocks within partner radius |

**Left out:** repairing dropped/enchanted gear requires adding a `repair` step to `FieldWork.kt`, which is reserved by open PR #87 (`ai/rock-tunnels`).

## Reused vs built
- **Reused:** existing `FieldPlan` / `FieldWork` engine (`convert`, `replace`, `ProtectionHook`, automatic delivery), Cobblemon 1.8.4 `closecombat` action effect (`closecombat_target`, `closecombat_target2`, `move.closecombat.*` sounds), `cobblemon:black_belt` / `cobblemon:fighting_gem`, Minecraft `crit` particle and `block.stone.break` sound.
- **Built:** `fighting.json`, isolated `companions_fighting` `en_us`/`pt_br` keys, `FightingFieldTest.kt`, and disposable probe under `tools/fighting-field/`.

## Client evidence

Captured with a level 60 Machamp via `bash gradlew -I tools/fighting-field/scene.gradle fightingClient -PprobeDir=<dir>`.

| Scene | Before / Impact | After |
| --- | --- | --- |
| Split 2 oak logs → 8 planks (stone floor untouched) | ![Two oak logs before G](planks-before.png) ![Close Combat flurry splitting logs](planks-impact.png) | ![Eight oak planks delivered](planks-after.png) |
| Cut 3 stone → 3 stone bricks (stone floor untouched) | ![Freshly cut stone bricks sparkling](cut-stone-impact.png) | ![Three stone bricks delivered](cut-stone-after.png) |
| Crack 3×3 stone brick wall | ![Intact stone brick wall](crack-before.png) ![Machamp striking the wall](crack-impact.png) | ![All nine cracked stone bricks](crack-after.png) |
| Cancel before contact | `/companions stop` at tick 85 | ![All nine deepslate bricks intact](cancel-after.png) |

Verified logs: `work fighting planks done=2` → `planks=8 logs=0 floor=minecraft:stone`; `work fighting cut_stone done=3` → `bricks=3 raw=0 floor=minecraft:stone`; `work fighting crack done=9` → `9/9 cracked_stone_bricks`; `official canceled move=closecombat started=false` → `9/9 deepslate_bricks intact`.

Not tested: manual Windows/Prism play, shaders, 2+ players, third-party claim mods, dual-type priority edge cases, and audio (**not heard**). Cobblemon's own `closecombat` actor animation briefly hides the Pokémon during the flurry.
