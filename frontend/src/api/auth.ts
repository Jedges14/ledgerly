import { api } from './http';
import type { AuthResponse, User } from './types';

export interface RegisterInput {
  email: string;
  password: string;
  businessName: string;
}

export interface LoginInput {
  email: string;
  password: string;
}

export const authApi = {
  register: (input: RegisterInput) =>
    api<AuthResponse>('/api/v1/auth/register', { method: 'POST', body: input }),
  login: (input: LoginInput) =>
    api<AuthResponse>('/api/v1/auth/login', { method: 'POST', body: input }),
  me: () => api<User>('/api/v1/auth/me'),
  google: (idToken: string) =>
    api<AuthResponse>('/api/v1/auth/google', { method: 'POST', body: { idToken } }),
};
