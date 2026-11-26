import { useEffect, useState } from 'react';
import { fetchHealth, type HealthResponse } from '../api/health';

type State =
  { kind: 'loading' } | { kind: 'ok'; health: HealthResponse } | { kind: 'error'; message: string };

export function HealthStatus() {
  const [state, setState] = useState<State>({ kind: 'loading' });

  useEffect(() => {
    const controller = new AbortController();
    fetchHealth(controller.signal)
      .then((health) => setState({ kind: 'ok', health }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) return;
        const message = error instanceof Error ? error.message : 'Unknown error';
        setState({ kind: 'error', message });
      });
    return () => controller.abort();
  }, []);

  if (state.kind === 'loading') {
    return <p role="status">Checking API health…</p>;
  }

  if (state.kind === 'error') {
    return (
      <p role="alert" className="health health--down">
        API unreachable: {state.message}
      </p>
    );
  }

  const { health } = state;
  const healthy = health.status === 'UP';
  return (
    <section
      aria-label="API health"
      className={`health ${healthy ? 'health--up' : 'health--down'}`}
    >
      <h2>
        API status: <span data-testid="api-status">{health.status}</span>
      </h2>
      <dl>
        <dt>Service</dt>
        <dd>{health.service}</dd>
        <dt>Version</dt>
        <dd>{health.version}</dd>
        <dt>Database</dt>
        <dd data-testid="db-status">{health.database}</dd>
        <dt>Checked at</dt>
        <dd>{new Date(health.timestamp).toLocaleString()}</dd>
      </dl>
    </section>
  );
}
