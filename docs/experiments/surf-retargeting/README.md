# Surf retargeting pilot

**Offline evidence only. Keep generic and authored playback in production.** The candidate passed the numerical screen on five of six unseen rigs. No Minecraft footage or blinded player preference was available. The visual gate in [the prompt](../../retargeting-prompt.md) remains open.

## Outcome

| Stage | Development (14) | Held out (6) | What changed |
|---|---:|---:|---|
| A | 0 | 0 | Existing generic clip. The pitch extreme came two ticks after FIRE. This screen cannot judge artistic intent. |
| B | 2 | 2 | Shared actor-space goals, planted chains and delayed flex |
| C | 2 | 2 | Target reference matching changed only two development clips |
| D | 9 | 5 | Bounded surface correction over C, including its B bypass |

[Split](cohort.json) committed in d8589a2. [Freeze](freeze.json) committed in b1e6866 before test generation. [First pass](first-pass.tsv) contains all 80 requested outputs, including rejected candidates. The second run reproduced the same 76 clip hashes and rejection lists. Herdier lacks a compatible idle for this importer. All four of its rows are unavailable, including offline A. This does not imply that the game cannot play its generic clip.

D was selected on development mechanics because game review was unavailable. Its median reduction in peak floor penetration relative to C on the six unseen rigs was 4.98 percentage points of rest height. Peak normalized acceleration increased by a median 4.43 per second squared. Druddigon showed the largest increase (38.80). Inspect abrupt changes before adoption. Krabby still reached 9.9% added penetration and 5.4% box overlap. Exclude it from the pack. An additional support constraint and temporally smooth vertical correction are the next experiment.

[Paired differences](paired.tsv) use later minus earlier, in normalized units. Launch uses absolute error in ticks, and the largest difference is the worst case even when all differences are negative. A blank support metric means inapplicable. All visual decisions, collision counts by an observer, in-game playback IDs, charge transitions and four required outright wins remain unverified. No per-rig repairs were made on the held-out set.

## Blender comparisons

Left three columns show A. Right three show D. Within each triplet, ticks 5, 8 and 14 show preparation, launch and follow-through. Rows are Dracovish, Druddigon, Dewpider, Krabby (rejected), Mew and Gorebyss. These are Cycles previews over the idle snapshot without the game wave. The back view makes the direction of the lean harder to see on some bodies.

![Side comparison](side.jpg)

![Elevated rear comparison](rear.jpg)

## Reproduce from the repository root

Use bpy 5.3.1 and the pinned Cobblemon 1.8.4 JAR. The sole local input was verified against both the uploaded archive and the project lock. No model or source clip is distributed. Use fresh output directories. A run refuses to overwrite earlier evidence.

```sh
python3 tools/lab.py prepare
R=tools/blender/retarget
E=docs/experiments/surf-retargeting
python3 "$R/cohort.py" > /tmp/surf-cohort.json
diff "$E/cohort.json" /tmp/surf-cohort.json
~/bpy/bin/python "$R/ik_compare.py"
for dest in build/pilot build/repeat; do
    ~/bpy/bin/python "$R/run.py" dev --out "$dest"
    ~/bpy/bin/python "$R/run.py" test --out "$dest"
done
python3 "$E/report.py" build/pilot build/repeat build/comparison
~/bpy/bin/python "$R/review.py" build/pilot/test --preview 0882_dracovish
python3 "$R/review.py" build/pilot/test --pack D
```

For debugging, pass `--only 0062_poliwrath --out build/debug` to the dev command. Each run records the input digest, profile, reference score and start frame (nine samples), thresholds' outcomes, normalized residuals, capture key, elapsed time, byte count and clip hash. Time includes import under A, reference selection under C and excludes separate source preparation. Total timed row work was about 16.5 s on this host. It excludes engineering, rendering and review. Agent quota and individual authoring costs were unavailable. No savings estimate follows from these times.

The preview writes shuffled, numbered PNGs at six ticks from two angles. Keep the results file with the mapping separate from reviewers. Inspect motion at normal speed in the client before scoring. The optional pack lives only in the output directory. Create B and C the same way. Use one pack at a time. Disable all packs for A. Missing or rejected entries revert to generic playback and must be marked as such during review.

### One-minute check in a prepared disposable client

Enable the comparison pack, reload assets and send out a partner that knows Surf, for example a held-out Dracovish. Select Surf and point at the ground a few blocks ahead. Give the order with G. Watch from behind and from the side. Look for a backward gather followed by a forward effort as the wave leaves, then recovery. Repeat with a charged hold and release, cancel a hold, then recast. Confirm that Lapras and Blastoise retain their authored motions and a missing entry still plays the generic motion. Record the selected clip in the debugger at `Wave.receive`. Verify no stale animation after actor removal. These are reproduction instructions, not observed game results.

## Technical notes

- The catalog and move resource allocate 8 CHARGE ticks, 20 FIRE ticks and 12 REST ticks. Session constructs SurfRun and sends the moving front. ChargeUp owns AIM hold and its existing release transition. SurfWave starts once on CHARGE or FIRE and seeks eight extra ticks for late FIRE. SurfLiftMixin supplies the wave translation. The experimental lookup falls between the existing authored and generic lookups. No new server code, rendering clock or runtime solver.
- Eligibility uses implemented base learnsets containing Surf, simple species IDs, no listed forms, one matching geometry, default texture and animation paths. The original controls were Lapras and Blastoise. Shape lists supply strata, with biped the repository default. Membership is a metadata filter. It does not guarantee a usable idle or an equipped move. Freeze the cohort per experiment. For a new batch add general role aliases in anatomy.py, review uncertain rigs, and use a new split and freeze. Never replace the original evaluation.
- B uses the existing Blender importer, Charge.reach, additive controls and Bedrock writer. Local axes are transformed to +Y forward and +Z up. C compares role position, direction and velocity to a development reference and modulates secondary follow-through from a matched speed envelope. It is a simplified adaptation of Motion2Motion. Missing evidence left 11 development clips and all six evaluation clips byte-identical to B. There is no evidence of a held-out benefit from matching.
- D searches three amplitude scales, limits horizontal correction to 2% and vertical compensation to 5.5% of rest height and varies support weights. It is a surface heuristic inspired by ReConForM. It uses sole corners and coarse axis-aligned boxes, a static idle and a trunk projection proxy. It cannot certify self-contact, moving idle blends or all joint limits. Peak slip is measured through tick 6. Pitch excursion is the largest departure from tick 5 over ticks 6–14. Samples run at 40 Hz. Jump is the largest change between retained Euler keys. Avoid treating overlap as an observed intersection.
- [IK fixtures](ik.json) use a 0.004-block tolerance and 24 iterations. The constrained FABRIK prototype reduced short-chain error but reached 0.0725 blocks on the long chain vs 0.00074 for the existing CCD-like method and reversed a bend. Retain the existing solver. The fixtures compare reconstructed positions independently of the exported-clip checks.
- Keep generated assets out of normal builds until the candidate is reviewed. Removing the pack restores current playback. The comparison pack is keyed by species for the pinned single-model cohort. Do not apply it to a different resource pack or model revision without rechecking compatibility. The fingerprint protects the frozen offline test, not runtime model replacement.
