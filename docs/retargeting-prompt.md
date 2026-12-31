# Retargeting prompt for Beyond Battle

Give GPT-6.3 Astra this whole file in a checkout of [Cobblemon Beyond Battle](https://github.com/takaokensei/cobblemon-beyond-battle). It is a standalone implementation task. The first experiment covers Surf only.

## Mission

Work as the animation tools engineer and gameplay developer. Build and evaluate an offline Blender pipeline that adapts one Surf action to different skeletons. Deliver a working, reproducible batch, its in-game integration, and evidence that tells the owner whether expanding it is worth the effort. Keep the existing wave and hand-authored performances intact.

**Success from the player's perspective.** From the usual camera behind the trainer, the player can tell that the partner gathers its weight and sends the wave forward. A second partner with different proportions looks balanced and moves in its own way. Both remain synchronized with the same wave. Canceling the order leaves neither partner stuck in a pose.

## Primary design reference — Spore and motion retargeting

Start with the animation system developed for **Spore** at Maxis. The broader field is **procedural animation**. The specific problem here is **motion retargeting** — preserving the intent and style of an action when the target skeleton has different proportions, joints or limbs.

Chris Hecker, Bernd Raabe, Ryan W. Enslow, John DeWeese, Jordan Maynard and Kees van Prooijen. *[Real-time Motion Retargeting to Highly Varied User-Created Morphologies](https://doi.org/10.1145/1360612.1360626)*. ACM Transactions on Graphics 27(3), SIGGRAPH 2008. [Read the full paper (PDF)](https://www.cmlab.csie.ntu.edu.tw/~ming/images/new_reference_papers_ICG/Proj_10_Sporeanim-siggraph08_Real-time%20Motion%20Retargeting.pdf).

Spore had to animate creatures that players could invent after the game shipped. Its authors represented relationships between body parts and the style of the motion independently of any one skeleton. At runtime the system turned that description into pose goals for each creature. Inverse kinematics (IK) then determined how to bend the joints to meet those goals.

For Beyond Battle, the target rigs are available before release. Solve the poses offline in Blender and bake the resulting clips into Bedrock resources. Minecraft only needs to select and play a compatible clip.

**Use Surf to demonstrate what transfers.** During the gather, describe how far the torso moves relative to the supporting limbs and when it reverses direction. On a short-legged rig, limit that displacement to keep the feet planted. On a rig without feet, distribute the bend along the body. Both should read as the same effort at the same launch tick.

In the experiment report, compare two contrasting rigs side by side. Identify one shared spatial goal, show how each rig met it, and explain any constraint that had to be relaxed. This makes it possible to judge whether the action itself transfers across anatomies.

## Why the current workflow gets expensive

The owner reports high agent quota use, repeated visual revisions and uneven results even after technical checks pass. Treat these as observations. Establish a baseline before promising savings.

| Observation on the starting branch | Consequence | Design response |
|---|---|---|
| [Strike bodies](queue/strikes.md) lists 87 pairs for 48 distinct moves and asks for a script per pair. | Agents repeatedly inspect bones, decide how to shift weight and debug contacts. | Measure a rig once and reuse its anatomical roles. Author timing and contact goals once per action. |
| [Habits](queue/habits.md), [charges](queue/charge-bodies.md) and attacks use related body parts. | A correction in a one-off script rarely improves other clips. | Keep anatomy independent of action and separate shared rules from individual art direction. |
| Generic clips cover many species, but skeletons differ in proportions, pivots, support and local axes. | Identical bone angles can cause sliding, clipping or motion too small to read. | Solve spatial goals against each rest pose and validate the exported motion. |
| A technically valid clip can still look unconvincing. | More amplitude alone may make a stiff or mistimed motion worse. | Compare silhouettes, balance, rhythm and actual game playback against the current result. |
| Bespoke clips can capture personality that broad rules miss. | Replacing them indiscriminately risks losing the best work. | Keep authored clips first and retain a safe generic fallback. |

For scale, 200 species with 20 attacks each would require 4,000 individual pair decisions before charge variants. This hypothetical count says nothing about measured cost. The question is how much *additional human and agent work* the next skeleton needs. A batch that hides 20 handwritten pose tables inside one Python file fails this experiment.

## Start here

1. Work alone in `takaokensei/cobblemon-beyond-battle`. Fetch the latest main, record its SHA and inspect open PRs and overlapping paths. Read [AGENTS.md](../AGENTS.md), [reuse](reuse.md), the project skill [companions](../.agents/skills/companions/SKILL.md), [signature-move](../.agents/skills/signature-move/SKILL.md) and the relevant testing and game-feel guidance. Follow the branch, issue, early draft PR and path reservation rules. This mission is already selected. Do not claim an unrelated queue row.
2. Confirm the observations below against your actual base. Trace one ordinary and one charged order from server phases through the client receiver, active animation, renderer and cleanup. Find the current generic Surf asset, every authored override, the real model selectors and the probe that can trigger a cast. Record discrepancies and adapt to the current code.
3. Use the pinned local assets and the project's Blender workflow. Record the Blender/bpy version and asset identity. Target bpy 5.3.1. Avoid 4.3.2 for body work. Do not install software without authorization, ship third-party models or change the pinned versions. If a prerequisite is unavailable, complete independent work and report the exact limitation.
4. Limit the implementation to Surf, its reusable offline machinery, tests and evidence. Leave combat, damage, targeting, packets, terrain, sounds, wave rendering and other moves alone. No runtime IK, remote inference, new paid service or model training. Keep the normal mod build independent of Blender.

## Reuse map

| Starting point | What to preserve or adapt |
|---|---|
| [flight_archetypes.py](../tools/blender/flight_archetypes.py) | Seven families share takeoff, boost and landing logic. Study how it groups motions and exports multiple clips. Verify bone compatibility separately for Surf. |
| [charge_rig.py](../tools/blender/charge_rig.py) | Reuse model-space turns, planted contacts, reaches, bounds and previews where applicable. Inspect the assumptions in `strike`, `hold`, `release` and `habit` before generalizing them. Keep existing callers working. |
| [AttackMotion.kt](../src/main/kotlin/dev/companions/AttackMotion.kt) | Reuse existing shape data as a hint. The default biped category is insufficient evidence of anatomy. Surf has its own playback path. |
| [SurfWave.kt](../src/client/kotlin/dev/companions/spectacle/SurfWave.kt) | Inspect `Wave.receive`, `lift`, `detach` and the renderer applying the lift. This is where the visible body is selected and synchronized. |
| [ChargeUp.kt](../src/client/kotlin/dev/companions/spectacle/ChargeUp.kt) | Establish who owns the pose during a variable hold and when it hands off to Surf. Avoid concurrent body drivers. |

## Experiment design — commit the split before tuning

- From the pinned data, identify partners that can actually use Surf in this mod. List the eligibility rule, exclusions and selected model variants. Include contrasting sizes and support patterns across at least three families where the data permits. Avoid padding the sample with near-identical forms.
- Select **20 distinct eligible species** for which the generated path can be observed. Assign **14 development and 6 held-out** using a reproducible, stratified split. Record IDs, selection seed or rule, family hints and split in a manifest. Keep authored-override and unknown-rig controls separate. If the available pool is smaller, document the shortfall and report raw counts without claiming the original target.
- Record current playback for comparison. Use the same client setup, actor scale, target distance, terrain, camera and charge level for each before/after pair. Use an existing bespoke clip as an artistic reference when available.
- During development, inspect and tune only the 14 development rigs. Freeze rules, mappings, thresholds and generator revision before the first held-out run. Eligibility metadata may be used for splitting. Do not inspect held-out pose previews or hand-map those rigs ahead of evaluation.
- Keep the first results, including failures. Later corrections belong in a separate column. Never swap difficult species out of the denominator.

## Build the smallest reusable pipeline

### 1. Extract anatomy once

Extend the existing tooling under `tools/blender/`. Load models through the existing importer. Inspect the actual hierarchy, parent transforms, pivots, rest axes, bounds and idle pose. Work in one documented coordinate system. The current helper uses +Y forward, +Z up and distances in blocks. Verify conversions on a known rig and a mirrored pair.

Derive a compact profile with model identity and fingerprint, role-to-bone mappings, support points, useful chain lengths, body dimensions, optional appendages and mapping confidence or diagnostics. Use aliases plus topology and geometry. Distinguish missing optional parts from ambiguous essential roles. Keep stable anatomical corrections separate from Surf parameters. Invalidate stale results when model data or mapping rules change.

For example, record which chain supports the front of a body and where its contact lies in the rest pose. A command to keep that contact planted then works on different segment lengths. Never assume a bone origin is the sole of a foot.

### 2. Describe the action in space and time

Define one Surf sequence with named events, normalized displacements, contact intervals and timing derived from the game. Express goals relative to measured dimensions and resting support. Let family rules choose how the skeleton accomplishes those goals.

| Beat | Visible intent | Constraint |
|---|---|---|
| Gather | Weight shifts back or the body compresses. | Keep grounded supports stable in the lifted actor's local frame. |
| Launch | A distinct forward effort coincides with the wave leaving. | Align with FIRE. Target contact can occur later and varies with distance. |
| Follow-through | Secondary parts continue briefly after the main effort. | Respect available chains and avoid crossing the torso. |
| Recovery | Weight settles naturally into the underlying pose. | Return to an additive neutral state without a snap or residual offset. |

Test grounded two-leg and four-leg supports and a body without planted feet where available. A long flexible body can distribute curvature over a chain. A supported body can shift its mass within reach of its feet. Use optional weight, flexibility and delay parameters only when they improve the comparison. Keep each family rule shared. Reserve bespoke choreography for independent authored assets.

### 3. Solve, bake and validate

Transform goals into each rig's local axes through the actual parent transforms. Reuse existing IK and contact primitives. Clamp unreachable targets, preserve bend directions and record significant residual errors. Skip optional motion safely. Reject ambiguous or physically invalid results with a reason and use the fallback.

Bake additive Bedrock clips through Blender. Validate sampled frames *between* keys and after export. Keep generated resources separate from authored files. Share clips only where bone names, axes and proportions actually permit it. Otherwise bake compatible per-rig outputs from the same source. A per-species output file is fine. A per-species generator defeats the goal.

Provide a documented batch command for discovery, development generation, frozen evaluation, previews and verification. Support a single ID for debugging. Emit a machine-readable report for every attempted model, including skipped and rejected ones. Sort output, control randomness and strip volatile metadata from shipped resources. Run twice and compare bytes. Detect stale generated clips without deleting authored content.

### 4. Connect the result to the real client

Use the smallest change that gives the following precedence. Verify which clip actually runs with a probe or test-only diagnostic.

1. Existing authored `animation.companions_<species>.surf`.
2. Valid generated motion for the current compatible rig or a verified shared family clip.
3. Existing `animation.companions_surf.surf`. If that is absent too, preserve the wave and fail gracefully.

Keep selection cheap. Never scan files or solve poses during rendering. If the client cannot distinguish two forms sharing a species ID, require compatibility across both or fall back. Do not silently shadow an authored clip. Prove the generated branch is reachable in a packaged client.

On the inspected base, `Wave.receive` attaches once during CHARGE or FIRE. A first frame received in FIRE seeks to `(phaseAge + 8) / 20f` seconds. At 20 ticks per second, FIRE age zero is already 0.4 seconds into the clip. Check the live server timing before locking the action. Test first observation in both phases, including a late FIRE frame. Never restart on every packet or count the offset twice.

The renderer already lifts the actor with the wave. Keep that translation out of the baked root. Test normal use, a long hold followed by release, cancellation during the hold, repeated casts and actor removal. Ensure the clip detaches on cleanup and cannot leak into another pose or actor. Reuse the existing charged path wherever possible. Add hold or release variants only if a demonstrated gap requires them.

## Decide whether the experiment worked

### Automated checks

- Test role mapping on different bone names, mirrored axes, missing optional limbs, ambiguous roots, incompatible forms and unreachable contacts. Use small synthetic fixtures where practical.
- Assert finite values, valid bone references, legal durations, ordered times, neutral endpoints and no drift across repeated casts. Measure contact slip and penetration relative to model size and the baseline idle. Exclude intentional lift and unplanted intervals. Record units, thresholds and reasons for each rejection before evaluation.
- Exercise authored precedence, generated selection, generic fallback, missing resources, phase seeking and cleanup. Include a negative control that deliberately breaks a constraint and proves the validator catches it.
- Run the applicable [AGENTS.md checks](../AGENTS.md#verify) on the exact implementation commit. On the inspected base the common checks are `python3 tools/lab.py prepare`, `./gradlew build`, `python3 -m unittest discover -v -s tools -p 'test_*.py'`, `python3 tools/lab.py A` and `python3 tools/lab.py client`. Follow the current table for any extra coverage. Report command tails and blockers. Do not start hosted workflows.

### Visual review

Render compact comparison sheets showing idle, gather, launch, follow-through and recovery from the side and the player's elevated rear view. Check readability at roughly 150 pixels of body height. Review motion at normal speed before using slow motion to diagnose faults.

Film real Minecraft in a disposable instance. Capture the six held-out cases before and after, a representative of each family, authored and generic controls, and a charged release and cancellation. Cases may overlap. Keep the body large enough to see the supports and include a wider shot showing the wave. Mark the FIRE frame in a review copy or supply frame numbers. Record how to reproduce a cast in under a minute with the actual controls. Keep compact evidence and results under `docs/experiments/surf-retargeting/` following repository conventions.

Randomize comparison order and hide the method label during review where practical. For each case record the selected clip, launch timing error, worst support error, readable anticipation and release, convincing balance and recovery, visible artifacts, comparison preference, manual edits and verdict. Identify the reviewer and distinguish automated capture from manual play. Never infer artistic approval from a passing script.

### Decision rule

A first-pass success requires the generated path to play without any species-specific intervention on the held-out rig, pass the mechanical checks and show an intentional, balanced action at least as good as the baseline in the recorded game comparison. Require the launch to be within one game tick of FIRE. Count rejected rigs, fallback playback and manual rescues separately as misses. Missing footage leaves the visual verdict unverified.

**Pilot target: at least 5 of 6 held-out species** (the smallest whole count above 80%), visible improvement over the generic baseline on a majority of held-out cases, and no regression in authored or fallback controls. This small sample only informs the next pilot. It cannot establish Pokédex-wide coverage.

Measure one-time engineering effort separately from incremental work per accepted rig. Report batch time, authoring and review time, correction counts, output size and agent usage if available. Compare with a documented individual workflow where measurements exist. Mark unavailable figures unknown. Do not convert hypothetical counts into claimed quota savings.

If the target is missed, keep unsafe outputs out of the shipped selection, identify the dominant failure and propose the smallest next experiment. Preserve the original evaluation. If it passes, recommend one different action to test transfer before scaling to 100 popular species. Leave that implementation for a later PR.

## Handoff

Deliver one focused implementation PR to main. Include the base and tested SHAs, reuse decisions, exact regeneration and playback instructions, frozen manifest, first-pass results, later repairs, evidence links and remaining issues. Explain how a contributor adds a new rig, corrects a mapping once, preserves an authored override and rolls back generated Surf safely. Separate domain, server GameTest, automated client and manual results. Follow the repository's review-state rules. Do not merge.
