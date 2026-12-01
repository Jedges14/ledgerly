import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it, vi } from 'vitest';
import { makeExpense, useExpenseApi } from '../test/expenseFixtures';
import { renderApp } from '../test/render';
import { server } from '../test/server';

describe('ExpensesPage', () => {
  it('lists expenses with category, amount and a receipt marker', async () => {
    useExpenseApi([makeExpense({ amount: '1234.5', receiptId: 9 })]);
    renderApp({ route: '/expenses', loggedIn: true });

    const row = (await screen.findByText('Cafe Nero')).closest('tr')!;
    expect(within(row).getByText('Meals')).toBeInTheDocument();
    expect(within(row).getByText('$1,234.50')).toBeInTheDocument();
    expect(within(row).getByText(/receipt/)).toBeInTheDocument();
  });

  it('sends category and date filters to the API', async () => {
    const requested = useExpenseApi([]);
    const { user } = renderApp({ route: '/expenses', loggedIn: true });
    await screen.findByText('No expenses match these filters.');
    await screen.findByRole('option', { name: 'Software' });

    await user.selectOptions(screen.getByLabelText('Category'), 'Software');
    await user.type(screen.getByLabelText('From'), '2026-11-01');
    await user.type(screen.getByLabelText('To'), '2026-11-30');

    await screen.findByText('No expenses match these filters.');
    const last = requested.at(-1)!;
    expect(last.searchParams.get('categoryId')).toBe('2');
    expect(last.searchParams.get('from')).toBe('2026-11-01');
    expect(last.searchParams.get('to')).toBe('2026-11-30');
  });

  it('deletes an expense after confirmation', async () => {
    useExpenseApi();
    let deleted = false;
    server.use(
      http.delete('*/api/v1/expenses/5', () => {
        deleted = true;
        return new HttpResponse(null, { status: 204 });
      }),
    );
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const { user } = renderApp({ route: '/expenses', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Delete Cafe Nero' }));

    await vi.waitFor(() => expect(deleted).toBe(true));
  });

  it('offers both receipt scanning and manual entry', async () => {
    useExpenseApi([]);
    renderApp({ route: '/expenses', loggedIn: true });

    expect(await screen.findByRole('link', { name: 'Scan receipt' })).toHaveAttribute(
      'href',
      '/expenses/scan',
    );
    expect(screen.getByRole('link', { name: 'Add manually' })).toHaveAttribute(
      'href',
      '/expenses/new',
    );
  });
});
