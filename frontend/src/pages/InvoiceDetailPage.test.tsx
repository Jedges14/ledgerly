import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it, vi } from 'vitest';
import type { InvoiceStatus } from '../api/invoices';
import { makeInvoice } from '../test/invoiceFixtures';
import { renderApp } from '../test/render';
import { page, server } from '../test/server';

/** Mock API that applies status changes with the same rules as the backend. */
function useInvoiceStore(status: InvoiceStatus) {
  let invoice = makeInvoice({ status });
  server.use(
    http.get('*/api/v1/invoices/7', () => HttpResponse.json(invoice)),
    http.post('*/api/v1/invoices/7/status', async ({ request }) => {
      const { status: target } = (await request.json()) as { status: InvoiceStatus };
      if (!invoice.allowedTransitions.includes(target)) {
        return HttpResponse.json(
          {
            status: 409,
            detail: `Cannot change invoice status from ${invoice.status} to ${target}`,
          },
          { status: 409 },
        );
      }
      invoice = makeInvoice({ status: target });
      return HttpResponse.json(invoice);
    }),
    http.delete('*/api/v1/invoices/7', () => new HttpResponse(null, { status: 204 })),
    http.get('*/api/v1/invoices', () => HttpResponse.json(page([]))),
  );
}

describe('InvoiceDetailPage', () => {
  it('shows line items and server-computed totals', async () => {
    useInvoiceStore('DRAFT');
    renderApp({ route: '/invoices/7', loggedIn: true });

    expect(await screen.findByRole('heading', { name: /Invoice INV-00001/ })).toBeInTheDocument();
    expect(screen.getByText('Logo design')).toBeInTheDocument();
    expect(screen.getByText('$50.00')).toBeInTheDocument();
    expect(screen.getByTestId('invoice-total')).toHaveTextContent('$184.03');
    expect(screen.getByText('Tax (8.25%)')).toBeInTheDocument();
  });

  it('walks a draft through Sent to Paid', async () => {
    useInvoiceStore('DRAFT');
    const { user } = renderApp({ route: '/invoices/7', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Mark as sent' }));
    expect(await screen.findByText('Sent')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Mark as overdue' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Mark as paid' }));
    expect(await screen.findByText('Paid')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Mark as/ })).not.toBeInTheDocument();
  });

  it('only offers edit and delete for drafts', async () => {
    useInvoiceStore('OVERDUE');
    renderApp({ route: '/invoices/7', loggedIn: true });

    expect(await screen.findByRole('button', { name: 'Mark as paid' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument();
  });

  it('shows the server error when a transition is rejected', async () => {
    useInvoiceStore('DRAFT');
    server.use(
      http.post('*/api/v1/invoices/7/status', () =>
        HttpResponse.json(
          { status: 409, detail: 'Cannot change invoice status from DRAFT to SENT' },
          { status: 409 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/invoices/7', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Mark as sent' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Cannot change invoice status');
  });

  it('deletes a draft after confirmation', async () => {
    useInvoiceStore('DRAFT');
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const { user } = renderApp({ route: '/invoices/7', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Delete' }));

    expect(await screen.findByRole('heading', { name: 'Invoices' })).toBeInTheDocument();
  });
});
