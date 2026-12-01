import { expect, test } from '@playwright/test';

test('a new user registers and creates a client', async ({ page }) => {
  const email = `e2e-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;

  await page.goto('/register');
  await page.getByLabel('Business name').fill('E2E Studio');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('password123');
  await page.getByRole('button', { name: 'Create account' }).click();

  await expect(page.getByRole('heading', { name: 'Clients' })).toBeVisible();
  await expect(page.getByText('No clients yet')).toBeVisible();

  const form = page.getByRole('form', { name: 'Add client' });
  await form.getByLabel('Client name').fill('Northwind Traders');
  await form.getByLabel('Client email').fill('billing@northwind.example');
  await form.getByRole('button', { name: 'Add client' }).click();

  const list = page.getByRole('list', { name: 'Clients' });
  await expect(list.getByText('Northwind Traders', { exact: true })).toBeVisible();
  await expect(list.getByText('billing@northwind.example')).toBeVisible();

  // The client survives a reload (session restored from the stored token, data from Postgres).
  await page.reload();
  await expect(list.getByText('Northwind Traders', { exact: true })).toBeVisible();
});
