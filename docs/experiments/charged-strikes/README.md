# Charged strikes: Rock Slide, Sludge Bomb and Dragon Breath

Side-by-side real-game captures comparing a quick tap (`0` ticks held, `CastFrame.power = 0`) against a full charge (`50` ticks held, `CastFrame.power = 1`) for the three moves that previously ignored `CastFrame.power`.

No animation clips were changed, and no real blocks are modified. Quick taps use the exact original values and impact ticks (`rockslide` `21`, `sludgebomb` `43`, `dragonbreath` `30`).

## Captures

- [Rock Slide (Golem)](rockslide_compare.png): trembling pebbles and dust during hold, more and larger falling rocks, one giant final boulder with secondary shake and deeper sound, denser dust column and longer settle.
- [Sludge Bomb (Muk)](sludgebomb_compare.png): swelling sludge orb and ooze droplets at the hand during hold, larger arcing ball with heavier trail, bigger splash, twice as many flying drops, wider/longer wall splat and floor puddle.
- [Dragon Breath (Dragonair)](dragonbreath_compare.png): hot cream/rose/violet energy pulling into the mouth during hold, thicker roaring stream with an extra inner core plume on charged shots, bigger burst, and a wider/longer cooling burn scar (5 lanes vs 3 lanes, 110 ticks vs 58 ticks).

## Limits

- Captured with a disposable headless client probe (`ChargedStrikesProbe`, kept outside the repository). Not a manual playtest.
- Audio pitch/volume scaling was not heard by a human.
- Tap vs full charge (`0%` vs `100%`) were filmed; intermediate half-charge (`50%`) and mid-hold cancel were not filmed separately.
- `dragonbreath_compare.png` comes from the first film pass (the second pass did not trigger `official start` on `dragonair_full`); its tap row shows a brief fading stain from the preceding scene at `t=12`.
