// Reads the mod's own files, so that the tables always match the code on the same commit.
import fs from 'node:fs';
import { validate } from './validate.mjs';
import path from 'node:path';
import types from './move-types.json' with { type: 'json' };

// Astro runs from the wiki folder.
const root = path.resolve(process.cwd(), '..');
const read = (file) => fs.readFileSync(path.join(root, file), 'utf8');
const resources = 'src/main/resources';
const animations = `${resources}/assets/companions/bedrock/animations`;

const catalog = read('src/main/kotlin/dev/companions/action/OfficialMoveCatalog.kt');
const registry = read('src/main/kotlin/dev/companions/action/MoveCatalog.kt');
const names = registry.match(/listOf\(([^)]+)\) \+ OfficialMoveCatalog.specs/)?.[1].split(', ');
const directory = `${resources}/data/companions/companions/moves`;
const files = fs.readdirSync(path.join(root, directory)).filter((f) => f.endsWith('.json'));
if (!names || files.length !== names.length) throw Error('MoveCatalog and move JSON files disagree');
const special = files.flatMap((file) => {
  const { id, mechanism, displayNamePtBr: alias, maxRange: range } = JSON.parse(read(directory + '/' + file));
  const key = names.find((key) => key.replaceAll('_', '').toLowerCase() === id);
  if (!key || file !== id + '.json' || !registry.includes('id = "' + id + '"'))
    throw Error('Orphan move ' + file);
  const defaults = registry.split('id = "' + id + '"')[1].split('id = "')[0];
  if (!defaults.includes('displayNamePtBr = "' + alias + '"'))
    throw Error('Move alias differs from MoveCatalog for ' + id);
  const expected = defaults.match(/mechanism = MoveMechanism\.(\w+)/)?.[1];
  if (expected && expected !== mechanism) throw Error('Move mechanism differs from MoveCatalog for ' + id);
  const name = key
    .toLowerCase()
    .split('_')
    .map((w) => w[0].toUpperCase() + w.slice(1))
    .join(' ');
  return mechanism === 'UTILITY' ? [] : [{ id, name, alias, range, contact: false }];
});
const [, close, far] = catalog.match(/maxRange = if \(contact\) ([\d.]+) else ([\d.]+)/) ?? [];
const status = new Set(
  'amnesia cottonguard doubleteam growl haze hypnosis kinesis leechseed leer lightscreen mist mudsport nastyplot poisongas poisonpowder powder protect ragepowder reflect sandattack scaryface sing sleeppowder smokescreen spore stringshot stunspore supersonic swordsdance tailwhip thunderwave toxic watersport willowisp withdraw'.split(
    ' ',
  ),
);

const table = (name) => {
  const found = catalog.match(new RegExp(`const val ${name} = """([\\s\\S]*?)"""`));
  if (!found) throw new Error(`The move list ${name} was not found in OfficialMoveCatalog.kt`);
  return found[1]
    .trim()
    .split('\n')
    .map((line) => line.trim().split('|'));
};

const bites = JSON.parse(read('wiki/src/data/bites.json'));
const sharedMoves = JSON.parse(read('wiki/src/data/shared-moves.json'));
const clips = {};
const habits = [];
for (const file of fs.readdirSync(path.join(root, animations))) {
  const found = file.match(/^companions_(habit_)?(\w+)\.animation\.json$/);
  if (!found) continue;
  const tracks = JSON.parse(read(`${animations}/${file}`)).animations;
  const names = Object.keys(tracks).map((name) => name.split('.').at(-1));
  if (found[1]) {
    const key = 'animation.companions_habit_' + found[2] + '.habit';
    const entry = tracks[key];
    if (!(entry?.animation_length > 0)) throw Error('Missing habit animation ' + key);
    habits.push(found[2]);
  } else clips[found[2]] = names;
}

const official = (key, contact) =>
  table(key).map((fields) => {
    if (fields.length !== 3) throw Error('Invalid ' + key + ' row ' + fields);
    const [id, name, alias] = fields;
    return { id, name, alias, contact, range: Number(contact ? close : far) };
  });
export const moves = validate([...special, ...official('RANGED', false), ...official('CONTACT', true)], types)
  .map((move) => ({ ...move, type: types[move.id], status: status.has(move.id) }))
  .sort((a, b) => a.name.localeCompare(b.name));

for (const id of status) if (!moves.some((move) => move.id === id)) throw Error('Orphan status move ' + id);
const moveNames = Object.fromEntries(moves.map((move) => [move.id, move.name]));
const title = (name) => name[0].toUpperCase() + name.slice(1);

// Shared clips have names of body shapes, not of species. They have no charge pose or listed move of their own.
const shared = new Set(['bite', 'body', 'breath', 'cast', 'dance', 'edge', 'flight', 'fling', 'joy', 'mood', 'ram', 'slam', 'solar', 'strike', 'surf', 'wake']);

// Two shipped body clips are not registered as field moves in this release.
// Keep them out of search and require review if another unmatched clip appears.
const dormant = new Set(['golem.earthquake', 'lucario.aurasphere']);
for (const [actor, tracks] of Object.entries(clips)) {
  if (shared.has(actor)) continue;
  for (const clip of tracks) {
    if (
      moveNames[clip] ||
      /^(hold.*|boost|brake|gallop|landing|release|release_flying|start|takeoff)$/.test(clip)
    )
      continue;
    if (!dormant.has(actor + '.' + clip)) throw Error('Unregistered animation ' + actor + '.' + clip);
  }
}

// Some bodies show the shared motion of a few moves in 3D. The file has the clip under the name of each move.
const own = new Set(Object.entries(clips).filter(([id, names]) => !shared.has(id) && names.some((name) => moveNames[name])).map(([id]) => id));
const fits = Object.entries(sharedMoves.shown).flatMap(([id, list]) => list.split(' ').map((move) => [id, move]));
for (const [id, move] of fits) {
  if (!sharedMoves.moves[move] || clips[id]?.includes(move)) throw Error('Invalid shared preview ' + id + '.' + move);
  clips[id] = [...(clips[id] ?? []), move];
}
/** The motion of a move that is the same performance on every body: its kind, and how many species use it. */
export const motion = (move) => sharedMoves.moves[move];
export const isShared = (id, move) => (sharedMoves.shown[id] ?? '').split(' ').includes(move);

export const species = [...new Set([...Object.keys(clips).filter((name) => !shared.has(name)), ...habits])]
  .sort()
  .map((id) => ({
    id,
    name: title(id),
    moves: (clips[id] ?? [])
      .filter((clip) => moveNames[clip])
      .map((clip) => moveNames[clip])
      .sort(),
    charge: (clips[id] ?? []).some((clip) => clip.startsWith('hold')),
    habit: habits.includes(id),
    travel: (clips[id] ?? []).includes('takeoff')
      ? 'Flight'
      : (clips[id] ?? []).includes('gallop')
        ? 'Gallop'
        : '',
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
    const list = Object.entries(spells)
      .map(([key, level]) => `${words(key)} ${level}`)
      .join(', ');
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
      return [
        {
          from: step.per > 1 ? `${step.per} × ${words(step.from)}` : words(step.from),
          to: made(step.to),
          on: 'Dropped items',
          note: note.filter(Boolean).join(', '),
        },
      ];
    }
    if (step.do === 'replace') {
      return Object.entries(step.blocks).map(([from, to]) => ({
        from: words(from),
        to: words(to),
        on: 'Blocks',
        note: '',
      }));
    }
    return [];
  });
}

export const boosts = (type) =>
  JSON.parse(read(`${resources}/data/companions/companions/field_work/${type}.json`)).boosts.map(words);

export const count = {
  moves: moves.length,
  attacks: own.size,
  habits: habits.length,
  charge: species.filter((one) => one.charge).length,
};

// One bite fitted to many bodies. A clip made for the species and the move plays instead where there is one.
const fitted = new Set(clips.bite);
export const sharedBites = Object.entries(bites)
  .map(([id, learned]) => ({
    id,
    name: title(id),
    moves: learned.split(' ').filter((move) => !clips[id]?.includes(move)),
    path: 'previews/' + id + '.glb',
  }))
  .filter((one) => one.moves.length)
  .sort((a, b) => a.name.localeCompare(b.name));
for (const id of fitted) if (!bites[id]) throw Error('No learner data for the bite of ' + id);
for (const { id, moves: learned } of sharedBites) {
  if (!fitted.has(id)) throw Error('Missing bite clip ' + id);
  for (const move of learned) if (!moveNames[move]) throw Error('Unknown bite ' + move);
}
/** Name of the shared clip inside the preview models. */
export const SHARED_BITE = 'shared_bite';

// One canonical key per active Bedrock track, shared by the renderer and both tables.
export const previews = species.flatMap(({id, habit}) =>
  [...(clips[id] ?? []), ...(habit ? ['habit'] : [])]
    .filter(track => !dormant.has(id + '.' + track))
    .map(track => ({
      id, track,
      kind: moveNames[track] ? 'attack' : track.startsWith('release') ? 'release' : track.startsWith('hold') ? 'charge' : track === 'habit' ? 'habit' : 'travel',
      path: 'previews/' + id + '.glb',
    }))
);
