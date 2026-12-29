import { chromium } from '@playwright/test';
import sharp from 'sharp';
import { mkdirSync } from 'node:fs';
mkdirSync('../build', { recursive: true });
const browser = await chromium.launch({
  executablePath: process.env.CHROME,
  args: ['--enable-unsafe-swiftshader'],
});
try {
  const page = await browser.newPage({ viewport: { width: 1440, height: 940 }, reducedMotion: 'reduce' });
  const base = 'http://localhost:4321/cobblemon-beyond-battle/';
  async function scene(path) {
    await page.goto(base + path);
    const figure = page.locator('.scene');
    await figure.scrollIntoViewIfNeeded();
    await page.waitForSelector('.scene.ready');
    return figure;
  }
  const home = await scene('');
  await page.evaluate(() => scrollTo(0, 0));
  const themes = [];
  for (const theme of ['light', 'dark']) {
    await page.emulateMedia({ colorScheme: theme });
    await page.evaluate((theme) => (document.documentElement.dataset.theme = theme), theme);
    const frame = await page.screenshot();
    themes.push({ input: frame, top: themes.length * 940, left: 0 });
  }
  const sheet = (width, height) => sharp({ create: { width, height, channels: 3, background: '#101c24' } });
  await sheet(1440, 1880).composite(themes).jpeg({ quality: 90 }).toFile('models/wiki-preview.jpg');
  const angles = [];
  for (let i = 0; i < 8; i++) {
    const frame = await home.screenshot();
    angles.push({
      input: await sharp(frame).resize(320).png().toBuffer(),
      top: Math.floor(i / 4) * 320,
      left: (i % 4) * 320,
    });
    await page.locator('[data-turn="1"]').click();
  }
  await sheet(1280, 640).composite(angles).jpeg().toFile('../build/wiki-angles.jpg');
  const panels = [];
  for (const path of ['moves/', 'farm-team/', 'species/']) {
    const figure = await scene(path);
    const frame = await figure.screenshot();
    panels.push({
      input: await sharp(frame).resize(640, 380, { fit: 'contain', background: '#101c24' }).png().toBuffer(),
      left: 0,
      top: panels.length * 380,
    });
  }
  await sheet(640, 1140).composite(panels).jpeg({ quality: 90 }).toFile('models/interaction.jpg');
} finally {
  await browser.close();
}
