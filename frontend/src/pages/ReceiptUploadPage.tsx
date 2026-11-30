import { useMutation, useQuery } from '@tanstack/react-query';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { MAX_RECEIPT_BYTES, POLL_MS, RECEIPT_ACCEPT, receiptsApi } from '../api/receipts';

export function ReceiptUploadPage() {
  const navigate = useNavigate();
  const [file, setFile] = useState<File | null>(null);
  const [fileError, setFileError] = useState<string | null>(null);

  const upload = useMutation({ mutationFn: receiptsApi.upload });
  const receiptId = upload.data?.id;
  const receipt = useQuery({
    queryKey: ['receipt', receiptId],
    queryFn: () => receiptsApi.get(receiptId!),
    enabled: receiptId !== undefined,
    refetchInterval: (query) => (query.state.data?.status === 'PENDING' ? POLL_MS : false),
  });

  // Never auto-save: once extraction ends, hand the user a pre-filled form to review.
  const status = receipt.data?.status;
  useEffect(() => {
    if (receiptId !== undefined && (status === 'EXTRACTED' || status === 'FAILED')) {
      navigate(`/expenses/new?receiptId=${receiptId}`, { replace: true });
    }
  }, [receiptId, status, navigate]);

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (!file) {
      setFileError('Choose a receipt file');
      return;
    }
    if (file.size > MAX_RECEIPT_BYTES) {
      setFileError('The file is larger than 10 MB');
      return;
    }
    setFileError(null);
    upload.mutate(file);
  };

  const busy = upload.isPending || (receiptId !== undefined && status !== 'FAILED');

  return (
    <section>
      <h1>Scan a receipt</h1>
      <p className="muted">
        Upload a photo or PDF of a receipt (JPEG, PNG or PDF, up to 10 MB). We’ll read the vendor,
        date and total, and you’ll review them before anything is saved.
      </p>
      <form onSubmit={onSubmit} noValidate aria-label="Upload receipt">
        {(fileError || upload.isError) && (
          <p role="alert" className="form-error">
            {fileError ?? upload.error?.message}
          </p>
        )}
        <div className="field">
          <label htmlFor="receipt-file">Receipt file</label>
          <input
            id="receipt-file"
            type="file"
            accept={RECEIPT_ACCEPT}
            disabled={busy}
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
          />
        </div>
        <div className="form-actions">
          <button type="submit" disabled={busy}>
            Upload and read
          </button>
          <Link to="/expenses/new" className="button secondary">
            Enter manually instead
          </Link>
        </div>
      </form>
      {busy && (
        <p role="status" className="banner">
          {upload.isPending ? 'Uploading…' : 'Reading your receipt… this can take a little while.'}
        </p>
      )}
    </section>
  );
}
