// Repack existing web assets only. Never read a game JAR or raw model here.
import { execFileSync } from 'node:child_process';
import { readFileSync, readdirSync, writeFileSync, mkdirSync } from 'node:fs';
import { join, resolve } from 'node:path';
import assert from 'node:assert/strict';

const [source, output] = process.argv.slice(2);
assert(source && output && resolve(source) !== resolve(output), 'Pass separate input and output folders');
mkdirSync(output, { recursive: true });
function decode(bytes) {
  const end = 20 + bytes.readUInt32LE(12);
  return [JSON.parse(bytes.toString('utf8', 20, end)), bytes.subarray(end)];
}
for (const file of readdirSync(source).filter((f) => f.endsWith('.glb'))) {
  const path = join(source, file),
    destination = join(output, file);
  const [original] = decode(readFileSync(path));
  assert(original.asset.copyright && !original.extensionsUsed?.includes('EXT_meshopt_compression'));
  execFileSync(process.env.GLTFPACK || 'gltfpack', [
    '-i',
    path,
    '-o',
    destination,
    '-cc',
    '-kn',
    '-km',
    '-kv',
    '-vc',
    '10',
    '-vp',
    '14',
    '-af',
    '30',
  ]);
  const buffer = readFileSync(destination);
  const [packed, bin] = decode(buffer);
  packed.asset.copyright = original.asset.copyright;
  const channels = (g) =>
    g.animations
      .flatMap((a) => a.channels.map(({ target }) => g.nodes[target.node].name + '.' + target.path))
      .sort();
  assert.deepEqual(channels(packed), channels(original));
  for (const { name } of original.nodes.filter((n) => n.name?.startsWith('locator_')))
    assert(
      packed.nodes.some((n) => n.name === name),
      file + ' lost ' + name,
    );
  assert(!packed.images);
  const json = Buffer.from(JSON.stringify(packed));
  const padding = Buffer.alloc((4 - (json.length % 4)) % 4, 32);
  const bytes = Buffer.concat([buffer.subarray(0, 20), json, padding, bin]);
  bytes.writeUInt32LE(bytes.length, 8);
  bytes.writeUInt32LE(json.length + padding.length, 12);
  writeFileSync(destination, bytes);
}
