import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { makeInvoice, summaryOf } from '../test/invoiceFixtures';
import { renderApp } from '../test/render';
import { page, server } from '../test/server';

describe('InvoicesPage', () => {
  it('lists invoices with status and formatted total', async () => {
    server.use(
      http.get('*/api/v1/invoices', () =>
        HttpResponse.json(page([summaryOf(makeInvoice({ status: 'SENT', total: '1234.5' }))])),
      ),
    );
    renderApp({ route: '/invoices', loggedIn: true });

    const row = (await screen.findByRole('link', { name: 'INV-00001' })).closest('tr')!;
    expect(within(row).getByText('Northwind')).toBeInTheDocument();
    expect(within(row).getByText('Sent')).toBeInTheDocument();
    expect(within(row).getByText('$1,234.50')).toBeInTheDocument();
  });

  it('sends the status and client filters to the API', async () => {
    const requested: URL[] = [];
    server.use(
      http.get('*/api/v1/invoices', ({ request }) => {
        requested.push(new URL(request.url));
        return HttpResponse.json(page([]));
      }),
    );
    const { user } = renderApp({ route: '/invoices', loggedIn: true });
    await screen.findByText('No invoices match these filters.');

    await user.selectOptions(screen.getByLabelText('Status'), 'PAID');
    await user.selectOptions(screen.getByLabelText('Client'), 'Northwind');

    await screen.findByText('No invoices match these filters.');
    const last = requested.at(-1)!;
    expect(last.searchParams.get('status')).toBe('PAID');
    expect(last.searchParams.get('clientId')).toBe('10');
    expect(last.searchParams.get('page')).toBe('0');
  });

  it('pages through results', async () => {
    server.use(
      http.get('*/api/v1/invoices', ({ request }) => {
        const pageNo = Number(new URL(request.url).searchParams.get('page'));
        const invoice = makeInvoice({ id: pageNo + 1, number: `INV-0000${pageNo + 1}` });
        return HttpResponse.json({ ...page([summaryOf(invoice)]), page: pageNo, totalPages: 2 });
      }),
    );
    const { user } = renderApp({ route: '/invoices', loggedIn: true });

    expect(await screen.findByText('Page 1 of 2')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled();
    await user.click(screen.getByRole('button', { name: 'Next' }));

    expect(await screen.findByRole('link', { name: 'INV-00002' })).toBeInTheDocument();
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument();
  });
});
