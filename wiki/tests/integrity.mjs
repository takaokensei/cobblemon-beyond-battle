import assert from 'node:assert/strict';
import fs from 'node:fs';
import groups from '../models/credits.json' with { type: 'json' };
import { moves, species } from '../src/data/mod.mjs';
import { validate } from '../src/data/validate.mjs';
import { manifest } from '../src/data/assets.mjs';
const inventory = [];
for (const group of groups) {
  for (const field of ['author', 'version', 'license', 'source', 'changes']) assert.ok(group[field]);
  assert.ok(group.files.length);
  inventory.push(...group.files);
}
const files = ['public', 'src/assets', 'models'].flatMap((dir) =>
  fs
    .readdirSync(dir, { recursive: true })
    .filter((file) => /\.(webp|png|jpg|mp4|glb|svg|gif|jpeg|avif)$/i.test(file))
    .map((file) => dir + '/' + file),
);
assert.deepEqual(inventory.sort(), files.sort(), 'Asset inventory is out of date');
const used = new Set();
for (const file of fs.readdirSync('public/models')) {
  const name = file.split('.')[0];
  assert.ok(files.includes('public/posters/' + name + '.webp'), name);
  Object.keys(manifest(name).actors).forEach((actor) => used.add(actor + '.glb'));
}
assert.deepEqual([...used].sort(), fs.readdirSync('public/partners').sort());
const sample = moves.find((m) => m.id === 'flamethrower');
assert.equal(sample.range, 12);
assert.equal(sample.alias.toLowerCase(), 'lança-chamas');
assert.equal(species.find((s) => s.id === 'ampharos').charge, true);
const types = { flamethrower: 'Fire' };
assert.throws(() => validate([sample, sample], types), /Duplicate/);
assert.throws(() => validate([{ ...sample, alias: '' }], types), /fields/);
assert.throws(() => validate([{ ...sample, range: -1 }], types), /fields/);
assert.throws(() => validate([sample], {}), /type/);
assert.throws(() => validate([], types), /Orphan/);
console.log(files.length, 'credited assets,', moves.length, 'moves,', species.length, 'species');

assert.ok(fs.statSync('src/assets/logo.webp').size <= 12000, 'Navigation logo exceeds 12 KB');
if (fs.existsSync('dist/_astro')) {
  for (const chunk of fs.readdirSync('dist/_astro').filter(name => name.endsWith('.js'))) {
    assert.ok(fs.statSync('dist/_astro/' + chunk).size <= 450000, chunk + ' exceeds 450 KB');
  }
}
