import { chromium } from '@playwright/test';
const browser = await chromium.launch({
  executablePath: process.env.CHROME,
  args: ['--enable-unsafe-swiftshader', '--no-sandbox'],
});
try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 940 },
    deviceScaleFactor: Number(process.env.DPR || 1),
  });
  page.on('pageerror', console.error);
  await page.addInitScript(() => {
    window.stats = { long: 0, cls: 0, lcp: 0 };
    for (const type of ['longtask', 'layout-shift', 'largest-contentful-paint'])
      new PerformanceObserver((list) => {
        for (const e of list.getEntries()) {
          if (type === 'longtask') stats.long++;
          if (type === 'layout-shift' && !e.hadRecentInput) stats.cls += e.value;
          if (type === 'largest-contentful-paint') stats.lcp = e.startTime;
        }
      }).observe({ type, buffered: true });
  });
  await page.goto('http://localhost:4321/cobblemon-beyond-battle/');
  await page.waitForSelector('.scene.ready');
  await page.waitForTimeout(5000);
  for (const drag of [false, true])
    console.log(
      await page.evaluate(
        (drag) =>
          new Promise((resolve) => {
            const el = document.querySelector('canvas'),
              times = [],
              start = performance.now();
            let prev = start;
            const send = (type, x) => el.dispatchEvent(new PointerEvent(type, { pointerId: 1, clientX: x }));
            if (drag) send('pointerdown', 500);
            function frame(t) {
              if (t > prev) times.push(t - prev);
              prev = t;
              if (drag) send('pointermove', 500 + 150 * Math.sin(t / 600));
              if (t - start < 30000) return requestAnimationFrame(frame);
              if (drag) send('pointerup', 500);
              times.sort((a, b) => a - b);
              resolve({
                drag,
                ...stats,
                buffer: [el.width, el.height],
                frames: times.length,
                p: [0.5, 0.95, 0.99].map((p) => times[Math.floor(times.length * p)]),
                over: [33, 50].map((v) => times.filter((t) => t > v).length / times.length),
                render: el.dataset.stats,
              });
            }
            requestAnimationFrame(frame);
          }),
        drag,
      ),
    );
} finally {
  await browser.close();
}
