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
  test('one bite shown on the body that the reader picks', async ({ page }) => {
    await page.goto('moves/');
    const row = page.locator('#move-hyperfang');
    await row.locator('summary').first().click();
    await row.locator('.biters summary').click();
    await row.getByRole('link', { name: /^Raticate/ }).click();
    const canvas = page.locator('dialog.preview canvas');
    await expect(canvas).toHaveAttribute('data-track', 'hyperfang');
    await expect(canvas).toHaveAttribute('data-animation', 'dedicated');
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
    await page.locator('.finder input[type=search]').fill(' BLAZIKEN ');
    await page.locator('[name=charge]').check();
    await expect(page.locator('#species-blaziken')).toBeVisible();
    await expect(page.locator('#species-blaziken [data-label="Charge"] a')).toHaveText(['Yes','Release']);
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
  await expect(page.locator('.lake img')).toBeVisible();
  await page.goto(baseURL+'species/');
  await expect(page.locator('#species-ampharos [data-track=hold]')).toHaveAttribute('href',/ampharos.glb$/);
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
  await page.locator('[data-load]').click();
  await expect(page.locator('.scene.ready')).toBeVisible({ timeout: 18000 });
  const vfx=page.locator('.scene [data-effects]');
  const before=await page.locator('.scene canvas').screenshot();
  await vfx.click();
  await expect(vfx).toHaveText('Move effects: Off');
  expect(await page.locator('.scene canvas').screenshot()).not.toEqual(before);
  await vfx.click();
  await page.locator('.scene canvas').press('ArrowRight');
  await expect(page.locator('[data-pause]')).toBeHidden();
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await page.locator('[data-pause]').click();
  await page.reload();
  await page.locator('[data-load]').click();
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
for (const [path, off, on] of [['moves/', 'Turn sound on', 'Turn sound off'], ['pt-br/moves/', 'Ligar som', 'Desligar som']]) {
  test('a move scene starts silent and its sound can be turned on, on ' + path, async ({ page }) => {
    await page.goto(path);
    const clips = page.locator('.clip:has(video[src*="/scene-"])');
    await expect(clips).toHaveCount(4);
    const video = clips.first().locator('video');
    const sound = clips.first().locator('.sound');
    await sound.scrollIntoViewIfNeeded();
    expect(await video.evaluate(v => v.muted)).toBe(true);
    await expect(sound).toHaveAccessibleName(off);
    await sound.click();
    await expect(sound).toHaveAccessibleName(on);
    await expect(sound).toHaveAttribute('aria-pressed', 'true');
    await expect.poll(() => video.evaluate(v => !v.paused && !v.muted)).toBe(true);
    expect((await sound.boundingBox()).height).toBeGreaterThanOrEqual(44);
    await sound.click();
    expect(await video.evaluate(v => v.muted)).toBe(true);
    await expect(sound).toHaveAccessibleName(off);
  });
}
for (const path of ['./', 'pt-br/moves/']) {
  test('showcase controls preserve manual pause on ' + path, async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('island.static', 'true'));
    await page.goto(path);
    const frame = page.locator('.clip-frame').first();
    const clip = frame.locator('video');
    const toggle = frame.getByRole('button').first();
    const pt = path.startsWith('pt-br');
    await frame.scrollIntoViewIfNeeded();
    await expect(page.locator('.clip video[controls]')).toHaveCount(0);
    expect(await clip.evaluate(v => v.muted && v.loop && v.playsInline)).toBe(true);
    expect(await toggle.boundingBox()).toMatchObject({width:44, height:44});
    async function playback(playing) {
      await expect(toggle).toHaveAttribute('aria-pressed', String(playing));
      await expect(toggle).toHaveAccessibleName(pt
        ? (playing ? 'Pausar vídeo' : 'Reproduzir vídeo')
        : (playing ? 'Pause video' : 'Play video'));
      await expect.poll(() => clip.evaluate(v => !v.paused)).toBe(playing);
    }
    await playback(false);
    await toggle.press('Space');
    await playback(true);
    await clip.click();
    await playback(false);
    await page.evaluate(() => scrollTo(0, 0));
    await expect(frame).not.toBeInViewport();
    await page.emulateMedia({ reducedMotion: 'no-preference' });
    await frame.scrollIntoViewIfNeeded();
    await expect(frame).toBeInViewport();
    await playback(false);
    await clip.click();
    await playback(true);
    await toggle.click();
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await page.emulateMedia({ reducedMotion: 'no-preference' });
    await playback(false);
    if (!pt) {
      await page.locator('.choices a').nth(1).click();
      await expect(clip).toHaveAttribute('src', /farm\.mp4$/);
      await playback(false);
    }
    await toggle.press('Enter');
    await playback(true);
    expect(await page.locator('.clip video').evaluateAll(list => list.filter(v => !v.paused).length)).toBe(1);
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await playback(false);
    await page.emulateMedia({ reducedMotion: 'no-preference' });
    await playback(true);
  });
}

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
  await expect(video).toHaveCount(0);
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
  test('interactive species viewer and WebGL cleanup ' + locale, async ({page}) => {
    test.setTimeout(90000);
    const requests = [];
    page.on('request', r => {if (/\.glb|three-(core|renderer|loaders)/.test(r.url())) requests.push(r.url())});
    const dialog = page.locator('dialog.preview');
    const canvas = dialog.locator('canvas');
    const invite = locale ? 'Muitas animações ainda precisam melhorar bastante. Se você trabalha com animação ou quer ajudar como voluntário, vou adorar contar com você!'
      : "Many animations still need a lot of work. If you’re a professional animator or a volunteer, I’d love your help improving them!";
    async function open(trigger,track) {
      await trigger.click();
      await expect(canvas).toHaveAttribute('data-track',track,{timeout:18000});
      await expect(dialog.locator('video')).toHaveCount(0);
      await expect(dialog.locator('.invite')).toHaveText(invite);
      await expect(dialog.locator('[data-play]')).toHaveText(locale?'Reproduzir':'Play');
    }
    async function close(trigger) {
      const gl = await canvas.evaluateHandle(c=>c.getContext('webgl2'));
      await page.keyboard.press('Escape');
      await expect(trigger).toBeFocused();
      await expect(canvas).toHaveCount(0);
      await expect.poll(()=>gl.evaluate(ctx=>ctx.isContextLost())).toBe(true);
      await gl.dispose();
    }
    await page.goto(locale+'moves/');
    await page.locator('#move-flamethrower summary').click();
    const trigger=page.locator('#move-flamethrower [data-id=charizard]');
    await trigger.hover();
    await expect(trigger).toHaveAttribute('data-astro-prefetch','false');
    await expect(page.locator('main > .invite,.sl-markdown-content > .invite').first()).toHaveText(invite);
    expect(requests).toHaveLength(0);
    await open(trigger,'flamethrower');
    await expect(dialog.locator('[data-related]')).toHaveAttribute('href',/species\/#species-charizard$/);
    const effects=dialog.locator('[data-effects]');
    await expect(effects).toHaveText(locale?'Efeitos de golpe: Ligado':'Move effects: On');
    const before=await canvas.screenshot();
    await effects.click();
    await expect(effects).toHaveAttribute('aria-pressed','false');
    expect(await canvas.screenshot()).not.toEqual(before);
    await effects.click();
    await expect(dialog.locator('select')).toHaveCount(0);
    await dialog.locator('[data-pick]').click();
    await dialog.locator('[role=option][data-track=takeoff]').click();
    await expect(canvas).toHaveAttribute('data-track','takeoff');
    await expect(effects).toBeHidden();
    await canvas.press('ArrowLeft');
    await dialog.locator('[data-reset]').click();
    expect(requests.filter(s=>s.includes('/previews/'))).toHaveLength(1);
    await close(trigger);
    requests.length=0;
    await page.goto(locale+'species/');
    expect(requests).toHaveLength(0);
    for (const [id,track] of [['ampharos','hold'],['pikachu','habit'],['arcanine','gallop'],['gyarados','hydropump']]) {
      const target=page.locator('#species-'+id+' [data-track="'+track+'"]');
      await open(target,track);
      await dialog.locator('[data-play]').click();
      await expect(dialog.locator('[data-play]')).toHaveText(locale?'Pausar':'Pause');
      await close(target);
    }
  });
}

test('body fallback and suppressed motion',async ({page})=>{
  await page.addInitScript(()=>{
    const get=HTMLCanvasElement.prototype.getContext;
    HTMLCanvasElement.prototype.getContext=function(type,...args){
      return type==='webgl2'?null:get.call(this,type,...args);
    };
  });
  await page.goto('species/');
  await page.locator('#species-ampharos [data-track=hold]').click();
  await expect(page.locator('dialog.preview [data-body] [role=status]')).toContainText('3D unavailable');
  await page.keyboard.press('Escape');
  await page.goto('./');
  await page.locator('#new').scrollIntoViewIfNeeded();
  await expect(page.locator('.lake img')).toBeVisible();
  await expect(page.locator('.lake canvas')).toHaveCount(0);
});

test('open preview accessibility across themes and dimensions',async({page})=>{
  test.setTimeout(120000);
  for(const [width,height] of [[320,568],[390,844],[1440,900],[1920,1080],[3440,1440]]){
    await page.setViewportSize({width,height});
    await page.goto('pt-br/species/');
    await page.locator('#species-pikachu [data-track=thunderbolt]').click();
    await expect(page.locator('dialog.preview canvas')).toBeVisible({timeout:15000});
    await page.addScriptTag({path:'node_modules/axe-core/axe.min.js'});
    for(const theme of ['light','dark']){
      await page.evaluate(t=>document.documentElement.dataset.theme=t,theme);
      const d=page.locator('dialog.preview');
      expect(await d.evaluate(o=>o.scrollWidth<=o.clientWidth)).toBe(true);
      const violations=await d.evaluate(async o=>(await window.axe.run(o,{runOnly:{type:'tag',values:['wcag2a','wcag2aa','wcag21aa','wcag22aa']}})).violations.map(v=>[v.id,v.nodes[0].target]));
      expect(violations).toEqual([]);
    }
    await page.keyboard.press('Escape');
  }
});

test('ambient sound requires a gesture and stops on pagehide',async({page})=>{
  await page.goto('./');
  const sound=page.locator('.scene.ready [data-audio]');
  await expect(sound).toHaveAttribute('aria-pressed','false',{timeout:15000});
  await sound.click();
  await expect(sound).toHaveAttribute('aria-pressed','true');
  await page.evaluate(()=>dispatchEvent(new PageTransitionEvent('pagehide',{persisted:true})));
  await expect(sound).toHaveAttribute('aria-pressed','false');
});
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

test('species names launch the viewer and release a lost context',async({page})=>{
  await page.goto('species/');
  const trigger=page.locator('#species-pikachu .open-species');
  await trigger.click();
  const canvas=page.locator('dialog.preview canvas');
  await expect(canvas).toHaveAttribute('data-track','thunderbolt',{timeout:15000});
  await canvas.evaluate(c=>c.getContext('webgl2').getExtension('WEBGL_lose_context').loseContext());
  await expect(page.locator('dialog.preview [data-body] [role=status]')).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(trigger).toBeFocused();
});

test('lake stops rendering away from the viewport and honors reduced motion',async({page})=>{
  await page.emulateMedia({reducedMotion:'no-preference'});
  await page.goto('./');
  const lake=page.locator('.lake');
  await expect(lake.locator('canvas')).toHaveCount(0);
  await lake.scrollIntoViewIfNeeded();
  await expect(page.locator('.lake.swimming canvas')).toBeVisible({timeout:15000});
  const water=lake.locator('[data-lake]');
  await expect(water).toHaveCSS('opacity','1');
  await page.evaluate(()=>scrollTo(0,0));
  await expect(lake.locator('canvas')).toHaveCount(0);
  await lake.scrollIntoViewIfNeeded();
  await expect(page.locator('.lake.swimming canvas')).toBeVisible({timeout:15000});
  const context=await lake.locator('canvas').evaluateHandle(c=>c.getContext('webgl2'));
  await page.emulateMedia({reducedMotion:'reduce'});
  await expect(lake.locator('img')).toBeVisible();
  const poster=await lake.locator('img').boundingBox();
  expect(poster.y).toBeGreaterThanOrEqual((await lake.boundingBox()).y-1);
  await expect.poll(()=>context.evaluate(c=>c.isContextLost())).toBe(true);
  await context.dispose();
});

test('catalog fallbacks keep mobile and wide layouts without JavaScript or WebGL',async({browser,baseURL})=>{
  test.setTimeout(90000);
  for(const javaScriptEnabled of [false,true]){
    const page=await browser.newPage({javaScriptEnabled});
    if (javaScriptEnabled) await page.addInitScript(()=>{
      const get=HTMLCanvasElement.prototype.getContext;
      HTMLCanvasElement.prototype.getContext=function(type,...args){
        return type==='webgl2'?null:get.call(this,type,...args);
      };
    });
    await page.goto(baseURL+'species/');
    for(const [width,height] of [[320,568],[390,844],[1440,900],[1920,1080],[3440,1440]]){
      await page.setViewportSize({width,height});
      for(const colorScheme of ['dark','light']){
        await page.emulateMedia({colorScheme});
        await expect(page.locator('#species-pikachu')).toBeVisible();
        expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
      }
    }
    await page.close();
  }
});

test('single clip title and keyboard picker keep focus inside the viewer',async({page})=>{
  await page.goto('species/');
  const dialog=page.locator('dialog.preview');
  await page.locator('#species-leafeon [data-track=razorleaf]').click();
  await expect(dialog.locator('[data-single]')).toHaveText('Razor Leaf');
  await expect(dialog.locator('[data-pick]')).toBeHidden();
  await expect(dialog.locator('canvas')).toHaveAttribute('data-family','leaves');
  await expect(dialog.locator('canvas')).toHaveAttribute('data-particles',/^[1-9]/);
  await page.keyboard.press('Escape');
  await page.locator('#species-pikachu [data-track=habit]').click();
  const trigger=dialog.locator('[data-pick]');
  await expect(dialog.locator('[data-note]')).toContainText('cheeks');
  await trigger.press('ArrowDown');
  await expect(dialog.locator('[role=option][aria-selected=true]')).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(trigger).toBeFocused();
  await trigger.press('Space');
  await expect(dialog.locator('[role=option]:focus')).toHaveCount(1);
  await page.keyboard.press('Home');
  await page.keyboard.press('Enter');
  await expect(dialog.locator('canvas')).toHaveAttribute('data-family','bolt');
  await expect(trigger).toBeFocused();
});

test('touch picker and island options fit the viewport',async({browser,baseURL})=>{
  const page=await browser.newPage({baseURL,hasTouch:true,reducedMotion:'reduce'});
  const inside=async el=>{
    await expect(el).toBeVisible();
    await expect.poll(()=>el.evaluate(e=>{
      const r=e.getBoundingClientRect();
      return r.top>=0 && r.left>=0 && r.bottom<=innerHeight && r.right<=innerWidth;
    })).toBe(true);
  };
  for(const [width,height] of [[320,568],[390,844],[768,1024],[1440,900],[1920,1080],[3440,1440]]){
    await page.setViewportSize({width,height});
    if(width===320)await page.goto('pt-br/');
    await page.locator('.scene.ready .tools [popovertarget]').tap();
    await inside(page.locator('.options'));
    expect(await page.locator('.options button:visible').evaluateAll(items=>new Set(items.map(el=>[el.clientHeight,getComputedStyle(el).fontSize,getComputedStyle(el).fontWeight].join('/'))).size)).toBe(1);
    await page.keyboard.press('Escape');
  }
  await page.setViewportSize({width:320,height:568});
  await page.goto('pt-br/species/');
  await page.locator('#species-charizard [data-track=flamethrower]').tap();
  await page.locator('[data-pick]').tap();
  await inside(page.locator('#tracks'));
  await page.locator('#tracks [data-track=takeoff]').tap();
  await expect(page.locator('dialog canvas')).toHaveAttribute('data-track','takeoff');
  await page.close();
});

async function pinArchive(page){
  const {existsSync,openSync,readSync,closeSync}=await import('node:fs');
  const audioIndex=JSON.parse((await import('node:fs')).readFileSync('src/data/audio-index.json'));
  const jar='../local/cobblemon.jar';
  test.skip(!existsSync(jar),'Run lab.py prepare for the pinned OGG fixture');
  const requests=[];
  await page.route('https://cdn.modrinth.com/**',async route=>{
    const range=route.request().headers().range;
    const [start,end]=range.slice(6).split('-').map(Number);
    if(Object.values(audioIndex.assets).some(([a,b])=>a===start && b===end))requests.push(range);
    const data=Buffer.alloc(end-start+1);
    const file=openSync(jar,'r');
    readSync(file,data,0,data.length,start);
    closeSync(file);
    await route.fulfill({status:206,headers:{'access-control-allow-origin':'*',
      'access-control-expose-headers':'Content-Range','content-range':'bytes '+start+'-'+end+'/139966403'},body:data});
  });
  return requests;
}
test('sound defaults on and follows playback, clip changes, mute, visibility, pause and close',async({page})=>{
  const requests=await pinArchive(page);
  await page.addInitScript(()=>{
    window.voices=new Set();
    const proto=AudioBufferSourceNode.prototype;
    const start=proto.start,stop=proto.stop;
    proto.start=function(...args){window.voices.add(this);this.addEventListener("ended",()=>window.voices.delete(this),{once:true});return start.apply(this,args)};
    proto.stop=function(...args){window.voices.delete(this);return stop.apply(this,args)};
  });
  const voices=()=>page.evaluate(()=>window.voices.size);
  await page.goto('species/');
  const open=()=>page.locator('#species-charizard [data-track=flamethrower]').click();
  await open();
  const sound=page.locator('dialog [data-move-sound]'), play=page.locator('dialog [data-play]');
  await expect(sound).toHaveAttribute('aria-pressed','true');
  const cue=()=>page.locator('dialog [data-seek]').fill('0.1');
  await cue();
  await play.click();
  await expect.poll(()=>requests.length).toBe(2);
  await expect.poll(voices).toBeGreaterThan(0);
  await page.locator('dialog [data-effects]').click();
  await expect(page.locator('dialog canvas')).toHaveAttribute('data-particles','0');
  await expect(play).toHaveAttribute('data-paused','false');
  await expect(sound).toHaveAttribute('aria-pressed','true');
  await play.click();
  expect(await voices()).toBe(0);
  await cue();
  await play.click();
  await expect.poll(voices).toBeGreaterThan(0);
  await page.evaluate(()=>{Object.defineProperty(document,'hidden',{configurable:true,value:true});document.dispatchEvent(new Event('visibilitychange'))});
  expect(await voices()).toBe(0);
  await page.evaluate(()=>{delete document.hidden;document.dispatchEvent(new Event('visibilitychange'))});
  await expect.poll(voices).toBeGreaterThan(0);
  await sound.click();
  expect(await voices()).toBe(0);
  await cue();
  await play.click();
  await sound.click();
  await expect.poll(voices).toBeGreaterThan(0);
  await page.click('[data-pick]');
  await page.click('#tracks [data-track=takeoff]');
  expect(await voices()).toBe(0);
  await page.click('[data-pick]');
  await page.click('#tracks [data-track=flamethrower]');
  await expect.poll(voices).toBeGreaterThan(0);
  await page.click('dialog .dismiss');
  await expect.poll(voices).toBe(0);
  await open();
  await expect(sound).toHaveAttribute('aria-pressed','true');
  await sound.click();
  await page.reload();
  await open();
  await expect(sound).toHaveAttribute('aria-pressed','false');
  expect(requests).toHaveLength(2);
});

test('source sprites survive scrubbing and disappear when effects are off',async({page},info)=>{
  const audio=await pinArchive(page);
  await page.goto('species/');
  for(const [id,track,time] of [['charizard','flamethrower',.89],['bayleef','razorleaf',1.65],
      ['pikachu','thunderbolt',1.385],['blastoise','hydropump',1.65],['mewtwo','psychic',1.65]]){
    await page.locator('#species-'+id+' [data-track="'+track+'"]').first().evaluate(a=>a.click());
    const canvas=page.locator('dialog canvas');
    const seek=page.locator('dialog [data-seek]');
    await expect(canvas).toHaveAttribute('data-track',track);
    await seek.fill(String(time));
    await expect(canvas).toHaveAttribute('data-particles',/^[1-9]/);
    await expect(canvas).toHaveAttribute('data-textures','ready');
    const still=await canvas.screenshot();
    await info.attach(track,{body:still,contentType:'image/png'});
    await seek.fill('0');
    await seek.fill(String(time));
    await expect(canvas).toHaveAttribute('data-textures','ready');
    expect((await canvas.screenshot()).equals(still)).toBe(true);
    await page.click('dialog [data-effects]');
    await expect(canvas).toHaveAttribute('data-particles','0');
    expect((await canvas.screenshot()).equals(still)).toBe(false);
    await page.click('dialog .dismiss');
    await expect(canvas).toHaveCount(0);
  }
  expect(audio).toEqual([]);
});

test('the related link follows the selected attack and hides for non-attacks',async({page})=>{
  for(const locale of ['','pt-br/']){
    await page.goto(locale+'species/');
    await page.locator('#species-blastoise [data-track=hydropump]').click();
    const related=page.locator('dialog [data-related]');
    const select=async name=>{
      await page.locator('[data-pick]').click();
      await page.locator('#tracks [data-track='+name+']').click();
    };
    await expect(related).toHaveAttribute('href','../moves/#move-hydropump');
    await select('hold');
    await expect(related).toBeHidden();
    await select('surf');
    await expect(related).toHaveAttribute('href','../moves/#move-surf');
    await related.click();
    await expect(page).toHaveURL(new RegExp('/'+locale+'moves/#move-surf$'));
  }
});

test('a cold CDN failure keeps the actual emission visible using local pixel shapes',async({page})=>{
  await page.route('https://cdn.modrinth.com/**',r=>r.abort());
  await page.goto('species/');
  for(const [id,name] of [['charizard','flamethrower'],['bayleef','razorleaf']]){
    await page.locator('#species-'+id+' [data-track='+name+']').click();
    const canvas=page.locator('dialog canvas');
    await expect(canvas).toHaveAttribute('data-textures','unavailable');
    await expect(page.locator('[data-note]')).toContainText('unavailable');
    const on=await canvas.screenshot();
    await page.locator('dialog [data-effects]').click();
    await expect(canvas).toHaveAttribute('data-particles','0');
    expect(await canvas.screenshot()).not.toEqual(on);
    await page.keyboard.press('Escape');
  }
});

test('verified entries survive a reload and a CDN outage',async({page})=>{
  const sounds=await pinArchive(page);
  const open=async()=>{
    await page.goto('species/');
    await page.locator('#species-charizard [data-track=flamethrower]').click();
    await expect(page.locator('dialog canvas')).toHaveAttribute('data-textures','ready');
    await page.locator('dialog [data-play]').click();
  };
  await open();
  await expect.poll(()=>page.evaluate(async()=>{
    const store=await caches.open('beyond-battle-effects-v1');
    return (await store.keys()).length;
  })).toBeGreaterThanOrEqual(4);
  expect(sounds.length).toBe(2);
  let retries=0;
  await page.route('https://cdn.modrinth.com/**',r=>{ retries++; return r.abort() });
  await open();
  await expect(page.locator('dialog canvas')).toHaveAttribute('data-particles',/^[1-9]/);
  await expect(page.locator('dialog [data-move-sound]')).toHaveAttribute('aria-pressed','true');
  expect(retries).toBe(0);
});

test('effect-only studies render without fetching a species rig',async({page})=>{
  const rigs=[];
  page.on('request',r=>{if(r.url().endsWith('.glb'))rigs.push(r.url())});
  await page.route('https://cdn.modrinth.com/**',r=>r.abort());
  await page.goto('pt-br/moves/');
  for(const name of ['amnesia','withdraw','growl']){
    await page.locator('#move-'+name+' summary').click();
    await page.locator('#move-'+name+' .study').click();
    const canvas=page.locator('dialog canvas');
    await expect(canvas).toHaveAttribute('data-track',name);
    await expect(page.locator('dialog [data-related]')).toBeHidden();
    await expect(page.locator('dialog [data-effects]')).toBeHidden();
    if(name==='growl'){
      const before=await canvas.screenshot();
      await page.locator('dialog [data-seek]').fill('0');
      expect(await canvas.screenshot()).not.toEqual(before);
    }else await expect(canvas).toHaveAttribute('data-particles',/^[1-9]/);
    await page.keyboard.press('Escape');
  }
  expect(rigs).toEqual([]);
});

test('verified move sounds start on five consecutive repeats across effect families',async({page})=>{
  test.setTimeout(240000);
  await pinArchive(page);
  await page.addInitScript(()=>{
    window.starts=[];
    const start=AudioBufferSourceNode.prototype.start;
    AudioBufferSourceNode.prototype.start=function(...args){
      const seek=document.querySelector('dialog[open] [data-seek]');
      if(seek)window.starts.push(seek.valueAsNumber);
      return start.apply(this,args);
    };
  });
  await page.setViewportSize({width:390,height:844});
  await page.goto('species/');
  for(const [id,track] of [['charizard','flamethrower'],['pikachu','thunderbolt'],['blastoise','hydropump']]){
    await page.locator('#species-'+id+' [data-track='+track+']').first().click();
    await page.locator('dialog [data-seek]').fill('0');
    await page.evaluate(()=>{window.starts=[]});
    await page.locator('dialog [data-play]').click();
    // The cold decoder may miss an opening cue. Measure five full warm cycles.
    await page.waitForFunction(()=>window.starts.filter((time,i,a)=>i && time<a[i-1]).length>=6,null,{timeout:75000});
    const starts=await page.evaluate(()=>window.starts);
    const cycles=starts.reduce((list,time,i)=>{
      if(i && time<starts[i-1])list.push([]);
      list.at(-1).push(time);
      return list;
    },[[]]);
    expect(cycles.slice(1,6).map(c=>c.length)).toEqual([2,2,2,2,2]);
    await page.keyboard.press('Escape');
  }
});
