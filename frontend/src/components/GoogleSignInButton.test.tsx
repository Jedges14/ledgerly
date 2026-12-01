import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderApp } from '../test/render';
import { authResponse, server } from '../test/server';

// No real Google/Firebase calls in tests: the sign-in helper is mocked.
const googleMock = vi.hoisted(() => ({
  configured: true,
  getGoogleIdToken: vi.fn<() => Promise<string>>(),
}));
vi.mock('../lib/googleSignIn', () => ({
  googleSignInConfigured: () => googleMock.configured,
  getGoogleIdToken: googleMock.getGoogleIdToken,
}));

describe('Continue with Google', () => {
  beforeEach(() => {
    googleMock.configured = true;
    googleMock.getGoogleIdToken.mockReset();
  });

  it('signs up with the Google ID token and continues to Clients, like email sign-up', async () => {
    let sentToken: string | undefined;
    server.use(
      http.post('*/api/v1/auth/google', async ({ request }) => {
        sentToken = ((await request.json()) as { idToken: string }).idToken;
        return HttpResponse.json(authResponse);
      }),
    );
    googleMock.getGoogleIdToken.mockResolvedValue('google-id-token');
    const { user } = renderApp({ route: '/register' });

    await user.click(await screen.findByRole('button', { name: 'Continue with Google' }));

    expect(await screen.findByRole('heading', { name: 'Clients' })).toBeInTheDocument();
    expect(sentToken).toBe('google-id-token');
    expect(sessionStorage.getItem('ledgerly.accessToken')).toBe('test-token');
  });

  it('is also on the login page, above the email form', async () => {
    renderApp({ route: '/login' });

    expect(await screen.findByRole('button', { name: 'Continue with Google' })).toBeInTheDocument();
    expect(screen.getByRole('separator')).toHaveTextContent('or');
  });

  it('stays quiet if the user closes the Google popup', async () => {
    googleMock.getGoogleIdToken.mockRejectedValue(
      Object.assign(new Error('closed'), { code: 'auth/popup-closed-by-user' }),
    );
    const { user } = renderApp({ route: '/login' });

    await user.click(await screen.findByRole('button', { name: 'Continue with Google' }));

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Continue with Google' })).toBeEnabled();
  });

  it('shows an error when the server rejects the Google token', async () => {
    server.use(
      http.post('*/api/v1/auth/google', () =>
        HttpResponse.json({ status: 401, detail: 'Invalid email or password' }, { status: 401 }),
      ),
    );
    googleMock.getGoogleIdToken.mockResolvedValue('bad-token');
    const { user } = renderApp({ route: '/login' });

    await user.click(await screen.findByRole('button', { name: 'Continue with Google' }));

    expect(await screen.findByRole('alert')).toBeInTheDocument();
  });

  it('is hidden when Google sign-in is not configured', async () => {
    googleMock.configured = false;
    renderApp({ route: '/login' });

    await screen.findByRole('heading', { name: 'Log in' });
    expect(screen.queryByRole('button', { name: 'Continue with Google' })).not.toBeInTheDocument();
  });
});
