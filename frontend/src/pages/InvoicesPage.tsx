import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router';
import { clientsApi } from '../api/clients';
import { INVOICE_STATUSES, invoicesApi, type InvoiceStatus } from '../api/invoices';
import { StatusBadge } from '../components/StatusBadge';
import { statusLabel } from '../lib/invoiceStatus';
import { formatMoney } from '../lib/money';

const PAGE_SIZE = 20;

export function InvoicesPage() {
  // Filters live in the URL so they survive reloads and can be shared.
  const [params, setParams] = useSearchParams();
  const status = (params.get('status') as InvoiceStatus | null) ?? undefined;
  const clientId = params.get('clientId') ? Number(params.get('clientId')) : undefined;
  const page = Number(params.get('page') ?? 0);

  const clients = useQuery({ queryKey: ['clients'], queryFn: () => clientsApi.list() });
  const invoices = useQuery({
    queryKey: ['invoices', { status, clientId, page }],
    queryFn: () => invoicesApi.list({ status, clientId, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
  });

  const setFilter = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    next.delete('page');
    setParams(next);
  };

  const goToPage = (target: number) => {
    const next = new URLSearchParams(params);
    next.set('page', String(target));
    setParams(next);
  };

  return (
    <section>
      <div className="page-header">
        <h1>Invoices</h1>
        <Link to="/invoices/new" className="button">
          New invoice
        </Link>
      </div>

      <div className="filters">
        <label>
          Status
          <select value={status ?? ''} onChange={(e) => setFilter('status', e.target.value)}>
            <option value="">All statuses</option>
            {INVOICE_STATUSES.map((s) => (
              <option key={s} value={s}>
                {statusLabel(s)}
              </option>
            ))}
          </select>
        </label>
        <label>
          Client
          <select value={clientId ?? ''} onChange={(e) => setFilter('clientId', e.target.value)}>
            <option value="">All clients</option>
            {clients.data?.content.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </label>
      </div>

      {invoices.isPending && <p role="status">Loading invoices…</p>}
      {invoices.isError && (
        <p role="alert" className="form-error">
          Could not load invoices: {invoices.error.message}
        </p>
      )}
      {invoices.data && invoices.data.content.length === 0 && (
        <p className="empty">No invoices match these filters.</p>
      )}

      {invoices.data && invoices.data.content.length > 0 && (
        <>
          <div className="table-scroll">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Number</th>
                  <th scope="col">Client</th>
                  <th scope="col">Issued</th>
                  <th scope="col">Due</th>
                  <th scope="col">Status</th>
                  <th scope="col" className="num">
                    Total
                  </th>
                </tr>
              </thead>
              <tbody>
                {invoices.data.content.map((inv) => (
                  <tr key={inv.id}>
                    <td>
                      <Link to={`/invoices/${inv.id}`}>{inv.number}</Link>
                    </td>
                    <td>{inv.clientName}</td>
                    <td>{inv.issueDate}</td>
                    <td>{inv.dueDate}</td>
                    <td>
                      <StatusBadge status={inv.status} />
                    </td>
                    <td className="num">{formatMoney(inv.total)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {invoices.data.totalPages > 1 && (
            <nav className="pagination" aria-label="Pagination">
              <button
                type="button"
                className="secondary"
                disabled={page === 0}
                onClick={() => goToPage(page - 1)}
              >
                Previous
              </button>
              <span>
                Page {page + 1} of {invoices.data.totalPages}
              </span>
              <button
                type="button"
                className="secondary"
                disabled={page + 1 >= invoices.data.totalPages}
                onClick={() => goToPage(page + 1)}
              >
                Next
              </button>
            </nav>
          )}
        </>
      )}
    </section>
  );
}
