import { chromium } from '@playwright/test';
let failed = false;
const browser = await chromium.launch({ executablePath: process.env.CHROME });
const page = await browser.newPage({ reducedMotion: 'reduce' });
page.on('pageerror', (e) => {
  failed = true;
  console.error(e.message);
});
await page.addInitScript(() => localStorage.setItem('island.static', 'true'));
for (const [width, height] of [
  [1440, 900], [320, 568], [844, 390], [1920, 1080], [3440, 1440],
  [320, 740],
  [390, 844],
  [768, 1024],
  [820, 1000],
  [1024, 768],
]) {
  await page.setViewportSize({ width, height });
  console.log('Viewport', width, height);
  for (const path of [
    '',
    'install',
    'species',
    'moves',
    'commands',
    'field-work',
    'pt-br',
    'pt-br/help',
    'pt-br/moves',
    'pt-br/servers',
    'servers',
    'data-packs',
    'pt-br/data-packs',
    'pt-br/voice',
    'pt-br/orders',
    'pt-br/farm-team',
  ]) {
    await page.goto('http://localhost:4321/cobblemon-beyond-battle/' + (path ? path + '/' : ''));
    if (path.endsWith('moves') || path === 'species') {
      await page.locator('.finder input[type=search]').fill(path === 'species' ? 'Ampharos' : 'thunderbolt');
      await page.locator('.finder').scrollIntoViewIfNeeded();
    }
    const overflow = await page.evaluate(() =>
      [document.documentElement, ...document.querySelectorAll('table,.stage,.horizon,.scene,header.header,.finder')]
        .filter((e) => e.scrollWidth > e.clientWidth + 2)
        .map((e) => [e.className, e.scrollWidth, e.clientWidth]),
    );
    if (overflow.length) {
      failed = true;
      console.log(width, path, overflow);
    }
    if ([1440, 320, 390].includes(width)) {
      await page.screenshot({ path: '/tmp/' + width + (path.replace('/', '-') || 'home') + '.png' });
      if (width === 390 || width === 1440) {
        await page.addScriptTag({ path: 'node_modules/axe-core/axe.min.js' });
        const errors = await page.evaluate(async () =>
          (
            await window.axe.run({ runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa', 'best-practice'] } })
          ).violations.map((v) => [
            v.id,
            v.nodes.length,
            v.nodes[0].target,
            v.nodes[0].failureSummary.slice(0, 150),
          ]),
        );
        if (errors.length) {
          failed = true;
          console.log(width, path, JSON.stringify(errors));
        }
      }
    }
  }
}
await browser.close();
if (failed) process.exitCode = 1;
