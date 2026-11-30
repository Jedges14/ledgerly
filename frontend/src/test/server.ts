import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import type { Client, User } from '../api/types';

/** Mock API for component tests. Tests override handlers with server.use(...) as needed. */
export const testUser: User = { id: 1, email: 'owner@example.com', businessName: 'Acme Studio' };

export const authResponse = {
  accessToken: 'test-token',
  tokenType: 'Bearer',
  expiresAt: '2099-01-01T00:00:00Z',
  user: testUser,
};

export function page<T>(content: T[]) {
  return { content, page: 0, size: 100, totalElements: content.length, totalPages: 1 };
}

export const sampleClient: Client = {
  id: 10,
  name: 'Northwind',
  email: 'billing@northwind.example',
  address: '1 Main St',
  createdAt: '2026-11-29T20:00:00Z',
};

export const server = setupServer(
  http.get('*/api/v1/auth/me', () => HttpResponse.json(testUser)),
  http.post('*/api/v1/auth/login', () => HttpResponse.json(authResponse)),
  http.post('*/api/v1/auth/register', () => HttpResponse.json(authResponse, { status: 201 })),
  http.get('*/api/v1/clients', () => HttpResponse.json(page([sampleClient]))),
);
