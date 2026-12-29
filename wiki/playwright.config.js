import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: 'tests',
  workers: 1,
  timeout: 45000,
  outputDir: '../build/wiki-tests',
  use: {
    baseURL: 'http://localhost:4321/cobblemon-beyond-battle/',
    reducedMotion: 'reduce',
    launchOptions: { executablePath: process.env.CHROME, args: ['--enable-unsafe-swiftshader'] },
  },
  webServer: {
    command: 'CI=true npm run preview -- --host localhost --port 4321 --ignore-lock',
    url: 'http://localhost:4321/cobblemon-beyond-battle/',
    reuseExistingServer: !process.env.CI,
  },
});
