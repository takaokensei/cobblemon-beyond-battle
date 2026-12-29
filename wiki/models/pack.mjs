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
