const port = Number(process.env.WIKI_PORT || 4321);
import { chromium } from '@playwright/test';
import sharp from 'sharp';
import { readdirSync, mkdirSync } from 'node:fs';
const browser = await chromium.launch({
  executablePath: process.env.CHROME,
  args: ['--enable-unsafe-swiftshader'],
});
try {
  const page = await browser.newPage({ viewport: { width: 1200, height: 980 }, reducedMotion: 'reduce' });
  page.on('pageerror', (e) => console.error(e));
  mkdirSync('public/posters', { recursive: true });
  for (const theme of ['light','dark']) {
  await page.emulateMedia({colorScheme:theme});
  for (const file of readdirSync('public/models')) {
    const name = file.split('.')[0];
    if (process.argv[2] && name !== process.argv[2]) continue;
    await page.goto(`http://localhost:${port}/cobblemon-beyond-battle/` + (name === 'home' ? '' : name + '/'));
    await page.addStyleTag({
      content: `body * {visibility:hidden!important} html,body {background:transparent!important} .scene {position:fixed!important;left:0!important;top:0!important;width:960px!important;height:776px!important;border:0!important;z-index:100!important} .scene canvas {visibility:visible!important} .stage,.main-pane {overflow:visible!important}`,
    });
    if (await page.locator('[data-autoplay=false]').count()) await page.locator('[data-load]').evaluate(b=>b.click());
    await page.waitForSelector('.scene.ready', { state: 'attached', timeout: 15000 });
    const png = await page.screenshot({ omitBackground: true, clip: { x: 0, y: 0, width: 960, height: 720 } });
    await sharp(png)
      .webp({ quality: 90 })
      .toFile('public/posters/' + name + (theme==='dark'?'-night':'') + '.webp');
    console.log(name, (await sharp(png).stats()).channels[3]?.max);
    if (name === 'home' && theme==='light')
      await sharp(png)
        .resize(1200, 630, { fit: 'contain', background: '#173945' })
        .flatten({ background: '#173945' })
        .jpeg({ quality: 90 })
        .toFile('public/share.jpg');
  }
  }
} finally {
  await browser.close();
}
