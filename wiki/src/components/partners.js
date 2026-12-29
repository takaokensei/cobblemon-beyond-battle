import {
  AnimationMixer,
  Box3,
  BoxGeometry,
  Mesh,
  MeshBasicMaterial,
  PointLight,
  RingGeometry,
  Vector3,
} from 'three';

// Original actors provide the placement and a fallback if a GLB fails to load.
const cast = {
  bob_ember: ['charmander', 1.48],
  bob_tide: ['squirtle', 1.46],
  bob_moss: ['bulbasaur', 1.55],
  fly_gust: ['pidgey', 1.08],
};

// Four-second loop shared with the baked clip. The jet arrives after the jaw opens.
const ramp = (x) => {
  const u = Math.min(1, Math.max(0, x));
  return u * u * (3 - 2 * u);
};
export function phase(time) {
  const t = time % 4;
  return {
    open: ramp((t - 0.35) / 0.4) * ramp((3.55 - t) / 0.45),
    reach: ramp((t - 0.75) / 0.32),
    power: ramp((t - 0.75) / 0.1) * ramp((3.1 - t) / 0.22),
    impact: ramp((t - 1.07) / 0.14) * ramp((3.45 - t) / 0.45),
  };
}
function fire(model, partner, actor, attack) {
  const cube = new BoxGeometry();
  const colors = [0xfff5b5, 0xffd441, 0xff9922, 0xff5b15].map(
    (color) => new MeshBasicMaterial({ color, toneMapped: false }),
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
  const blocks = (count) =>
    Array.from({ length: count }, (_, i) => {
      const block = new Mesh(cube, colors[Math.floor((i * colors.length) / count)]);
      model.add(block);
      return block;
    });
  const tail = blocks(5);
  const stream = blocks(attack ? 15 : 0);
  const sparks = blocks(attack ? 9 : 0);
  if (attack) {
    stream[0].name = 'jet-start';
    stream.at(-1).name = 'jet-end';
  }
  const light = new PointLight(0xff8532, 1, 2.5);
  model.add(light);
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
    if (!attack) return;
    const { power, reach, impact } = phase(time);
    model.worldToLocal(target.getWorldPosition(end));
    light.position.copy(end);
    light.position.y += 0.35;
    light.intensity = impact * (2 + 0.3 * Math.sin(time * 12));
    for (const ember of embers) {
      ember.visible = impact > 0;
      ember.scale.y = (0.85 + 0.15 * Math.sin(time * 13 + ember.id)) * impact;
    }
    for (const block of stream) block.visible = power > 0;
    for (const spark of sparks) spark.visible = power > 0;
    if (power === 0) return;
    upper.getWorldPosition(origin);
    lower.getWorldPosition(bottom);
    model.worldToLocal(origin.lerp(bottom, 0.5));
    end.lerpVectors(origin, end, reach);
    direction.subVectors(end, origin);
    const length = direction.length() / stream.length;
    direction.normalize();
    stream.forEach((block, i) => {
      const pulse = Math.sin(time * 12 - i * 1.3);
      const width = power * (0.085 + 0.022 * i * reach) * (1 + 0.18 * pulse);
      block.position.lerpVectors(origin, end, (i + 0.5) / stream.length);
      block.scale.set(width, width, length * (i === 0 || i === stream.length - 1 ? 1 : 1.12));
      block.quaternion.setFromUnitVectors(axis, direction);
      block.rotateZ(i * 0.8 + time * 2);
    });
    sparks.forEach((spark, i) => {
      const u = (time * 1.4 + i / sparks.length) % 1;
      spark.position.lerpVectors(origin, end, u);
      spark.position.y += Math.sin(Math.PI * u) * (0.22 + 0.1 * Math.sin(i * 2));
      spark.position.z += u * 0.35 * Math.cos(i * 4);
      spark.scale.setScalar(power * 0.11 * Math.sin(Math.PI * u));
      spark.rotation.z = time * 7 + i;
    });
  };
}

function water(model, partner, pond) {
  const cube = new BoxGeometry();
  const blue = new MeshBasicMaterial({ color: 0x87e5ff, toneMapped: false });
  if (pond) {
    const surface = model.getObjectByName('ripple_pond');
    const level = new Box3().setFromObject(surface).max;
    const height = model.worldToLocal(level).y - surface.position.y;
    const ripple = new Mesh(new RingGeometry(0.93, 1, 16), blue);
    ripple.rotation.x = -Math.PI / 2;
    model.add(ripple);
    blue.transparent = true;
    return (time) => {
      const u = (time * 0.5) % 1;
      ripple.position.copy(partner.position);
      ripple.position.y = surface.position.y + height + 0.014;
      ripple.scale.setScalar(0.37 + u * 0.46);
      blue.opacity = 0.8 * Math.sin(Math.PI * u);
    };
  }
  const mouth = partner.getObjectByName('locator_mouth');
  const stalk = model.getObjectByName('sway_wheat_5');
  const start = new Vector3(),
    crop = new Vector3();
  const drops = Array.from({ length: 12 }, () => {
    const drop = new Mesh(cube, blue);
    model.add(drop);
    return drop;
  });
  return (time) => {
    model.worldToLocal(mouth.getWorldPosition(start));
    const hit = 0.5 + 0.5 * Math.sin((time - 0.8) * Math.PI);
    stalk.rotation.z = -0.13 * hit;
    model.worldToLocal(stalk.getWorldPosition(crop));
    crop.y += 0.65;
    drops.forEach((drop, i) => {
      const u = (time * 1.25 + i / drops.length) % 1;

      drop.position.lerpVectors(start, crop, u);
      drop.position.y += 1.8 * u * (1 - u);
      drop.scale.setScalar((0.07 + 0.024 * Math.sin(i)) * (0.8 + 0.2 * Math.sin((time - u * 0.8) * Math.PI)));
      drop.rotation.z = i + time * 3;
    });
  };
}

export async function partners(model, url, loader, material, versions = {}) {
  url = url.split('?')[0];
  const performers = [];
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
      mixer.clipAction(asset.animations[0]).play();
      partner.scale.setScalar(size);
      model.add(partner);
      actor.visible = false;
      if (url.endsWith('/home.glb')) {
        if (species === 'squirtle') actor.userData.r = -1.55;
        if (species === 'bulbasaur') actor.position.x -= 1.15;
      }
      let effect;
      if (species === 'charmander') effect = fire(model, partner, actor, attack);
      if (species === 'squirtle' && /\/(home|farm-team)\.glb$/.test(url))
        effect = water(model, partner, url.endsWith('/home.glb'));
      if (url.endsWith('/install.glb')) actor.userData.r = 1.88;
      if (url.endsWith('/life.glb')) {
        const camera = model.getObjectByName('camera');
        actor.userData.r = Math.atan2(
          actor.position.z - camera.position.z,
          camera.position.x - actor.position.x,
        );
      }
      const jaw = partner.getObjectByName('jaw');
      const rest = jaw?.quaternion.clone().identity();
      const focus = url.endsWith('/voice.glb')
        ? model.getObjectByName('microphone')
        : url.endsWith('/install.glb')
          ? model.getObjectByName('hover_gift')
          : null;
      const bars = model.children.filter((o) => o.name.startsWith('flame_sound'));
      performers.push((time) => {
        partner.position.copy(actor.position);
        partner.rotation.y = (species === 'pidgey' ? actor.rotation.y : actor.userData.r) - Math.PI / 2;
        mixer.setTime(time);
        if (attack) {
          const { open } = phase(time);
          jaw.quaternion.slerp(rest, 1 - open);
          partner.rotation.x = -0.045 * Math.sin(Math.PI * Math.min(1, (time % 4) / 0.75));
        }
        if (focus) {
          const pulse = (1 + Math.sin(time * (bars.length ? 3 : 1.6))) * 0.5;
          const aim =
            Math.atan2(actor.position.z - focus.position.z, focus.position.x - actor.position.x) - Math.PI / 2;
          const delta = aim - partner.rotation.y;
          partner.rotation.y += Math.atan2(Math.sin(delta), Math.cos(delta)) * (0.35 + 0.65 * pulse);
          bars.forEach(
            (bar, i) =>
              (bar.scale.y = bar.userData.s.y * (0.45 + pulse * (0.8 + 0.2 * Math.sin(time * 8 + i)))),
          );
        }
        if (species === 'pidgey') partner.rotation.z = 0.14 * Math.sin(time * 1.7);
        effect?.(time);
      });
    }),
  );
  return (time) => performers.forEach((draw) => draw(time));
}
