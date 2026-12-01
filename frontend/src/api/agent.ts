import { api } from './http';

export interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
}

export interface AgentAction {
  tool: string;
  summary: string;
  ok: boolean;
}

export interface AgentReply {
  reply: string;
  actions: AgentAction[];
  model: string;
}

export interface AgentStatus {
  enabled: boolean;
  /** The provider tried first, e.g. "Groq · openai/gpt-oss-120b". */
  model: string | null;
  /** Every free provider in the pool, in the order they are tried. */
  providers?: string[];
}

export const agentApi = {
  status: () => api<AgentStatus>('/api/v1/agent/status'),
  chat: (messages: ChatMessage[]) =>
    api<AgentReply>('/api/v1/agent/chat', { method: 'POST', body: { messages } }),
};
