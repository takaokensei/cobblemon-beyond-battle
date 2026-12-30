import { camp } from '../src/components/camp.js';
import { inside, waterY } from '../src/components/pond.js';
import { props } from '../src/components/props.js';
// Exercise the production mixer and effect anchors without a browser or game install.
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { bounds, frameCamera, orbit } from '../src/components/framing.js';
import { Box3, PerspectiveCamera, Group, MeshStandardMaterial, Vector3 } from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';
import { partners, phase } from '../src/components/partners.js';

const parser = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
const loader = {
  async loadAsync(url) {
    const bytes = await readFile(new URL(url));
    const asset = await parser.parseAsync(
      bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.length),
      '',
    );
    assert.ok(!asset.parser.json.images);
    return asset;
  },
};
const material = new MeshStandardMaterial({ vertexColors: true });
for (const name of [
  'moves',
  'home',
  'farm-team',
  'commands',
  'data-packs',
  'field-work',
  'help',
  'install',
  'life',
  'orders',
  'servers',
  'species',
  'voice',
]) {
  const url = new URL('../public/models/' + name + '.glb', import.meta.url);
  const { scene, animations } = await loader.loadAsync(url);
  const env = props(scene, animations);
  assert.equal(
    animations.length,
    { home: 2, life: 2, install: 1, voice: 5, 'field-work': 1, 'farm-team': 11 }[name] ?? 0,
  );
  for (const clip of animations) {
    assert.ok(Math.abs(clip.duration - 4) < 1e-4, clip.name);
    let changed = false;
    for (const track of clip.tracks) {
      const n = track.getValueSize(),
        values = track.values;
      for (let j = 0; j < n; j++)
        assert.ok(Math.abs(values[j] - values[values.length - n + j]) < 0.002, track.name);
      changed ||= values.some((x, i) => Math.abs(x - values[i % n]) > 0.005);
    }
    assert.ok(changed, clip.name + ' has no movement');
  }
  const stage = new Group();
  stage.add(scene);
  scene.position.set(1, -2, 3);
  scene.traverse((node) => {
    node.userData.p = node.position.clone();
    node.userData.s = node.scale.clone();
    node.userData.r = node.rotation.y;
  });
  const draw = await partners(scene, url.href, loader, material);
  const actors = scene.children.filter((child) => child.isGroup);
  assert.equal(
    actors.length,
    {
      moves: 1,
      home: 4,
      'farm-team': 2,
      commands: 1,
      'data-packs': 0,
      'field-work': 1,
      help: 1,
      install: 1,
      life: 3,
      orders: 1,
      servers: 3,
      species: 3,
      voice: 1,
    }[name],
  );
  env.sample(1.6);
  draw(1.6);
  const { middle, size, radius } = bounds(scene);
  scene.position.sub(middle);
  // Sample narrow and wide viewports, including the entire orbit and eight camera angles.
  const cameras = [288 / 232, 358 / 287, 736 / 392, 560 / 504, 3.5].map((aspect) => {
    const camera = new PerspectiveCamera(26, aspect, 0.1, 200);
    frameCamera(camera, size, radius, name === 'home');
    return camera;
  });
  const bird = scene.getObjectByName('fly_gust');
  const target = scene.getObjectByName('target_flame');
  const tip = scene.getObjectByName('locator_fire');
  let extent = 0;
  for (let i = 0; i < 40; i++) {
    const t = (i * Math.PI * 2) / (40 * 0.45);
    if (bird) orbit(bird, t, 0);
    env.sample(t);
    draw(t);
    for (let angle = 0; angle < 8; angle++) {
      stage.rotation.y = (angle * Math.PI) / 4;
      stage.updateMatrixWorld(true);
      const boxes = actors.map((actor) => new Box3().setFromObject(actor));
      if (tip)
        boxes.push(
          new Box3().setFromCenterAndSize(
            tip.getWorldPosition(new Vector3()).add(new Vector3(0, 0.18, 0)),
            new Vector3(0.5, 0.56, 0.5),
          ),
        );
      if (target)
        boxes.push(new Box3().setFromObject(target).expandByPoint(target.getWorldPosition(new Vector3())));
      const v = new Vector3();
      for (const box of boxes)
        for (let j = 0; j < 8; j++)
          for (const camera of cameras) {
            v.set(
              j & 1 ? box.min.x : box.max.x,
              j & 2 ? box.min.y : box.max.y,
              j & 4 ? box.min.z : box.max.z,
            ).project(camera);
            extent = Math.max(extent, Math.abs(v.x), Math.abs(v.y));
          }
    }
  }
  assert.ok(extent < 0.99, name + ' outside safe frame ' + extent);
  const poses = actors.map(() => new Set());
  const point = (id) => scene.getObjectByName(id).getWorldPosition(new Vector3());
  for (let i = 0; i < 240; i++) {
    stage.rotation.y = (2 * Math.PI * i) / 240;
    stage.scale.setScalar(1 + i / 480);
    if (name === 'moves') scene.getObjectByName('target_flame').position.z = Math.sin(i / 30) * 0.2;
    env.sample(i / 60);
    draw(i / 60);
    scene.updateMatrixWorld(true);
    actors.forEach((actor, j) => {
      const head = actor.getObjectByName('head');
      const position = actor.worldToLocal(head.getWorldPosition(new Vector3()));
      poses[j].add([...position, ...head.quaternion].map((x) => x.toFixed(6)).join());
    });
    if (name !== 'moves') continue;
    const { power, reach } = phase(i / 60);
    const jawBone = actors[0].getObjectByName('jaw');
    if (power) assert.ok(Math.abs(jawBone.quaternion.w) < 0.999, 'Jet emitted with closed jaw');
    if (phase(i / 60).open === 0) assert.ok(Math.abs(jawBone.quaternion.w) > 0.999);
    assert.ok(!scene.getObjectByName('flame_jet_1').visible);
    assert.equal(scene.getObjectByName('jet-start').visible, power > 0);
    assert.equal(scene.getObjectByName('flame_impact_0').visible, i >= 36 && i < 108);
    if (!power) continue;
    if (reach === 1)
      assert.ok(
        point('target_flame').distanceTo(
          scene.getObjectByName('jet-end').localToWorld(new Vector3(0, 0, 0.5)),
        ) < 0.02,
      );
    const jaw = point('locator_jaw_upper').lerp(point('locator_jaw_lower'), 0.5);
    const nozzle = scene.getObjectByName('jet-start').localToWorld(new Vector3(0, 0, -0.5));
    assert.ok(jaw.distanceTo(nozzle) < 0.02, 'Jet separated from the jaw at sample ' + i);
  }
  if (name === 'home') {
    const leaf = scene.getObjectByName('amber-leaf');
    const ring = scene.getObjectByName('wake-0');
    const second = scene.getObjectByName('wake-1');
    let reference;
    for (const fps of [24, 30, 60, 120]) {
      let active = false,
        count = 0,
        echo = 0,
        echoActive = false;
      for (let i = 0; i < 18 * fps; i++) {
        const t = i / fps;
        if (t < 4) draw.trigger(t);
        draw(t);
        if (ring.visible && !active) {
          assert.ok(t > 2.6 && t < 2.8);
          count++;
          reference ??= ring.position.clone();
          assert.ok(Math.abs(ring.position.x - reference.x) < 1e-6);
          assert.ok(Math.abs(ring.position.y - waterY(t) - 0.014) < 1e-6);
        }
        if (second.visible && !echoActive) {
          assert.ok(active);
          echo++;
        }
        active = ring.visible;
        echoActive = second.visible;
        if (active) {
          for (let a = 0; a < 6.29; a += 0.1)
            assert.ok(
              inside(
                ring.position.x + ring.scale.x * Math.cos(a),
                ring.position.z + ring.scale.x * Math.sin(a),
              ),
            );
          const frozen = leaf.position.clone();
          draw(t);
          assert.ok(frozen.equals(leaf.position));
        }
      }
      assert.equal(count, 1);
      assert.equal(echo, 1);
      assert.equal(leaf.visible, false);
    }
    draw.trigger(18);
    draw(21);
    assert.ok(ring.visible);

    // Test the same socket after turning the island and re-sampling a paused frame.
    const light = { intensity: 1 };
    const story = camp(scene, draw.cast, light);
    draw.direct = (name, actor, t) => story.pose(name, actor, 'fire', t);
    const sample = t => {
      story.restore();
      draw(t);
      light.intensity = 1;
      story.draw(t, t);
    };
    sample(1.4);
    assert.ok(light.intensity < .5);
    for (const angle of [0, .75, 2.5]) {
      stage.rotation.y = angle;
      sample(2.1);
      assert.ok(light.intensity > 1.5);
      const socket = id => draw.cast.get('charmander').getObjectByName(id).getWorldPosition(new Vector3());
      const jaw = socket('locator_jaw_upper').lerp(socket('locator_jaw_lower'), .5);
      assert.ok(point('camp-jet').distanceTo(jaw) < 1e-5);
    }
    sample(3);
    assert.ok(!scene.getObjectByName('camp-jet').visible);
    assert.ok(scene.getObjectByName('startle').visible);
    sample(4.5);
    assert.ok(!scene.getObjectByName('startle').visible);
    assert.equal(light.intensity, 1);
  }
  if (name === 'farm-team') {
    const drop = scene.getObjectByName('water-0');
    draw(3.6);
    const origin = drop.position.clone();
    draw(3.97);
    const middle = drop.position.clone();
    draw(4.34 - 1e-8);
    assert.ok(drop.position.distanceTo(scene.getObjectByName('sway_wheat_5').parent.position) < 1);
    const expected = origin.lerp(drop.position, 0.5);
    expected.y += 0.9;
    assert.ok(middle.distanceTo(expected) < 1e-5);
  }
  console.log(
    name,
    'distinct head poses across 240 samples',
    poses.map((set) => set.size),
  );
  for (const set of poses) assert.ok(set.size > 16);
}
