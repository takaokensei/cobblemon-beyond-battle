# Partner footfalls

Drop an item on a snow bank or a beach and ask a nearby partner to fetch it with `busca`. Follow the prints as it returns. The same effect works on a walk with `segue`. Nothing needs to be equipped or enabled.

Walking partners use the existing body groups. Quadrupeds leave paw pads, bipeds leave three toes. These are stylized shapes, not exact tracks for each species. Steps alternate based on horizontal travel. Wider partners have longer strides and a lower pitch. Prints fade within 3.1 seconds. Water makes a short expanding ripple, then the next five steps can leave damp marks on a hard floor. Only the trainer's client draws the impressions and adds a quiet local sound. The world, inventory, navigation and order packets are unchanged.

## Compare

The gallery uses two disposable worlds with a supported sand bank, a water channel and snow. The client sends the normal fetch request. The camera follows the partner on the way back, so framing and foot position vary with movement.

| Fetch | Before | After |
| --- | --- | --- |
| On the way out | ![Before](snow-before.png) | ![Three-toed tracks](snow-after.png) |
| Returning | ![Before](sand-before.png) | ![Sand and snow](sand-after.png) |

## Reproduce

1. Run the normal build and `python3 tools/lab.py client`.
2. In the same Linux lab with the same display and audio setup, run `python3 tools/footfalls/capture.py`. It instruments a temporary copy of the current demo. The regular demo and its checks are unchanged.
3. Look under the printed world's `run/screenshots` for `footfall_*.png` and `bank_*.png`. Inspect the ground while the partner moves and after delivery. The trace in `client.log` identifies the chosen sounds. Listen in game to judge their balance.
4. Rebuild the original print atlas with `blender -b -t 2 -P art/footfalls/atlas.py` from the repository root. This starts a separate empty scene. No game models or textures are inputs.
