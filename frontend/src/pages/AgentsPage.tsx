import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { agentApi, type AgentAction, type ChatMessage } from '../api/agent';

interface Turn {
  message: ChatMessage;
  actions?: AgentAction[];
  /** Which provider in the pool answered. */
  model?: string;
}

/** "Groq · openai/gpt-oss-120b" -> "Groq" */
const providerName = (label: string) => label.split(' · ')[0];

const SUGGESTIONS = [
  'How is this month going?',
  'Which invoices are overdue?',
  'What did I spend on software this month?',
  'Add a client called Northwind Traders',
];

/** Keep the request small: the server is stateless, so we send recent turns each time. */
const HISTORY_LIMIT = 12;

export function AgentsPage() {
  const queryClient = useQueryClient();
  const status = useQuery({ queryKey: ['agent-status'], queryFn: agentApi.status });
  const [turns, setTurns] = useState<Turn[]>([]);
  const [draft, setDraft] = useState('');
  const endRef = useRef<HTMLDivElement>(null);

  const send = useMutation({
    mutationFn: (messages: ChatMessage[]) => agentApi.chat(messages),
    onSuccess: async (reply) => {
      setTurns((t) => [
        ...t,
        {
          message: { role: 'assistant', content: reply.reply },
          actions: reply.actions,
          model: reply.model,
        },
      ]);
      // The agent may have changed data: refresh what other pages show.
      if (reply.actions.some((a) => a.ok && !a.summary.startsWith('Looked up'))) {
        await Promise.all(
          ['clients', 'invoices', 'invoice', 'dashboard'].map((key) =>
            queryClient.invalidateQueries({ queryKey: [key] }),
          ),
        );
      }
    },
  });

  useEffect(() => {
    endRef.current?.scrollIntoView?.({ block: 'end' });
  }, [turns, send.isPending]);

  const submit = (text: string) => {
    const content = text.trim();
    if (!content || send.isPending) return;
    const next: Turn[] = [...turns, { message: { role: 'user', content } }];
    setTurns(next);
    setDraft('');
    send.mutate(next.slice(-HISTORY_LIMIT).map((t) => t.message));
  };

  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    submit(draft);
  };

  if (status.isPending) return <p role="status">Loading…</p>;

  return (
    <section className="agents">
      <div className="page-header">
        <h1>Agents</h1>
        {status.data?.enabled && (
          <span className="muted" title={(status.data.providers ?? []).join('\n')}>
            {(status.data.providers?.length ?? 0) > 1
              ? `Free AI pool: ${status.data.providers!.map(providerName).join(', ')}`
              : `Model: ${status.data.model}`}
          </span>
        )}
      </div>
      <p className="muted">
        Ask about your business or tell the assistant what to do. It can read your dashboard,
        invoices, expenses and clients, add clients, draft invoices and update invoice status.
        Everything it does is listed under its reply.
      </p>

      {!status.data?.enabled ? (
        <p className="banner" role="note">
          The AI agent isn’t switched on for this server. It runs on free models: a pool of free
          hosted tiers (Groq, Google Gemini, OpenRouter) or a local Ollama model (see the README).
        </p>
      ) : (
        <>
          <div className="chat" role="log" aria-label="Conversation" aria-live="polite">
            {turns.length === 0 && (
              <div className="suggestions">
                {SUGGESTIONS.map((s) => (
                  <button key={s} type="button" className="secondary" onClick={() => submit(s)}>
                    {s}
                  </button>
                ))}
              </div>
            )}
            {turns.map((turn, i) => (
              <div key={i} className={`bubble bubble--${turn.message.role}`}>
                <span className="visually-hidden">
                  {turn.message.role === 'user' ? 'You' : 'Assistant'}:
                </span>
                <p>{turn.message.content}</p>
                {turn.actions && turn.actions.length > 0 && (
                  <ul className="actions" aria-label="Actions taken">
                    {turn.actions.map((a, j) => (
                      <li key={j} className={a.ok ? 'action' : 'action action--failed'}>
                        {a.ok ? '✓' : '✗'} {a.summary}
                      </li>
                    ))}
                  </ul>
                )}
                {turn.model && <p className="answered-by muted">Answered by {turn.model}</p>}
              </div>
            ))}
            {send.isPending && (
              <p role="status" className="muted">
                Thinking…
              </p>
            )}
            <div ref={endRef} />
          </div>

          {send.isError && (
            <p role="alert" className="form-error">
              {send.error.message}
            </p>
          )}

          <form onSubmit={onSubmit} className="chat-form" aria-label="Message the assistant">
            <label htmlFor="agent-input" className="visually-hidden">
              Message
            </label>
            <textarea
              id="agent-input"
              rows={2}
              maxLength={2000}
              value={draft}
              placeholder="e.g. Draft an invoice for Northwind: 10 hours of design at $85"
              onChange={(e) => setDraft(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault();
                  submit(draft);
                }
              }}
            />
            <button type="submit" disabled={send.isPending || !draft.trim()}>
              Send
            </button>
          </form>
        </>
      )}
    </section>
  );
}
