import { defineConfig, devices } from '@playwright/test';

/** Smoke tests against an already-deployed site: SMOKE_BASE_URL=https://... npx playwright test -c playwright.smoke.config.ts */
export default defineConfig({
  testDir: './e2e-smoke',
  // Render's free tier sleeps when idle; the first request can take about a minute.
  timeout: 120_000,
  expect: { timeout: 30_000 },
  retries: 1,
  reporter: [['list'], ['github']],
  use: {
    baseURL: process.env.SMOKE_BASE_URL,
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
