import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import type { ChatMessage } from '../api/agent';
import { renderApp } from '../test/render';
import { server } from '../test/server';

function useAgent(enabled = true) {
  const sent: ChatMessage[][] = [];
  server.use(
    http.get('*/api/v1/agent/status', () =>
      HttpResponse.json({
        enabled,
        model: enabled ? 'Groq · openai/gpt-oss-120b' : null,
        providers: enabled
          ? [
              'Groq · openai/gpt-oss-120b',
              'Gemini · gemini-3.5-flash-lite',
              'OpenRouter · openrouter/free',
            ]
          : [],
      }),
    ),
    http.post('*/api/v1/agent/chat', async ({ request }) => {
      const body = (await request.json()) as { messages: ChatMessage[] };
      sent.push(body.messages);
      return HttpResponse.json({
        reply: 'Created Northwind Traders.',
        actions: [{ tool: 'create_client', summary: 'Created client Northwind Traders', ok: true }],
        model: 'Gemini · gemini-3.5-flash-lite',
      });
    }),
  );
  return sent;
}

describe('AgentsPage', () => {
  it('is in the main navigation after Clients', async () => {
    useAgent();
    renderApp({ route: '/agents', loggedIn: true });

    const nav = await screen.findByRole('navigation', { name: 'Main' });
    const links = within(nav)
      .getAllByRole('link')
      .map((l) => l.textContent);
    expect(links.slice(-2)).toEqual(['Clients', 'Agents']);
  });

  it('sends the conversation and shows the reply with the actions taken', async () => {
    const sent = useAgent();
    const { user } = renderApp({ route: '/agents', loggedIn: true });

    await user.type(
      await screen.findByLabelText('Message'),
      'Add a client called Northwind Traders',
    );
    await user.click(screen.getByRole('button', { name: 'Send' }));

    const log = screen.getByRole('log', { name: 'Conversation' });
    expect(await within(log).findByText('Created Northwind Traders.')).toBeInTheDocument();
    expect(within(log).getByRole('list', { name: 'Actions taken' })).toHaveTextContent(
      '✓ Created client Northwind Traders',
    );
    expect(sent[0]).toEqual([{ role: 'user', content: 'Add a client called Northwind Traders' }]);
  });

  it('shows the free provider pool and which provider answered', async () => {
    useAgent();
    const { user } = renderApp({ route: '/agents', loggedIn: true });

    expect(await screen.findByText('Free AI pool: Groq, Gemini, OpenRouter')).toBeInTheDocument();
    await user.click(await screen.findByRole('button', { name: 'How is this month going?' }));

    expect(
      await screen.findByText('Answered by Gemini · gemini-3.5-flash-lite'),
    ).toBeInTheDocument();
  });

  it('offers suggestions that send immediately', async () => {
    const sent = useAgent();
    const { user } = renderApp({ route: '/agents', loggedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Which invoices are overdue?' }));

    expect(await screen.findByText('Created Northwind Traders.')).toBeInTheDocument();
    expect(sent[0][0].content).toBe('Which invoices are overdue?');
  });

  it('explains when the agent is not configured', async () => {
    useAgent(false);
    renderApp({ route: '/agents', loggedIn: true });

    expect(await screen.findByRole('note')).toHaveTextContent('isn’t switched on');
    expect(screen.queryByLabelText('Message')).not.toBeInTheDocument();
  });

  it('shows provider errors', async () => {
    useAgent();
    server.use(
      http.post('*/api/v1/agent/chat', () =>
        HttpResponse.json(
          { status: 502, detail: "The AI provider didn't respond. Try again in a moment." },
          { status: 502 },
        ),
      ),
    );
    const { user } = renderApp({ route: '/agents', loggedIn: true });

    await user.type(await screen.findByLabelText('Message'), 'hello');
    await user.click(screen.getByRole('button', { name: 'Send' }));

    expect(await screen.findByRole('alert')).toHaveTextContent("didn't respond");
  });
});
