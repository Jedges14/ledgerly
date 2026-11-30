import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import App from '../App';
import { AuthProvider } from '../auth/AuthContext';
import { setToken } from '../auth/tokenStore';

interface Options {
  route?: string;
  loggedIn?: boolean;
}

/** Renders the whole app (routes, auth, React Query) at a given URL against the MSW mock API. */
export function renderApp({ route = '/', loggedIn = false }: Options = {}) {
  if (loggedIn) setToken('test-token');
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  const user = userEvent.setup();
  const result = render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[route]}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
  return { user, ...result };
}
