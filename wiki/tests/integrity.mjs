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

const { previews, sharedBites, SHARED_BITE } = await import('../src/data/mod.mjs');
const battle=JSON.parse(fs.readFileSync('src/data/battle.json'));
const shared=new Set(sharedBites.flatMap(b=>b.moves));
const extra=Object.entries(battle).filter(([track])=>!shared.has(track)).map(([track,b])=>({path:'previews/'+b.id+'.glb',track}));
const bites=sharedBites.flatMap(b=>b.moves.map(track=>({path:b.path,track})));
const expected = [...new Set([...species, ...sharedBites].map(c => 'public/previews/' + c.id + '.glb'))];
assert.deepEqual(files.filter(f => f.startsWith('public/previews/')).sort(), expected.sort());
let total = 0;
for (const path of expected) {
  const bytes = fs.readFileSync(path);
  total += bytes.length;
  const doc = JSON.parse(bytes.toString('utf8',20,20+bytes.readUInt32LE(12)));
  assert.ok(!doc.images && !doc.textures && doc.asset.copyright.includes('CC BY-NC 3.0'),path);
  assert.ok(doc.extensionsRequired.includes('EXT_meshopt_compression'),path);
  const tracks = previews.filter(c=>'public/'+c.path===path).map(c=>c.track);
  if(sharedBites.some(b=>'public/'+b.path===path))tracks.push(SHARED_BITE);
  assert.deepEqual(doc.animations.map(a=>a.name).sort(),tracks.sort(),path);
  assert.ok(doc.animations.every(a=>a.channels.length && a.samplers.length),path);
}
// Each file loads alone, when somebody opens that partner.
assert.ok(total <= 55000000);
assert.ok(fs.statSync('src/assets/logo-strip.webp').size < 30000);
console.log(expected.length,'models,', previews.length, 'tracks,', total, 'bytes');

// Check the production routes as well as the asset registry. Multiple variants
// of the same phase must remain reachable in each language.
for (const locale of ['', 'pt-br/']) {
  for (const route of ['species','moves']) {
    const page = 'dist/' + locale + route + '/index.html';
    if (!fs.existsSync(page)) continue;
    const html = fs.readFileSync(page,'utf8');
    const links = [...html.matchAll(/href="[^"]*\/(previews\/[^"]+\.glb)"[^>]*data-track="([^"]+)"/g)].map(m => m[1]+'#'+m[2]);
    const required = previews.filter(c => route === 'species' || c.kind === 'attack');
    if(route==='moves')required.push(...extra,...bites);
    assert.deepEqual(links.sort(), required.map(c => c.path+'#'+c.track).sort(), page);
    assert.equal((html.match(/data-preview="game"/g) ?? []).length, route === 'species' ? 3 : 0);
    assert.ok(!/src="[^"]*\/previews\//.test(html), page);
  }
}

import { observations } from '../src/data/habits.mjs';
const habits = previews.filter(p => p.kind === 'habit');
assert.deepEqual(Object.keys(observations).sort(), habits.map(p => p.id).sort());
for (const locale of [0,1]) {
  const seen = new Set();
  for (const {id,track} of habits) {
    assert.deepEqual(Object.keys(observations[id]), [track]);
    const line = observations[id][track][locale]?.trim();
    assert.ok(line && !/placeholder|TODO|TBD|lorem ipsum/.test(line) && !seen.has(line), id);
    seen.add(line);
  }
}
console.log(habits.length, 'habits in both languages');

import effects from '../src/data/moves-index.json' with {type:'json'};
assert.deepEqual(Object.keys(effects).sort(),moves.map(m=>m.id).sort());
for(const locale of ['','pt-br/']){
  const html=fs.readFileSync('dist/'+locale+'moves/index.html','utf8');
  const keys=[...html.matchAll(/data-preview="study" data-track="([^"]+)"/g)].map(m=>m[1]);
  assert.deepEqual(keys.sort(),Object.keys(effects).filter(name=>effects[name].effectOnly).sort());
}
