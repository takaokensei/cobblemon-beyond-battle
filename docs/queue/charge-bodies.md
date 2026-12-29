# Charge bodies

While the trainer holds G, most partners stand still. Each row gives one species a body for the wait. One agent takes one row. Read [the queue rules](README.md) first.

This list ends here on purpose. It has only the species that players bring most. A partner needs more than a charge pose, so take it only when the [small tasks](small-tasks.md) are gone, or when the owner asks for it.

**Result.** Two clips in `src/main/resources/assets/companions/bedrock/animations/companions_<species>.animation.json`. If the file exists, add to it and keep its other clips exactly as they are.

- `animation.companions_<species>.hold`, 5.6 s: the pose of the row. Full strength comes at 2 s.
- `animation.companions_<species>.release`, about 0.35 s: undoes the pose while the move begins.

`ChargeUp.kt` finds both by name. Change no Kotlin.

**How.** Use `tools/blender/charge_rig.py` when it is on `main`: it turns bones in the space of the model and keeps the feet planted. Otherwise copy the template of the row from `tools/blender/` to `tools/blender/<species>_hold.py` and keep its timing. Load the model with `Pokemon(jar, "<model>", "ground_idle")`, with `model="<file>"` where the row has a second name, and use its real bone names.

**Rules**, from the first twelve species filmed in the real game:

- The usual failure was a timid pose. Shrink the before and full pictures to 150 px side by side: the silhouette must still be obviously different. If it is not, double the main angles and look again.
- The player usually sees the partner from behind and above. Render that view too, not only the side. The pose must read in both.
- Half charge (1 s) is about half of the way and full charge (2 s) is the peak. Do not save all the change for the end or spend it all at the start.
- From 2 s to 5 s the body stays alive: breathing, trembling, or a tail, ears or fins that move out of step.
- Nothing sinks into the floor, including flat planes at y = 0. No holes between parts, no loose parts, and nothing cuts through the body.
- The last key of hold keeps the full pose and scale. Release starts exactly from it and ends at zero.
- Animate only bones that need it. Improve the pose at least twice after you look at it.

**Who does what.** You make the clips and check them in Blender. The reviewer builds the mod, runs the game checks and films many species at once, so do not spend time on Gradle, xvfb or PulseAudio. You need bpy 5.3.1 on Python 3.13 and `local/cobblemon.jar`.

**Checks, once each:** `python3 -m unittest discover -s tools -p 'test_*.py'`; the animation file is valid JSON; every animated bone exists in the model; no frame goes below the floor; the end of hold equals the start of release; `git diff --check`.

**Picture.** One file of at most 500 KB in `docs/experiments/<species>-hold/`, with before, half, full and release from the same camera, plus full from behind and above.

| Species | Branch | Model | Move | Template | Pose |
|---|---|---|---|---|---|
| Vaporeon | `ai/vaporeon-hold` | `0134_vaporeon` | watergun | `blastoise_hold.py` | A sleek swimmer fills with water. The chest swells, the front legs push the body up, the fins around the neck and head flare open, and the long tail coils up behind and sways. |
| Espeon | `ai/espeon-hold` | `0196_espeon` | psychic | `mewtwo_hold.py` | A calm psychic. It rises tall and light on its toes, the head lifts, the ears open wide, and the split tail rises high and slowly parts, like antennae that find a signal. |
| Glaceon | `ai/glaceon-hold` | `0471_glaceon` | icebeam | `blastoise_hold.py` | A cold, precise hunter. It drops the front into a low crouch with the hips up, the head goes back, the long ear tassels lift and float, and a fine shiver runs from the tail to the nose. |
| Flareon | `ai/flareon-hold` | `0136_flareon` | flamethrower | `charizard_hold.py` | A small furnace. It takes huge breaths, the chest and mane puff out more with each one, the head pulls back, the bushy tail stands straight up and the feet knead the ground. |
| Luxray | `ai/luxray-hold` | `0405_luxray`, `luxray_male` | thunderbolt | `pikachu_hold.py` | A stalking lion. The shoulders rise above the lowered head, one front paw goes forward, the mane bristles, and the tail with its star arches high over the back and trembles. |
| Feraligatr | `ai/feraligatr-hold` | `0160_feraligatr` | hydropump | `blastoise_hold.py` | A brutal crocodile. It stamps its feet apart, opens both arms with the claws out, leans the whole trunk back and opens the huge jaw wider and wider while the heavy tail lifts. |
| Blaziken | `ai/blaziken-hold` | `0257_blaziken`, `blaziken_male` | flamethrower | `blastoise_hold.py` | A kickboxer in guard. It drops into a deep stance with one leg back, crosses the arms in front of the chest and then pulls both fists down to the hips while the head feathers lift. |
| Greninja | `ai/greninja-hold` | `0658_greninja` | watergun | `gengar_hold.py` | A ninja about to strike. It folds down to a very low, wide crouch, one hand on the ground, the other drawn far behind the back, the head locked on the target. |
| Metagross | `ai/metagross-hold` | `0376_metagross` | psychic | `mewtwo_hold.py` | A living machine powers up. The four legs spread and lock one after another, the heavy body rises on them, the front claws lift off the ground, and it hums with a tight, fast vibration. |
| Chandelure | `ai/chandelure-hold` | `0609_chandelure` | shadowball | `gengar_hold.py` | A haunted lamp. It floats up, the arms with their flames spread and rise like a chandelier that opens, the body turns slowly from side to side, and the flames lag behind each move. |
| Salamence | `ai/salamence-hold` | `0373_salamence` | dragonbreath | `charizard_hold.py` | A fierce dragon spreads itself. The wings open wide and rise, the front of the body goes down, the neck draws back like a spring, the jaw opens and the tail lashes. |
| Torterra | `ai/torterra-hold` | `0389_torterra` | rockslide | `blastoise_hold.py` | A walking continent. The front legs lift slowly off the ground as the whole shell tilts back, the tree on top sways late, and it hangs there, trembling with its weight. |
| Dragonite | `ai/dragonite-hold` | `0149_dragonite` | dragonbreath | `charizard_hold.py` | A kind giant gets serious. It plants its feet, the small wings beat once and spread, the belly and chest swell, the arms open and the head goes back with the mouth open. |
| Milotic | `ai/milotic-hold` | `0350_milotic`, `milotic_male` | hydropump | `mewtwo_hold.py` | A graceful river serpent. The long body gathers in a loose spiral, the neck draws an elegant curve back, and the tail fins open like a fan and ripple. |
| Zapdos | `ai/zapdos-hold` | `0145_zapdos` | thunderbolt | `pikachu_hold.py` | A storm with wings. The sharp wings jerk open in two steps, the legs bend, the crest stands up, and short violent shivers run through the feathers. |
| Moltres | `ai/moltres-hold` | `0146_moltres` | flamethrower | `charizard_hold.py` | A bird of fire. The wings rise like a curtain of flames, the chest goes out, the long neck draws back and the tail feathers spread. |
| Articuno | `ai/articuno-hold` | `0144_articuno` | icebeam | `mewtwo_hold.py` | A calm blizzard. The wings open slowly and very wide, the body floats up onto its toes, and the long tail drifts behind in slow waves. |
| Swampert | `ai/swampert-hold` | `0260_swampert` | hydropump | `blastoise_hold.py` | A strong wrestler in a river. It drops onto both fists, the back and head fins rise, the shoulders swell and the wide mouth opens. |
| Infernape | `ai/infernape-hold` | `0392_infernape` | flamethrower | `charizard_hold.py` | A restless fighter. It crouches on its toes, one hand on the ground, the other arm back, the tail curls up and the whole body bounces with impatience. |
| Zoroark | `ai/zoroark-hold` | `0571_zoroark` | shadowball | `gengar_hold.py` | A trickster. It bends low and wide, both clawed hands circle in front of the chest around an empty space, and the long mane rises and sways late. |
| Decidueye | `ai/decidueye-hold` | `0724_decidueye` | shadowball | `gengar_hold.py` | An archer. It turns its body sideways, one wing reaches forward like a bow, the other draws far back, and the head stays locked on the target. |
| Mimikyu | `ai/mimikyu-hold` | `0778_mimikyu` | shadowball | `gengar_hold.py` | A sad little disguise. The cloth body shrinks down, then stretches up too tall, the fake head flops to one side and the whole thing trembles. |
| Dragapult | `ai/dragapult-hold` | `0887_dragapult` | dragonbreath | `mewtwo_hold.py` | A ghostly jet. The body goes low and long, the flat head pulls back like a slingshot, the arms fold in and the tail floats up and sways. |
| Absol | `ai/absol-hold` | `0359_absol` | icebeam | `blastoise_hold.py` | An omen on a cliff. It lifts its chest and head high, then bends its front legs and turns the blade on its head slowly toward the target while the fur blows. |
