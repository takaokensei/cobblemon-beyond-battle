// Exercise the production mixer and effect anchors without a browser or game install.
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { Group, MeshStandardMaterial, Vector3 } from 'three';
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
  const { scene } = await loader.loadAsync(url);
  const stage = new Group();
  stage.add(scene);
  scene.position.set(1, -2, 3);
  scene.traverse((node) => {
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
  const poses = actors.map(() => new Set());
  const point = (id) => scene.getObjectByName(id).getWorldPosition(new Vector3());
  for (let i = 0; i < 240; i++) {
    stage.rotation.y = (2 * Math.PI * i) / 240;
    stage.scale.setScalar(1 + i / 480);
    if (name === 'moves') scene.getObjectByName('target_flame').position.z = Math.sin(i / 30) * 0.2;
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
  console.log(
    name,
    'distinct head poses across 240 samples',
    poses.map((set) => set.size),
  );
  for (const set of poses) assert.ok(set.size > 16);
}
