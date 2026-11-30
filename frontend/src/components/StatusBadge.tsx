import type { InvoiceStatus } from '../api/invoices';
import { statusLabel } from '../lib/invoiceStatus';

export function StatusBadge({ status }: { status: InvoiceStatus }) {
  return <span className={`badge badge--${status.toLowerCase()}`}>{statusLabel(status)}</span>;
}
