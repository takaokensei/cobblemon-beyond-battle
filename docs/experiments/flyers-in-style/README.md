# Flyers in style: Pidgeot and Dragonite

Custom `takeoff`, `boost`, and `landing` clips authored in Blender (`bpy==5.3.1`) on top of Cobblemon's own poses for **Pidgeot** and **Dragonite**, wired into `Trip.CLIPS` alongside Charizard.

## Reused vs built
- **Reused:** `Trip.kt` flight loop, `GUST`/`POOF` wind particles, Cobblemon's `wing_flap.medium` sound, Cobblemon 1.8.4 `ground_idle` / `air_fly` poses, and `tools/blender/pokemon.py`.
- **Built:** `tools/blender/pidgeot_flight.py`, `tools/blender/dragonite_flight.py`, `companions_pidgeot.animation.json`, `companions_dragonite.animation.json`, `TravelClipsTest.kt`, and `pidgeot`/`dragonite` chase scenes in `tools/trip/TripProbe.java`.

## What Blender caught before launching the game
1. **Pidgeot crest direction:** positive `X` rotation on `hair`/`hair2` flipped the crest forward over the beak; inverted to negative `X` so the golden crest streams cleanly back during takeoff and boost.
2. **Dragonite flat wing hinge:** `wing_left2`/`wing_right2` pivot from the top corner of flat (`z size = 0`) wing membranes. Keeping `*2` strictly on the `Y` axis matches Cobblemon's `air_fly` rig. (In `tools/blender/pokemon.py`'s preview render, `d = 0` UV edges appear separated even at frame 0; the actual texture alpha edges touch cleanly and render seamlessly in-game.)

## Evidence

| Species | Blender key poses | Real client (`python3 tools/lab.py trip`) |
| --- | --- | --- |
| Pidgeot (`TRIP delivered pidgeot items=6 after=221`, 28.8 blocks away) | ![Pidgeot Blender poses](blender-pidgeot.jpg) | ![Pidgeot in-game flight](pidgeot-flight.jpg) |
| Dragonite (`TRIP delivered dragonite items=5 after=191`, 27.9 blocks away) | ![Dragonite Blender poses](blender-dragonite.jpg) | ![Dragonite in-game flight](dragonite-flight.jpg) |

`tools/lab.py trip` also kept passing `chase` (Charizard, 27 blocks), `eyes` (Charizard, 27 blocks), and `stone` (Squirtle, 57 blocks).

Not tested: manual Windows/Prism play, shaders, 2+ players, land runners (Arcanine/Rapidash) and swimmers (Blastoise/Lapras) deferred to keep this PR scoped to flyers, and audio (**not heard**).
