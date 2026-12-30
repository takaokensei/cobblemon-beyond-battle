import { AnimationMixer, MathUtils, Object3D, PointLight, Vector3 } from 'three';
import { pond } from './pond.js';
import { particles } from './particles.js';
// Original actors provide the placement and a fallback if a GLB fails to load.
const cast = {
  bob_ember: ['charmander', 1.48],
  bob_tide: ['squirtle', 1.46],
  bob_moss: ['bulbasaur', 1.55],
  fly_gust: ['pidgey', 1.08],
};

// Flamethrower uses 8 charge ticks, 24 emission ticks and a 4-tick flight.
export function phase(time) {
  const t = time % 4;
  return {
    open: t > 0.2 && t < 56 / 30,
    power: t > 0.4 && t <= 1.6,
    reach: MathUtils.clamp((t - 0.4) / 0.2, 0, 1),
    back: MathUtils.clamp((t - 1.6) / 0.2, 0, 1),
    impact: t >= 0.6 && t < 1.8,
  };
}
function fire(model, partner, actor, attack) {
  const { allocate: blocks, upload } = particles(
    model,
    [0xfff5b5, 0xffd441, 0xff9922, 0xff5b15],
    attack ? 29 : 5,
  );
  const tip = partner.getObjectByName('locator_fire');
  const upper = partner.getObjectByName('locator_jaw_upper');
  const lower = partner.getObjectByName('locator_jaw_lower');
  const target = model.getObjectByName('target_flame');
  const embers = [];
  model.traverse((node) => {
    if (/^flame_(jet|tail)_/.test(node.name)) node.visible = false;
    if (node.name.startsWith('flame_impact_')) embers.push(node);
  });
  const ignition = new PointLight(0xffb545, 0, 1.8);
  if (attack) model.add(ignition);
  const tail = blocks(5);
  const stream = blocks(attack ? 15 : 0);
  const sparks = blocks(attack ? 9 : 0);
  if (attack) {
    stream[0].name = 'jet-start';
    stream.at(-1).name = 'jet-end';
  }
  const light = new PointLight(0xff8532, 1, 2.5);
  model.add(light);
  const strike = new PointLight(0xff8532, 0, 2.5);
  if (attack) model.add(strike);
  const origin = new Vector3(),
    bottom = new Vector3(),
    end = new Vector3();
  const axis = new Vector3(0, 0, 1),
    direction = new Vector3();

  return (time) => {
    // All effects live in the island's coordinate system, even during a drag.
    model.worldToLocal(tip.getWorldPosition(origin));
    light.position.copy(origin);
    light.intensity = 0.8 + 0.15 * Math.sin(time * 11);
    tail.forEach((block, i) => {
      const wave = Math.sin(time * 11 - i * 0.8);
      block.position.copy(origin);
      block.position.y += 0.09 * i;
      block.position.x += 0.03 * i * wave;
      block.scale.setScalar((0.26 - i * 0.04) * (1 + wave * 0.16));
      block.rotation.y = time + i;
    });
    if (!attack) return upload();
    const { power, reach, impact, back } = phase(time);
    if (model.userData.hideEffects) {
      ignition.intensity = strike.intensity = 0;
      for (const part of [...stream, ...sparks, ...embers]) part.visible = false;
      return upload();
    }
    model.worldToLocal(target.getWorldPosition(end));
    strike.position.copy(end);
    strike.position.y += 0.35;
    strike.intensity = impact * (2 + 0.3 * Math.sin(time * 12));
    for (const ember of embers) {
      ember.visible = impact > 0;
      ember.scale.y = (0.85 + 0.15 * Math.sin(time * 13 + ember.id)) * impact;
    }
    ignition.intensity = power ? 1.7 : 0;
    upper.getWorldPosition(origin);
    lower.getWorldPosition(bottom);
    model.worldToLocal(origin.lerp(bottom, 0.5));
    ignition.position.lerpVectors(origin, end, 0.08);
    const front = reach;
    const t = time % 4;
    direction.subVectors(end, origin);
    const length = direction.length();
    direction.normalize();
    stream.forEach((block, i) => {
      const a = Math.max(back, i / stream.length),
        b = Math.min(front, (i + 1) / stream.length);
      block.visible = b > a;
      if (!block.visible) return;
      const pulse = Math.sin(time * 15 - i * 1.35);
      const width = (0.09 + 0.023 * i) * (1 + 0.2 * pulse);
      block.position.lerpVectors(origin, end, (a + b) / 2);
      const billow = i === 0 || i === stream.length - 1 ? 0 : Math.sin(Math.PI*(a+b)/2);
      block.position.y += billow*(.12+.06*pulse);
      block.position.x += billow*.06*Math.sin(time*11-i);
      block.scale.set(width, width*(1+.27*billow), length * (b - a) + 0.02);
      block.quaternion.setFromUnitVectors(axis, direction);
      block.rotateZ(i * 0.8 + time * 2);
    });
    sparks.forEach((spark, i) => {
      const elapsed = t - 0.6 - i * 0.042;
      spark.visible = elapsed >= 0 && elapsed < 1.32;
      const u = (elapsed % 0.44) / 0.44;
      spark.position.copy(end);
      spark.position.y += 2.7 * u * (1 - u);
      spark.position.x += u * 0.8 * Math.sin(i * 4);
      spark.position.z += u * 0.8 * Math.cos(i * 4);
      spark.scale.setScalar(0.11 * Math.max(0, Math.sin(Math.PI * u)));
      spark.rotation.z = time * 7 + i;
    });
    upload();
  };
}

function water(model, partner, pose) {
  const { allocate, upload } = particles(model, [0x66dcff], 30);
  const mouth = partner.getObjectByName('locator_mouth');
  const sample = new Vector3();
  const row = [5, 6, 7].map((n) => {
    const stalk = model.getObjectByName('sway_wheat_' + n);
    // Find the tallest ear in the compressed mesh, in island space.
    const hit = new Vector3();
    stalk.traverse((o) => {
      if (!o.isMesh) return;
      const vertices = o.geometry.attributes.position;
      for (let i = 0; i < vertices.count; i++) {
        model.worldToLocal(o.localToWorld(sample.fromBufferAttribute(vertices, i)));
        if (sample.y > hit.y) hit.copy(sample);
      }
    });
    const bend = new Object3D();
    bend.position.copy(stalk.position);
    stalk.parent.add(bend);
    bend.add(stalk);
    stalk.position.setScalar(0);
    return { stalk: bend, hit };
  });
  const drops = Array.from({ length: 15 }, (_, i) => {
    const [drop, splash] = allocate(2);
    drop.name = 'water-' + i;

    return { drop, splash, origin: new Vector3(), target: row[Math.floor(i / 5)], launch: -1 };
  });
  return (time) => {
    const cycle = Math.floor(time / 3.6) * 3.6;
    for (const { stalk } of row) stalk.rotation.set(0, 0, 0);
    let sampled = false;
    drops.forEach((state, i) => {
      const {
        drop,
        splash,
        origin,
        target: { hit, stalk },
      } = state;
      const launch = cycle + i * 0.132;
      const u = (time - launch) / 0.74;
      drop.visible = u >= 0 && u <= 1;
      if (drop.visible) {
        if (state.launch !== launch) {
          // Sample at emission even if a slow frame crossed several launches.
          pose(launch);
          model.worldToLocal(mouth.getWorldPosition(origin));
          state.launch = launch;
          sampled = true;
        }
        drop.position.lerpVectors(origin, hit, u);
        drop.position.y += 3.6 * u * (1 - u);
        const radius = (.115 + .016*Math.sin(i))*(1-.52*u);
        drop.scale.set(radius,radius*(1.6-u),radius);
        drop.position.x += .13*Math.sin(i*5)*u*(1-u);
        drop.rotation.z = i + time * 3;
      }
      const age = time - launch - 0.74;
      splash.visible = age >= 0 && age < 0.22;
      if (splash.visible) {
        const v = age / 0.22;
        splash.position.copy(hit);
        splash.position.x += 0.25 * v;
        splash.position.y += 0.68 * v * (1 - v);
        splash.scale.set(0.18, 0.07, 0.18).multiplyScalar(1 - v);
      }
      if (age >= 0 && age < 0.9) stalk.rotation.z -= 0.25 * Math.sin(16 * age) * Math.exp(-6 * age);
    });
    if (sampled) pose(time);
    upload();
  };
}

export async function partners(model, url, loader, material, versions = {}) {
  url = url.split('?')[0];
  const performers = [];
  const mixers = [];
  const castModels = new Map();
  const draw = (time) => performers.forEach((fn) => fn(time));
  await Promise.all(
    Object.entries(cast).map(async ([name, [species, size]]) => {
      const actor = model.getObjectByName(name);
      if (!actor) return;
      const attack = species === 'charmander' && url.endsWith('/moves.glb');
      const file = attack ? 'charmander-jet' : species;
      const path = new URL('../partners/' + file + '.glb', url);
      if (versions[file]) path.searchParams.set('v', versions[file]);
      const asset = await loader.loadAsync(path.href).catch(() => null);
      if (!asset) return;
      const partner = asset.scene;
      partner.traverse((node) => {
        if (!node.isMesh) return;
        node.material = material;
        node.castShadow = node.receiveShadow = true;
      });
      const mixer = new AnimationMixer(partner);
      mixers.push(mixer);
      mixer.clipAction(asset.animations[0]).play();
      partner.scale.setScalar(size);
      model.add(partner);
      castModels.set(species,partner);
      actor.visible = false;
      if (url.endsWith('/home.glb')) {
        if (species === 'squirtle') actor.userData.r = -2.31;
        if (species === 'bulbasaur') actor.position.x -= 0.51;
      }
      const photo = url.endsWith('/life.glb');
      const settle = species === 'bulbasaur' ? 1.3 : species === 'squirtle' ? 1.85 : 2.2;
      const pose = (time) => {
        let sample = time + (attack ? 0 : size * 13);
        if (photo) {
          const t = time % 8;
          const hold =
            MathUtils.smoothstep(t, settle - 0.65, settle) * (1 - MathUtils.smoothstep(t, 3.55, 4.3));
          sample = MathUtils.lerp(sample, time - t + settle + size * 13, hold);
          partner.rotation.y += 0.42 * (1 - hold);
        }
        if (species === 'pidgey') {
          sample = time + 0.28 * Math.sin(time * 3);
          partner.rotation.z = 0.22 * Math.sin(time * 1.16);
        }
        mixer.setTime(sample);
      };
      let effect;
      if (species === 'charmander') effect = fire(model, partner, actor, attack);
      if (species === 'squirtle' && url.endsWith('/home.glb')) {
        effect = pond(model, partner);
        draw.trigger = effect.trigger;
      }
      if (species === 'squirtle' && url.endsWith('/farm-team.glb')) effect = water(model, partner, pose);
      if (url.endsWith('/install.glb')) actor.userData.r = 1.88;
      if (url.endsWith('/life.glb')) {
        const camera = model.getObjectByName('camera');
        actor.userData.r = Math.atan2(
          actor.position.z - camera.position.z,
          camera.position.x - actor.position.x,
        );
      }
      const focus = url.endsWith('/voice.glb')
        ? model.getObjectByName('microphone')
        : url.endsWith('/install.glb')
          ? model.getObjectByName('hover_gift')
          : null;
      const bars = model.children.filter((o) => o.name.startsWith('flame_sound'));
      performers.push((time) => {
        partner.position.copy(actor.position);
        partner.rotation.y = (species === 'pidgey' ? actor.rotation.y : actor.userData.r) - Math.PI / 2;
        effect?.restore?.();
        pose(time);
        if (focus) {
          const pulse = bars.length
            ? Math.min(1, Math.max(...bars.map((bar) => bar.scale.y / bar.userData.s.y)) - 0.3)
            : Math.min(1, Math.max(0, (focus.position.y - 1.48) * 1.6));
          const aim =
            Math.atan2(actor.position.z - focus.position.z, focus.position.x - actor.position.x) -
            Math.PI / 2;
          const delta = aim - partner.rotation.y;
          partner.rotation.y += Math.atan2(Math.sin(delta), Math.cos(delta)) * (0.35 + 0.65 * pulse);
        }

        draw.direct?.(species, partner, time);
        effect?.(time);
      });
    }),
  );
  draw.cast = castModels;
  draw.dispose = () => {
    for (const mixer of mixers) {
      mixer.stopAllAction();
      mixer.uncacheRoot(mixer.getRoot());
    }
  };
  return draw;
}
