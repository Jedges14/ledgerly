import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router';
import { expensesApi, type Expense } from '../api/expenses';
import { formatMoney } from '../lib/money';

const PAGE_SIZE = 20;

export function ExpensesPage() {
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const categoryId = params.get('categoryId') ? Number(params.get('categoryId')) : undefined;
  const from = params.get('from') ?? undefined;
  const to = params.get('to') ?? undefined;
  const page = Number(params.get('page') ?? 0);

  const categories = useQuery({ queryKey: ['categories'], queryFn: expensesApi.categories });
  const expenses = useQuery({
    queryKey: ['expenses', { categoryId, from, to, page }],
    queryFn: () => expensesApi.list({ categoryId, from, to, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
  });
  const remove = useMutation({
    mutationFn: expensesApi.remove,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['expenses'] }),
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

  const onDelete = (expense: Expense) => {
    if (window.confirm(`Delete the ${expense.vendor} expense?`)) remove.mutate(expense.id);
  };

  return (
    <section>
      <div className="page-header">
        <h1>Expenses</h1>
        <div className="form-actions">
          <Link to="/expenses/scan" className="button">
            Scan receipt
          </Link>
          <Link to="/expenses/new" className="button secondary">
            Add manually
          </Link>
        </div>
      </div>

      <div className="filters">
        <label>
          Category
          <select
            value={categoryId ?? ''}
            onChange={(e) => setFilter('categoryId', e.target.value)}
          >
            <option value="">All categories</option>
            {categories.data?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          From
          <input
            type="date"
            value={from ?? ''}
            onChange={(e) => setFilter('from', e.target.value)}
          />
        </label>
        <label>
          To
          <input type="date" value={to ?? ''} onChange={(e) => setFilter('to', e.target.value)} />
        </label>
      </div>

      {(expenses.isError || remove.isError) && (
        <p role="alert" className="form-error">
          {(expenses.error ?? remove.error)?.message}
        </p>
      )}
      {expenses.isPending && <p role="status">Loading expenses…</p>}
      {expenses.data && expenses.data.content.length === 0 && (
        <p className="empty">No expenses match these filters.</p>
      )}

      {expenses.data && expenses.data.content.length > 0 && (
        <>
          <div className="table-scroll">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Date</th>
                  <th scope="col">Vendor</th>
                  <th scope="col">Category</th>
                  <th scope="col" className="num">
                    Amount
                  </th>
                  <th scope="col">
                    <span className="visually-hidden">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {expenses.data.content.map((e) => (
                  <tr key={e.id}>
                    <td>{e.expenseDate}</td>
                    <td>
                      {e.vendor}
                      {e.receiptId && <span className="muted"> · receipt</span>}
                    </td>
                    <td>{e.categoryName}</td>
                    <td className="num">{formatMoney(e.amount)}</td>
                    <td className="card-actions">
                      <Link
                        to={`/expenses/${e.id}/edit`}
                        className="button secondary"
                        aria-label={`Edit ${e.vendor}`}
                      >
                        Edit
                      </Link>
                      <button
                        type="button"
                        className="danger"
                        aria-label={`Delete ${e.vendor}`}
                        onClick={() => onDelete(e)}
                      >
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {expenses.data.totalPages > 1 && (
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
                Page {page + 1} of {expenses.data.totalPages}
              </span>
              <button
                type="button"
                className="secondary"
                disabled={page + 1 >= expenses.data.totalPages}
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
