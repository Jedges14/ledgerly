import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests run the real frontend against a real backend, which must already be running on
 * :8080 with Postgres (see README "Tests and checks").
 *
 * In CI the frontend is a production build served by `vite preview` (same /api proxy as dev): no dev
 * server dependency re-optimization or live-reload can reload the page mid-test. Locally the dev
 * server is used (and reused if already running) for a faster loop.
 */
const ci = !!process.env.CI;

export default defineConfig({
  testDir: './e2e',
  timeout: 30_000,
  retries: ci ? 1 : 0,
  reporter: ci ? [['list'], ['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: ci
      ? 'npm run build && npx vite preview --port 5173 --strictPort'
      : 'npm run dev -- --strictPort',
    url: 'http://localhost:5173',
    reuseExistingServer: !ci,
    timeout: 120_000,
  },
});
