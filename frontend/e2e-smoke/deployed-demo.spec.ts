import { expect, test } from '@playwright/test';

/**
 * Smoke test against the DEPLOYED app (run by .github/workflows/deploy-smoke.yml).
 * Read-only: logs in as the demo account and checks the main pages render with data.
 */
const email = process.env.DEMO_EMAIL ?? 'demo@ledgerly.app';
const password = process.env.DEMO_PASSWORD ?? '';

test('demo account can log in and see the dashboard, invoices and expenses', async ({ page }) => {
  test.skip(!password, 'DEMO_PASSWORD is not set');

  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Log in' }).click();

  await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  await expect(page.getByTestId('revenue')).toContainText('$');
  await expect(page.getByRole('figure', { name: 'Expenses by category' })).toBeVisible();

  await page
    .getByRole('navigation', { name: 'Main' })
    .getByRole('link', { name: 'Invoices' })
    .click();
  await expect(page.getByRole('link', { name: /INV-\d{5}/ }).first()).toBeVisible();

  await page
    .getByRole('navigation', { name: 'Main' })
    .getByRole('link', { name: 'Expenses' })
    .click();
  await expect(page.getByRole('heading', { name: 'Expenses' })).toBeVisible();
});
