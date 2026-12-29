# Companions | A partner that understands its trainer

**Technical GDD · revision 0.2 · M0 · December 26, 2026**  
Standalone sidemod for Minecraft Java · Fabric 1.21.1 · Cobblemon 1.8.4 · reference integration with COBBLEVERSE 1.8.1 from Modrinth

> Translated from Portuguese on December 27, 2026. The Portuguese original is in the Git history at commit `1f2ed4b`.

**Architecture decision.** The sidemod receives a field order, the server decides whether it may happen, and the client presents the move using Cobblemon's rig. The first art investment is a short body clip with emission from the mouth. The first experimental integration is CobbleStrike's visual API. None of the five combat mods is required by the core.

**What the research changed.** The pack blocks zombies. The species already has a mouth anchor, but none of its six local clips is an attack. A vanilla target may receive the jet at its feet if we use the default path. The partner can already defend the trainer on its own. These four findings change the scene, the aiming system, damage control and the coexistence test.

**Status.** M0 completed the static analysis of the artifacts and the choice for prototyping. Instance startup, loader logs, effective in-game order, visual quality, latency and the server distribution in use remain unvalidated. The research package accompanies this GDD with versions, matrix, sources and repeatable tests. It also works as a standalone document.

## 1 · Master prompt for the next agent

Implement the first Companions experiment as a gameplay and animation engineer. Read this document, the repository instructions and, if present, versions.lock.json. Preserve the user's changes. Do not redo M0 unless the pack, loader or Cobblemon differ. In that case, first produce the inventory of differences.

Start with M1.0 in section 7. Start A and B separately in disposable worlds and record what actually loaded. First make a visual demonstration on a training point, using a debug input, without AI and without damage. Prove that the body moves, the jet starts at the mouth and cancellation works. Only then enable the single impact on a zombie in profile A. Run the E1–E5 comparisons. Do not change the mob list, the saves or the main configuration to make the demonstration easier.

For each stage, deliver changes, reproducible instructions, logs, tests, limitations and the next decision. Separate client code from shared types, keep domain tests free of Minecraft and record contract changes. Do not publish artifacts, send audio externally or buy services. Move forward with the independent proofs if no GPU, authenticated client or server is available. Record what was left unmeasured.

## 2 · Desired experience

> “Charmeleon, use Flamethrower on that zombie!”

In profile A, the player points at one of two zombies, holds a key to speak or opens a private text input. The target gets a subtle marker. The partner turns its head, plants its feet, inhales and breathes fire from its mouth. The jet follows the target's movement within a turning limit. An obstacle cuts the attack. The player stays free to walk around and watch from any angle. Another nearby player sees the same action.

In Cobbleverse with unmodified configuration, the demonstration command is “Charmeleon, usa lança-chamas aqui” (“use flamethrower here”), pointing at a block face. The training version must be as expressive as the combat one.

**Quality test.** Record the scene from the front, in profile and from behind, with the interface off. An observer must be able to tell who received the order, which enemy was chosen, when the attack landed and why it ended. If the particles seem to come from a fixed point while the body stands still, the scene has still failed.

| Situation | Expected response |
|---|---|
| “Usa lança-chamas nele” (“use flamethrower on it”) with a single active partner and a valid target | Recognize the move alias and keep the target that was marked when the order was sent |
| Two zombies in A and not enough indication | Ask “Which one?” and offer selection by aim. Do not fire |
| “Não ataca o zumbi” (“don't attack the zombie”) or “Para!” (“stop!”) | Prevent the start or cancel immediately, even during inference |
| “Usa um golpe de fogo” (“use a fire move”) with two choices | Show the valid choices in the first prototype. Evaluate autonomy later |
| Move the partner does not know | Show the available moves without silently replacing the order |
| The target died, left the range or disappeared | End the order. Never pick another victim automatically |
| Ordinary conversation or another player's voice | Ignore. Listen only during explicit activation |

**Initial scope of profile A.** One active partner owned by the player, one channeled move, one eligible hostile mob, PT-BR text with move names in English, a cancel key and a debug mode. Voice belongs to the first complete playable version. First prove the gesture and the impact through a direct command. No PvP, damage to allies, terrain fires, block destruction, extra rewards or changes to turn-based battles. Evaluate PP and progression before enabling it for survival. The prototype uses its own cooldown in a test world.

**Expansion driven by mechanics.** After validating the jet, try Ember for a projectile and Scratch for approach and contact. Then test a second anatomy with the same attack. Only grow the catalog once changing species mostly requires data and art adjustments. Patrol, protection and personality come after reliable control. Do not promise universal support.

## 3 · M0 — evidence and choices

### 3.1 · Frozen environments

The edition was chosen because there was no local user instance. [File 3H4vNHWe](https://modrinth.com/modpack/cobbleverse/version/3H4vNHWe) was published on November 27, 2026. I checked the SHA-512 of the 232,100,015-byte package, extracted the index and read the overrides. The reference does not automatically extend to CurseForge, to manually updated installations or to a provider's server.

| Profile | Contents | Purpose |
|---|---|---|
| A | Minecraft 1.21.1, Java 21, Loader 0.19.5, Fabric API 0.116.18+1.21.1, Cobblemon Fabric 1.8.4+1.21.1 | Clean reference. Two zombie entities in an isolated arena, command against the indicated one |
| B | Same game and loader, full pack 1.8.1 with original overrides and defaults | Integrated client, block training target, default shaders and a second take without shaders |
| Dedicated B | Server projection of the index, keep the appropriate overrides and check the actual distribution | Resolve the dependencies flagged below before attributing failures to the sidemod |
| C | Copy of B with a single additional candidate per trial and its dependencies | Test integration and interference. Return to B between candidates |

**Inventory.** 164 entries in the index, 136 of them JARs. The overrides/mods directory adds Battle Positions, for a total of **137 distinct IDs**. The file is named 1.1.3 and its internal descriptor declares 1.1.2. Of the 137, 27 declare a direct Cobblemon dependency. That excludes integrations that do not declare the relationship. Of the 136 external ones, 93 are marked as required on the server and 43 as incompatible with that side. The override needs a separate assessment.

I checked the SHA-512 of 151 external downloads, including every JAR in the index. I also read the descriptors of the JAR bundled in the pack. The CSV lists 185 distribution files, counting 21 archives of mods, datapacks and resources embedded as overrides. The other 13 external ones only have the manifest hash. Unpacked configurations and directories, such as the default shader, are outside the CSV count.

**Dependency check.** The tool uses Fabric Loader 0.19.5's own VersionPredicate over the depends and breaks of first-level mods, considering the IDs and aliases of available nested JARs. The table shows satisfied conditions over the total. Several available versions are treated as candidates. This step does not solve the global graph, does not apply mixins and does not start the game.

| Scenario | Client | Projected server | Reading |
|---|---:|---:|---|
| A | 7/7 | 7/7 | No declarative issue |
| B | 632/632 | 414/416 | Athena is missing for CobbleFurnies and Fusion for Rechiseled |
| B with Athena and Fusion considered available | 632/632 | 422/422 | Diagnostic hypothesis. Both appear as server unsupported in the index |
| B + CobbleStrike | 638/639 | 420/423 | KopperLib is also missing |
| B + CobbleStrike + KopperLib Fabric 1.6.0 | 642/642 | 424/426 | The two issues from B remain |

The publication contains one .mrpack, with no second server file in that Modrinth version. See the [maintainer's note](https://www.lumyverse.com/cobbleverse/cobbleverse-1-8-1/) and the log of the actual distribution. Do not install components marked as incompatible just to satisfy the checker. The integrated client profile is the first reference for B.

### 3.2 · What the pack changes in the game

| Observed evidence | Consequence |
|---|---|
| MobsBeGone 0.0.9 and config/mobsbegone-blacklist.json with 85 IDs, including minecraft:zombie | ServerWorldMixin.onAddEntity discards the listed LivingEntity. MobsBeGone.onEntityLoad also queues it for discard. Do not rely on /summon |
| config/cobblemon/main.json contains playerDamagePokemon=false | Preserve the rule. Do not read it as a universal permission or prohibition for any damage source |
| RCTMod 0.19.2-beta, RCT API 0.16.2-beta, Battle Positions, Battle Extras 1.13.47, Mega Showdown 1.3.3, Z-A Mega and Raid Dens 0.13.5 | Field actions yield to battle, switching, transformation and raids. Battle Positions intercepts ActiveBattlePokemon.getSendOutPosition and SwitchInstruction.invoke. Never correct the position by teleporting |
| Capture XP, Tim Core and TMCraft ask for 1.8.4+1.21.1 in the descriptor. Catch Indicator and OS Cobblemon Library declare a ceiling below 1.8.5 | Keep the pack version and audit before updating. Do not add XP, drops or move teaching through the sidemod |
| Fabric Language Kotlin 1.14.2+kotlin.2.4.21 in the pack and 1.13.6+kotlin.2.2.20 bundled in Cobblemon | Compile against the lower base, avoid packaging another runtime and record which one is selected in A and B |
| Sodium 0.8.13, Iris 1.8.14-beta.1, Particle Core 0.3.3, EntityCulling, ImmediatelyFast, EMF and ETF | iris.properties selects COBBLEVERSE - Shaders and enables shaders. Particle Core declares a limit of 3,600 per sheet and a distance multiplier of ≈ 0.751. Measure whether the Snowstorm path is affected |
| 43 items in the same order in defaultoptions/options.txt and resourcepackoverrides.json | HydroReanimodel RP and OJsAnimations RP appear in the defaults. CobbleMotion appears as a credits file. The last default is COBBLEVERSE RP. In the resources examined I found no direct replacement of the species or move files at the same paths |
| global_packs.toml loads datapacks/ and treats datapacks/extra/ as optional | The DP-v33 package contains Charmeleon's spawn table. Do not confuse the spawn with the rig definition |

**Demonstration in B.** The player points at a block face and says “Charmeleon, lança-chamas aqui”. The server confirms the point with a raycast. A temporary marker shows the center of the affected area. The jet ends at the face, produces a visual impact and disappears. No block changes. In M2, a dedicated training target with a hitbox and counter can test hits on a moving target. If the user wants continuous combat in the default pack, decide later between training challenges and explicit rules for other entities. Attacking wild Pokémon changes progression and needs a separate project.

### 3.3 · What to reuse from the sidemods

None of the five candidates is part of the distribution examined. For Cobblemon, Fight or Flight Reborn and CobbleGuard, I examined versioned public repositories. For the other three, I examined the bytecode of the published JARs with CFR 0.152. The reconstruction helps to understand calls and conditions. It is not a supported contract, nor permission to incorporate code.

| Fabric candidate | Path found | Decision |
|---|---|---|
| [CobbleStrike 0.6.3 beta](https://modrinth.com/mod/cobblestrike/version/mCEDZfxe) | CobbleStrikeApi.VERSION=1, deliveryOf, playMoveFx, playMoveFxAt and playMoveAnimation. ApiFx.play dispatches the effect by category. ProjectilesConfig includes flamethrower in dragonfireMoves | Visual comparator C1. Use animate=false with our own clip and a single call per action. The facade examined does not expose stopping by ID. AttackEventHandler observes Pokémon moves and FofCompat arbitrates AI. Block production use without proof of cancellation and of no extra effects |
| [Fight or Flight Reborn 0.12.0F](https://modrinth.com/mod/cobblemon-fight-or-flight-reborn/version/US2tkBJw) | SendMoveSlotHandler selects the move, SendCommandHandler changes the order and PokeStaffAttackTargetSensor keeps the target by UUID. FOFPokemonRangeTask starts attacks. MoveAnimationPlayback adapts frames to the world | Comparator C2 for defense and autonomy. The options play_move_action_effect_animation, delay_melee_hit_until_animation_end and freeze_movement_while_casting are off by default. Measure first with the first one on. The others only in separate tests |
| [CRZ FieldMoves 2.2.0](https://modrinth.com/mod/crzcobblemonfieldmoves/version/kH1t3gMX) | CobblemonFieldAPI.executeMoveByName/Index discovers the actor and takes no explicit target. FieldMoveHandler.handleMoveRequest accepts a target and checks the UUID against findPlayerPokemon, which considers mounts and proximity. MoveExecutor decides approach and timing. VoiceCommandProcessor integrates Vosk or remote Whisper | Reference for voice and execution. A positive return from the facade indicates forwarding. It does not guarantee a hit. Avoid coupling to the choice of the nearest partner |
| [Synchro Machine 1.9.2](https://modrinth.com/mod/cobblemon-synchro-machine/version/7sgQJiur) | SynchroActions.useMove requires a transformation and sends slot and target. SynchroMoveTimelinePlayer.play organizes the client presentation around the player | Synchronization reference. Do not use as the partner's controller. Declared licenses differ between Modrinth and the JAR descriptor |
| [CobbleGuard 1.0.4](https://modrinth.com/mod/cobbleguard/version/QEYa0xLp) | DefendOwnerTask writes a target and clears memories on stop. PokemonMixin changes brainProvider, customServerAiStep and damage. The build consulted uses Cobblemon 1.6.1+1.21.1-SNAPSHOT and SmartBrainLib | Exclude from the MVP. The descriptor does not express those two dependencies. A green metadata check does not demonstrate compatibility |

**Correction to revision 0.1.** CobbleStrike 1.6.6 is for Forge 1.20.1. In the Fabric branch evaluated, the descriptor asks for Forge Config API Port ≥21.1.0, already present in B, and KopperLib ≥1.2.0 and <2.0.0, absent. In C1, check the ID, the version and both sides before loading the adapter. Turning the adapter off does not turn off the global events of an installed mod.

### 3.4 · Choosing between alternatives

First apply the eliminatory criteria: authority, cancellation, single damage and preservation of battles. Scores from 0 to 5 are engineering judgment from static analysis. Without trials, leave visuals and performance pending. Avoid a final score that assigns fictitious values to 40% of the weight.

| Option | Compatibility 25% | Control 20% | Maintenance 15% | Visuals 30% and performance 10% | Result |
|---|---:|---:|---:|---|---|
| Fully reproduce the battle timeline | 3 | 1 | 3 | Pending | Depends on battle context and does not guarantee stopping callbacks |
| Delegate execution to a combat mod | 2 | 2 | 3 | Pending | No verified contract covers selection, interruption and single damage together |
| Coordinate the action on the server and use native primitives on the client | 4 | 5 | 4 | Pending | Chosen for M1. Internal interfaces require a versioned adapter |
| Entirely custom animation engine and renderer | 2 | 5 | 1 | Pending | Reserve for a visual deficiency demonstrated in E2 |

### 3.5 · Pending proofs for M1

- **E1 · Control.** A debug input selects the partner and an authorized target. Test starting, canceling, recalling and starting a traditional battle during the action. Prove that only one system controls the partner and that control is returned.
- **E2 · Presentation.** Compare the same take with the native effects and with an additional visual layer. Check whether the emission point follows the mouth in the minimal profile and with the pack's resources. Record video, frame times and limitations per option.
- **E3 · Integration.** Test the most promising candidate from R1 present and absent. Count damage events, visual effects and target changes. The absence of a usable API is a valid result. Do not base an essential integration on an unstable private method without documenting the cost.
- **E4 · Language.** Run the evaluation in section 6 without Minecraft, with recorded scenes as synthetic data. Repeat inside the game to measure contention for CPU and VRAM. Check cancellation under latency.
- **E5 · Network.** Two clients on a dedicated server, with delay and a duplicated order. Only the owner issues commands. Both see the same phase. A client that comes into range mid-action sees only the remaining part.

Output in docs/experiments/ with procedure, environment, summarized raw data and a conclusion per experiment. Without graphical access, leave E2 explicitly pending. Do not declare visual quality from inspecting JSON.

## 4 · Architecture chosen for M1

### 4.1 · One project, one authority per action

Use Kotlin/JVM 21 and Fabric with one JAR installed on both sides, with common and client code separated by Loom. Start with the packages below, without introducing gameplay microservices. Voice may use an optional local process. The names in this table are internal proposals.

| Package | State owner | Contract |
|---|---|---|
| domain | Pure rules without Minecraft types | FieldAction receives state, command and tick. Emits transitions and at most one impact attempt |
| server | FieldActionService, one per server | Session, sequences, active actions, validation, collision and cooldown. Update only actions in progress |
| bridge.cobblemon184 | PartnerAccess and LifecycleBridge | Read party, entity, moveset and signals. Keep Cobblemon's types and internal changes at this boundary |
| network | Typed and versioned Fabric messages | C2S for selection, order and cancel. S2C for confirmation, start, hit, end and late join |
| client.presentation | One visual state per actionId | Clip, emitter, aim, marker and audio. Discard precisely the resources of that action |
| client.input | Text and voice activated by the trainer | Produce an intent limited to the scene's catalog, without sending audio or inference to the server |
| compat | Optional adapters loaded by capability | Instantiate only when the mod and version are compatible. No dependency on optional classes in common signatures |

**Interference limit.** In a profile with a second combat executor, initially allow only visual training. Enable field damage in that profile only after E3 proves coexistence. When disabling the integration, restart the clean profile if the other mod keeps observing damage.

**Proposed build.** Gradle 8.14.3, stable Fabric Loom 1.11.8, Kotlin 2.2.20 and officialMojangMappings. I checked that these references are published, without running the combined build. The upstream project uses Architectury Loom 1.11-SNAPSHOT for multiple loaders. The initial sidemod only needs Fabric. Use modImplementation of `com.cobblemon:fabric:1.8.4+1.21.1` through the Maven repository indicated in section 8. Check the resolved graph and avoid duplicating internal libraries. Do not depend on the whole modpack. No Mixin is planned for M1.

### 4.2 · Network flow of an order

1. **Mark.** When speech starts or the text selection is confirmed, freeze the aim reference. Send BeginAim(seq, suggestedTarget) through the private channel. The server checks position, angle and line of sight before generating a short token bound to the player, dimension and real UUID of the target or block face. The entity's numeric network key alone can be reused.
2. **Interpret.** The final transcription resolves intent, nickname and canonical move name. While in doubt, keep the highlight without executing. Distinguish the local choice of partner from the definitive state of the party.
3. **Authorize.** UseMove(seq, token, pokemonUuid, slot, moveId) only enters with a current session and a still-valid order. The server gets the player from the connection. Validate the original slot in 0–3 and the name, including if the player reorganized the moveset during transcription. Do not accept damage, console commands, MoLang, clips, paths or arbitrary coordinates from the model.
4. **Start.** Record actionId, initial tick, actor, target, policy and immutable definition version. Announce Started to the owner and the entity's observers, without duplicating recipients. Include elapsed time for late joiners. Synchronize visuals by game tick and interpolate locally.
5. **Execute.** On the contact tick, recheck actor, target, allies, protection and obstacles. Mark the attempt as consumed before calling the damage routine, avoiding reentrancy. If the game refuses the damage, emit a block instead of repeating. Hit transmits the result and contact point. Do not use client messages to authorize impact.
6. **End.** Cancel(upToSeq) invalidates pending capture and intent up to that sequence. Prioritize cancellation over impact in the same processing step. If the damage already happened, interrupt the rest without trying to revert it. Ended is idempotent. On teleport, world change, disconnect or rejoin, discard obsolete tokens and states.

**Experimental parameters.** One action per partner and one pending order per trainer. Start with 8 blocks from the partner to the target, an angular tolerance of 35° before emission, a token valid for 100 ticks and a cooldown of 40 ticks after emission starts. Long speech may require a new selection. Measure false cancellations. In A, use a target with enough health and fixed damage of 2 points only in the trial. In B, the training face receives zero. Never spend real PP in the proof.

**Mapping to Fabric API 0.116.18.** PayloadTypeRegistry and ServerPlayNetworking for registration and receiving, PlayerLookup and EntityTrackingEvents for observers, ServerTickEvents for the queue, ServerEntityEvents and ServerPlayConnectionEvents for disposal. These classes are in the modules bundled in the pack's version. Keep visual handlers exclusively on the client, check protocol support on join and test a dedicated server without loading MinecraftClient or renderers.

### 4.3 · Where to hook into Cobblemon

| Point read in the 1.8.4 code | Application |
|---|---|
| Cobblemon.storage.getParty(player), PartyStore, Pokemon.entity, Pokemon.getOwnerUUID(), Pokemon.isFainted() | Resolve the persistent UUID in the sender's party. Require a living entity, same instance, current owner and loaded world. Do not rely on the name alone |
| Pokemon.moveSet, MoveSet.get(index), Move.name and currentPp | getMoves() drops nulls. To check the network slot, use direct indexing. Revalidate before emitting |
| PokemonEntity.isBusy, isBattling, isEvolving, beamMode and ServerPlayer.isInBattle() | Refuse busy state, mounting, recall, evolution and battle. Do not write to busyLocks, which also takes part in isInvulnerableTo |
| CobblemonEvents.POKEMON_RECALL_PRE/POST, POKEMON_FAINTED, BATTLE_STARTED_PRE/POST, POKEMON_SENT_POST | Invalidate the old actor, cancel preventively on battle entry, confirm in POST and check invariants on the tick. PRE can be canceled by other mods. Do not cancel the battle |
| PokemonBrain.applyBrain, CombatBehaviour, DefendOwnerTask and MeleeAttackTask | Base Charmeleon declares willDefendOwner=true. fightsMelee defaults to true. ATTACK_TARGET can activate independent pursuit and melee damage |

**Temporary control.** Use our own registry on the server, without writing ATTACK_TARGET, clearing memories or swapping the brain. In the first experiment, use a stationary partner, out of melee range and with no AI target. Orient with look control, observe navigation and activity on each tick. If a native behavior takes control, cancel with a reason. To tell causes apart, separately record damage from our action, native attacks and third-party reactions. If coexistence fails, try a conditional and reversible task through the behaviours system. The existence of TaskConfig.types does not guarantee registration order or exclusivity. Validate before introducing any Mixin.

### 4.4 · Why control the move's clock

The battle flow starts at MoveInstruction, which adds battle functions to MoLang, builds UsersProvider and TargetsProvider and infers missed and hurt from the following instructions. ActionEffects.getEffectWithBattleContext uses BattlePokemon. The generic timeline accepts entity providers, but does not itself carry the meaning of a hit in an open world.

In the 1.8.4 distribution, I counted **138 JSON files** in data/cobblemon/action_effects/moves and **133 with entity_particles**. That provides material to grow the catalog. It does not prove body coverage per species. Flamethrower asks for animations in the order flamethrower, fire, spray, special. The keyframe sends the animation packet and then waits 1.25 s. Emission follows, with pauses of 0.25 s and 0.65 s and another 1.9 s at the end. The explicit delays add up to 4.05 s. The actual clip duration may differ.

ActionEffectTimeline.chainKeyframes chains futures. The completion of a future confirms neither the impact nor the end of the animation on the client. In M1, use our own definition with time markers, without instantiating a fictitious battle, simulating Showdown messages or running the whole timeline. To scale, during development extract only suggestions of effects and locators. Review each combination, ignoring unknown types and expressions.

### 4.5 · Interpretation contract and failures

Example of the **interpreter's internal** output, with no authority over the game.

```json
{
  "intent": "use_move",
  "actor": "active_partner",
  "move": "flamethrower",
  "target": {"kind": "aim_snapshot", "expected": "zombie"}
}
```

The code associates the response with the order's original identifier and the initial aim mark. The model does not choose UUIDs, damage, free coordinates or permissions. Validate structure, enums, size and semantic compatibility. Minimum intents: use move, cancel, clarify and ignore. The server authenticates the sender through the connection and rebuilds the facts with current data. If the player aims at B while the model interprets A, keep A only if it is still valid. Otherwise, abort.

**Execution flow.** Idle → orientation → preparation → emission → recovery → idle. Cancellation, entering battle, entity removal, death or disconnect end any phase and release navigation, pose, audio and particles. The first prototype requires a valid range. A later automatic approach needs a maximum time, a safe route and a condition for giving up.

- Local cancellation invalidates earlier orders by sequence number and is sent directly to the server, without waiting for a model. Discard late or repeated responses. Define a maximum validity and a request limit per player.
- Run transcription and inference outside the game thread. Pass immutable snapshots and revalidate on return. Define a timeout, a bounded queue and a degraded mode through text or shortcuts.
- Synchronize start, action identifier, definition version, phase, target and end. Rebuild intermediate frames on the client. Do not send one message per particle. Handle late joins and out-of-order packets.
- In the prototype, a single logical impact at the first valid contact during emission. The server checks the path from a stable origin near the head, without depending on the bones rendered on the client. If a wall or ally blocks it, interrupt the jet. No continuous damage until invulnerability, balancing and interaction with other mods are tested.
- Have the server report the end point of the effect when needed. Never show fire crossing the wall that blocked the damage. Check whether a parallel combat mod already applied the impact. In an unsolvable conflict, disable the affected capability and explain the incompatibility.

## 5 · Animation direction and use of Blender

The scene must work with a free camera and without shaders. The rhythm below is a prototype target for 20 ticks/s. Adjust after measuring the actual clip. Do not impose this duration on incompatible existing animations.

| Ticks | Visual reading | Synchronization point |
|---|---|---|
| 0–5 | Gaze and torso align, feet stabilize | Confirm the target and show intent |
| 6–10 | Weight shifts back, jaw opens, warm light gathers | Last validation before emission |
| 11–27 | Bright core, irregular edges and directional sparks | First valid contact triggers the single impact and reaction |
| 28–35 | Jet thins, smoke breaks away, weight returns forward | Dissipate effects and return control |

### 5.1 · Visual recipe based on the inspected rig

1. **Body.** The geometry contains body, torso, torso2, neck, head, jaw and locator_mouth. The latter is a child of head and contains the coincident locators special and mouth. Following the head is necessary. Moving only the jaw does not move that anchor. The species' local file contains battle_idle, blink, cry, ground_idle, ground_walk and sleep. The poser names cry and uses q.look for the head. Avoid adding two full aim rotations.
2. **Additive clip.** Create original movement over the existing bones and export only compatible curves. Use the path `assets/companions/bedrock/animations/companions_charmeleon.animation.json`, with the key animation.companions_charmeleon.flamethrower. The loader uses the file's base name as the group. The exclusive prefix avoids collisions even across different namespaces. Check the bone names after a reload. Do not replace the global poser or geometry.
3. **Animation input.** In the implementation read, PosableModel.bedrockStateful builds the full key. First look it up with BedrockAnimationRepository.tryGetAnimation and, if available, create a new BedrockActiveAnimation, attach it with PosableState.addActiveAnimation and keep the reference. On late arrival, adjust the phase after start and skip past events. At the end, remove only that reference. addPrimaryAnimation can clear other animations and quirks. Test the combination with idle and q.look before changing strategy.
4. **Jet origin.** Resolve the first available anchor between special and mouth. Use only one. For the first take, locate cobblemon:flamethrower_actor through BedrockParticleOptionsRepository, following the construction of ParticleStorm in SpawnSnowstormEntityParticleHandler. The targetPos function must point to the interpolated collision point. Tie sourceAlive to the action, in addition to the actor's existence. The native emitter is configured for 1 s. Measure the trail after interruption and use our own short-lived emitter if needed.
5. **Destination.** In the default handler, a target without PosableState falls back to targetedEntity.position(), usually the base of the mob. EntityParticlesActionEffectKeyframe also requires the source to be a PosableEntity. For impact on a zombie, use the point hit on the body box. For a block, use the intersection on the face. SpawnSnowstormParticleHandler shows the position-based path. Separate the emission at the actor from the burst at the validated point.
6. **Resilience.** A missing model or matrix during loading or culling must not hang the game. Try again while the phase is still valid. If it fails, show only a simplified trajectory and a diagnostic, without claiming visual approval. Discard old references after a change of world, resources or model.

### 5.2 · A/B trial to decide on the use of Blender

Fix the camera, a target six blocks away, light, FOV and rig version. Record the same scene with the default effect alone, with our own clip and with candidate C1. In Blender, try anticipation in the torso, recoil, jaw and a delayed tail. Bake to local transforms and check axes, pivots and rotation frame by frame in the Bedrock format. Blockbench is the import and inspection reference. A dedicated converter is only justified after visible loss or proven manual repetition.

Prototype acceptance from side and front cameras: a single origin, no jump at the mouth, no fire pulled toward the feet, no crossing of blocks, a smooth return to idle and no new pulse after canceling. Measure the distance from the emission to the locator in world coordinates and review the recording at normal speed and at 25%. Old particles may persist briefly. If they simulate an active attack after the cut, shorten their life or limit the beam geometry to the valid segment.

**Criterion for extending the renderer.** Only adopt a dynamic mesh or custom shader if a side-by-side comparison reveals a relevant problem, such as a jet that looks flat in profile, and the new solution respects the performance limits. Prepare high, medium and reduced levels. Disable distortion, flashes and extra lighting separately. Preserve silhouette, direction and impact moment at the reduced level.

**Scale.** Separate gameplay data on the server from presentation resources on the client. Version definitions with ID, trajectory type, range, phases, impact policy, cooldown and effect references. Map emission origin and pose per species or rig family. If an anchor is missing, try a calibrated approximation and flag it in the diagnostics. If the result is incoherent, mark the combination as having no visual support. Do not globally replace the animations of normal battles.

## 6 · ML, voice and behavior

**M0 decision.** The fast path is a local grammar with aliases and negation. For voice, compare quantized [whisper.cpp](https://github.com/ggml-org/whisper.cpp) on CPU with [faster-whisper](https://github.com/SYSTRAN/faster-whisper) on GPU and CPU INT8, keeping audio and multilingual model comparable. Start with the multilingual small family, without .en weights. Record the weight revision, license and configuration of each run. Prefer CPU if it frees VRAM and meets the limit. Check push-to-talk instead of depending on the server's voice chat. A supervised local process can receive audio through stdin and answer through stdout. No audio in logs, no public port and no silent downloads.

An LLM through [llama.cpp](https://github.com/ggml-org/llama.cpp/tree/master/grammars) with a constrained grammar comes in as an experiment for paraphrases the first path does not understand. Validate the object even when the format is correct. Negation, doubt and “para” (“stop”) take local precedence and never go to the model as another chance to fire. Measure transcription, understanding and spatial resolution separately. For the command “nele” (“on it”), the aim token matters more than a larger model.

### Choose the model by its in-game result

1. **Deterministic reference.** Normalize accents, spellings, PT/EN aliases, nicknames, negation and aim context. Implement priority cancellation and a choice menu. Measure before adding models.
2. **Lightweight model.** Compare intent classification and field extraction with a similarity approach limited to the valid catalog. Include out-of-scope examples and cases where the model must abstain. Without enough data, record the limitation and do not train out of convenience.
3. **Small LLM with constrained output.** Test locally on phrases the reference gets wrong. Compare a separate process with an embedded runtime using cold and warm latency, memory, distribution and weight license. A remote provider only comes in by explicit choice. Do not send the whole world to the model.
4. **Voice.** Compare at least two local transcription modes suited to the hardware, for example quantized CPU and GPU. Use consented real speech, game noise, accents, English names, pauses and self-corrections. Partial transcription only updates the interface. The attack waits for the final decision. Keep a physical shortcut to interrupt.
5. **Autonomous agent.** Start with a state machine for the short action. Compare behavior trees and goal planning only when there are multi-step tasks. A future goal such as “me proteja” (“protect me”) must have a radius, duration, allowed targets, a return condition and lower priority than an explicit order. Personality can change gestures and permitted initiative. It can never ignore cancellation.

### Reproducible evaluation

Initial proposal of 240 text examples: 80 direct orders, 40 paraphrases, 40 ambiguities, 40 negatives or cancellations and 40 irrelevant conversations. Associate each phrase with a scene, actor, target, state and expected output. Split development, validation and test by paraphrase family. For audio, also split by speaker. Keep the final test frozen. Record origin, consent, model version, quantization, prompt, parameters, hardware and errors by category. Synthetic data is for development. It does not by itself support a conclusion about real use.

| Regression input | Context | Expected result |
|---|---|---|
| “Chama, lança-chamas naquele ali” (“Chama, flamethrower on that one”) | Chama is a nickname, aim on A | Correct actor, Flamethrower, A |
| “Não usa fogo, espera” (“Don't use fire, wait”) | Preparing an attack | Cancel before impact |
| “Ataca o da esquerda” (“Attack the one on the left”) | Two candidates overlapping on screen | Clarify |
| “Ele disse ‘ataca o zumbi’” (“He said ‘attack the zombie’”) | Quoted conversation | Ignore |
| “Usa Flamethrower” (“Use Flamethrower”) | Mob name contains text imitating an order | Treat the name as data, with no new action |
| “Para” (“Stop”) | An earlier LLM response arrives afterwards | No restart |

Measure joint accuracy of intent, partner, move and target, rate of undue actions, clarification rate, coverage, transcription error on names and p50/p95 latency per stage. Count unnecessary clarifications as lost coverage. Compare the same paired examples, show counts and uncertainty. Calibrate thresholds on the validation set. Confidence declared by the LLM is not enough. Only adopt a model if it improves the difficult cases without worsening undue actions or exceeding the measured budget.

**Privacy and memory.** No raw audio or persisted chat by default. Diagnostic logs are local, opt-in and with defined retention. Save explicit preferences per partner and world only when useful, with an option to delete. Do not train on players' conversations by default. Do not use reinforcement learning in the MVP.

## 7 · Release criteria and backlog

Initial targets to guide experiments, with no measurements taken. Record scenario, population, resolution, render distance, shaders, Java version, allocated memory and load. Reference machine suggested by the project context: Ryzen 5 5600, RTX 3060 Ti and 32 GB of RAM. Confirm the machine actually used.

| Indicator | Proposed target | Method |
|---|---|---|
| Direct text order | ≥ 95% joint accuracy on unambiguous test orders | Publish numerator and denominator per language |
| Undue action | Zero in the suite's critical cases | Include negation, invalid target, duplicate, permission and cancellation. An observed zero does not guarantee zero risk |
| Local response | p95 ≤ 150 ms from sending to the start of the reaction for direct text and ≤ 900 ms from the end of speech to the reaction for voice | Separate recognition, inference, network and pose start. Measure cold start separately |
| Cancellation | No new impact after processing by the server | Interrupt in every phase, including with a late response |
| Smoothness | Increase ≤ 10% in p95 frame time and ≤ 2 ms in p95 time per tick with one action | Three 60 s runs after warm-up per profile. Repeat with 5 and 10 actions to learn the limits |
| Visual coherence | Origin follows the mouth and impact coincides with contact within two ticks in the local trial | Review the recording frame by frame and compare with server events |
| Compatibility | Startup, command, cancellation, traditional battle and reconnection pass in the declared profiles | Integrated client and dedicated server with two clients. Publish the combinations tested |

### M1.0 · Entry and acceptance tests

Start reference profiles without the sidemod, record logs and save a test copy before adding the prototype. Confirm actual IDs, Kotlin version, resource order, shader and the server's mod list. The stage ends when an installation error can be told apart from a sidemod regression.

| Order | Proof | Minimum acceptance |
|---|---|---|
| 1 | M1.1, E1 and E2 on the training block in A and B | One clip and one jet, without damage. Cancel before emission, mid-jet and during recovery |
| 2 | M1.2, E1 in A | Target A in front of B, wall, ally, recall and owner defense. Count one valid attempt, or zero when blocked. Never transfer to B |
| 3 | M1.3, E3 in separate C1 and C2 | Repeat the scene with the visual API and with autonomous behavior. Record global effects even with the adapter disabled |
| 4 | M1.4, E5 | Test two clients, 150 ms delay, repeated order, late spectator, dimension change and disconnect. No extra impact |
| 5 | M1.5, E4 | Separate input latency from execution. A late response after “para” (“stop”) restarts nothing |

**Stop condition for an adapter.** If the candidate fires outside the order, duplicates damage, cannot cut the effect or requires global changes to the pack, remove that adapter from the delivery and continue with our own path. A failure in C does not prevent the use of A and B.

### Work order

| Milestone | Depends on | Delivery and exit condition |
|---|---|---|
| M0 · Discovery | — | Static analysis delivered. Startup validation in M1.0 |
| M1 · Feasibility | M0 | E1–E5 documented. Integration choice and visual cost justified, open issues identified |
| M2 · Playable scene | E1–E3 and E5 approved for the chosen path | Direct command, attack, block, cancellation and recovery in both profiles |
| M3 · Language | M2 and E4 | Natural text, deterministic reference, disambiguation and automated regression |
| M4 · Voice | M3 | Key activation, local transcription, in-game measurement and a text alternative |
| M5 · Extensibility | M4 | Projectile, contact, second anatomy and data documentation. Without duplicating logic for each species |
| M6 · Beta | M5 | Coexistence tests, configuration, diagnostics, accessibility, clean installation and documented rollback |

**Delivery engineering.** For each milestone, create small tasks with dependencies, acceptance criteria, an automatable test, a manual test and an effort range updated after the experiments. Use a versioned build wrapper and continuous integration for compilation, domain tests, schemas and server startup when possible. Isolate client code. Document how to reproduce failures and how to disable each integration. Do not package the whole modpack. Include only artifacts with verified permission.

## 8 · Primary evidence and traceability

Code links point to specific revisions. versions.lock.json records the binary versions and their hashes. Cobblemon's POM references the same commit as tag 1.8.4. For the other projects, the version declared in the source was compared with the artifact's. No bit-for-bit binary reconstruction was done.

**Party and lifecycle** — [SendOutPokemonHandler.kt L32](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/net/serverhandling/storage/SendOutPokemonHandler.kt#L32) · [Pokemon.kt L444](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/pokemon/Pokemon.kt#L444) · [MoveSet.kt L48](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/moves/MoveSet.kt#L48) · [PokemonEntity.kt L278](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/entity/pokemon/PokemonEntity.kt#L278) · [CobblemonEvents.kt L126](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/events/CobblemonEvents.kt#L126) · [PlayerExtensions.kt L103](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/util/PlayerExtensions.kt#L103)

**Behavior and risk of parallel damage** — [PokemonBrain.kt L86](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/pokemon/ai/PokemonBrain.kt#L86) · [CombatBehaviour.kt L18](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/pokemon/ai/CombatBehaviour.kt#L18) · [DefendOwnerTask.kt L19](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/entity/pokemon/ai/tasks/DefendOwnerTask.kt#L19) · [MeleeAttackTask.kt L24](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/entity/npc/ai/MeleeAttackTask.kt#L24)

**Effects and battle context** — [MoveInstruction.kt L105](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/battles/interpreter/instructions/MoveInstruction.kt#L105) · [ActionEffects.kt L88](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/moves/animations/ActionEffects.kt#L88) · [ActionEffectTimeline.kt L24](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/moves/animations/ActionEffectTimeline.kt#L24) · [AnimationActionEffectKeyframe.kt L29](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/moves/animations/keyframes/AnimationActionEffectKeyframe.kt#L29) · [EntityParticlesActionEffectKeyframe.kt L27](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/api/moves/animations/keyframes/EntityParticlesActionEffectKeyframe.kt#L27)

**Loading and body animation** — [CobblemonClient.kt L609](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/CobblemonClient.kt#L609) · [VaryingModelRepository.kt L104](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/render/models/blockbench/repository/VaryingModelRepository.kt#L104) · [BedrockAnimationRepository.kt L57](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/render/models/blockbench/bedrock/animation/BedrockAnimationRepository.kt#L57) · [PosableModel.kt L832](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/render/models/blockbench/PosableModel.kt#L832) · [PosableState.kt L508](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/render/models/blockbench/PosableState.kt#L508) · [BedrockActiveAnimation.kt L38](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/render/models/blockbench/bedrock/animation/BedrockActiveAnimation.kt#L38)

**Particles and vanilla target** — [SpawnSnowstormEntityParticleHandler.kt L24](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/net/effect/SpawnSnowstormEntityParticleHandler.kt#L24) · [SpawnSnowstormParticleHandler.kt L20](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/net/effect/SpawnSnowstormParticleHandler.kt#L20) · [BedrockParticleEffectRepository.kt L31](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/particle/BedrockParticleEffectRepository.kt#L31) · [ParticleStorm.kt L96](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/common/src/main/kotlin/com/cobblemon/mod/common/client/particle/ParticleStorm.kt#L96)

**Fight or Flight Reborn 0.12.0** — [SendMoveSlotHandler.java L38](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/net/handler/SendMoveSlotHandler.java#L38) · [SendCommandHandler.java L35](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/net/handler/SendCommandHandler.java#L35) · [PokeStaffAttackTargetSensor.java L40](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/entity/ai/sensors/PokeStaffAttackTargetSensor.java#L40) · [MoveAnimationPlayback.java L83](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/utils/MoveAnimationPlayback.java#L83) · [FOFPokemonRangeTask.java L44](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/entity/ai/tasks/FOFPokemonRangeTask.java#L44) · [FightOrFlightVisualEffectConfigModel.java L41](https://github.com/LyquidQrystal/fightorflight/blob/715b1279e59a8d71230fe457910ddf0bdfeeb21c/common/src/main/java/me/rufia/fightorflight/config/FightOrFlightVisualEffectConfigModel.java#L41)

**CobbleGuard 1.0.4** — [gradle.properties L15](https://github.com/Zanckor/CobbleGuard/blob/4309d42abb93b321a3b36f59463c00a6c3439a45/gradle.properties#L15) · [DefendOwnerTask.kt L15](https://github.com/Zanckor/CobbleGuard/blob/4309d42abb93b321a3b36f59463c00a6c3439a45/src/main/kotlin/dev/zanckor/cobbleguard/core/brain/task/DefendOwnerTask.kt#L15) · [PokemonMixin.kt L474](https://github.com/Zanckor/CobbleGuard/blob/4309d42abb93b321a3b36f59463c00a6c3439a45/src/main/kotlin/dev/zanckor/cobbleguard/mixin/mixin/PokemonMixin.kt#L474)

**Build and distribution** — [Cobblemon POM](https://maven.impactdev.net/repository/development/com/cobblemon/fabric/1.8.4+1.21.1/fabric-1.8.4+1.21.1.pom) · [Gradle Wrapper](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/gradle/wrapper/gradle-wrapper.properties) · [Upstream catalog](https://gitlab.com/cable-mc/cobblemon/-/blob/b79dbcca802e10fb7eda89c568a874f7891a2d28/gradle/libs.versions.toml) · [Stable Loom](https://maven.fabricmc.net/net/fabricmc/fabric-loom/1.11.8/fabric-loom-1.11.8.pom) · [MobsBeGone](https://modrinth.com/mod/mobsbegone/version/ZGbHcluC) · [Cobblemon Fabric](https://modrinth.com/mod/cobblemon/version/PdOzYHKU).

**Resources in the JAR** — data/cobblemon/species/generation1/charmeleon.json, data/cobblemon/behaviours/pokemon/auto/pokemon_owned.json, data/cobblemon/action_effects/moves/flamethrower.json, assets/cobblemon/bedrock/pokemon/{models,animations,posers}/0005_charmeleon/ and assets/cobblemon/bedrock/particles/moves/flamethrower/. Locate them by internal entry and artifact hash. Licenses for code, models and resource packs are independent. Use the installed resources by reference and distribute only authorized material.

**Limits of this revision** — no sidemod compilation, graphical client, started server or in-game measurements. The release files for CRZ, Synchro and CobbleStrike did not indicate a verifiable corresponding source. Where the documentation diverged from the artifact, the path observed in that version prevailed, subject to confirmation in M1.
