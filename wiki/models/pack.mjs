import sharp from 'sharp';
import { join } from 'node:path';

const logo = sharp(process.argv[2]).trim({ threshold: 5 });
for (const [size, file] of [[248, '../src/assets/logo.png'], [96, '../public/favicon.png']]) {
  const background = '#0000';
  await logo.clone().resize(size, size, { fit: 'contain', background })
    .extend({ top: 4, bottom: 4, left: 4, right: 4, background })
    .png().toFile(join(import.meta.dirname, file));
}
