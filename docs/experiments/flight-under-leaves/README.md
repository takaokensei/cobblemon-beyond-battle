# Flight under leaves

A flyer sent for wood walked there and flew only on the way back. It asked for open sky over itself and over the target, and the spot beside a tree is usually under its crown. Trips shorter than about 18 blocks also never got the forward burst, because the distance left was checked after the climb.

Leaves no longer count as a roof, and the burst needs 8 blocks left instead of 14. Under a real roof, or with less than 7 blocks to go, the partner still walks.

![Under one crown, over both and down beside the trunk](canopy.jpg)

The `canopy` scene puts leaves over the partner and over the only tree. Run it with `TRIP_SCENES=canopy python3 tools/lab.py trip`. The check needs a takeoff and a burst on the way out.

## Stuck between trunks

Dragonite once hovered in front of a tree for ten seconds and then teleported home. Trunks and the ground touched its body box, so it could neither advance nor push through the leaves. A flyer that makes no progress now rises straight up through the leaves, which are the only thing over its middle.

![Dragonite lands in a grove, cuts one trunk, rises through the crown and flies home](thicket.jpg)

The `thicket` scene plants twelve trunks under one low crown. Every flying scene now also fails if the partner teleports home.
