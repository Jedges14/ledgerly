import { api } from './http';
import type { Page } from './types';

export type InvoiceStatus = 'DRAFT' | 'SENT' | 'PAID' | 'OVERDUE';
export const INVOICE_STATUSES: InvoiceStatus[] = ['DRAFT', 'SENT', 'PAID', 'OVERDUE'];

export interface LineItem {
  id: number;
  description: string;
  quantity: string;
  unitPrice: string;
  lineTotal: string;
}

export interface Invoice {
  id: number;
  number: string;
  clientId: number;
  clientName: string;
  issueDate: string;
  dueDate: string;
  status: InvoiceStatus;
  allowedTransitions: InvoiceStatus[];
  taxRate: string;
  notes: string | null;
  lineItems: LineItem[];
  subtotal: string;
  tax: string;
  total: string;
}

export interface InvoiceSummary {
  id: number;
  number: string;
  clientId: number;
  clientName: string;
  issueDate: string;
  dueDate: string;
  status: InvoiceStatus;
  total: string;
}

export interface InvoiceInput {
  clientId: number;
  issueDate: string;
  dueDate: string;
  taxRate: string;
  notes: string | null;
  lineItems: { description: string; quantity: string; unitPrice: string }[];
}

export interface InvoiceFilters {
  status?: InvoiceStatus;
  clientId?: number;
  page?: number;
  size?: number;
}

export const invoicesApi = {
  list: ({ status, clientId, page = 0, size = 20 }: InvoiceFilters = {}) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (status) params.set('status', status);
    if (clientId) params.set('clientId', String(clientId));
    return api<Page<InvoiceSummary>>(`/api/v1/invoices?${params}`);
  },
  get: (id: number) => api<Invoice>(`/api/v1/invoices/${id}`),
  create: (input: InvoiceInput) =>
    api<Invoice>('/api/v1/invoices', { method: 'POST', body: input }),
  update: (id: number, input: InvoiceInput) =>
    api<Invoice>(`/api/v1/invoices/${id}`, { method: 'PUT', body: input }),
  changeStatus: (id: number, status: InvoiceStatus) =>
    api<Invoice>(`/api/v1/invoices/${id}/status`, { method: 'POST', body: { status } }),
  remove: (id: number) => api<void>(`/api/v1/invoices/${id}`, { method: 'DELETE' }),
};
