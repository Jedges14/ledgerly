import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { HealthStatus } from './HealthStatus';

function mockFetch(response: Partial<Response> & { json?: () => Promise<unknown> }) {
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue(response as Response);
}

describe('HealthStatus', () => {
  it('shows a loading message before the response arrives', () => {
    vi.spyOn(globalThis, 'fetch').mockReturnValue(new Promise(() => {}));
    render(<HealthStatus />);
    expect(screen.getByRole('status')).toHaveTextContent('Checking API health');
  });

  it('displays the health response from /api/v1/health', async () => {
    const fetchSpy = mockFetch({
      ok: true,
      status: 200,
      json: async () => ({
        status: 'UP',
        service: 'ledgerly',
        version: '0.0.1-SNAPSHOT',
        database: 'UP',
        timestamp: '2026-11-26T12:00:00Z',
      }),
    });

    render(<HealthStatus />);

    expect(await screen.findByTestId('api-status')).toHaveTextContent('UP');
    expect(screen.getByTestId('db-status')).toHaveTextContent('UP');
    expect(screen.getByText('ledgerly')).toBeInTheDocument();
    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/health', expect.any(Object));
  });

  it('shows a degraded database status', async () => {
    mockFetch({
      ok: true,
      status: 200,
      json: async () => ({
        status: 'DEGRADED',
        service: 'ledgerly',
        version: '0.0.1-SNAPSHOT',
        database: 'DOWN',
        timestamp: '2026-11-26T12:00:00Z',
      }),
    });

    render(<HealthStatus />);

    expect(await screen.findByTestId('api-status')).toHaveTextContent('DEGRADED');
    expect(screen.getByTestId('db-status')).toHaveTextContent('DOWN');
  });

  it('shows an error when the API returns a non-2xx status', async () => {
    mockFetch({ ok: false, status: 502 });

    render(<HealthStatus />);

    expect(await screen.findByRole('alert')).toHaveTextContent('HTTP 502');
  });

  it('shows an error when the API is unreachable', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));

    render(<HealthStatus />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to fetch');
  });
});
