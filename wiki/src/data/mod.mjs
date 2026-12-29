// Reads the mod's own files, so that the tables always match the code on the same commit.
import fs from 'node:fs';
import path from 'node:path';
import types from './move-types.json' with { type: 'json' };

// Astro runs from the wiki folder.
const root = path.resolve(process.cwd(), '..');
const read = (file) => fs.readFileSync(path.join(root, file), 'utf8');
const resources = 'src/main/resources';
const animations = `${resources}/assets/companions/bedrock/animations`;

const catalog = read('src/main/kotlin/dev/companions/action/OfficialMoveCatalog.kt');
const custom = {
  flamethrower: ['Flamethrower', false],
  solarbeam: ['Solar Beam', false],
  surf: ['Surf', false],
  waterfall: ['Waterfall', false],
  hyperbeam: ['Hyper Beam', false],
};

const table = (name) => {
  const found = catalog.match(new RegExp(`const val ${name} = """([\\s\\S]*?)"""`));
  if (!found) throw new Error(`The move list ${name} was not found in OfficialMoveCatalog.kt`);
  return found[1].trim().split('\n').map((line) => line.trim().split('|'));
};

const clips = {};
const habits = [];
for (const file of fs.readdirSync(path.join(root, animations))) {
  const found = file.match(/^companions_(habit_)?(\w+)\.animation\.json$/);
  if (!found) continue;
  const names = Object.keys(JSON.parse(read(`${animations}/${file}`)).animations).map((name) => name.split('.').at(-1));
  if (found[1]) habits.push(found[2]);
  else clips[found[2]] = names;
}

const range = (id) => {
  const file = `${resources}/data/companions/companions/moves/${id}.json`;
  return JSON.parse(read(file)).maxRange;
};

export const moves = [
  ...Object.entries(custom).map(([id, [name]]) => ({ id, name, contact: false, range: range(id) })),
  ...table('RANGED').map(([id, name]) => ({ id, name, contact: false, range: 12 })),
  ...table('CONTACT').map(([id, name]) => ({ id, name, contact: true, range: 3.5 })),
]
  .map((move) => {
    if (!types[move.id]) throw new Error(`Add the type of ${move.id} to wiki/src/data/move-types.json`);
    return { ...move, type: types[move.id] };
  })
  .sort((a, b) => a.name.localeCompare(b.name));

const moveNames = Object.fromEntries(moves.map((move) => [move.id, move.name]));
const title = (name) => name[0].toUpperCase() + name.slice(1);

// Shared clips have names of body shapes, not of species. They have no charge pose or listed move of their own.
const shared = new Set(['body', 'dance', 'edge', 'flight', 'joy', 'mood', 'solar', 'surf', 'wake']);

export const species = [...new Set([...Object.keys(clips).filter((name) => !shared.has(name)), ...habits])]
  .sort()
  .map((id) => ({
    name: title(id),
    moves: (clips[id] ?? []).filter((clip) => moveNames[clip]).map((clip) => moveNames[clip]).sort(),
    charge: (clips[id] ?? []).some((clip) => clip.startsWith('hold')),
    habit: habits.includes(id),
    travel: (clips[id] ?? []).includes('takeoff') ? 'Flight' : (clips[id] ?? []).includes('gallop') ? 'Gallop' : '',
  }))
  .filter((one) => one.moves.length || one.charge || one.habit || one.travel);

const words = (id) => {
  const name = typeof id === 'string' ? id : id.id;
  const plain = name.replace(/^#?\w+:/, '').replaceAll('_', ' ');
  if (plain === 'air') return 'nothing';
  return name.startsWith('#') ? `any ${plain}` : plain;
};
const made = (to) => {
  const parts = to.components ?? {};
  const potion = parts['minecraft:potion_contents']?.potion?.replace('minecraft:', '').replaceAll('_', ' ');
  const spells = parts['minecraft:stored_enchantments']?.levels ?? parts['minecraft:enchantments']?.levels;
  let text = words(to);
  if (to.count > 1) text = `${to.count} × ${text}`;
  if (potion) text += ` of ${potion}`;
  if (spells) {
    const list = Object.entries(spells).map(([key, level]) => `${words(key)} ${level}`).join(', ');
    text += ` with ${list}`;
  }
  if (parts['minecraft:food']) text += ' (a better meal)';
  return text;
};

/** The item and block recipes of one type of field work. */
export function recipes(type) {
  const { steps } = JSON.parse(read(`${resources}/data/companions/companions/field_work/${type}.json`));
  return steps.flatMap((step) => {
    if (step.do === 'convert') {
      const note = [step.limit && `up to ${step.limit} at a time`, step.min_tier && 'needs a strong partner'];
      return [{ from: step.per > 1 ? `${step.per} × ${words(step.from)}` : words(step.from), to: made(step.to), on: 'Dropped items', note: note.filter(Boolean).join(', ') }];
    }
    if (step.do === 'replace') {
      return Object.entries(step.blocks).map(([from, to]) => ({ from: words(from), to: words(to), on: 'Blocks', note: '' }));
    }
    return [];
  });
}

export const boosts = (type) =>
  JSON.parse(read(`${resources}/data/companions/companions/field_work/${type}.json`)).boosts.map(words);

export const count = {
  moves: moves.length,
  attacks: species.filter((one) => one.moves.length).length,
  habits: habits.length,
  charge: species.filter((one) => one.charge).length,
};
