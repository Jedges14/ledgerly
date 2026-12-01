import { fireEvent, screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import type { DashboardSummary } from '../api/dashboard';
import { renderApp } from '../test/render';
import { server } from '../test/server';

function summary(overrides: Partial<DashboardSummary> = {}): DashboardSummary {
  return {
    month: '2026-11',
    revenue: '1650.00',
    outstandingTotal: '2310.5',
    outstandingCount: 3,
    overdueCount: 1,
    expensesTotal: '160.50',
    net: '1489.50',
    expensesByCategory: [
      { category: 'Software', total: '120.50' },
      { category: 'Meals', total: '40.00' },
    ],
    ...overrides,
  };
}

function useSummary(data: (month: string | null) => DashboardSummary) {
  const requested: (string | null)[] = [];
  server.use(
    http.get('*/api/v1/dashboard/summary', ({ request }) => {
      const month = new URL(request.url).searchParams.get('month');
      requested.push(month);
      return HttpResponse.json(data(month));
    }),
  );
  return requested;
}

describe('DashboardPage', () => {
  it('is the home page after login and shows the four tiles', async () => {
    useSummary(() => summary());
    renderApp({ route: '/', loggedIn: true });

    expect(await screen.findByTestId('revenue')).toHaveTextContent('$1,650.00');
    expect(screen.getByTestId('outstanding')).toHaveTextContent('$2,310.50');
    expect(screen.getByTestId('expenses')).toHaveTextContent('$160.50');
    expect(screen.getByTestId('net')).toHaveTextContent('$1,489.50');
    expect(screen.getByRole('link', { name: '3 invoices open' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /1 overdue/ })).toHaveAttribute(
      'href',
      '/invoices?status=OVERDUE',
    );
    expect(screen.getAllByText(/November 2026/).length).toBeGreaterThan(0);
  });

  it('shows expenses by category with a table view of the same numbers', async () => {
    useSummary(() => summary());
    renderApp({ route: '/', loggedIn: true });

    const figure = await screen.findByRole('figure', { name: 'Expenses by category' });
    const table = within(figure).getByRole('table');
    const rows = within(table).getAllByRole('row');
    expect(rows[1]).toHaveTextContent('Software$120.50');
    expect(rows[2]).toHaveTextContent('Meals$40.00');
  });

  it('shows a negative net with a minus sign', async () => {
    useSummary(() => summary({ revenue: '0.00', net: '-30.00' }));
    renderApp({ route: '/', loggedIn: true });

    expect(await screen.findByTestId('net')).toHaveTextContent('−$30.00');
  });

  it('loads another month when the picker changes', async () => {
    const requested = useSummary((month) =>
      summary({ month: month ?? '2026-11', expensesByCategory: [] }),
    );
    renderApp({ route: '/?month=2026-11', loggedIn: true });
    await screen.findByTestId('revenue');

    // jsdom can't type into <input type="month"> key by key; a picker selection is a change event.
    fireEvent.change(screen.getByLabelText('Month'), { target: { value: '2026-10' } });

    expect(await screen.findByText('No expenses recorded for October 2026.')).toBeInTheDocument();
    expect(requested.at(-1)).toBe('2026-10');
  });

  it('shows an error if the summary fails', async () => {
    server.use(
      http.get('*/api/v1/dashboard/summary', () =>
        HttpResponse.json({ status: 500, detail: 'An unexpected error occurred' }, { status: 500 }),
      ),
    );
    renderApp({ route: '/', loggedIn: true });

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not load the dashboard');
  });
});
