import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it, vi } from 'vitest';
import type { Client } from '../api/types';
import { renderApp } from '../test/render';
import { page, sampleClient, server } from '../test/server';

/** In-memory clients API so create/edit/delete round-trip through React Query. */
function useClientStore(initial: Client[]) {
  let clients = [...initial];
  let nextId = 100;
  server.use(
    http.get('*/api/v1/clients', () => HttpResponse.json(page(clients))),
    http.post('*/api/v1/clients', async ({ request }) => {
      const body = (await request.json()) as Partial<Client>;
      const created = {
        id: nextId++,
        name: body.name ?? '',
        email: body.email ?? null,
        address: body.address ?? null,
        createdAt: '2026-11-29T21:00:00Z',
      };
      clients = [...clients, created];
      return HttpResponse.json(created, { status: 201 });
    }),
    http.put('*/api/v1/clients/:id', async ({ params, request }) => {
      const body = (await request.json()) as Partial<Client>;
      clients = clients.map((c) => (c.id === Number(params.id) ? { ...c, ...body } : c));
      return HttpResponse.json(clients.find((c) => c.id === Number(params.id)));
    }),
    http.delete('*/api/v1/clients/:id', ({ params }) => {
      clients = clients.filter((c) => c.id !== Number(params.id));
      return new HttpResponse(null, { status: 204 });
    }),
  );
}

describe('ClientsPage', () => {
  it('lists the user’s clients', async () => {
    renderApp({ route: '/clients', loggedIn: true });

    const list = await screen.findByRole('list', { name: 'Clients' });
    expect(within(list).getByText('Northwind')).toBeInTheDocument();
    expect(within(list).getByText('billing@northwind.example')).toBeInTheDocument();
  });

  it('shows an empty state', async () => {
    server.use(http.get('*/api/v1/clients', () => HttpResponse.json(page([]))));
    renderApp({ route: '/clients', loggedIn: true });

    expect(await screen.findByText(/No clients yet/)).toBeInTheDocument();
  });

  it('validates the new-client form', async () => {
    const { user } = renderApp({ route: '/clients', loggedIn: true });
    await screen.findByRole('list', { name: 'Clients' });

    await user.click(screen.getByText('New client'));
    await user.type(screen.getByLabelText('Client email'), 'nope');
    await user.click(screen.getByRole('button', { name: 'Add client' }));

    expect(await screen.findByText('Name is required')).toBeInTheDocument();
    expect(screen.getByText('Enter a valid email')).toBeInTheDocument();
  });

  it('creates a client and shows it in the list', async () => {
    useClientStore([sampleClient]);
    const { user } = renderApp({ route: '/clients', loggedIn: true });
    await screen.findByRole('list', { name: 'Clients' });

    await user.click(screen.getByText('New client'));
    await user.type(screen.getByLabelText('Client name'), 'Contoso');
    await user.click(screen.getByRole('button', { name: 'Add client' }));

    const list = screen.getByRole('list', { name: 'Clients' });
    expect(await within(list).findByText('Contoso')).toBeInTheDocument();
  });

  it('edits a client', async () => {
    useClientStore([sampleClient]);
    const { user } = renderApp({ route: '/clients', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Edit Northwind' }));
    const form = screen.getByRole('form', { name: 'Save client' });
    const name = within(form).getByLabelText('Client name');
    await user.clear(name);
    await user.type(name, 'Northwind Traders');
    await user.click(within(form).getByRole('button', { name: 'Save client' }));

    expect(
      await screen.findByText('Northwind Traders', { selector: 'strong' }),
    ).toBeInTheDocument();
  });

  it('deletes a client after confirmation', async () => {
    useClientStore([sampleClient]);
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const { user } = renderApp({ route: '/clients', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Delete Northwind' }));

    expect(await screen.findByText(/No clients yet/)).toBeInTheDocument();
  });
});
