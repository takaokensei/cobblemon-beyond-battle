# Preview exceptions by move

Regenerate with `node models/audit.mjs`. Flags are conservative. They identify authored features that can differ from Minecraft, even if a particular emitter is hidden. A blank audio index is not evidence of intentional silence.

| Move | Remaining approximations | Unindexed sound |
|---|---|---|
| absorb | per-particle children, one cycle, potential cap |  |
| acid | scene lighting, potential cap, flat floor collision |  |
| acidspray | per-particle children, scene lighting, flat floor collision, potential cap |  |
| aerialace | potential cap, camera-facing sprite |  |
| amnesia | potential cap, per-particle children | No matching registered move sample and verified trigger |
| aurorabeam | camera-facing sprite, potential cap, flat floor collision |  |
| bite | one cycle, flat floor collision |  |
| blizzard | flat floor collision, potential cap |  |
| bodyslam | camera-facing sprite |  |
| bubble | per-particle children, flat floor collision, potential cap |  |
| bubblebeam | potential cap, per-particle children |  |
| bulldoze | per-particle children, flat floor collision, potential cap |  |
| bulletpunch | per-particle children |  |
| closecombat | per-particle children, camera-facing sprite, potential cap |  |
| confusion | one cycle, camera-facing sprite, potential cap |  |
| cottonguard | per-particle children, potential cap |  |
| crunch | one cycle, flat floor collision |  |
| disarmingvoice | camera-facing sprite, potential cap |  |
| doubleteam | camera-facing sprite, potential cap |  |
| dracometeor | per-particle children, potential cap, scene lighting, camera-facing sprite |  |
| dragonbreath | flat floor collision, potential cap, one cycle |  |
| dragonclaw | camera-facing sprite, potential cap, per-particle children, scene lighting |  |
| dragonrage | potential cap, flat floor collision, camera-facing sprite, expression: (v.entity_height*(0.7-(v.particle_random_4*0.15)))*math.clamp(v.entity_scale,0.5,1)) | No matching registered move sample and verified trigger |
| drainpunch | per-particle children, one cycle, flat floor collision, potential cap, camera-facing sprite |  |
| eggbomb | per-particle children, scene lighting, flat floor collision |  |
| ember | flat floor collision, potential cap |  |
| eruption | potential cap, per-particle children, flat floor collision, scene lighting |  |
| fairywind | per-particle children, flat floor collision, potential cap |  |
| fireblast | per-particle children, potential cap, flat floor collision |  |
| firefang | flat floor collision, potential cap, one cycle |  |
| firepunch | flat floor collision, potential cap, one cycle, per-particle children |  |
| firespin | potential cap, flat floor collision, per-particle children |  |
| flameburst | potential cap, per-particle children, flat floor collision | No matching registered move sample and verified trigger |
| flamecharge | per-particle children, potential cap, expression: (v.entity_height*(0.5-(v.particle_random_4*0.15)))*math.clamp(v.entity_scale,0.7,1)), expression: -0.05+(v.particle_random_1*0.25)+(v.particle_age*((math.clamp(q.entity_height*2.5,1.5,5))*(v.particle_random_4+0.5)))+(v.particle_random_2*0.5)), expression: -0.05+(v.particle_random_1*0.25)+(v.particle_age*math.clamp(q.entity_height*2,1.5,5))+(v.particle_random_2*0.25)), flat floor collision, expression: (v.entity_height*(0.7-(v.particle_random_4*0.15)))*math.clamp(v.entity_scale,0.5,1)) |  |
| flamewheel | potential cap, per-particle children, expression: (v.entity_height*(0.75-(v.particle_random_4*0.15)))*math.clamp(v.entity_scale,0.5,1)), flat floor collision, expression: (v.entity_height*(0.7-(v.particle_random_4*0.15)))*math.clamp(v.entity_scale,0.5,1)) |  |
| frostbreath | flat floor collision, potential cap | No matching registered move sample and verified trigger |
| frustration | flat floor collision, scene lighting | No matching registered move sample and verified trigger |
| gigadrain | per-particle children, one cycle, potential cap |  |
| growl |  | Target recoil only. No indexed move cue. |
| gust | flat floor collision, scene lighting, potential cap |  |
| haze | flat floor collision, one cycle, potential cap |  |
| hornattack | scene lighting, camera-facing sprite |  |
| horndrill | potential cap, camera-facing sprite, flat floor collision |  |
| hydropump | scene lighting, potential cap, camera-facing sprite, flat floor collision |  |
| hyperbeam |  | No matching registered move sample and verified trigger |
| hyperfang | one cycle, flat floor collision |  |
| hypnosis | one cycle, camera-facing sprite, potential cap | No matching registered move sample and verified trigger |
| icebeam | camera-facing sprite, potential cap, flat floor collision, scene lighting |  |
| icefang | flat floor collision, scene lighting, one cycle |  |
| icepunch | flat floor collision, potential cap, one cycle, scene lighting |  |
| iceshard | per-particle children, flat floor collision, scene lighting, potential cap | Numbered samples. Child launch timing unresolved. |
| icywind | flat floor collision, scene lighting, potential cap |  |
| infestation | kill plane, potential cap, camera-facing sprite, one cycle |  |
| kinesis | one cycle, potential cap |  |
| lavaplume | potential cap, per-particle children, flat floor collision |  |
| leafage | flat floor collision, scene lighting, potential cap | No matching registered move sample and verified trigger |
| leafstorm | potential cap, flat floor collision, camera-facing sprite |  |
| leechlife | per-particle children, one cycle |  |
| leechseed | per-particle children, scene lighting, potential cap |  |
| leer | one cycle | No matching registered move sample and verified trigger |
| lick | one cycle, flat floor collision, potential cap |  |
| lightscreen | camera-facing sprite, potential cap |  |
| magicalleaf | camera-facing sprite, flat floor collision, potential cap, per-particle children |  |
| megadrain | per-particle children, one cycle, potential cap |  |
| mist | flat floor collision, one cycle, potential cap |  |
| mudbomb | per-particle children, scene lighting, flat floor collision, potential cap |  |
| mudsport | flat floor collision, scene lighting, per-particle children, potential cap |  |
| mysticalfire | per-particle children, potential cap, flat floor collision | No matching registered move sample and verified trigger |
| nastyplot | potential cap, per-particle children | Numbered samples. No verified variant order. |
| nightshade | camera-facing sprite, flat floor collision, potential cap | No matching registered move sample and verified trigger |
| playrough | flat floor collision, scene lighting, potential cap |  |
| poisonfang | scene lighting, flat floor collision, one cycle |  |
| poisongas | scene lighting, potential cap, flat floor collision |  |
| poisonpowder | scene lighting, one cycle, potential cap |  |
| pound | scene lighting |  |
| powder | scene lighting, potential cap, expression: math.clamp((q.entity_radius*0.7)-(v.emitter_age*0.2),0.55,1.05)-(v.emitter_age*0.3),0.75,1.35) |  |
| powdersnow | potential cap |  |
| present | per-particle children, scene lighting | No matching registered move sample and verified trigger |
| protect | camera-facing sprite, potential cap |  |
| psybeam | camera-facing sprite, potential cap, flat floor collision |  |
| psychic | camera-facing sprite, one cycle, potential cap |  |
| pyroball | per-particle children, flat floor collision, potential cap | No matching registered move sample and verified trigger |
| quickattack | flat floor collision |  |
| ragepowder | scene lighting, one cycle, potential cap |  |
| razorleaf | scene lighting, camera-facing sprite, flat floor collision, potential cap, per-particle children |  |
| reflect | camera-facing sprite, potential cap | No matching registered move sample and verified trigger |
| return | scene lighting, potential cap, flat floor collision | No matching registered move sample and verified trigger |
| rockslide | per-particle children, flat floor collision, scene lighting, potential cap | No matching registered move sample and verified trigger |
| rockthrow | per-particle children, scene lighting, flat floor collision |  |
| sandattack | flat floor collision, scene lighting, one cycle, expression: -(q.entity_radius*0.7)) |  |
| scaryface | one cycle |  |
| scratch | per-particle children |  |
| seedbomb | per-particle children, scene lighting, potential cap |  |
| seismictoss | camera-facing sprite, potential cap, one cycle |  |
| shadowball | one cycle, potential cap, per-particle children |  |
| shadowclaw | potential cap, per-particle children, scene lighting |  |
| sing | one cycle, potential cap, camera-facing sprite |  |
| sleeppowder | scene lighting, one cycle, potential cap |  |
| sludge | scene lighting, potential cap, flat floor collision | No matching registered move sample and verified trigger |
| sludgebomb | per-particle children, scene lighting, flat floor collision, potential cap |  |
| smokescreen | scene lighting, potential cap, flat floor collision |  |
| solarbeam |  | No matching registered move sample and verified trigger |
| sonicboom | camera-facing sprite | No matching registered move sample and verified trigger |
| spore | scene lighting, camera-facing sprite, one cycle, potential cap |  |
| stomp | scene lighting, camera-facing sprite |  |
| stringshot | scene lighting, camera-facing sprite, potential cap, flat floor collision |  |
| stunspore | scene lighting, one cycle, potential cap |  |
| suckerpunch | camera-facing sprite, flat floor collision |  |
| superfang | one cycle, potential cap, flat floor collision |  |
| supersonic | camera-facing sprite, per-particle children | No matching registered move sample and verified trigger |
| surf |  | No matching registered move sample and verified trigger |
| swordsdance | per-particle children, camera-facing sprite |  |
| tackle | flat floor collision |  |
| tailwhip | camera-facing sprite, potential cap |  |
| thunder | flat floor collision, camera-facing sprite, scene lighting, potential cap, per-particle children |  |
| thunderbolt | camera-facing sprite, potential cap, flat floor collision, per-particle children |  |
| thunderfang | flat floor collision |  |
| thunderpunch | flat floor collision, potential cap, one cycle |  |
| thundershock | camera-facing sprite, potential cap, flat floor collision |  |
| thunderwave | camera-facing sprite, potential cap |  |
| toxic | scene lighting, potential cap | No matching registered move sample and verified trigger |
| waterfall |  | No matching registered move sample and verified trigger |
| watergun | scene lighting, potential cap, flat floor collision |  |
| waterpulse | per-particle children, scene lighting, camera-facing sprite, flat floor collision |  |
| watershuriken | per-particle children, camera-facing sprite | No matching registered move sample and verified trigger |
| watersport | flat floor collision, scene lighting, potential cap, per-particle children, camera-facing sprite |  |
| willowisp | per-particle children, flat floor collision, potential cap |  |
| withdraw | one cycle, scene lighting, potential cap |  |
