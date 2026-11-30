import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate, useParams } from 'react-router';
import { invoicesApi, type InvoiceStatus } from '../api/invoices';
import { StatusBadge } from '../components/StatusBadge';
import { formatMoney } from '../lib/money';

const ACTION_LABELS: Record<InvoiceStatus, string> = {
  DRAFT: 'Move to draft',
  SENT: 'Mark as sent',
  PAID: 'Mark as paid',
  OVERDUE: 'Mark as overdue',
};

export function InvoiceDetailPage() {
  const id = Number(useParams().id);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const invoice = useQuery({ queryKey: ['invoice', id], queryFn: () => invoicesApi.get(id) });

  const changeStatus = useMutation({
    mutationFn: (status: InvoiceStatus) => invoicesApi.changeStatus(id, status),
    onSuccess: async (updated) => {
      queryClient.setQueryData(['invoice', id], updated);
      await queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
  });
  const remove = useMutation({
    mutationFn: () => invoicesApi.remove(id),
    onSuccess: async () => {
      queryClient.removeQueries({ queryKey: ['invoice', id] });
      await queryClient.invalidateQueries({ queryKey: ['invoices'] });
      navigate('/invoices', { replace: true });
    },
  });

  if (invoice.isPending) return <p role="status">Loading invoice…</p>;
  if (invoice.isError) {
    return (
      <p role="alert" className="form-error">
        {invoice.error.message}
      </p>
    );
  }

  const inv = invoice.data;
  const actionError = changeStatus.error ?? remove.error;

  return (
    <section>
      <p>
        <Link to="/invoices">← All invoices</Link>
      </p>
      <div className="page-header">
        <h1>
          Invoice {inv.number} <StatusBadge status={inv.status} />
        </h1>
        <div className="form-actions">
          {inv.allowedTransitions.map((target) => (
            <button
              key={target}
              type="button"
              disabled={changeStatus.isPending}
              onClick={() => changeStatus.mutate(target)}
            >
              {ACTION_LABELS[target]}
            </button>
          ))}
          {inv.status === 'DRAFT' && (
            <>
              <Link to={`/invoices/${inv.id}/edit`} className="button secondary">
                Edit
              </Link>
              <button
                type="button"
                className="danger"
                onClick={() => {
                  if (window.confirm(`Delete draft ${inv.number}?`)) remove.mutate();
                }}
              >
                Delete
              </button>
            </>
          )}
        </div>
      </div>

      {actionError && (
        <p role="alert" className="form-error">
          {actionError.message}
        </p>
      )}

      <dl className="meta">
        <dt>Client</dt>
        <dd>{inv.clientName}</dd>
        <dt>Issued</dt>
        <dd>{inv.issueDate}</dd>
        <dt>Due</dt>
        <dd>{inv.dueDate}</dd>
      </dl>

      <div className="table-scroll">
        <table className="table">
          <thead>
            <tr>
              <th scope="col">Description</th>
              <th scope="col" className="num">
                Qty
              </th>
              <th scope="col" className="num">
                Unit price
              </th>
              <th scope="col" className="num">
                Amount
              </th>
            </tr>
          </thead>
          <tbody>
            {inv.lineItems.map((line) => (
              <tr key={line.id}>
                <td>{line.description}</td>
                <td className="num">{line.quantity}</td>
                <td className="num">{formatMoney(line.unitPrice)}</td>
                <td className="num">{formatMoney(line.lineTotal)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <dl className="totals" aria-label="Totals">
        <dt>Subtotal</dt>
        <dd>{formatMoney(inv.subtotal)}</dd>
        <dt>Tax ({inv.taxRate}%)</dt>
        <dd>{formatMoney(inv.tax)}</dd>
        <dt>Total</dt>
        <dd data-testid="invoice-total">{formatMoney(inv.total)}</dd>
      </dl>

      {inv.notes && <p className="notes">{inv.notes}</p>}
    </section>
  );
}
