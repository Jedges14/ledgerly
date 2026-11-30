import type { Invoice, InvoiceStatus, InvoiceSummary } from '../api/invoices';

const ALLOWED: Record<InvoiceStatus, InvoiceStatus[]> = {
  DRAFT: ['SENT'],
  SENT: ['PAID', 'OVERDUE'],
  OVERDUE: ['PAID'],
  PAID: [],
};

export function makeInvoice(overrides: Partial<Invoice> = {}): Invoice {
  const status = overrides.status ?? 'DRAFT';
  return {
    id: 7,
    number: 'INV-00001',
    clientId: 10,
    clientName: 'Northwind',
    issueDate: '2026-11-29',
    dueDate: '2026-12-29',
    status,
    allowedTransitions: ALLOWED[status],
    taxRate: '8.25',
    notes: 'Net 30',
    lineItems: [
      {
        id: 1,
        description: 'Logo design',
        quantity: '1.50',
        unitPrice: '33.33',
        lineTotal: '50.00',
      },
      { id: 2, description: 'Hosting', quantity: '12.00', unitPrice: '10.00', lineTotal: '120.00' },
    ],
    subtotal: '170.00',
    tax: '14.03',
    total: '184.03',
    ...overrides,
  };
}

export function summaryOf(invoice: Invoice): InvoiceSummary {
  const { id, number, clientId, clientName, issueDate, dueDate, status, total } = invoice;
  return { id, number, clientId, clientName, issueDate, dueDate, status, total };
}

export { ALLOWED };
