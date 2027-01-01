# The first strikes

Attack clips that were made for one species and one move, and that the [shared motions](../../shared-motions.md) replaced in #28. They are kept for reference. The game and the wiki do not load them.

- `clips/`: 59 clips, one file for each species.
- `scripts/`: the scripts that made them. They import `charge_rig.py` and `pokemon.py`, so copy one back to `tools/blender/` to run it.
- `before-after.mp4`: 71 numbered pairs in the real client, the old clip on the left and the one that replaced it on the right. Graveler is the exception: on the right it plays Cobblemon's own attack.

Of the 71, these 12 looked better than the shared motion and stay in the game: Electivire Thunder Punch (4), Hitmonchan Ice Punch (6), Persian Scratch (11), Ponyta Stomp (25), Bibarel Super Fang (27), Floatzel Ice Fang (30), Incineroar Fire Fang (31), Inteleon Water Gun (43), Bayleef Razor Leaf (50), Meganium Razor Leaf (55), Kirlia Psybeam (66) and Magneton Thunder Shock (67).

The pairs were judged from still frames of the recordings. The contact distance of some charges (16, 18, 21 and 22) was fixed after the recording.

To bring one back, put its clip in `src/main/resources/assets/companions/bedrock/animations/`. A clip of the species itself always comes before a shared one.

Recordings of Minecraft 1.21.1 with Cobblemon 1.8.4. Cobblemon models are CC BY-NC 3.0.
