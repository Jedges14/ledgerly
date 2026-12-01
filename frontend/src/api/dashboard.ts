import { api } from './http';

export interface DashboardSummary {
  month: string;
  revenue: string;
  outstandingTotal: string;
  outstandingCount: number;
  overdueCount: number;
  expensesTotal: string;
  net: string;
  expensesByCategory: { category: string; total: string }[];
}

export const dashboardApi = {
  summary: (month?: string) =>
    api<DashboardSummary>(`/api/v1/dashboard/summary${month ? `?month=${month}` : ''}`),
};
