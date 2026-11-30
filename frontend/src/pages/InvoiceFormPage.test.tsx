import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import type { InvoiceInput } from '../api/invoices';
import { makeInvoice } from '../test/invoiceFixtures';
import { renderApp } from '../test/render';
import { page, server } from '../test/server';

function line(index: number) {
  return within(screen.getByRole('group', { name: `Line ${index}` }));
}

describe('InvoiceFormPage', () => {
  it('validates required fields, amounts and dates', async () => {
    const { user } = renderApp({ route: '/invoices/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Northwind' });

    await user.clear(line(1).getByLabelText('Quantity'));
    await user.type(line(1).getByLabelText('Quantity'), '0');
    await user.type(line(1).getByLabelText('Unit price'), '1.234');
    await user.clear(screen.getByLabelText('Due date'));
    await user.type(screen.getByLabelText('Due date'), '2000-01-01');
    await user.click(screen.getByRole('button', { name: 'Create invoice' }));

    expect(await screen.findByText('Choose a client')).toBeInTheDocument();
    expect(screen.getByText('Description is required')).toBeInTheDocument();
    expect(screen.getByText('Quantity must be greater than 0')).toBeInTheDocument();
    expect(
      screen.getByText('Unit price must be a number with up to 2 decimals'),
    ).toBeInTheDocument();
    expect(screen.getByText('Due date must be on or after the issue date')).toBeInTheDocument();
  });

  it('previews totals with exact decimal math as lines change', async () => {
    const { user } = renderApp({ route: '/invoices/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Northwind' });

    await user.clear(line(1).getByLabelText('Quantity'));
    await user.type(line(1).getByLabelText('Quantity'), '1.5');
    await user.type(line(1).getByLabelText('Unit price'), '33.33');
    await user.click(screen.getByRole('button', { name: 'Add line' }));
    await user.clear(line(2).getByLabelText('Quantity'));
    await user.type(line(2).getByLabelText('Quantity'), '12');
    await user.type(line(2).getByLabelText('Unit price'), '10');
    await user.clear(screen.getByLabelText('Tax rate (%)'));
    await user.type(screen.getByLabelText('Tax rate (%)'), '8.25');

    // 1.5 × 33.33 = 49.995 → 50.00; + 120.00 = 170.00; tax 14.025 → 14.03
    expect(screen.getByTestId('preview-total')).toHaveTextContent('$184.03');

    await user.click(screen.getByRole('button', { name: 'Remove line 2' }));
    expect(screen.getByTestId('preview-total')).toHaveTextContent('$54.13');
    expect(screen.getByRole('button', { name: 'Remove line 1' })).toBeDisabled();
  });

  it('creates the invoice with decimal strings and opens it', async () => {
    let sent: InvoiceInput | undefined;
    server.use(
      http.post('*/api/v1/invoices', async ({ request }) => {
        sent = (await request.json()) as InvoiceInput;
        return HttpResponse.json(makeInvoice({ id: 42, number: 'INV-00042' }), { status: 201 });
      }),
      http.get('*/api/v1/invoices/42', () =>
        HttpResponse.json(makeInvoice({ id: 42, number: 'INV-00042' })),
      ),
    );
    const { user } = renderApp({ route: '/invoices/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Northwind' });

    await user.selectOptions(screen.getByLabelText('Client'), 'Northwind');
    await user.type(line(1).getByLabelText('Description'), '  Logo design ');
    await user.type(line(1).getByLabelText('Unit price'), '120');
    await user.click(screen.getByRole('button', { name: 'Create invoice' }));

    expect(await screen.findByRole('heading', { name: /Invoice INV-00042/ })).toBeInTheDocument();
    expect(sent).toMatchObject({
      clientId: 10,
      taxRate: '0',
      notes: null,
      lineItems: [{ description: 'Logo design', quantity: '1', unitPrice: '120' }],
    });
  });

  it('shows server field errors', async () => {
    server.use(
      http.post('*/api/v1/invoices', () =>
        HttpResponse.json(
          { status: 400, detail: 'Validation failed', errors: { clientId: 'Unknown client' } },
          { status: 400 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/invoices/new', loggedIn: true });
    await screen.findByRole('option', { name: 'Northwind' });

    await user.selectOptions(screen.getByLabelText('Client'), 'Northwind');
    await user.type(line(1).getByLabelText('Description'), 'Work');
    await user.type(line(1).getByLabelText('Unit price'), '5');
    await user.click(screen.getByRole('button', { name: 'Create invoice' }));

    expect(await screen.findByText('Unknown client')).toBeInTheDocument();
  });

  it('asks for a client first when there are none', async () => {
    server.use(http.get('*/api/v1/clients', () => HttpResponse.json(page([]))));
    renderApp({ route: '/invoices/new', loggedIn: true });

    expect(await screen.findByRole('link', { name: 'go to Clients' })).toBeInTheDocument();
  });

  it('loads a draft into the edit form', async () => {
    server.use(http.get('*/api/v1/invoices/7', () => HttpResponse.json(makeInvoice())));
    renderApp({ route: '/invoices/7/edit', loggedIn: true });

    expect(await screen.findByRole('heading', { name: 'Edit INV-00001' })).toBeInTheDocument();
    expect(line(2).getByLabelText('Description')).toHaveValue('Hosting');
    expect(screen.getByTestId('preview-total')).toHaveTextContent('$184.03');
  });

  it('refuses to edit an invoice that is not a draft', async () => {
    server.use(
      http.get('*/api/v1/invoices/7', () => HttpResponse.json(makeInvoice({ status: 'SENT' }))),
    );
    renderApp({ route: '/invoices/7/edit', loggedIn: true });

    expect(await screen.findByText('Only draft invoices can be edited.')).toBeInTheDocument();
  });
});
