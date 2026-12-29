import { chromium } from '@playwright/test';
import assert from 'node:assert/strict';
const browser = await chromium.launch({
  executablePath: process.env.CHROME,
  args: ['--enable-unsafe-swiftshader'],
});
const base = 'http://localhost:4321/cobblemon-beyond-battle/';
try {
  for (const dpr of [1, 1.5, 2]) {
    const page = await browser.newPage({
      viewport: { width: 390, height: 844 },
      deviceScaleFactor: dpr,
      reducedMotion: 'reduce',
      colorScheme: 'dark',
    });
    await page.goto(base);
    await page.waitForSelector('.scene.ready');
    const sizes = await page
      .locator('canvas')
      .evaluate((c) => [c.clientWidth, c.clientHeight, c.width, c.height]);
    console.log(dpr, sizes);
    assert.ok(Math.abs(sizes[0] * dpr - sizes[2]) < 1 && Math.abs(sizes[1] * dpr - sizes[3]) < 1);
    await page.locator('.tools [popovertarget]').click();
    await page.locator('[data-save]').click();
    await page.goto(base + 'pt-br/species/');
    await page.locator('[name=q]').fill('Ampharos');
    await page.addStyleTag({ content: 'html {font-size:200%!important}' });
    const overflow = await page.locator('table.catalog').evaluate((t) => t.scrollWidth - t.clientWidth);
    assert.equal(overflow, 0);
    await page.close();
  }
} finally {
  await browser.close();
}
