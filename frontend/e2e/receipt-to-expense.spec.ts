import { expect, test } from '@playwright/test';

// A valid 1×1 PNG. The backend runs FakeReceiptExtractor in e2e/CI, so no model is called.
const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==',
  'base64',
);

test('scan a receipt, review the pre-filled expense, save it', async ({ page }) => {
  const email = `e2e-rcpt-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;

  await page.goto('/register');
  await page.getByLabel('Business name').fill('E2E Receipts');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('password123');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Clients' })).toBeVisible();

  await page
    .getByRole('navigation', { name: 'Main' })
    .getByRole('link', { name: 'Expenses' })
    .click();
  await page.getByRole('link', { name: 'Scan receipt' }).click();
  await page
    .getByLabel('Receipt file')
    .setInputFiles({ name: 'receipt.png', mimeType: 'image/png', buffer: PNG });
  await page.getByRole('button', { name: 'Upload and read' }).click();

  // Extraction finishes, and the user lands on a pre-filled form that is NOT saved yet.
  await expect(page.getByRole('note')).toContainText('Pre-filled from your receipt');
  await expect(page.getByLabel('Vendor')).toHaveValue('Sample Vendor (fake extractor)');
  await expect(page.getByLabel('Amount')).toHaveValue('12.34');

  await page.getByLabel('Vendor').fill('Corner Cafe');
  await page.getByLabel('Category').selectOption({ label: 'Meals' });
  await page.getByRole('button', { name: 'Add expense' }).click();

  await expect(page.getByRole('heading', { name: 'Expenses' })).toBeVisible();
  const row = page.getByRole('row', { name: /Corner Cafe/ });
  await expect(row).toContainText('$12.34');
  await expect(row).toContainText('receipt');
});
