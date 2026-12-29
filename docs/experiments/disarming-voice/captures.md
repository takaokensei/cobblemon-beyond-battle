# Gardevoir sings Disarming Voice

Equip Disarming Voice on Gardevoir and aim at a surface or a hostile mob. Hold the order key for a stronger cast. The field animation brings the hands to the chest, lifts the chin and opens the arms. The hem follows the torso and settles as the song ends.

![Daytime cast on main and with the signature move](comparison.jpg)

Both images show the daytime order five ticks before the contact packet. Left is main at b2d4d4c. Right adds three staggered crests to the native rings. Later crests travel faster so all three arrive together.

![Nighttime wall close and fade](bloom.jpg)

The hearts fold toward the point of contact, then the remaining sparkles rise and fade. The wall uses its own plane so the petals stay visible even when viewed across the shot.

![Ground by day, wall by night, husk at dusk and cancellation](sequence.jpg)

The disposable client ran at 14 ticks per second. A local adaptation of FlameProbe equipped a level 65 Gardevoir and recorded CastFrame signals alongside the images. The regular scenes used `/companions order usa disarmingvoice`. The last scene sent `/companions stop` 22 ticks after the start of the charge.

![Full power from held order to bloom](charge.jpg)

![Cropped in-game views of the charged pose, handoff and recovery](motion.jpg)

The charged scene used the same primary trigger, hold and release packets as the order key. Its final frame packet at contact reported full power. The hold and release clips use the existing species animation hooks. The attack itself starts on the official timeline.

![Side and front Blender poses](poses.jpg)

## Animation source

With the local Cobblemon 1.8.4 JAR prepared, use a fresh Python process with Blender 5.3.1's bpy module. Capture a log with `-Dcompanions.trace=true`. This recording gave `official start move=disarmingvoice impact=45 end=59 target=true`.

```sh
python tools/blender/gardevoir_voice.py /tmp/gardevoir /path/to/latest.log
```

The script loads the ground idle, previews the front and side and exports only the three additive clips. The rig has two eye locators and no mouth locator, so the field effect follows their midpoint with a downward offset. Heart and sparkle textures come from the installed mod.
