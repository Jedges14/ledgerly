import type { InvoiceStatus } from '../api/invoices';

const LABELS: Record<InvoiceStatus, string> = {
  DRAFT: 'Draft',
  SENT: 'Sent',
  PAID: 'Paid',
  OVERDUE: 'Overdue',
};

export function statusLabel(status: InvoiceStatus): string {
  return LABELS[status];
}
