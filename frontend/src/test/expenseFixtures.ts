import { http, HttpResponse } from 'msw';
import type { Expense } from '../api/expenses';
import type { Receipt } from '../api/receipts';
import { page, server } from './server';

export const categories = [
  { id: 1, name: 'Meals' },
  { id: 2, name: 'Software' },
  { id: 3, name: 'Travel' },
];

export function makeExpense(overrides: Partial<Expense> = {}): Expense {
  return {
    id: 5,
    categoryId: 1,
    categoryName: 'Meals',
    vendor: 'Cafe Nero',
    amount: '8.50',
    expenseDate: '2026-11-28',
    notes: null,
    receiptId: null,
    createdAt: '2026-11-29T20:00:00Z',
    ...overrides,
  };
}

export function makeReceipt(overrides: Partial<Receipt> = {}): Receipt {
  return {
    id: 9,
    status: 'EXTRACTED',
    extracted: {
      vendor: 'STARBUCKS',
      date: '2026-03-14',
      total: '4.95',
      currency: 'USD',
      confidence: 0.87,
    },
    failureReason: null,
    model: 'fake',
    latencyMs: 12,
    createdAt: '2026-11-29T20:00:00Z',
    ...overrides,
  };
}

/** Categories plus an expenses list that records the query string of each request. */
export function useExpenseApi(expenses: Expense[] = [makeExpense()]) {
  const requested: URL[] = [];
  server.use(
    http.get('*/api/v1/expense-categories', () => HttpResponse.json(categories)),
    http.get('*/api/v1/expenses', ({ request }) => {
      requested.push(new URL(request.url));
      return HttpResponse.json(page(expenses));
    }),
  );
  return requested;
}
