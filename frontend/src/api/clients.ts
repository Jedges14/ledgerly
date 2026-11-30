import { api } from './http';
import type { Client, ClientInput, Page } from './types';

export const clientsApi = {
  list: (page = 0, size = 100) => api<Page<Client>>(`/api/v1/clients?page=${page}&size=${size}`),
  create: (input: ClientInput) => api<Client>('/api/v1/clients', { method: 'POST', body: input }),
  update: (id: number, input: ClientInput) =>
    api<Client>(`/api/v1/clients/${id}`, { method: 'PUT', body: input }),
  remove: (id: number) => api<void>(`/api/v1/clients/${id}`, { method: 'DELETE' }),
};
