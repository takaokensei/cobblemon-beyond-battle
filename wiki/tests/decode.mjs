import { readFileSync, readdirSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';
import { AnimationMixer, Vector3 } from 'three';
import assert from 'node:assert/strict';
const parser = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
await MeshoptDecoder.ready;
const directories = process.argv.slice(2);
assert.equal(directories.length, 2);
const files = readdirSync(directories[0]).filter((f) => f.endsWith('.glb'));
const groups = directories.map((dir) => files.map((f) => readFileSync(dir + '/' + f)));
async function decode(group) {
  return Promise.all(
    group.map((b) => parser.parseAsync(b.buffer.slice(b.byteOffset, b.byteOffset + b.length), '')),
  );
}
const timings = [[], []];
for (let i = 0; i < 14; i++) {
  for (const index of [i % 2, 1 - (i % 2)]) {
    const start = performance.now();
    await decode(groups[index]);
    if (i >= 2) timings[index].push(performance.now() - start);
  }
}
for (const [i, g] of groups.entries())
  console.log(
    directories[i],
    g.reduce((s, b) => s + b.length, 0),
    'bytes',
    g.reduce((s, b) => s + gzipSync(b, { level: 9 }).length, 0),
    'gzip',
    timings[i].sort((a, b) => a - b)[6].toFixed(2),
    'ms',
  );
const [original, packed] = await Promise.all(groups.map(decode));
for (const [i, a] of original.entries()) {
  const b = packed[i];
  const mixers = [a, b].map((asset) => {
    const mixer = new AnimationMixer(asset.scene);
    mixer.clipAction(asset.animations[0]).play();
    return mixer;
  });
  const pairs = [];
  a.scene.traverse((o) => {
    if (o.name === 'head' || o.name.startsWith('locator_')) pairs.push([o, b.scene.getObjectByName(o.name)]);
  });
  let error = 0;
  for (let frame = 0; frame < 120; frame++) {
    mixers.forEach((m) => m.setTime(frame / 30));
    for (const [l, r] of pairs)
      error = Math.max(error, l.getWorldPosition(new Vector3()).distanceTo(r.getWorldPosition(new Vector3())));
  }
  console.log(files[i], error);
  assert(error < 0.01);
}
