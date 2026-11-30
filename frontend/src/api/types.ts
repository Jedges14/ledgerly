export interface User {
  id: number;
  email: string;
  businessName: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresAt: string;
  user: User;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Client {
  id: number;
  name: string;
  email: string | null;
  address: string | null;
  createdAt: string;
}

export interface ClientInput {
  name: string;
  email?: string | null;
  address?: string | null;
}
