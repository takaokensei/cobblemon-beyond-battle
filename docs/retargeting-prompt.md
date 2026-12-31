# Retargeting prompt for Beyond Battle

Give GPT-6.3 Astra this whole file in a checkout of [Cobblemon Beyond Battle](https://github.com/takaokensei/cobblemon-beyond-battle). It is a standalone implementation task. The first experiment covers Surf only.

## Mission

Work as the animation tools engineer and gameplay developer. Build and evaluate an offline Blender pipeline that adapts one Surf action to different skeletons. Deliver a working, reproducible batch, its in-game integration, and evidence that tells the owner whether expanding it is worth the effort. Keep the existing wave and hand-authored performances intact.

**Success from the player's perspective.** From the usual camera behind the trainer, the player can tell that the partner gathers its weight and sends the wave forward. A second partner with different proportions looks balanced and moves in its own way. Both remain synchronized with the same wave. Canceling the order leaves neither partner stuck in a pose.

## Design foundations — Spore, Motion2Motion and ReConForM

### Spore and motion retargeting

Start with the animation system developed for **Spore** at Maxis. The broader field is **procedural animation**. The specific problem here is **motion retargeting** — preserving the intent and style of an action when the target skeleton has different proportions, joints or limbs.

Chris Hecker, Bernd Raabe, Ryan W. Enslow, John DeWeese, Jordan Maynard and Kees van Prooijen. *[Real-time Motion Retargeting to Highly Varied User-Created Morphologies](https://doi.org/10.1145/1360612.1360626)*. ACM Transactions on Graphics 27(3), SIGGRAPH 2008. [Read the full paper (PDF)](https://www.cmlab.csie.ntu.edu.tw/~ming/images/new_reference_papers_ICG/Proj_10_Sporeanim-siggraph08_Real-time%20Motion%20Retargeting.pdf).

Spore had to animate creatures that players could invent after the game shipped. Its authors represented relationships between body parts and the style of the motion independently of any one skeleton. At runtime the system turned that description into pose goals for each creature. Inverse kinematics (IK) then determined how to bend the joints to meet those goals.

For Beyond Battle, the target rigs are available before release. Solve the poses offline in Blender and bake the resulting clips into Bedrock resources. Minecraft only needs to select and play a compatible clip.

**Use Surf to demonstrate what transfers.** During the gather, describe how far the torso moves relative to the supporting limbs and when it reverses direction. On a short-legged rig, limit that displacement to keep the feet planted. On a rig without feet, distribute the bend along the body. Both should read as the same effort at the same launch tick.

In the experiment report, compare two contrasting rigs side by side. Identify one shared spatial goal, show how each rig met it, and explain any constraint that had to be relaxed. This makes it possible to judge whether the action itself transfers across anatomies.

### Research to use in the pilot

Keep Spore as the model for describing intent. Use the next two papers to answer different questions. The pilot borrows mechanisms from these papers. Document each simplification and avoid claiming a reproduction of their results.

- **[Motion2Motion](https://lhchen.top/Motion2Motion/) · [Chen et al., SIGGRAPH Asia 2025](https://arxiv.org/abs/2508.13139).** Which parts of a movement can transfer across different skeletons? The method uses sparse correspondences and matches and blends short motion segments from one or a few examples on the target skeleton, without network training. For variant C, test whether locally available target motions actually contain useful examples. A quiet idle may say little about a launch.
- **[ReConForM](https://doi.org/10.1111/cgf.70028) · [Cheynel et al., 2025](https://arxiv.org/abs/2502.21207).** Which spatial relationships must survive a change of proportions? The method follows selected surface points and varies the importance of constraints over time. For D, derive landmarks from rigid cubes. Section 7.1 explicitly limits transfer across bodies lacking a common template. Never invent matching feet or infer inertia from contact geometry.

### Further reading by engineering decision

These are design references. No external model, code import or training run is required.

| Decision | Evidence and boundary |
|---|---|
| How to solve a chain | [FABRIK, 2011](https://www.andreasaristidou.com/publications/papers/FABRIK.pdf) and [Extending FABRIK with model constraints, 2016](https://doi.org/10.1002/cav.1630) motivate a fixed-length, constrained comparison including unreachable targets. Measure against the existing solver. |
| How to make a transition look driven by the body | [Full-body IK, part 2, CEDEC 2013, Japanese industry talk](https://cedil.cesa.or.jp/cedil_sessions/view/1120) describes adding weight transfer to pose interpolation. Check the torso trajectory between the two extremes, even when the endpoints look good. |
| When to collapse a chain | [Skeleton-Aware Networks, 2020](https://deepmotionediting.github.io/retargeting) and [High-order graph convolution for homeomorphic skeletons, Chinese, 2024](https://www.cjig.cn/zh/article/doi/10.11834/jig.230909/) address graphs with compatible branching. Compare chains by normalized length, retaining branch points and tips. A missing limb is a different problem. |
| How to measure contacts | [Contact-Aware Retargeting of Skinned Motion, ICCV 2021](https://arxiv.org/abs/2109.07431) treats floor contacts, self-contact and penetration separately. Borrow these distinctions for rigid geometry. |
| How to handle competing goals | [JAX-IK, 2025 preprint](https://arxiv.org/abs/2507.00792) explores multiple constraints on human rigs. [Physics-Based IK, SIGGRAPH Asia 2026](https://www.weixianlan.com/papers/rpik/) combines spatial relationships and collision proxies. Test simple box distances before considering heavier solvers. |
| What to defer | [UniMate](https://arxiv.org/abs/2609.05415) generates motion from text and a rig. [Learnable Flattening](https://arxiv.org/abs/2609.38578) studies neural transfer across skeletons. These 2026 papers motivate future comparisons only. Neither establishes Bedrock compatibility, local cost or frame-accurate Surf timing. |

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
- Record current playback for comparison. Keep charge level fixed for the main comparison and test charged behavior separately. Use the same client setup, actor scale, target distance, terrain, camera and charge level for each before/after pair. Use an existing bespoke clip as an artistic reference when available.
- During development, inspect and tune only the 14 development rigs. Freeze rules, mappings, thresholds and generator revision before the first held-out run. Eligibility metadata may be used for splitting. Do not inspect held-out pose previews or hand-map those rigs ahead of evaluation.
- Keep the first results, including failures. Later corrections belong in a separate column. Never swap difficult species out of the denominator.

## Run a paired comparison of four Surf variants

Implement one batch runner. Each row adds one stage to the preceding row. Reuse intermediate results so toggling a stage cannot silently change source timing, scale, camera or the previous solve.

| ID | Input and change | Paired question |
|---|---|---|
| A | Unmodified generic Surf from the pinned base, recorded through normal playback. | What does the player see today? |
| B | The shared Surf action below, anatomical roles, family rules and current IK. No motion matching or extra surface correction. | B vs A — does anatomical adaptation help? |
| C | B plus sparse matching against existing motions of the target rig. | C vs B — does the target's own movement improve rhythm or character? |
| D | C plus time-varying surface constraints and bounded correction. | D vs C — does correcting contacts improve balance without flattening the action? |

Run all four on all 20 species. For the full cohort, produce **80 result rows**, including explicit failures. The four outputs of one rig are paired observations. The six held-out species remain six trials. Treat a missing sample as missing evidence. Preserve A even if it looks bad.

### C — use existing motion as evidence

1. Use a single declared development reference for the source, such as B on a representative development rig. Record its role trajectories and event times. Never select a source from the six evaluation rigs.
2. Read only compatible local clips belonging to the target model. Inventory the actual names, pose context and duration. Exclude Surf, generated variants, reviewed answers and incompatible forms. Use an automatic selection rule fixed on development data. Retain provenance and derived statistics only. Respect [reuse and licensing](reuse.md) for any distributed output. Do not bundle original animation data.
3. Align rest axes, normalize distances by a stable body measure and resample on a shared clock. Compare short windows using differences in root-relative position, direction and velocity at a few reliable roles, such as trunk, head and support endpoints. Exclude missing roles from both numerator and denominator. Require enough independent evidence. Log the matched roles, candidate IDs, window bounds, confidence and rejection reason.
4. Blend only bounded changes relative to B, such as delayed follow-through or distributed curvature. Keep FIRE, contact intervals and neutral endpoints fixed. Preserve left/right continuity. Never replay unrelated steps from a walk during a planted gather.
5. If evidence is weak, leave B unchanged and report C as bypassed. D can still correct that pose. Report how often this happens. An unchanged C earns no credit for motion matching. Demonstrate on development fixtures that disabling reference use exactly restores B.

### D — correct surface relationships

Derive local support points and coarse collision boxes from the transformed model cubes. Track actual sole or support surfaces separately from pivots. Select meaningful pairs from the action and rig. Exclude adjacent joints, decorative overlaps, intentional self-contact and existing rest intersections from false alarms. Record contact tolerances relative to body size.

Start from C. Minimize a weighted sum of pose deviation, support drift, penetration, abrupt changes in velocity and imbalance. Use the trunk projection over the support region only as a balance proxy during grounded, supported intervals. Increase support weight while planted, fade it at release and allow follow-through. Preserve launch timing, bone lengths and joint limits. Solve in the actor frame before the renderer adds lift.

Bound correction magnitude and iteration count. Report residuals before and after correction, which constraints were relaxed and whether a safe earlier pose was retained. If no supported landmarks exist, mark that term inapplicable. A lower contact error obtained by suppressing the main movement fails visual review.

### Isolate the IK choice

Keep the same solver across B, C and D. On development rigs only, compare the current CCD-like `Charge.reach` with a constrained FABRIK prototype on identical goals for a short limb, a long chain and an unreachable target. Use synthetic fixtures where necessary. Match stopping tolerances and report endpoint error, segment-length drift, bend flips, joint-limit violations, time and iteration count. Test a mirrored chain and continuity through a nearly straight pose. Reconstruct local rotations and check exported playback. Keep the simpler working solver unless the alternative fixes a measured problem. If switching, rerun all development variants with the selected solver before freezing.

### Freeze the choice and measure the differences

- During development, select **one** candidate B, C or D for the primary comparison with A. First exclude unsafe candidates, then prefer more visual wins, fewer manual fixes and lower production cost, in that order. Resolve ties in favor of the simpler variant. Freeze the choice, code revision, settings, input hashes, scoring rubric, sample rate and randomization seed before processing the six held-out rigs. Do not pick a different winner per held-out rig.
- For each rig and variant record requested and effective stages, actual playing clip, status, input hash, elapsed generation time, output bytes, manual interventions and capture ID. Distinguish a planned C bypass from a rejected clip that fell back to generic playback. Retain all rows in the report. Use one primary outcome per held-out species. Report stage coverage alongside the effect among cases where it ran.
- Sample the exported clip at fixed times including between keys. Measure peak horizontal support drift from plant onset and additional floor penetration relative to idle as percentages of the same declared rest dimension. Record peak change in trunk velocity per second at that sampling rate, event error in ticks and the number of visible collisions. Define launch by an observable event on the body before viewing results. Do not simply read the scheduled FIRE time back as the measured launch.
- For each adjacent comparison and the frozen candidate vs A, report per-rig differences, median and worst regression on comparable observations, visual wins/ties/losses and missing counts. Show development and held-out results separately. The C and D comparisons estimate the added effect in this order only. Preserve the first report and include one failure analysis if any case fails.
- Keep variant switches in tooling or a disposable probe. Only the approved candidate and safe fallback logic belong in production. Verify that the packaged client selects the same generated clip seen in the comparison.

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

Film real Minecraft in a disposable instance. Capture A, B, C and D for every held-out species under matched conditions (24 views, which may be synchronized in six comparison reels). For a failed variant, label any fallback footage explicitly. Include a representative of each family, authored and generic controls, a charged release and cancellation. Cases may overlap. Keep the body large enough to see the supports and include a wider shot showing the wave. Mark the FIRE frame in a review copy or supply frame numbers. Record how to reproduce a cast in under a minute with the actual controls. Keep compact evidence and results under `docs/experiments/surf-retargeting/` following repository conventions.

Shuffle the four versions independently per rig with a saved seed. Keep the key separate until scores are recorded. Review at normal speed, then inspect slow motion. Declare any unblinded review. Score clarity of weight shift, timing, stability and species character on a fixed scale (0 absent or broken, 1 acceptable, 2 convincing). Record a preference or tie and any veto for a visible defect. For each case record the selected clip, launch timing error, worst support error, readable anticipation and release, convincing balance and recovery, visible artifacts, comparison preference, manual edits and verdict. Identify the reviewer and distinguish automated capture from manual play. Never infer artistic approval from a passing script.

### Decision rule

Evaluate the frozen candidate against A. A first-pass success requires the generated path to play without any species-specific intervention on the held-out rig, pass the mechanical checks and show an intentional, balanced action at least as good as the baseline in the recorded game comparison. Require the launch to be within one game tick of FIRE. Count rejected rigs, generic fallback playback and manual rescues separately as misses. A predeclared C bypass can count toward pipeline success only if the resulting generated clip passes all criteria. Record the bypass separately. Missing footage leaves the visual verdict unverified.

**Aim for first-pass success on at least 5 of 6 held-out species** (the smallest whole count above 80%), at least four outright visual wins over A, and no regression in authored or fallback controls. This small sample only informs the next pilot. It cannot establish Pokédex-wide coverage.

Measure one-time engineering effort separately from incremental work per accepted rig. Report batch time, authoring and review time, correction counts, output size and agent usage if available. Compare with a documented individual workflow where measurements exist. Mark unavailable figures unknown. Do not convert hypothetical counts into claimed quota savings.

If the target is missed, keep unsafe outputs out of the shipped selection, identify the dominant failure and propose the smallest next experiment. Preserve the original evaluation. If it passes, recommend one different action to test transfer before scaling to 100 popular species. Leave that implementation for a later PR.

## Handoff

Deliver one focused implementation PR to main. Include the base and tested SHAs, reuse decisions, exact regeneration and playback instructions, frozen manifest, first-pass results, later repairs, evidence links and remaining issues. Explain how a contributor adds a new rig, corrects a mapping once, preserves an authored override and rolls back generated Surf safely. Separate domain, server GameTest, automated client and manual results. Follow the repository's review-state rules. Do not merge.
