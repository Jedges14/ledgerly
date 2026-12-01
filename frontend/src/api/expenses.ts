import { api } from './http';
import type { Page } from './types';

export interface Category {
  id: number;
  name: string;
}

export interface Expense {
  id: number;
  categoryId: number;
  categoryName: string;
  vendor: string;
  amount: string;
  expenseDate: string;
  notes: string | null;
  receiptId: number | null;
  createdAt: string;
}

export interface ExpenseInput {
  categoryId: number;
  vendor: string;
  amount: string;
  expenseDate: string;
  notes: string | null;
  receiptId: number | null;
}

export interface ExpenseFilters {
  categoryId?: number;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

export const expensesApi = {
  categories: () => api<Category[]>('/api/v1/expense-categories'),
  list: ({ categoryId, from, to, page = 0, size = 20 }: ExpenseFilters = {}) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (categoryId) params.set('categoryId', String(categoryId));
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    return api<Page<Expense>>(`/api/v1/expenses?${params}`);
  },
  get: (id: number) => api<Expense>(`/api/v1/expenses/${id}`),
  create: (input: ExpenseInput) =>
    api<Expense>('/api/v1/expenses', { method: 'POST', body: input }),
  update: (id: number, input: ExpenseInput) =>
    api<Expense>(`/api/v1/expenses/${id}`, { method: 'PUT', body: input }),
  remove: (id: number) => api<void>(`/api/v1/expenses/${id}`, { method: 'DELETE' }),
};
