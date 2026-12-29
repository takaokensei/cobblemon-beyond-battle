import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
const cache = new Map();
export function asset(path) {
  if (!cache.has(path)) {
    const data = readFileSync('public/' + path);
    cache.set(path, {
      rev: createHash('sha256').update(data).digest('hex').slice(0, 12),
      nodes: path.endsWith('.glb')
        ? JSON.parse(data.toString('utf8', 20, 20 + data.readUInt32LE(12))).nodes.map((n) => n.name)
        : [],
    });
  }
  return cache.get(path);
}
export function manifest(name) {
  const file = 'models/' + name + '.glb';
  const { nodes, rev } = asset(file);
  const cast = {
    bob_ember: name === 'moves' ? 'charmander-jet' : 'charmander',
    bob_tide: 'squirtle',
    bob_moss: 'bulbasaur',
    fly_gust: 'pidgey',
  };
  return {
    file,
    rev,
    actors: Object.fromEntries(
      Object.entries(cast)
        .filter(([key]) => nodes.includes(key))
        .map(([, actor]) => [actor, asset('partners/' + actor + '.glb').rev]),
    ),
  };
}
