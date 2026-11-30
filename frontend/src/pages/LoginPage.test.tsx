import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderApp } from '../test/render';
import { server } from '../test/server';

describe('LoginPage and protected routes', () => {
  it('redirects an anonymous visitor from /clients to the login page', async () => {
    renderApp({ route: '/clients' });

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
  });

  it('requires email and password', async () => {
    const { user } = renderApp({ route: '/login' });

    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByText('Enter a valid email')).toBeInTheDocument();
    expect(screen.getByText('Enter your password')).toBeInTheDocument();
  });

  it('logs in and returns to the page the user asked for', async () => {
    const { user } = renderApp({ route: '/clients' });

    await user.type(await screen.findByLabelText('Email'), 'owner@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('heading', { name: 'Clients' })).toBeInTheDocument();
    expect(screen.getByText('Acme Studio')).toBeInTheDocument();
  });

  it('shows the error for wrong credentials', async () => {
    server.use(
      http.post('*/api/v1/auth/login', () =>
        HttpResponse.json(
          { title: 'Unauthorized', status: 401, detail: 'Invalid email or password' },
          { status: 401 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/login' });

    await user.type(screen.getByLabelText('Email'), 'owner@example.com');
    await user.type(screen.getByLabelText('Password'), 'wrong-password');
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password');
  });

  it('restores the session from a stored token and logs out', async () => {
    const { user } = renderApp({ route: '/clients', loggedIn: true });

    expect(await screen.findByRole('heading', { name: 'Clients' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Log out' }));

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    expect(sessionStorage.getItem('ledgerly.accessToken')).toBeNull();
  });

  it('sends the user to login when the token is rejected', async () => {
    server.use(
      http.get('*/api/v1/auth/me', () => HttpResponse.json({ status: 401 }, { status: 401 })),
    );
    renderApp({ route: '/clients', loggedIn: true });

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
  });
});
