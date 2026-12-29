# Show your partner a flower

Send your partner out of its ball. Stand close, hold a small flower such as a poppy in your main hand and right-click your partner. Leave the flower in your hand. A star shower marks the greeting, with a chime and the first available species animation from `happy` and `cry`. The greeting has a 60-tick cooldown. It does not award friendship, restore HP or use PP.

| Holding the poppy | Six client ticks after interacting |
|---|---|
| ![Before clicking](before.png) | ![Stars around the partner](stars.png) |

These are first-pass client captures. They show the particles and the unchanged hotbar. That run timed out while saving and its temporary capture class failed the packaging check. The final probe belongs to the disposable lab. It checks the animation separately, since a head turn can also come from the follow order.

## Verification

Run `python3 tools/lab.py client` after assembling the JAR. The Survival trainer keeps the diamond from the previous fetch in a second slot, holds one poppy, then calls the server's normal player interaction. Check the `FLOWER_OK` and `FLOWER_CLIP` lines and open the four `flower_*.png` images. This exercises the server interaction directly. Manual checks still include a real right-click, the sound, a second trainer and other species.

## Runtime assets

Cobblemon supplies owner checks, item matching, cooldowns, animation selection and the star effect. A scripted interaction supplies its partner as a target to the timeline. The default animation condition selects the user, so the greeting selects the target explicitly. The timeline has no waits, holds, target movement or item effects. All clips, particles and sounds come from the installed game.
