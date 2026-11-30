import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { clientsApi } from '../api/clients';
import type { Client, ClientInput } from '../api/types';
import { ClientForm } from '../components/ClientForm';

export function ClientsPage() {
  const queryClient = useQueryClient();
  const [editingId, setEditingId] = useState<number | null>(null);
  const clients = useQuery({ queryKey: ['clients'], queryFn: () => clientsApi.list() });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['clients'] });
  const create = useMutation({ mutationFn: clientsApi.create, onSuccess: invalidate });
  const update = useMutation({
    mutationFn: ({ id, input }: { id: number; input: ClientInput }) => clientsApi.update(id, input),
    onSuccess: async () => {
      setEditingId(null);
      await invalidate();
    },
  });
  const remove = useMutation({ mutationFn: clientsApi.remove, onSuccess: invalidate });

  const onDelete = (client: Client) => {
    if (window.confirm(`Delete ${client.name}? This cannot be undone.`)) {
      remove.mutate(client.id);
    }
  };

  return (
    <section>
      <h1>Clients</h1>

      <details className="panel" open={clients.data?.totalElements === 0 || undefined}>
        <summary>New client</summary>
        <ClientForm submitLabel="Add client" onSubmit={(input) => create.mutateAsync(input)} />
      </details>

      {remove.isError && (
        <p role="alert" className="form-error">
          {remove.error.message}
        </p>
      )}

      {clients.isPending && <p role="status">Loading clients…</p>}
      {clients.isError && (
        <p role="alert" className="form-error">
          Could not load clients: {clients.error.message}
        </p>
      )}
      {clients.data && clients.data.content.length === 0 && (
        <p className="empty">No clients yet. Add your first one above.</p>
      )}

      {clients.data && clients.data.content.length > 0 && (
        <ul className="card-list" aria-label="Clients">
          {clients.data.content.map((client) => (
            <li key={client.id} className="card">
              {editingId === client.id ? (
                <ClientForm
                  initial={client}
                  submitLabel="Save client"
                  onSubmit={(input) => update.mutateAsync({ id: client.id, input })}
                  onCancel={() => setEditingId(null)}
                />
              ) : (
                <>
                  <div>
                    <strong>{client.name}</strong>
                    {client.email && <div className="muted">{client.email}</div>}
                    {client.address && <div className="muted">{client.address}</div>}
                  </div>
                  <div className="card-actions">
                    <button
                      type="button"
                      className="secondary"
                      aria-label={`Edit ${client.name}`}
                      onClick={() => setEditingId(client.id)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="danger"
                      aria-label={`Delete ${client.name}`}
                      onClick={() => onDelete(client)}
                    >
                      Delete
                    </button>
                  </div>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
