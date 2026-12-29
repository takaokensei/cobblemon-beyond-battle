import sharp from 'sharp';
import { mkdir } from 'node:fs/promises';
import { join } from 'node:path';

const [, , dir, name, steps] = process.argv;
const size = 128;
const path = join(import.meta.dirname, '../public/partners');
await mkdir(path, { recursive: true });
const frames = Array.from({ length: steps ** 2 }, (_, i) => {
  const x = i % steps, y = Math.floor(i / steps);
  return { input: join(dir, `${name}-${y}-${x}.png`), left: x * size, top: y * size };
});
const create = { width: size * steps, height: size * steps, channels: 4, background: '#0000' };
await sharp({ create }).composite(frames).webp({ quality: 86, effort: 5 }).toFile(join(path, name + '.webp'));
if (name === 'charmander') {
  const logo = sharp(join(dir, 'logo.png')).trim({ threshold: 5 }).resize(248, 248, {
    fit: 'contain', background: '#0000',
  }).extend({ top: 4, bottom: 4, left: 4, right: 4, background: '#0000' });
  await logo.png().toFile(join(import.meta.dirname, '../src/assets/logo.png'));
  await logo.resize(96, 96, { fit: 'contain', background: '#0000' }).png().toFile(join(path, '../favicon.png'));
}
