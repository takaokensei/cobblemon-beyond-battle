# Attack motion

The 109 catalog moves each have a user animation step in the pinned jar. The 19 other animation steps have target conditions. The old field player passed through only the list in the step, so a model with no match kept idling.

The per-cast copy extends the default user list. Cobblemon selects the first animation on the current client model. The original move names lead, followed by attack categories, cry and battle cry. For each category or cry we also try the species file directly for clips without a poser alias. The last choice is one of ten short additive clips. These are visual offsets only. Cancel stops future steps, while an already sent fallback settles in 16 ticks.

The four lists in `data/companions/companions/motion` use species IDs. I grouped rigs by front and hind legs, wings, feet and tail chains, then corrected ambiguous names by hand. Unlisted bodies use the upright motion. Alternate forms share a choice. Cobblemon resolves `root_part` on all rigs and skips absent head, tail and wing joints. No model files are shipped.

Run `blender -b --factory-startup -P art/attack-motion/motion.py` from the repository root. The script previews abstract blocks from the side and front at ticks 4, 6 and 12 in the temporary folder, then exports the runtime JSON.

## Reproduce

Run `python3 tools/lab.py client`. In the disposable client the motion probe renders six models in profile using Cobblemon's animation selector. Compare the four `motion_*.png` captures and the `MOTION` lines in the client log. The before shot supplies only the old special category, then the same client tries the extended lists at ticks 4 and 6. This isolates model selection from the camera and the particles. The ordinary official move sequence exercises real orders and cancellation separately.

## Client comparison

[Before](motion_before.png) and [wind-up](motion_windup.png) from run 52067240380 show the five previously idle models preparing an attack. Pikachu uses its own special in both. That run missed the two release frames on a slow renderer. The probe now captures at render time and requires all four screenshots.
