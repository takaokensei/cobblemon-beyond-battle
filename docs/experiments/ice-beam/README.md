# Ice Beam

A field order used to kick up a little dirt or stone before the thin beam reached the target. In the reference shots there was almost nothing left by the time the partner stood upright. Now the hit sends a short spray of ice out from the surface and the frost spreads in forks. The tips thaw first. The last pixels disappear after 62 game ticks.

## Motion study

![The leading edge and frost growing in profile and head-on](blender.jpg)

I used MCP for Blender 5.3.1 in an isolated scene to compare the leading edge and the shape of the forks at ticks −1, 2, 7, 13 and 43 relative to contact. Run `blender -b -P tools/blender/ice_beam.py` in a fresh process to render the study in `/tmp`. Only the ice was modeled.

The installed Cobblemon 1.8.4 timeline already gives Lapras a neck windup, a forward snap, a sustained beam and a recovery. It also supplies the sounds and fine spray. The first target event is at tick 29. I kept that sequence intact and added a five-tick flash that samples the live mouth every frame and clips to terrain. The flash and the leading native particle can briefly appear as two strands while the head moves.

A confirmed contact starts the effect. Only exposed full block faces support frost. A mob gets the burst. Canceling before contact leaves no mark. After contact, canceling stops the flash and the existing frost finishes thawing. No block, item, damage or order rules change.

## In-game comparison

Each row shows one order from the real client. Read across from charge to contact, growth, recovery and residue. The rows show grass in daylight, a stone brick wall at night and a husk at dusk. Camera positions are fixed. Independent worlds and the time spent turning to aim vary between runs.

### Before

![Three Ice Beam orders on the base commit](before.jpg)

### After

![Same targets with the impact flash and frost](after.jpg)

### Thaw

![The frost recedes on grass and on a wall](thaw.jpg)

## Reproduce

Run `python3 tools/lab.py prepare`, `./gradlew assemble` and `python3 tools/icebeam/film.py`. The film script specializes a temporary copy of the Hydro Pump camera, presses G and records the client at four game ticks per second. It checks three contacts, then presses Backspace during a fourth charge and checks that it ends without contact. The initial capture used the first three scenes on `bd260e0d80b71376c8d76e09120b0ce5e52c42c5`. Sound not heard.
