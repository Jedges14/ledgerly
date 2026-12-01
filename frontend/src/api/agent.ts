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

export const agentApi = {
  status: () => api<{ enabled: boolean; model: string | null }>('/api/v1/agent/status'),
  chat: (messages: ChatMessage[]) =>
    api<AgentReply>('/api/v1/agent/chat', { method: 'POST', body: { messages } }),
};
