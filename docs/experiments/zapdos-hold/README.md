# Zapdos charge pose

`review.jpg` shows the idle, middle, full and held poses from a front view and a high rear view. The local Blender renders use the pinned Cobblemon `ground_idle` model.

The hold reaches its pose at 2 seconds and remains active through 5.6 seconds. The 0.35 second release starts from the final hold pose and returns all generated channels to zero. The visible folded wing layer fans out, the legs brace, and the body rises over the planted feet.

The idle model itself has wing feather vertices below the y=0 floor (lowest measured idle vertex: -0.290 blocks). The charge reaches positive clearance at full strength, but the initial ramp and the return to the original idle pose retain that source-model floor intersection. Game capture and in-game blend review remain for the reviewer.
