import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderApp } from '../test/render';
import { server } from '../test/server';

describe('RegisterPage', () => {
  it('shows validation errors without calling the API', async () => {
    const { user } = renderApp({ route: '/register' });

    await user.type(screen.getByLabelText('Email'), 'not-an-email');
    await user.type(screen.getByLabelText('Password'), 'short');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText('Enter your business name')).toBeInTheDocument();
    expect(screen.getByText('Enter a valid email')).toBeInTheDocument();
    expect(screen.getByText('At least 8 characters')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true');
  });

  it('registers and lands on the clients page', async () => {
    let sentBody: unknown;
    server.use(
      http.post('*/api/v1/auth/register', async ({ request }) => {
        sentBody = await request.json();
        return HttpResponse.json(
          {
            accessToken: 'new-token',
            tokenType: 'Bearer',
            expiresAt: '2099-01-01T00:00:00Z',
            user: { id: 2, email: 'new@example.com', businessName: 'New Co' },
          },
          { status: 201 },
        );
      }),
    );
    const { user } = renderApp({ route: '/register' });

    await user.type(screen.getByLabelText('Business name'), 'New Co');
    await user.type(screen.getByLabelText('Email'), 'new@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByRole('heading', { name: 'Clients' })).toBeInTheDocument();
    expect(sentBody).toEqual({
      businessName: 'New Co',
      email: 'new@example.com',
      password: 'password123',
    });
    expect(sessionStorage.getItem('ledgerly.accessToken')).toBe('new-token');
  });

  it('shows the server message when the email is already registered', async () => {
    server.use(
      http.post('*/api/v1/auth/register', () =>
        HttpResponse.json(
          { title: 'Conflict', status: 409, detail: 'An account with this email already exists' },
          { status: 409 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/register' });

    await user.type(screen.getByLabelText('Business name'), 'Acme');
    await user.type(screen.getByLabelText('Email'), 'taken@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'An account with this email already exists',
    );
  });
});
