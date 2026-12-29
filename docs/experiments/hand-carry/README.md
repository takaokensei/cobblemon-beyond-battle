# Carrying a fetched item

Aim at a loose item and type `/companions order busca`. Watch the pickup and return. The item should lift from the ground, stay beside the moving palm and disappear into the inventory on delivery. Cancel during the return to see it drop. The same action works through the existing voice bridge.

The client reads the live `hand_primary`, then `hand_secondary`, then `mouth` locator. If none is usable it keeps the [original overhead view](overhead.png). The server still moves the original drop and controls pickup and release. Its temporary Fabric attachment contains the carrier ID, pickup time and origin. The client changes only how that drop renders.

## Reproduce

Run `python3 tools/lab.py client` after assembling the mod. Compare `fetch_01_aim.png`, `fetch_02_carry.png` and `fetch_03_handoff.png` in the probe's screenshots. Check that there is just one visible item on return and one diamond in the first slot after delivery. The automatic count checks the inventory. Hand placement requires opening the image.

## Editable studies

Run `blender -b --factory-startup -P art/hand-carry/grip.py` for front and side views of an abstract gripper at pickup and after settling. The separate [Blockbench study](../../../art/hand-carry/Grip.bbmodel) and [Bedrock export](../../../art/hand-carry/grip.geo.json) check palm contact. These simple shapes stay outside the mod. In game, the existing animated rig provides the motion and Minecraft draws the actual item.

## In-game comparison

| Before | After |
|---|---|
| ![Diamond overhead](overhead.png) | ![Diamond in the right hand](grip.png) |

The baseline shows the diamond above the nameplate. In the [first hand placement](palm.png) from `28ce128`, the forearm partly covered it. The adjusted capture from `6b90cf8` shows the diamond at the claws. The renderer uses the rig's `item` point only within a quarter block of the palm, so a distant socket cannot pull the item away.

Both fetch checks passed in that adjusted capture. The same run failed the separate Flamethrower direction check (minimum 0.819, required 0.85). See the current PR checks for the full result.
