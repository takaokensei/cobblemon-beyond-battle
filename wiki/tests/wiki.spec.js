import { test, expect } from '@playwright/test';

test.describe('Guides', () => {
  test.beforeEach(async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('island.static', 'true'));
  });
  test('installation on a phone and recovery', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('install/');
    const link = page.locator('.compatibility .cta');
    await expect(link).toBeInViewport();
    await expect(link).toHaveAttribute('href', /github.com.*releases\/latest/);
    await page.goto('./');
    await page.locator('.all-guides summary').click();
    await expect(page.locator('.all-guides a')).toHaveCount(13);
    await page.keyboard.press('Escape');
    await expect(page.locator('.all-guides summary')).toBeFocused();
    const res = await page.goto('nested/unknown/');
    expect(res.status()).toBe(404);
    await expect(page.locator('main a[href$="/#guides"]').first()).toBeVisible();
    await expect(page.locator('site-search button[data-open-modal]')).toBeEnabled();
  });
  test('moves filter, empty state, history, alias', async ({ page }) => {
    await page.goto('moves/');
    const input = page.locator('.finder input');
    await input.fill('Thunderbolt');
    await expect(page.locator('output')).toHaveText('1 move');
    await page.locator('.finder select').selectOption('Fire');
    await expect(page.locator('output')).toContainText('Try another');
    await page.reload();
    await expect(input).toHaveValue('Thunderbolt');
    await page.locator('.finder button').click();
    await expect(page).toHaveURL(/moves\/$/);
    await input.fill(' Lança-chamas ');
    await expect(page.locator('tr[data-row]:visible')).toHaveCount(1);
    await page.locator('#move-flamethrower summary').click();
    await page.locator('#move-flamethrower a[data-preview]').first().click();
    await page.locator("dialog.preview [data-related]").click();
    await expect(page.locator('tr:target')).toBeInViewport();
    await page.goBack();
    await expect(input).toHaveValue(' Lança-chamas ');
  });
  test('mobile species and filters', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 740 });
    await page.goto('species/');
    await page.locator('.finder input[type=search]').fill(' AMPHAROS ');
    await page.locator('[name=charge]').check();
    await expect(page.locator('#species-ampharos')).toBeVisible();
    await expect(page.locator('#species-ampharos [data-label="Charge"] a')).toHaveText(['Yes','Release']);
    expect(await page.locator('.catalog').evaluate((t) => t.scrollWidth <= t.clientWidth)).toBeTruthy();
    await page.locator('[name=attack]').check();
    await expect(page.locator('output')).toContainText('0 species');
  });
  test('global search in Portuguese', async ({ page }) => {
    await page.goto('pt-br/');
    await page.keyboard.press('Control+k');
    const input = page.locator('site-search dialog input').first();
    await expect(input).toBeFocused();
    await input.fill('Lança-Chamas');
    await expect(page.locator('.entities a')).toHaveCount(1);
    await page.keyboard.press('Enter');
    await expect(page).toHaveURL(/pt-br\/moves\/#move-flamethrower/);
    await expect(page.locator('tr:target')).toBeInViewport();
    await page.keyboard.press('Control+k');
    await page.keyboard.press('Escape');
    await expect(page.locator('site-search dialog')).not.toBeVisible();
  });
  test('Portuguese and English recipe names lead to the same result', async ({ page }) => {
    await page.goto('pt-br/field-work/');
    const input = page.locator('.finder input');
    for (const term of ['teia de aranha', 'cobweb']) {
      await input.fill(term);
      await expect(page.locator('details[open] tr[data-row]:visible').first()).toContainText(
        'teia de aranha',
      );
    }
  });
  test('recipe output and restore', async ({ page }) => {
    await page.goto('field-work/');
    const first = page.locator('[data-recipe]').first();
    await first.locator('summary').click();
    await page.locator('.finder input').fill('cobweb');
    await expect(page.locator('details[open] tr[data-row]:visible').first()).toContainText('cobweb');
    await page.locator('.finder button').click();
    await expect(first).toHaveAttribute('open', '');
  });
  test('permissions & private diagnostics', async ({ page }) => {
    for (const path of ['servers', 'field-work', 'farm-team', 'help']) {
      await page.goto(path + '/');
      await expect(page.locator('aside.panel')).toContainText('work.disabledTypes');
    }
    await expect(page.locator('main')).toContainText('Voice language');
    await expect(page.locator('main')).toContainText('tokens');
  });
});
test('poster is available without JavaScript', async ({ browser, baseURL }) => {
  const page = await browser.newPage({ javaScriptEnabled: false });
  await page.goto(baseURL);
  expect(await page.locator('.scene img').evaluate((img) => img.naturalWidth)).toBe(960);
  await expect(page.locator('.tools')).toBeHidden();
  await page.close();
});
test('island failure, retry, WebGL recovery and fallback partner', async ({ page }) => {
  await page.route('**/models/home.glb*', (r) => r.abort());
  await page.goto('./');
  await expect(page.locator('.scene.failed picture img')).toBeVisible();
  const box = await page.locator('.scene').boundingBox();
  await page.unroute('**/models/home.glb*');
  await page.route('**/partners/squirtle.glb*', (r) => r.abort());
  await page.locator('[data-load]').click();
  await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
  expect((await page.locator('.scene').boundingBox()).height).toBe(box.height);
  await page
    .locator('canvas')
    .evaluate((c) => c.getContext('webgl2').getExtension('WEBGL_lose_context').loseContext());
  await expect(page.locator('.scene.failed')).toBeVisible();
  await page.locator('[data-load]').click();
  await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
});
test('rotate, pause, reduced motion, reload', async ({ page }) => {
  await page.goto('moves/');
  await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
  await page.locator('canvas').press('ArrowRight');
  await expect(page.locator('[data-pause]')).toBeHidden();
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await page.locator('[data-pause]').click();
  await page.reload();
  await expect(page.locator('[data-pause]')).toHaveAccessibleName('Resume', { timeout: 15000 });
});
for (const kind of ['bundle', 'WebGL'])
  test('static recovery without ' + kind, async ({ page }) => {
    if (kind === 'bundle') await page.route('**/_astro/scene.*.js', (r) => r.abort());
    else
      await page.addInitScript(() => {
        const get = HTMLCanvasElement.prototype.getContext;
        HTMLCanvasElement.prototype.getContext = function (type, ...args) {
          return type === 'webgl2' ? null : get.call(this, type, ...args);
        };
      });
    await page.goto('./');
    await expect(page.locator('.scene.failed [data-load]')).toBeVisible({ timeout: 12000 });
    expect(await page.locator('.scene img').evaluate((img) => img.naturalWidth)).toBe(960);
    if (kind === 'bundle') {
      await page.unroute('**/_astro/scene.*.js');
      await page.locator('[data-load]').click();
      await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
    }
  });
test('copy uses only executable commands', async ({ page, context }) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  await page.goto('commands/');
  await page.locator('.command-query input').fill('farm');
  await page.locator('[data-copy]:visible').click();
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe('/companionsfarm size 4');
});
test('native video pause survives scrolling and a motion change', async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem('island.static', 'true'));
  await page.goto('./');
  const clip = page.locator('video').first();
  await clip.scrollIntoViewIfNeeded();
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await expect.poll(() => clip.evaluate((v) => v.paused)).toBe(false);
  await clip.evaluate((v) => v.pause());
  await page.evaluate(() => scrollTo(0, 0));
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await clip.scrollIntoViewIfNeeded();
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await expect.poll(() => clip.evaluate((v) => v.paused)).toBe(true);
  expect(
    await page.locator('video').evaluateAll((list) => list.filter((v) => !v.paused).length),
  ).toBeLessThanOrEqual(1);
});

test('keyboard can switch between poster and 3D without accumulating WebGL contexts', async ({ page }) => {
  test.setTimeout(90000);
  await page.addInitScript(() => localStorage.setItem('island.static', 'true'));
  await page.goto('pt-br/install/');
  const load = page.getByRole('button', { name: 'Carregar 3D' });
  for (let i = 0; i < 10; i++) {
    await load.press('Enter');
    await expect(page.locator('[data-turn="-1"]')).toBeFocused({ timeout: 15000 });
    const previous = await page.locator('canvas').evaluateHandle((c) => c.getContext('webgl2'));
    await page.locator('.tools [popovertarget]').click();
    await page.locator('[data-save]').press('Enter');
    await expect(load).toBeFocused();
    await expect.poll(() => previous.evaluate((gl) => gl.isContextLost())).toBe(true);
    await previous.dispose();
  }
});

test('slow frames activate batching and keep the scene interactive', async ({ page }) => {
  const errors = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('console', (m) => {
    if (m.type() === 'error' && /shader|webgl/i.test(m.text())) errors.push(m.text());
  });
  await page.addInitScript(() => {
    const raf = window.requestAnimationFrame.bind(window);
    window.requestAnimationFrame = (callback) => raf((time) => callback(time * 4));
  });
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await page.goto('./');
  const canvas = page.locator('.scene.ready canvas');
  await expect(canvas).toHaveAttribute('data-stats', /"fast":true/, { timeout: 25000 });
  const stats = JSON.parse(await canvas.getAttribute('data-stats'));
  expect(await canvas.evaluate(c => c.width / c.clientWidth)).toBeGreaterThanOrEqual(1);
  expect(stats.calls).toBeLessThanOrEqual(25);
  expect(stats.triangles).toBeGreaterThan(20000);
  await page.locator('[data-pause]').click();
  const before = await canvas.screenshot();
  await page.locator('canvas').press('ArrowRight');
  expect(await canvas.screenshot()).not.toEqual(before);
  expect(errors).toEqual([]);
});

test('Portuguese species preview reuses a single player', async ({ page }) => {
  await page.goto('pt-br/species/?q=Lapras');
  await page.locator('#species-lapras .preview-link').click();
  const video = page.locator('dialog.preview video');
  await expect(video).toHaveAttribute('src', /clips\/surf.mp4$/);
  expect(await video.evaluate(v => v.paused)).toBe(true);
  await page.locator('[data-replay]').click();
  await page.keyboard.press('Escape');
  await expect.poll(() => video.evaluate((v) => v.paused)).toBe(true);
});
test('leaf control follows motion and pause settings', async ({ page }) => {
  await page.goto('./');
  await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
  const leaf = page.locator('[data-leaf]');
  await expect(leaf).toBeHidden();
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await page.locator('.tools [popovertarget]').click();
  await leaf.press('Enter');
  await page.locator('[data-pause]').click();
  await expect(leaf).toBeHidden();
});

test('landing menu, theme persistence and localized first orders', async ({ page }) => {
  await page.setViewportSize({width:320,height:568});
  await page.goto('pt-br/');
  await page.locator('#day').click();
  const theme = await page.locator('html').getAttribute('data-theme');
  await page.reload();
  await expect(page.locator('html')).toHaveAttribute('data-theme',theme);
  await page.locator('[popovertarget="atlas-menu"]').click();
  await expect(page.locator('#atlas-menu')).toContainText('Todos os guias');
  await page.keyboard.press('Escape');
  for (const [i,name] of ['flamethrower','farm','family-photo','wood'].entries()) {
    await page.locator('.choices a').nth(i).click();
    const clip = page.locator('.demo video');
    await expect(clip).toHaveAttribute('src',new RegExp(name+'\\.mp4$'));
    expect(await clip.evaluate(v => v.paused)).toBe(true);
  }
});

test('reference pages wait for an explicit 3D request', async ({page}) => {
  const requests = [];
  page.on('request', r => { if (r.url().includes('.glb')) requests.push(r.url()); });
  for (const route of ['install','commands','species','help','servers','data-packs']) {
    await page.goto(route+'/');
    await expect(page.locator('[data-load]')).toBeVisible();
  }
  expect(requests).toEqual([]);
});

test('island stays sharp and fits the first screen across orientations', async ({ browser, baseURL }) => {
  test.setTimeout(90000);
  for (const deviceScaleFactor of [1, 2]) {
    const page = await browser.newPage({ deviceScaleFactor, reducedMotion: 'reduce' });
    await page.goto(baseURL);
    const canvas = page.locator('.scene.ready canvas');
    await expect(canvas).toBeVisible({ timeout: 15000 });
    for (const [width, height] of [
      [320, 568], [844, 390], [390, 844], [320, 740], [768, 1024],
      [820, 1000], [1024, 768], [1440, 900], [1920, 1080], [3440, 1440],
    ]) {
      await page.setViewportSize({ width, height });
      await expect.poll(() => canvas.evaluate(c =>
        Math.min(c.width / c.clientWidth, c.height / c.clientHeight),
      )).toBeGreaterThanOrEqual(deviceScaleFactor === 2 ? 1.8 : 1);
      expect(JSON.parse(await canvas.getAttribute('data-stats')).calls).toBeLessThanOrEqual(25);
      if (height <= 568) {
        await expect(page.locator('h1')).toBeInViewport({ratio: 1});
        await expect(page.locator('.stage .cta').first()).toBeInViewport({ratio: 1});
        await expect(page.locator('.scene')).toBeInViewport({ratio: .5});
      }
      const ratio = await page.locator('.horizon svg svg').evaluate(svg => {
        const m = svg.getScreenCTM();
        return m.a / m.d;
      });
      expect(ratio).toBeCloseTo(1, 1);
    }
    await page.close();
  }
});

for (const locale of ['', 'pt-br/']) {
  test('exact on-demand body previews and focus recovery ' + locale, async ({page}) => {
    const requests = [];
    page.on('request', r => { if (r.url().includes('/previews/')) requests.push(r.url()); });
    await page.goto(locale+'moves/');
    await page.locator('#move-flamethrower summary').click();
    const trigger = page.locator('#move-flamethrower [href$="/charizard/flamethrower.mp4"]');
    await trigger.focus();
    expect(requests).toHaveLength(0);
    const player = page.locator('dialog.preview video');
    await trigger.press('Enter');
    await expect(player).toHaveAttribute('src', /charizard\/flamethrower.mp4$/);
    await expect(page.locator('dialog.preview [data-related]')).toHaveAttribute('href', /species\/#species-charizard$/);
    await page.keyboard.press('Escape');
    await expect(trigger).toBeFocused();
    await expect(player).not.toHaveAttribute('src', /.+/);
    requests.length = 0;
    await page.goto(locale+'species/');
    await expect(page.locator('dialog.preview')).toHaveCount(1);
    expect(requests).toHaveLength(0);
    for (const key of ['ampharos/hold','pikachu/habit','arcanine/gallop','charizard/takeoff','gyarados/hydropump']) {
      const target = page.locator('[data-preview][href$="/'+key+'.mp4"]');
      await target.click();
      await expect(player).toHaveAttribute('src', new RegExp(key+'\\.mp4$'));
      expect(await player.evaluate(v => v.paused)).toBe(true);
      await page.locator('[data-replay]').click();
      await expect.poll(() => player.evaluate(v => v.readyState)).toBeGreaterThan(1);
      await page.keyboard.press('Escape');
      await expect(target).toBeFocused();
    }
    await expect(page.locator('.brand .still')).toBeVisible();
    await expect(page.locator('.brand object')).toBeHidden();
  });
}

test('a late poster cannot overwrite a newer demo', async ({page}) => {
  await page.addInitScript(() => localStorage.setItem('island.static','true'));
  await page.emulateMedia({reducedMotion:'no-preference'});
  await page.route('**/farm.jpg', async route => {
    await new Promise(resolve => setTimeout(resolve, 600));
    await route.continue().catch(()=>{});
  });
  await page.goto('pt-br/');
  const demo = page.locator('.demo');
  const choices = demo.locator('.choices a');
  await choices.nth(1).click();
  await expect(demo.locator('kbd')).toHaveText('G');
  await expect(demo.locator('video')).toHaveAttribute('src', /flamethrower.mp4$/);
  await choices.nth(2).click();
  await choices.first().click();
  await expect(demo.locator('video')).toHaveAttribute('src', /flamethrower.mp4$/);
  await choices.last().click();
  await expect(demo.locator('kbd')).toHaveText('V');
  await page.waitForTimeout(650);
  await expect(demo.locator('video')).toHaveAttribute('poster', /wood.jpg$/);
  await expect(demo.locator('video')).toHaveAttribute('src', /wood.mp4$/);
  await expect(demo.locator('.instruction')).toContainText('pega madeira');
});

test('the header still has a portrait if the animation strip fails', async ({page}) => {
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await page.route('**/*logo-strip*', r => r.abort());
  await page.goto('commands/');
  const fallback = page.locator('.brand object img');
  await expect(fallback).toBeVisible();
  await expect.poll(() => fallback.evaluate(img => img.naturalWidth)).toBe(96);
});
