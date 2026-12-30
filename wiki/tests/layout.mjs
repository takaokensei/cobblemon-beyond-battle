const port = Number(process.env.WIKI_PORT || 4321);
import { groups } from '../src/data/site.mjs';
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
  [320, 740], [360,800], [430,932],
  [390, 844],
  [768, 1024],
  [820, 1000],
  [1024, 768],
]) {
  await page.setViewportSize({ width, height });
  console.log('Viewport', width, height);
  for (const theme of [390, 1440].includes(width) ? ['light', 'dark'] : ['light']) {
    await page.emulateMedia({ colorScheme: theme });
    const routes = ['', ...groups.flatMap(group => group.items)];
    const paths = [...routes, ...routes.map(path => path ? 'pt-br/' + path : 'pt-br')];
    for (const path of [...paths, '404.html', 'pt-br/404']) {
      await page.goto(`http://localhost:${port}/cobblemon-beyond-battle/` + (path && path !== '404.html' ? path + '/' : path));
      const overflow = await page.evaluate(() =>
        [document.documentElement, ...document.querySelectorAll('table,.stage,.horizon,.scene,header.header,.finder')]
          .filter((e) => e.scrollWidth > e.clientWidth)
          .map((e) => [e.className, e.scrollWidth, e.clientWidth]),
      );
      if (overflow.length) {
        failed = true;
        console.log(width, theme, path, overflow);
      }
      if ([1440, 320, 390].includes(width)) {
        await page.screenshot({ path: (process.env.WIKI_SHOTS || '/tmp') + '/' + theme + width + (path.replace('/', '-') || 'home') + '.png' });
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
            console.log(width, theme, path, JSON.stringify(errors));
          }
        }
      }
    }
  }
}
await browser.close();
if (failed) process.exitCode = 1;
else console.log('Layout and axe checks passed');
