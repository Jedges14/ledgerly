import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { makeReceipt, useExpenseApi } from '../test/expenseFixtures';
import { renderApp } from '../test/render';
import { server } from '../test/server';

function pngFile(size = 100) {
  return new File([new Uint8Array(size)], 'receipt.png', { type: 'image/png' });
}

describe('ReceiptUploadPage', () => {
  it('requires a file', async () => {
    const { user } = renderApp({ route: '/expenses/scan', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Upload and read' }));

    expect(screen.getByRole('alert')).toHaveTextContent('Choose a receipt file');
  });

  it('rejects files over 10 MB before uploading', async () => {
    const { user } = renderApp({ route: '/expenses/scan', loggedIn: true });

    await user.upload(await screen.findByLabelText('Receipt file'), pngFile(10 * 1024 * 1024 + 1));
    await user.click(screen.getByRole('button', { name: 'Upload and read' }));

    expect(screen.getByRole('alert')).toHaveTextContent('larger than 10 MB');
  });

  it('uploads, waits while PENDING, then opens the pre-filled form for review', async () => {
    useExpenseApi();
    let polls = 0;
    let uploadedSize: number | undefined;
    server.use(
      http.post('*/api/v1/receipts', async ({ request }) => {
        const form = await request.formData();
        // jsdom drops the file name in FormData; the backend ignores names anyway.
        uploadedSize = (form.get('file') as Blob).size;
        return HttpResponse.json({ id: 9, status: 'PENDING' }, { status: 202 });
      }),
      http.get('*/api/v1/receipts/9', () => {
        polls += 1;
        return HttpResponse.json(
          polls === 1 ? makeReceipt({ status: 'PENDING', extracted: null }) : makeReceipt(),
        );
      }),
    );
    const { user } = renderApp({ route: '/expenses/scan', loggedIn: true });

    await user.upload(await screen.findByLabelText('Receipt file'), pngFile());
    await user.click(screen.getByRole('button', { name: 'Upload and read' }));

    expect(await screen.findByText(/Reading your receipt/)).toBeInTheDocument();
    expect(await screen.findByLabelText('Vendor', {}, { timeout: 5000 })).toHaveValue('STARBUCKS');
    expect(uploadedSize).toBe(100);
    expect(polls).toBeGreaterThanOrEqual(2);
  });

  it('shows the server error when the upload is rejected', async () => {
    server.use(
      http.post('*/api/v1/receipts', () =>
        HttpResponse.json(
          { status: 429, detail: 'Daily receipt upload limit of 50 reached' },
          { status: 429 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/expenses/scan', loggedIn: true });

    await user.upload(await screen.findByLabelText('Receipt file'), pngFile());
    await user.click(screen.getByRole('button', { name: 'Upload and read' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Daily receipt upload limit');
  });
});
