# Flamethrower, redone

One move told as a short story. The fire is drawn by `src/client/kotlin/dev/companions/spectacle` with Cobblemon's own flame sprites:

1. **Breath:** embers are drawn in and small flames lick out of the mouth.
2. **Shot:** the body lunges and a stream of fire grows from pale yellow to red. It lights the blocks nearby.
3. **Impact:** a burst of flames, then fire that rolls over the surface, with a light camera shake.
4. **Mark:** the block glows, burns small and cools by itself in 8 seconds. No fire is placed and no block changes.

| | |
|---|---|
| ![Breath](breath.jpg) | ![Wall](wall.jpg) |
| ![Mob](husk.jpg) | ![Burn](burn.jpg) |

`python3 tools/lab.py flame` films it again in a disposable world with the game slowed down. It only takes pictures and checks nothing by itself.

Charizard has its own body clip, made in Blender with `tools/blender/charizard_flamethrower.py`. Charmeleon keeps the one it had. Other species use Cobblemon's attack clip, which now replaces the idle pose instead of being added to it. That sum was what bent Charizard's neck twice.

The first version used a circle of light, ribbons and rings. The owner rejected it because it looked like a magic mod. How to repeat the approved style: [signature-move](../../../.agents/skills/signature-move/SKILL.md).

Not tested: manual play, shader packs, Iris, two players, sound, and the cost in frames per second on a real graphics card.
