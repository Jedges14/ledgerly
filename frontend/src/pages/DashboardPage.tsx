import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router';
import { dashboardApi } from '../api/dashboard';
import { ExpensesByCategoryChart } from '../components/ExpensesByCategoryChart';
import { SponsoredSlot } from '../components/SponsoredSlot';
import { formatMoney } from '../lib/money';

function currentMonth(): string {
  return new Date().toISOString().slice(0, 7); // UTC, matching the API
}

function monthLabel(month: string): string {
  const [year, m] = month.split('-').map(Number);
  return new Date(Date.UTC(year, m - 1, 1)).toLocaleString(undefined, {
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  });
}

function signedMoney(value: string): string {
  return value.startsWith('-') ? `−${formatMoney(value.slice(1))}` : formatMoney(value);
}

export function DashboardPage() {
  const [params, setParams] = useSearchParams();
  const month = params.get('month') ?? currentMonth();
  const summary = useQuery({
    queryKey: ['dashboard', month],
    queryFn: () => dashboardApi.summary(month),
    placeholderData: keepPreviousData,
  });

  const s = summary.data;

  return (
    <section>
      <div className="page-header">
        <h1>Dashboard</h1>
        <label className="month-picker">
          Month
          <input
            type="month"
            value={month}
            onChange={(e) => e.target.value && setParams({ month: e.target.value })}
          />
        </label>
      </div>

      {summary.isPending && <p role="status">Loading summary…</p>}
      {summary.isError && (
        <p role="alert" className="form-error">
          Could not load the dashboard: {summary.error.message}
        </p>
      )}

      {s && (
        <>
          <div className="tiles">
            <div className="tile">
              <span className="tile-label">Revenue · {monthLabel(s.month)}</span>
              <span className="tile-value" data-testid="revenue">
                {formatMoney(s.revenue)}
              </span>
              <span className="tile-note">Invoices paid this month</span>
            </div>
            <div className="tile">
              <span className="tile-label">Outstanding</span>
              <span className="tile-value" data-testid="outstanding">
                {formatMoney(s.outstandingTotal)}
              </span>
              <span className="tile-note">
                <Link to="/invoices?status=SENT">
                  {s.outstandingCount} {s.outstandingCount === 1 ? 'invoice' : 'invoices'} open
                </Link>
                {s.overdueCount > 0 && (
                  <>
                    {' · '}
                    <Link to="/invoices?status=OVERDUE" className="overdue">
                      ⚠ {s.overdueCount} overdue
                    </Link>
                  </>
                )}
              </span>
            </div>
            <div className="tile">
              <span className="tile-label">Expenses · {monthLabel(s.month)}</span>
              <span className="tile-value" data-testid="expenses">
                {formatMoney(s.expensesTotal)}
              </span>
              <span className="tile-note">
                <Link to={`/expenses?from=${s.month}-01`}>View expenses</Link>
              </span>
            </div>
            <div className="tile">
              <span className="tile-label">Net · {monthLabel(s.month)}</span>
              <span className="tile-value" data-testid="net">
                {signedMoney(s.net)}
              </span>
              <span className="tile-note">Revenue minus expenses</span>
            </div>
          </div>

          <h2>Expenses by category</h2>
          {s.expensesByCategory.length === 0 ? (
            <p className="empty">No expenses recorded for {monthLabel(s.month)}.</p>
          ) : (
            <ExpensesByCategoryChart data={s.expensesByCategory} />
          )}
        </>
      )}

      <SponsoredSlot />
    </section>
  );
}
