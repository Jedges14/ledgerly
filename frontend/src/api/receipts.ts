import { api } from './http';

export type ReceiptStatus = 'PENDING' | 'EXTRACTED' | 'FAILED';

export interface Receipt {
  id: number;
  status: ReceiptStatus;
  extracted: {
    vendor: string;
    date: string;
    total: string;
    currency: string | null;
    confidence: number | null;
  } | null;
  failureReason: string | null;
  model: string | null;
  latencyMs: number | null;
  createdAt: string;
}

export const MAX_RECEIPT_BYTES = 10 * 1024 * 1024;
/** Polling interval while extraction runs. */
export const POLL_MS = 1500;
export const RECEIPT_ACCEPT = 'image/jpeg,image/png,application/pdf';

export const receiptsApi = {
  upload: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return api<{ id: number; status: ReceiptStatus }>('/api/v1/receipts', {
      method: 'POST',
      body: form,
    });
  },
  get: (id: number) => api<Receipt>(`/api/v1/receipts/${id}`),
};
