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

const { previews } = await import('../src/data/mod.mjs');
const expected = previews.map(c => 'public/' + c.path);
assert.equal(new Set(expected).size, expected.length);
assert.deepEqual(files.filter(f => f.startsWith('public/previews/')).sort(), expected.sort());
let total = 0;
for (const { id, track, path } of previews) {
  assert.ok(!['golem.earthquake','lucario.aurasphere'].includes(id+'.'+track));
  const bytes = fs.statSync('public/' + path).size;
  assert.ok(bytes > 1500, path);
  total += bytes;
}
assert.ok(total <= 25000000);
assert.ok(fs.statSync('src/assets/logo-strip.webp').size < 30000);
console.log(previews.length, 'body previews,', total, 'bytes');

// Check the production routes as well as the asset registry. Multiple variants
// of the same phase must remain reachable in each language.
for (const locale of ['', 'pt-br/']) {
  for (const route of ['species','moves']) {
    const page = 'dist/' + locale + route + '/index.html';
    if (!fs.existsSync(page)) continue;
    const html = fs.readFileSync(page,'utf8');
    const links = [...html.matchAll(/href="[^"]*\/(previews\/[^"]+\.mp4)"/g)].map(m => m[1]);
    const required = previews.filter(c => route === 'species' || c.kind === 'attack');
    assert.deepEqual(links.sort(), required.map(c => c.path).sort(), page);
    assert.equal((html.match(/data-preview="game"/g) ?? []).length, route === 'species' ? 3 : 0);
    assert.ok(!/src="[^"]*\/previews\//.test(html), page);
  }
}
