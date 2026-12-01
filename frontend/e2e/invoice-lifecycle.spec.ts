import { expect, test } from '@playwright/test';

test('create an invoice, mark it sent, then paid', async ({ page }) => {
  const email = `e2e-inv-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;
  // Diagnostics for an intermittent CI failure: record navigations, console errors and API calls.
  const events: string[] = [];
  page.on('framenavigated', (f) => f === page.mainFrame() && events.push(`nav ${f.url()}`));
  page.on('console', (m) => m.type() === 'error' && events.push(`console ${m.text()}`));
  page.on('pageerror', (e) => events.push(`pageerror ${e.message}`));
  page.on(
    'response',
    (r) => r.url().includes('/api/') && events.push(`api ${r.status()} ${r.url()}`),
  );
  const trail = () => events.slice(-25).join('\n');

  await page.goto('/register');
  await page.getByLabel('Business name').fill('E2E Invoicing');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('password123');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Clients' })).toBeVisible();

  const clientForm = page.getByRole('form', { name: 'Add client' });
  await clientForm.getByLabel('Client name').fill('Northwind Traders');
  await clientForm.getByRole('button', { name: 'Add client' }).click();
  await expect(page.getByRole('list', { name: 'Clients' })).toContainText('Northwind Traders');

  await page
    .getByRole('navigation', { name: 'Main' })
    .getByRole('link', { name: 'Invoices' })
    .click();
  await expect(page.getByRole('heading', { name: 'Invoices' }), trail()).toBeVisible();
  await page.getByRole('link', { name: 'New invoice' }).click();
  await expect(page, `after clicking New invoice:\n${trail()}`).toHaveURL(/\/invoices\/new$/);
  await expect(page.getByRole('heading', { name: 'New invoice' }), trail()).toBeVisible();

  await page.getByLabel('Client').selectOption({ label: 'Northwind Traders' });
  await page.getByLabel('Tax rate (%)').fill('8.25');
  const line1 = page.getByRole('group', { name: 'Line 1' });
  await line1.getByLabel('Description').fill('Logo design');
  await line1.getByLabel('Quantity').fill('1.5');
  await line1.getByLabel('Unit price').fill('33.33');
  await page.getByRole('button', { name: 'Add line' }).click();
  const line2 = page.getByRole('group', { name: 'Line 2' });
  await line2.getByLabel('Description').fill('Hosting');
  await line2.getByLabel('Quantity').fill('12');
  await line2.getByLabel('Unit price').fill('10');
  await expect(page.getByTestId('preview-total')).toHaveText('$184.03');
  await page.getByRole('button', { name: 'Create invoice' }).click();

  // The server's totals match the preview.
  await expect(page.getByRole('heading', { name: /Invoice INV-00001/ })).toBeVisible();
  await expect(page.getByTestId('invoice-total')).toHaveText('$184.03');

  await page.getByRole('button', { name: 'Mark as sent' }).click();
  await expect(page.getByRole('heading', { name: /Invoice INV-00001/ })).toContainText('Sent');
  await expect(page.getByRole('link', { name: 'Edit' })).toHaveCount(0);

  await page.getByRole('button', { name: 'Mark as paid' }).click();
  await expect(page.getByRole('heading', { name: /Invoice INV-00001/ })).toContainText('Paid');
  await expect(page.getByRole('button', { name: /Mark as/ })).toHaveCount(0);

  await page.getByRole('link', { name: '← All invoices' }).click();
  await page.getByLabel('Status').selectOption('PAID');
  await expect(page.getByRole('link', { name: 'INV-00001' })).toBeVisible();
});
