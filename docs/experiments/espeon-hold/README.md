# Espeon Psychic charge pose

Blender-authored `hold` (5.6 s) and `release` (0.35 s) clips lift Espeon into a calm Psychic stance: the chest rises, the head lifts, the ears open and the split tail fans in staggered timing. The pose reaches its peak at 2 s, breathes and sways until the hold ends, then unwinds to zero. Small front-paw position offsets keep the pose at its contact baseline; they are support motion, not charge strength.

![Before, half charge, full charge, release, and full charge from behind and above](espeon-hold-sheet.jpg)

Checks: Blender/bpy 5.3.1 rendered the supplied Cobblemon 1.8.4 model and `ground_idle`; every animated bone exists. The `ground_idle` minimum cube height is -0.005227 Blender units at a front paw; every hold and release frame stayed at or above that original baseline, so this clip adds no floor intersection. Hold ends match release start, release channels end at zero, and full-strength keys are present at 2 s for all charge pose channels. The small front-paw support positions are constant before full charge and are excluded from the full-strength timing check.

`python3 -m unittest discover -s tools -p 'test_*.py'` passed (11 tests, 3 skipped); `git diff --check` passed. No game build or film was run; the reviewer handles those checks.
