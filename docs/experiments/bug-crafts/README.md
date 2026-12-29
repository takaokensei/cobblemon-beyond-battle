# Bug field work

A Bug partner can spin dropped string into cobwebs and compost organic plant drops into bone meal using Cobblemon's official **String Shot** action effect. Enable field work first with `/companions work allow`, toggle it on with `/companions work on` (or **Shift + G**), aim at dropped items, and press **G**. Cancel before contact with `/companions stop`.

| Aim at | Result | Scope |
| --- | --- | --- |
| Dropped `minecraft:string` | `minecraft:cobweb` (`4 → 1`, cooldown `100`) | Item drops near target |
| Dropped seeds, berries, grass, ferns, kelp, seagrass, `#minecraft:leaves`, `#minecraft:flowers`, `#minecraft:saplings` | `minecraft:bone_meal` (`4 → 1`, cooldown `100`) | Item drops near target (no `bone_meal` self-loop) |

Boost items: `cobblemon:silver_powder`, `cobblemon:bug_gem`. Completion feedback: `minecraft:happy_villager` particles and `minecraft:block.cobweb.place` sound.

**Left out:** harvesting full beehives and placing cobwebs require new steps in `FieldWork.kt`, which is reserved by open PRs #101 (`ai/gust-harvest`) and #102 (`fix/p0-audit-hardening`).

## Reused vs built
- **Reused:** existing `FieldPlan` / `FieldWork` engine (`convert`, `ProtectionHook`, automatic delivery), Cobblemon 1.8.4 `stringshot` action effect (`stringshot_actorspray`, `stringshot_actor`, `stringshot_target1`, `stringshot_target2`, `stringshot_targetwrap`, `move.stringshot.actor` / `move.stringshot.target` sounds), `cobblemon:silver_powder` / `cobblemon:bug_gem`, Minecraft `happy_villager` particle and `block.cobweb.place` sound.
- **Built:** `bug.json`, isolated `companions_bug` `en_us`/`pt_br` keys, `BugFieldTest.kt`, and disposable probe under `tools/bug-field/`.

## Client evidence

Captured with a level 60 Butterfree via `bash gradlew -I tools/bug-field/scene.gradle bugClient -PprobeDir=<dir>`.

| Scene | Before / Impact | After |
| --- | --- | --- |
| Spin 8 string → 2 cobwebs | ![Eight string drops before G](web-before.png) ![Butterfree firing String Shot to spin cobwebs](web-impact.png) | ![Two cobwebs delivered](web-after.png) |
| Compost 8 wheat seeds → 2 bone meal | ![Butterfree firing String Shot to compost seeds](compost-impact.png) | ![Two bone meal delivered](compost-after.png) |
| Cancel before contact | `/companions stop` at tick 85 | ![All eight string intact](cancel-after.png) |

Verified logs:
- `BUG verified web cobweb=2 string=0` (`official start move=stringshot impact=25 end=46 target=true`, `cobblemon:stringshot_target1`, `stringshot_target2`, `stringshot_targetwrap`, `official end move=stringshot canceled=false error=null`)
- `BUG verified compost bone_meal=2 wheat_seeds=0`
- `BUG verified cancel cobweb=0 string=8` (`official canceled move=stringshot started=false`)

Not tested: manual Windows/Prism play, shaders, 2+ players, third-party claim mods, dual-type priority edge cases (Butterfree is Bug/Flying with no `flying.json` on `main`), non-seed compost inputs beyond unit tests, and audio (**not heard**).
